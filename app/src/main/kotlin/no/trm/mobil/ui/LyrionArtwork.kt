package no.trm.mobil.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.player.ArtworkTokenRegistry
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.Semaphore

object ArtworkCache {
    private const val MAX_ARTWORK_BYTES = 10 * 1024 * 1024
    private val loopbackSemaphore = Semaphore(4)
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val jpegCache = object : LruCache<String, ByteArray>(24) {
        override fun sizeOf(key: String, value: ByteArray): Int = 1
    }

    fun get(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return cache.get(url)
    }

    fun clear() {
        cache.evictAll()
        jpegCache.evictAll()
    }

    private data class DownloadOutcome(val bitmap: Bitmap?, val securityBlocked: Boolean = false)

    internal fun verifySocketAddress(
        remote: InetAddress?,
        expectedHost: String,
        requestHost: String?,
        pinnedAddresses: List<InetAddress>
    ): Boolean {
        if (remote == null) return false
        val blockedPrivate = remote.isLoopbackAddress ||
            remote.isSiteLocalAddress ||
            remote.isLinkLocalAddress ||
            remote.isAnyLocalAddress ||
            ArtworkTokenRegistry.isPrivateOrLoopbackHost(remote.hostAddress.orEmpty())
        if (blockedPrivate) return false
        if (requestHost.equals(expectedHost, ignoreCase = true) && pinnedAddresses.isNotEmpty()) {
            if (pinnedAddresses.none { it == remote }) return false
        }
        return true
    }

    fun fetchBlocking(url: String, maxSizePx: Int = 720): Bitmap? {
        cache.get(url)?.let { return it }
        val direct = downloadBitmap(url, maxSizePx)
        if (direct.bitmap != null) {
            cache.put(url, direct.bitmap)
            return direct.bitmap
        }
        if (direct.securityBlocked) {
            return null
        }
        val proxyUrl = LyrionFormatters.imageProxyFallbackUrl(url)
        if (proxyUrl != null) {
            cache.get(proxyUrl)?.let { return it }
            val proxied = downloadBitmap(proxyUrl, maxSizePx)
            if (proxied.bitmap != null) {
                cache.put(url, proxied.bitmap)
                return proxied.bitmap
            }
        }
        return null
    }

    fun fetchWithFallback(primaryUrl: String?, fallbackUrl: String?, maxSizePx: Int = 720): Bitmap? {
        val p = primaryUrl?.trim().orEmpty()
        if (p.isNotEmpty()) {
            fetchBlocking(p, maxSizePx)?.let { return it }
        }
        val f = fallbackUrl?.trim().orEmpty()
        if (f.isNotEmpty() && f != p) {
            fetchBlocking(f, maxSizePx)?.let { return it }
        }
        return null
    }

    fun fetchJpegBytesWithFallback(primaryUrl: String?, fallbackUrl: String?, maxSizePx: Int = 960): ByteArray? {
        val key = "${primaryUrl.orEmpty()}|${fallbackUrl.orEmpty()}|$maxSizePx"
        jpegCache.get(key)?.let { return it }
        val bmp = fetchWithFallback(primaryUrl, fallbackUrl, maxSizePx) ?: return null
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)
        val bytes = out.toByteArray()
        if (bytes.isNotEmpty()) {
            jpegCache.put(key, bytes)
        }
        return bytes.takeIf { it.isNotEmpty() }
    }

    private class ArtworkSecurityBlockedException(msg: String) : java.io.IOException(msg)

    private fun downloadBitmap(startUrl: String, maxSizePx: Int): DownloadOutcome {
        var currentUrl = upgradeExternalHttp(startUrl)
        if (!ArtworkTokenRegistry.isAllowedArtworkSourceUrl(currentUrl)) {
            return DownloadOutcome(null, securityBlocked = true)
        }
        val startParsed = runCatching { URL(currentUrl) }.getOrNull() ?: return DownloadOutcome(null)
        val initialWasLoopback = (
            startParsed.host.equals("127.0.0.1", ignoreCase = true) ||
                startParsed.host.equals("localhost", ignoreCase = true)
            ) && startParsed.port == LocalRouter.HTTP_PORT

        for (hop in 0 until 5) {
            if (hop > 0 && !ArtworkTokenRegistry.isAllowedArtworkRedirect(currentUrl)) {
                return DownloadOutcome(null, securityBlocked = true)
            }
            val parsed = runCatching { URL(currentUrl) }.getOrNull() ?: return DownloadOutcome(null)
            val isInitialLoopbackHop = (hop == 0 && initialWasLoopback)
            var pinnedExternalAddrs: List<InetAddress> = emptyList()
            if (!isInitialLoopbackHop) {
                val addrs = runCatching { InetAddress.getAllByName(parsed.host) }.getOrNull()
                if (addrs.isNullOrEmpty()) {
                    return DownloadOutcome(null)
                }
                if (addrs.any {
                        it.isLoopbackAddress ||
                            it.isSiteLocalAddress ||
                            it.isLinkLocalAddress ||
                            it.isAnyLocalAddress ||
                            ArtworkTokenRegistry.isPrivateOrLoopbackHost(it.hostAddress.orEmpty())
                    }
                ) {
                    return DownloadOutcome(null, securityBlocked = true)
                }
                pinnedExternalAddrs = addrs.toList()
            }
            var conn: HttpURLConnection? = null
            var acquired = false
            try {
                if (isInitialLoopbackHop) {
                    loopbackSemaphore.acquire()
                    acquired = true
                }
                conn = (parsed.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 4_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "RallarMekk/1.2")
                    if (isInitialLoopbackHop) {
                        setRequestProperty(LocalRouter.AUTH_HEADER, LocalRouter.SHARED_AUTH_TOKEN)
                    } else if (pinnedExternalAddrs.isNotEmpty() && this is javax.net.ssl.HttpsURLConnection) {
                        sslSocketFactory = PinnedAddressSslSocketFactory(
                            javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory(),
                            parsed.host,
                            pinnedExternalAddrs
                        )
                    }
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (loc.isEmpty()) return DownloadOutcome(null)
                    val resolved = URL(parsed, loc).toString()
                    val upgraded = upgradeExternalHttp(resolved)
                    if (!ArtworkTokenRegistry.isAllowedArtworkRedirect(upgraded)) {
                        return DownloadOutcome(null, securityBlocked = true)
                    }
                    currentUrl = upgraded
                    continue
                }
                if (code !in 200..299) return DownloadOutcome(null)
                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_ARTWORK_BYTES) return DownloadOutcome(null)
                val bytes = conn.inputStream.use { readBoundedBytes(it, MAX_ARTWORK_BYTES) } ?: return DownloadOutcome(null)
                if (bytes.isEmpty()) return DownloadOutcome(null)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return DownloadOutcome(null)
                var sample = 1
                while (bounds.outWidth / sample > maxSizePx || bounds.outHeight / sample > maxSizePx) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                return DownloadOutcome(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts))
            } catch (_: ArtworkSecurityBlockedException) {
                return DownloadOutcome(null, securityBlocked = true)
            } catch (_: Throwable) {
                return DownloadOutcome(null)
            } finally {
                conn?.disconnect()
                if (acquired) {
                    loopbackSemaphore.release()
                }
            }
        }
        return DownloadOutcome(null)
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private class PinnedAddressSslSocketFactory(
        private val delegate: javax.net.ssl.SSLSocketFactory,
        private val expectedHost: String,
        private val pinnedAddresses: List<InetAddress>
    ) : javax.net.ssl.SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites
        override fun createSocket(s: java.net.Socket?, host: String?, port: Int, autoClose: Boolean): java.net.Socket {
            val sock = s ?: throw ArtworkSecurityBlockedException("Missing underlying socket for TLS")
            if (!verifySocketAddress(sock.inetAddress, expectedHost, host, pinnedAddresses)) {
                if (autoClose) runCatching { sock.close() }
                throw ArtworkSecurityBlockedException("Rejected unpinned or private IP during TLS handshake")
            }
            return delegate.createSocket(sock, host, port, autoClose)
        }
        override fun createSocket(host: String?, port: Int): java.net.Socket {
            val targets = if (host.equals(expectedHost, ignoreCase = true) && pinnedAddresses.isNotEmpty()) {
                pinnedAddresses
            } else {
                listOf(InetAddress.getByName(host))
            }
            var lastErr: java.io.IOException? = null
            for (addr in targets) {
                if (!verifySocketAddress(addr, expectedHost, host, pinnedAddresses)) {
                    throw ArtworkSecurityBlockedException("Rejected private or unpinned IP for $host")
                }
                val raw = java.net.Socket()
                try {
                    raw.connect(java.net.InetSocketAddress(addr, port), 4_000)
                    return delegate.createSocket(raw, host ?: expectedHost, port, true)
                } catch (e: java.io.IOException) {
                    runCatching { raw.close() }
                    lastErr = e
                }
            }
            throw lastErr ?: java.io.IOException("Could not connect to $expectedHost:$port")
        }
        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): java.net.Socket =
            createSocket(host, port)
        override fun createSocket(host: InetAddress?, port: Int): java.net.Socket {
            if (!verifySocketAddress(host, expectedHost, expectedHost, pinnedAddresses)) {
                throw ArtworkSecurityBlockedException("Rejected private or unpinned IP")
            }
            return delegate.createSocket(host, port)
        }
        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): java.net.Socket {
            if (!verifySocketAddress(address, expectedHost, expectedHost, pinnedAddresses)) {
                throw ArtworkSecurityBlockedException("Rejected private or unpinned IP")
            }
            return delegate.createSocket(address, port, localAddress, localPort)
        }
    }

    private fun upgradeExternalHttp(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val host = runCatching { URL(trimmed).host.lowercase() }.getOrNull().orEmpty()
        if (ArtworkTokenRegistry.isPrivateOrLoopbackHost(host)) {
            return trimmed
        }
        return "https://" + trimmed.substring("http://".length)
    }
}

@Composable
fun LyrionArtwork(
    imagePath: String?,
    fallbackText: String,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 6,
    accentTint: Color = RoonColors.SurfaceElevated,
    fallbackImagePath: String? = null
) {
    var bitmap by remember(imagePath, fallbackImagePath) {
        mutableStateOf(ArtworkCache.get(imagePath) ?: ArtworkCache.get(fallbackImagePath))
    }

    LaunchedEffect(imagePath, fallbackImagePath) {
        val primary = imagePath?.trim().orEmpty()
        val secondary = fallbackImagePath?.trim().orEmpty()
        if (primary.isEmpty() && secondary.isEmpty()) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = ArtworkCache.get(primary) ?: ArtworkCache.get(secondary)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            ArtworkCache.fetchWithFallback(primary.ifEmpty { null }, secondary.ifEmpty { null })
        }
        if (loaded != null) {
            bitmap = loaded
        } else {
            bitmap = null
        }
    }

    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(accentTint)
            .border(1.dp, RoonColors.Hairline, shape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val compact = maxWidth < 56.dp
            Text(
                text = fallbackText.take(12).uppercase(),
                color = RoonColors.TextSecondary,
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (compact) 0.sp else 0.8.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(if (compact) 2.dp else 6.dp)
            )
        }
    }
}
