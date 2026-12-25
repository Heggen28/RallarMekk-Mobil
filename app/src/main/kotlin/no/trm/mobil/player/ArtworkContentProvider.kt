package no.trm.mobil.player

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import no.trm.mobil.TrmMobilApp
import no.trm.mobil.core.TunnelState
import no.trm.mobil.lyrion.LyrionFormatters
import no.trm.mobil.ui.ArtworkCache
import java.io.File
import java.io.FileNotFoundException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Ren JVM-testbar register- og valideringslogikk for [ArtworkContentProvider].
 * Bruker ingen `android.*` eller `org.json.*`-typer slik at enhetstester i `:app` kjører uten stubs.
 */
object ArtworkTokenRegistry {

    private val TOKEN_FILE_RE = Regex("^([0-9a-f]{32})\\.jpg$")
    private val TOKEN_RE = Regex("^[0-9a-f]{32}$")
    private val LOCAL_TILE_RE = Regex("^local://tile/[a-z0-9_-]{1,48}$")
    private val STATIC_IMAGE_EXT_RE = Regex("\\.(png|jpe?g|webp|gif)$", RegexOption.IGNORE_CASE)
    private val FORBIDDEN_QUERY_RE = Regex(
        "(^|&)(p0|p1|p2|command|action|savesettings|trm_csrf|lag_qr|sett_admin_pin)=",
        RegexOption.IGNORE_CASE
    )

    fun buildAuthority(packageName: String): String = "$packageName.artwork"

    fun isPrivateOrLoopbackHost(rawHost: String?): Boolean {
        val h = rawHost?.trim()?.lowercase()?.removeSurrounding("[", "]").orEmpty()
        if (h.isEmpty()) return true
        if (h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".lan")) return true
        if (h == "::1" || h == "0:0:0:0:0:0:0:1" || h == "::") return true
        if (h.startsWith("fe80:") || h.startsWith("fc") || h.startsWith("fd") || h.startsWith("::ffff:")) return true
        val parts = h.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            if (a == 127 || a == 0 || a == 10) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
            if (a == 169 && b == 254) return true
            if (a == 100 && b in 64..127) return true
        }
        return false
    }

    fun isAllowedLoopbackArtworkPath(rawPath: String?, rawQuery: String?): Boolean {
        val p = rawPath?.trim().orEmpty()
        if (p.isEmpty() || !p.startsWith("/") || p.contains("..") || p.contains('\\')) return false
        val lowP = p.lowercase()
        if (lowP.contains("/jsonrpc.js") ||
            lowP.startsWith("/plugins/trmmobilserver") ||
            lowP.startsWith("/plugins/trmhjemmeforbindelse") ||
            lowP.startsWith("/settings") ||
            lowP.startsWith("/classic") ||
            lowP.startsWith("/material")
        ) {
            return false
        }
        val pathAllowed = when {
            lowP.startsWith("/music/") -> true
            lowP.startsWith("/imageproxy/") -> {
                val encodedSeg = p.substring("/imageproxy/".length).substringBefore('/')
                val decoded = runCatching {
                    java.net.URLDecoder.decode(encodedSeg, StandardCharsets.UTF_8.name())
                }.getOrNull()?.trim().orEmpty()
                val targetUri = runCatching { URI(decoded) }.getOrNull()
                val targetScheme = targetUri?.scheme?.lowercase().orEmpty()
                val targetHost = targetUri?.host?.lowercase().orEmpty()
                (targetScheme == "http" || targetScheme == "https") &&
                    targetUri?.userInfo == null &&
                    !isPrivateOrLoopbackHost(targetHost)
            }
            lowP.startsWith("/plugins/") -> STATIC_IMAGE_EXT_RE.containsMatchIn(lowP)
            lowP.startsWith("/html/images/") -> STATIC_IMAGE_EXT_RE.containsMatchIn(lowP)
            else -> false
        }
        if (!pathAllowed) return false
        val q = rawQuery?.trim().orEmpty()
        if (q.isNotEmpty()) {
            if (FORBIDDEN_QUERY_RE.containsMatchIn(q)) return false
            val lowQ = q.lowercase()
            if (lowQ.contains("_sperr") || lowQ.contains("_tillat") || lowQ.contains("_slett") || lowQ.contains("_modus")) {
                return false
            }
        }
        return true
    }

    fun isAllowedArtworkSourceUrl(normalizedUrl: String?): Boolean {
        val u = normalizedUrl?.trim().orEmpty()
        if (u.isEmpty()) return false
        if (u.contains('\r') || u.contains('\n') || u.contains("..") || u.contains('\\')) return false
        val low = u.lowercase()
        if (LOCAL_TILE_RE.matches(low)) return true
        val uri = runCatching { URI(u) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (host.isEmpty() || uri.userInfo != null) return false
        return when (scheme) {
            "http" -> (host == "127.0.0.1" || host == "localhost") &&
                uri.port == 9000 &&
                isAllowedLoopbackArtworkPath(uri.rawPath, uri.rawQuery)
            "https" -> !isPrivateOrLoopbackHost(host)
            else -> false
        }
    }

    fun isAllowedArtworkRedirect(nextUrl: String?): Boolean {
        val u = nextUrl?.trim().orEmpty()
        if (!u.startsWith("https://", ignoreCase = true)) return false
        return isAllowedArtworkSourceUrl(u)
    }

    private val DEFAULT_JVM_TEST_SECRET = ByteArray(32) { (it + 1).toByte() }

    fun computeToken(normalizedUrl: String, hmacKey: ByteArray = DEFAULT_JVM_TEST_SECRET): String {
        val keyBytes = if (hmacKey.isNotEmpty()) hmacKey else DEFAULT_JVM_TEST_SECRET
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        val digest = mac.doFinal(normalizedUrl.toByteArray(StandardCharsets.UTF_8))
        val sb = StringBuilder(32)
        for (i in 0 until 16) {
            val b = digest[i].toInt() and 0xFF
            sb.append(HEX_CHARS[b ushr 4])
            sb.append(HEX_CHARS[b and 0x0F])
        }
        return sb.toString()
    }

    fun parseValidTokenFromPathSegments(segments: List<String>?): String? {
        if (segments == null || segments.size != 2) return null
        if (segments[0] != "art") return null
        val m = TOKEN_FILE_RE.matchEntire(segments[1]) ?: return null
        return m.groupValues[1]
    }

    fun serializeIndex(entries: Map<String, String>): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val sb = StringBuilder()
        for ((token, url) in entries) {
            if (!TOKEN_RE.matches(token) || !isAllowedArtworkSourceUrl(url)) continue
            val b64 = enc.encodeToString(url.toByteArray(StandardCharsets.UTF_8))
            sb.append(token).append('\t').append(b64).append('\n')
        }
        return sb.toString()
    }

    fun deserializeIndex(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val dec = Base64.getUrlDecoder()
        for (line in raw.lineSequence()) {
            val idx = line.indexOf('\t')
            if (idx <= 0) continue
            val token = line.substring(0, idx).trim()
            val b64 = line.substring(idx + 1).trim()
            if (!TOKEN_RE.matches(token) || b64.isEmpty()) continue
            val decoded = runCatching {
                String(dec.decode(b64), StandardCharsets.UTF_8)
            }.getOrNull() ?: continue
            if (isAllowedArtworkSourceUrl(decoded)) {
                out[token] = decoded
            }
        }
        return out
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Intern ContentProvider (`${applicationId}.artwork`) som eksponerer mellomlagrede albumomslag
 * til Android Auto over `content://` (Android Auto blokkerer direkte `http://127.0.0.1:9000`-URL-er).
 */
class ArtworkContentProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? {
        return if (ArtworkTokenRegistry.parseValidTokenFromPathSegments(uri.pathSegments) != null) {
            "image/*"
        } else {
            null
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val token = ArtworkTokenRegistry.parseValidTokenFromPathSegments(uri.pathSegments) ?: return null
        val ctx = context ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols, 1)
        val artFile = File(artCacheDir(ctx), "$token.jpg")
        val row = Array<Any?>(cols.size) { i ->
            when (cols[i]) {
                OpenableColumns.DISPLAY_NAME -> "$token.jpg"
                OpenableColumns.SIZE -> if (artFile.isFile && artFile.length() > 0L) artFile.length() else null
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") {
            throw SecurityException("Read-only provider")
        }
        val token = ArtworkTokenRegistry.parseValidTokenFromPathSegments(uri.pathSegments)
            ?: throw FileNotFoundException("Invalid artwork URI")
        val ctx = context ?: throw FileNotFoundException("No context")
        val dir = artCacheDir(ctx)
        val targetFile = File(dir, "$token.jpg")
        if (targetFile.isFile && targetFile.length() > 0L) {
            return ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        val sourceUrl = lookupUrlForToken(ctx, token)
            ?: throw FileNotFoundException("Unregistered artwork token")

        if (sourceUrl.startsWith("local://tile/")) {
            val slug = sourceUrl.removePrefix("local://tile/")
            val bytes = AutoTileArtworkGenerator.generateTileJpeg(ctx, slug)
            writeJpegAtomically(dir, token, bytes)
            return ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        if (isLoopbackHttp(sourceUrl)) {
            waitForTunnelIfConnecting(ctx)
        }

        val bytes = ArtworkCache.fetchJpegBytesWithFallback(sourceUrl, null, maxSizePx = 960)
            ?: throw FileNotFoundException("Artwork fetch failed")

        writeJpegAtomically(dir, token, bytes)
        return ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        private const val MAX_REGISTERED_TOKENS = 1024
        private const val MAX_CACHED_IMAGE_FILES = 256
        private const val DIR_NAME = "auto_art_hd"
        private const val INDEX_FILE_NAME = "index.txt"
        private const val HMAC_KEY_FILE_NAME = "artwork_hmac.key"

        private val lock = Any()
        private var hmacKeyCache: ByteArray? = null
        private var hydrated = false
        private val urlByToken = object : LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
                return size > MAX_REGISTERED_TOKENS
            }
        }

        private val persistExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "ArtworkArtPersist").apply { isDaemon = true }
        }

        private fun getOrCreateHmacKeyLocked(context: Context): ByteArray {
            hmacKeyCache?.let { return it }
            val appCtx = context.applicationContext
            val keyFile = File(appCtx.noBackupFilesDir, HMAC_KEY_FILE_NAME)
            val existing = runCatching {
                if (keyFile.isFile) keyFile.readBytes() else null
            }.getOrNull()
            if (existing != null && existing.size == 32) {
                hmacKeyCache = existing
                return existing
            }
            val fresh = ByteArray(32)
            SecureRandom().nextBytes(fresh)
            runCatching {
                keyFile.parentFile?.mkdirs()
                val tmp = File(appCtx.noBackupFilesDir, "$HMAC_KEY_FILE_NAME.tmp")
                tmp.writeBytes(fresh)
                if (!tmp.renameTo(keyFile)) {
                    keyFile.writeBytes(fresh)
                    tmp.delete()
                }
            }
            hmacKeyCache = fresh
            return fresh
        }

        private fun artCacheDir(context: Context): File {
            return File(context.cacheDir, DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
        }

        private fun ensureHydratedLocked(context: Context) {
            if (hydrated) return
            hydrated = true
            val indexFile = File(artCacheDir(context), INDEX_FILE_NAME)
            if (!indexFile.isFile) return
            val raw = runCatching { indexFile.readText(StandardCharsets.UTF_8) }.getOrNull().orEmpty()
            if (raw.isEmpty()) return
            for ((token, url) in ArtworkTokenRegistry.deserializeIndex(raw)) {
                urlByToken[token] = url
            }
        }

        private fun scheduleIndexPersist(context: Context, snapshot: Map<String, String>) {
            val appCtx = context.applicationContext
            persistExecutor.execute {
                runCatching {
                    val dir = artCacheDir(appCtx)
                    val tmp = File(dir, "$INDEX_FILE_NAME.tmp")
                    val dst = File(dir, INDEX_FILE_NAME)
                    tmp.writeText(ArtworkTokenRegistry.serializeIndex(snapshot), StandardCharsets.UTF_8)
                    if (!tmp.renameTo(dst)) {
                        dst.writeText(ArtworkTokenRegistry.serializeIndex(snapshot), StandardCharsets.UTF_8)
                        tmp.delete()
                    }
                }
            }
        }

        fun registerArtworkUrl(context: Context, rawUrl: String?): Uri? {
            val normalized = LyrionFormatters.normalizeArtworkUrl(rawUrl) ?: return null
            if (!ArtworkTokenRegistry.isAllowedArtworkSourceUrl(normalized)) return null
            var token = ""
            var snapshotToWrite: Map<String, String>? = null
            synchronized(lock) {
                val hmacKey = getOrCreateHmacKeyLocked(context)
                token = ArtworkTokenRegistry.computeToken(normalized, hmacKey)
                ensureHydratedLocked(context)
                val prev = urlByToken.put(token, normalized)
                if (prev != normalized) {
                    snapshotToWrite = LinkedHashMap(urlByToken)
                }
            }
            snapshotToWrite?.let { scheduleIndexPersist(context, it) }
            val authority = ArtworkTokenRegistry.buildAuthority(context.packageName)
            return Uri.parse("content://$authority/art/$token.jpg")
        }

        fun seedCachedJpeg(context: Context, rawUrl: String?, jpegBytes: ByteArray?, overwrite: Boolean = false) {
            if (jpegBytes == null || jpegBytes.isEmpty()) return
            val normalized = LyrionFormatters.normalizeArtworkUrl(rawUrl) ?: return
            if (!ArtworkTokenRegistry.isAllowedArtworkSourceUrl(normalized)) return
            val token = synchronized(lock) {
                ArtworkTokenRegistry.computeToken(normalized, getOrCreateHmacKeyLocked(context))
            }
            registerArtworkUrl(context, normalized)
            val appCtx = context.applicationContext
            val dir = artCacheDir(appCtx)
            val target = File(dir, "$token.jpg")
            if (!overwrite && target.isFile && target.length() > 0L) return
            persistExecutor.execute {
                runCatching {
                    writeJpegAtomically(dir, token, jpegBytes)
                }
            }
        }

        /**
         * Deletes cached JPEG files for all registered `local://tile/` tokens so they are
         * regenerated on demand (e.g. after a locale change), leaving remote covers and the index intact.
         */
        fun invalidateLocalTileFiles(context: Context) {
            val appCtx = context.applicationContext
            val localTokens = synchronized(lock) {
                ensureHydratedLocked(appCtx)
                urlByToken.entries
                    .filter { it.value.startsWith("local://tile/") }
                    .map { it.key }
            }
            if (localTokens.isEmpty()) return
            val dir = artCacheDir(appCtx)
            for (token in localTokens) {
                runCatching { File(dir, "$token.jpg").delete() }
            }
        }

        private fun lookupUrlForToken(context: Context, token: String): String? {
            synchronized(lock) {
                ensureHydratedLocked(context)
                return urlByToken[token]
            }
        }

        private fun isLoopbackHttp(url: String): Boolean {
            val low = url.lowercase()
            return low.startsWith("http://127.0.0.1:") || low.startsWith("http://localhost:")
        }

        private fun waitForTunnelIfConnecting(context: Context) {
            val app = context.applicationContext as? TrmMobilApp ?: return
            val deadline = System.currentTimeMillis() + 2_000L
            while (System.currentTimeMillis() < deadline) {
                val st = app.tunnelManager.currentState()
                if (st !is TunnelState.ProbingLan && st !is TunnelState.ConnectingSsh) {
                    return
                }
                runCatching { Thread.sleep(150L) }
            }
        }

        private fun writeJpegAtomically(dir: File, token: String, bytes: ByteArray) {
            if (!dir.exists()) dir.mkdirs()
            val tmp = File(dir, "$token.${Thread.currentThread().id}.tmp")
            val dst = File(dir, "$token.jpg")
            try {
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(dst)) {
                    dst.writeBytes(bytes)
                    tmp.delete()
                }
            } catch (t: Throwable) {
                tmp.delete()
                throw t
            }
            trimCachedJpegs(dir)
        }

        private fun trimCachedJpegs(dir: File) {
            val files = dir.listFiles { _, name -> name.endsWith(".jpg") } ?: return
            if (files.size <= MAX_CACHED_IMAGE_FILES) return
            files.sortBy { it.lastModified() }
            val excess = files.size - MAX_CACHED_IMAGE_FILES
            for (i in 0 until excess) {
                runCatching { files[i].delete() }
            }
        }
    }
}
