package no.trm.mobil.core

import com.jcraft.jsch.ChannelDirectTCPIP
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.BindException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class RouterBindException(
    val port: Int,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

class SlimPortBlockedException(
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

interface TunnelStream : Closeable {
    val inputStream: InputStream
    val outputStream: OutputStream
    fun shutdownOutput()
}

class SocketTunnelStream(private val socket: Socket) : TunnelStream {
    override val inputStream: InputStream = socket.getInputStream()
    override val outputStream: OutputStream = socket.getOutputStream()

    override fun shutdownOutput() {
        try {
            if (!socket.isClosed && !socket.isOutputShutdown) {
                socket.shutdownOutput()
            }
        } catch (_: IOException) {
        }
    }

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
        }
    }
}

class JschChannelTunnelStream(
    private val channel: ChannelDirectTCPIP,
    override val inputStream: InputStream,
    override val outputStream: OutputStream
) : TunnelStream {
    override fun shutdownOutput() {
        try {
            // Lukking av kanalens OutputStream sender SSH_MSG_CHANNEL_EOF uten å drepe innkommende strøm.
            outputStream.close()
        } catch (_: IOException) {
        }
    }

    override fun close() {
        try {
            channel.disconnect()
        } catch (_: Throwable) {
        }
    }
}

fun interface SshChannelOpener {
    val isSessionConnected: Boolean get() = true

    fun openDirectTcpIp(
        targetHost: String,
        targetPort: Int,
        connectTimeoutMs: Int,
        originPort: Int
    ): TunnelStream
}

class JschChannelOpener(private val session: Session) : SshChannelOpener {
    override val isSessionConnected: Boolean
        get() = session.isConnected

    override fun openDirectTcpIp(
        targetHost: String,
        targetPort: Int,
        connectTimeoutMs: Int,
        originPort: Int
    ): TunnelStream {
        val channel = session.openChannel("direct-tcpip") as ChannelDirectTCPIP
        channel.setHost(targetHost)
        channel.setPort(targetPort)
        channel.setOrgIPAddress(LocalRouter.LOOPBACK_HOST)
        channel.setOrgPort(originPort)
        val inStream = channel.inputStream
        val outStream = channel.outputStream
        try {
            channel.connect(connectTimeoutMs)
            return JschChannelTunnelStream(channel, inStream, outStream)
        } catch (e: Throwable) {
            try {
                channel.disconnect()
            } catch (_: Throwable) {
            }
            if (targetPort == LocalRouter.SLIM_PORT && isExplicitlyProhibited(e)) {
                throw SlimPortBlockedException(CoreStrings.provider.slimPortBlockedOnSshServer(), e)
            }
            throw IOException(
                CoreStrings.provider.sshDirectTcpIpFailed(targetHost, targetPort, e.message.orEmpty()),
                e
            )
        }
    }

    companion object {
        fun isExplicitlyProhibited(error: Throwable): Boolean {
            var cur: Throwable? = error
            while (cur != null) {
                if (cur is SlimPortBlockedException) return true
                val msg = cur.message?.lowercase().orEmpty()
                if (msg.contains("administratively prohibited") ||
                    msg.contains("ssh_open_administratively_prohibited")
                ) {
                    return true
                }
                cur = cur.cause
            }
            return false
        }

        fun isAmbiguousChannelOpenFailure(error: Throwable, sessionStillConnected: Boolean): Boolean {
            var cur: Throwable? = error
            while (cur != null) {
                val msg = cur.message?.lowercase().orEmpty()
                if (msg.contains("channel is not opened") ||
                    (sessionStillConnected && msg.contains("open failed")) ||
                    (cur is JSchException && sessionStillConnected && msg.contains("reason 1"))
                ) {
                    return true
                }
                cur = cur.cause
            }
            return false
        }

        fun isTargetConnectRefused(error: Throwable): Boolean {
            var cur: Throwable? = error
            while (cur != null) {
                val msg = cur.message?.lowercase().orEmpty()
                if (msg.contains("connect failed") || msg.contains("connection refused")) {
                    return true
                }
                cur = cur.cause
            }
            return false
        }

        fun isSlimChannelBlocked(error: Throwable, sessionStillConnected: Boolean): Boolean {
            return isExplicitlyProhibited(error) || isAmbiguousChannelOpenFailure(error, sessionStillConnected)
        }
    }
}

sealed interface RouteMode {
    data object Disconnected : RouteMode

    data class Connecting(
        val maxWaitMs: Long = 5_000L
    ) : RouteMode

    data class DirectLan(
        val host: String,
        val httpPort: Int = LocalRouter.HTTP_PORT,
        val slimPort: Int = LocalRouter.SLIM_PORT,
        val connectTimeoutMs: Int = 3_000
    ) : RouteMode

    data class SshTunnel(
        val channelOpener: SshChannelOpener,
        val remoteHost: String = LocalRouter.LOOPBACK_HOST,
        val httpPort: Int = LocalRouter.HTTP_PORT,
        val slimPort: Int = LocalRouter.SLIM_PORT,
        val connectTimeoutMs: Int = 3_000,
        val onSlimPortBlocked: (() -> Unit)? = null,
        val onSessionDead: (() -> Unit)? = null
    ) : RouteMode
}

class LocalRouter(
    private val httpBindPort: Int = HTTP_PORT,
    private val slimBindPort: Int = SLIM_PORT,
    private val authToken: String = SHARED_AUTH_TOKEN,
    private val allowedStreamPlayerMacProvider: () -> String? = { null },
    private val isPlayerActiveProvider: () -> Boolean = { true }
) {
    private val running = AtomicBoolean(false)
    private val modeRef = AtomicReference<RouteMode>(RouteMode.Disconnected)
    private val modeLock = java.lang.Object()
    private val activeSlimProbes = AtomicInteger(0)
    private val activeSlimConnections = AtomicInteger(0)

    private var httpServerSocket: ServerSocket? = null
    private var slimServerSocket: ServerSocket? = null
    private var executor: ExecutorService? = null

    private val activeClientSockets: MutableSet<Socket> =
        Collections.synchronizedSet(mutableSetOf())
    private val activeUpstreams: MutableSet<TunnelStream> =
        Collections.synchronizedSet(mutableSetOf())

    @Synchronized
    fun start() {
        if (running.get()) return
        val loopback = InetAddress.getByName(LOOPBACK_HOST)
        val httpSock = bindFixedPort(loopback, httpBindPort)
        val slimSock = try {
            bindFixedPort(loopback, slimBindPort)
        } catch (t: Throwable) {
            try {
                httpSock.close()
            } catch (_: IOException) {
            }
            throw t
        }

        httpServerSocket = httpSock
        slimServerSocket = slimSock

        val threadCounter = AtomicInteger(1)
        val pool = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "TrmLocalRouter-${threadCounter.getAndIncrement()}").apply {
                isDaemon = true
            }
        }
        executor = pool
        running.set(true)

        pool.execute { acceptLoop(httpSock, isSlimPort = false) }
        pool.execute { acceptLoop(slimSock, isSlimPort = true) }
    }

    private fun bindFixedPort(addr: InetAddress, port: Int): ServerSocket {
        val ss = ServerSocket()
        try {
            ss.reuseAddress = true
            ss.bind(InetSocketAddress(addr, port), 64)
            return ss
        } catch (e: BindException) {
            try {
                ss.close()
            } catch (_: IOException) {
            }
            throw RouterBindException(
                port = port,
                message = CoreStrings.provider.portAlreadyInUse(port, LOOPBACK_HOST),
                cause = e
            )
        } catch (e: IOException) {
            try {
                ss.close()
            } catch (_: IOException) {
            }
            throw e
        }
    }

    fun isRunning(): Boolean = running.get()

    fun currentMode(): RouteMode = modeRef.get()

    fun setMode(newMode: RouteMode) {
        val prev: RouteMode
        synchronized(modeLock) {
            prev = modeRef.getAndSet(newMode)
            modeLock.notifyAll()
        }
        if (prev != newMode && (prev is RouteMode.DirectLan || prev is RouteMode.SshTunnel)) {
            closeAllActiveConnections()
        }
    }

    fun activeConnectionCount(): Int = activeClientSockets.size

    fun <T> withSlimProbeAllowance(block: () -> T): T {
        activeSlimProbes.incrementAndGet()
        return try {
            block()
        } finally {
            activeSlimProbes.decrementAndGet()
        }
    }

    fun closeAllActiveConnections() {
        val clients = synchronized(activeClientSockets) {
            val copy = activeClientSockets.toList()
            activeClientSockets.clear()
            copy
        }
        val upstreams = synchronized(activeUpstreams) {
            val copy = activeUpstreams.toList()
            activeUpstreams.clear()
            copy
        }
        clients.forEach { socket ->
            try {
                socket.close()
            } catch (_: IOException) {
            }
        }
        upstreams.forEach { upstream ->
            try {
                upstream.close()
            } catch (_: IOException) {
            }
        }
    }

    @Synchronized
    fun stop() {
        synchronized(modeLock) {
            running.set(false)
            modeRef.set(RouteMode.Disconnected)
            modeLock.notifyAll()
        }
        try {
            httpServerSocket?.close()
        } catch (_: IOException) {
        }
        try {
            slimServerSocket?.close()
        } catch (_: IOException) {
        }
        httpServerSocket = null
        slimServerSocket = null
        closeAllActiveConnections()
        val pool = executor
        executor = null
        pool?.shutdownNow()
        try {
            pool?.awaitTermination(1, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun acceptLoop(serverSocket: ServerSocket, isSlimPort: Boolean) {
        while (running.get() && !serverSocket.isClosed) {
            val clientSocket = try {
                serverSocket.accept()
            } catch (_: IOException) {
                break
            }
            val pool = executor
            if (!running.get() || pool == null || pool.isShutdown) {
                try {
                    clientSocket.close()
                } catch (_: IOException) {
                }
                break
            }
            activeClientSockets.add(clientSocket)
            try {
                pool.execute { handleClient(clientSocket, isSlimPort) }
            } catch (_: Throwable) {
                activeClientSockets.remove(clientSocket)
                try {
                    clientSocket.close()
                } catch (_: IOException) {
                }
            }
        }
    }

    private fun awaitReadyMode(): RouteMode {
        var cur = modeRef.get()
        if (cur !is RouteMode.Connecting) return cur
        val deadline = System.currentTimeMillis() + cur.maxWaitMs
        synchronized(modeLock) {
            while (running.get()) {
                cur = modeRef.get()
                if (cur !is RouteMode.Connecting) return cur
                val rem = deadline - System.currentTimeMillis()
                if (rem <= 0L) return cur
                try {
                    modeLock.wait(rem)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return modeRef.get()
                }
            }
            return modeRef.get()
        }
    }

    private class AuthorizedHttpHead(
        val forwardedHeaderBytes: ByteArray,
        val leftoverBodyBytes: ByteArray,
        val closeClientToUpstreamAfterHead: Boolean = false
    )

    private fun readAndAuthorizeHttpHead(clientSocket: Socket): AuthorizedHttpHead? {
        val cIn = clientSocket.getInputStream()
        val buf = ByteArray(MAX_HTTP_HEADER_BYTES)
        var total = 0
        var headerEnd = -1
        clientSocket.soTimeout = HTTP_HEADER_READ_TIMEOUT_MS
        try {
            while (total < buf.size) {
                val n = cIn.read(buf, total, buf.size - total)
                if (n < 0) return null
                total += n
                headerEnd = findHeaderEndIndex(buf, total)
                if (headerEnd > 0) break
            }
        } finally {
            runCatching { clientSocket.soTimeout = 0 }
        }
        if (headerEnd <= 0) {
            sendForbidden(clientSocket)
            return null
        }

        val headStr = String(buf, 0, headerEnd, StandardCharsets.ISO_8859_1)
        val sep = if (headerEnd >= 2 && buf[headerEnd - 2] == '\r'.code.toByte()) "\r\n" else "\n"
        val rawBodySection = if (headStr.endsWith(sep + sep)) headStr.dropLast(sep.length * 2) else headStr.trimEnd('\r', '\n')
        val lines = rawBodySection.split(Regex("\\r?\\n"))
        val requestLine = lines.firstOrNull()?.trim().orEmpty()
        val reqParts = requestLine.split(Regex("\\s+"), limit = 3)
        if (reqParts.size < 2) {
            sendForbidden(clientSocket)
            return null
        }
        val method = reqParts[0].uppercase()
        val target = reqParts[1]

        var tokenMatched = false
        val expectedTokenBytes = authToken.toByteArray(StandardCharsets.UTF_8)
        val keptHeaders = ArrayList<String>(lines.size)
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colon = line.indexOf(':')
            if (colon > 0) {
                val hdrName = line.substring(0, colon).trim()
                if (hdrName.equals(AUTH_HEADER, ignoreCase = true)) {
                    val hdrVal = line.substring(colon + 1).trim()
                    if (expectedTokenBytes.isNotEmpty() &&
                        MessageDigest.isEqual(hdrVal.toByteArray(StandardCharsets.UTF_8), expectedTokenBytes)
                    ) {
                        tokenMatched = true
                    }
                    continue
                }
            }
            keptHeaders.add(line)
        }

        if (tokenMatched) {
            val rebuilt = buildString {
                append(requestLine).append(sep)
                for (h in keptHeaders) {
                    append(h).append(sep)
                }
                append(sep)
            }
            val leftover = if (total > headerEnd) buf.copyOfRange(headerEnd, total) else ByteArray(0)
            return AuthorizedHttpHead(
                forwardedHeaderBytes = rebuilt.toByteArray(StandardCharsets.ISO_8859_1),
                leftoverBodyBytes = leftover
            )
        }

        if (isAuthorizedSqueezeliteStream(method, target)) {
            // Tving Connection: close og forkast evt. pipelinede bytes så /stream.* aldri kan smugle et kall til /jsonrpc.js
            val rebuilt = buildString {
                append(requestLine).append(sep)
                for (h in keptHeaders) {
                    val colon = h.indexOf(':')
                    if (colon > 0 && h.substring(0, colon).trim().equals("Connection", ignoreCase = true)) {
                        continue
                    }
                    append(h).append(sep)
                }
                append("Connection: close").append(sep)
                append(sep)
            }
            return AuthorizedHttpHead(
                forwardedHeaderBytes = rebuilt.toByteArray(StandardCharsets.ISO_8859_1),
                leftoverBodyBytes = ByteArray(0),
                closeClientToUpstreamAfterHead = true
            )
        }

        sendForbidden(clientSocket)
        return null
    }

    private fun isAuthorizedSqueezeliteStream(method: String, target: String): Boolean {
        if (method != "GET" && method != "HEAD") return false
        if (target.contains("..") || target.contains('\\') || target.contains('\r') || target.contains('\n')) return false
        if (!isPlayerActiveProvider()) return false

        val allowedMac = allowedStreamPlayerMacProvider()?.trim()?.lowercase().orEmpty()
        if (!VIRTUAL_MAC_REGEX.matches(allowedMac)) return false

        val qIdx = target.indexOf('?')
        if (qIdx <= 0 || qIdx >= target.length - 1) return false
        val path = target.substring(0, qIdx)
        if (!STREAM_PATH_REGEX.matches(path)) return false

        val query = target.substring(qIdx + 1)
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = runCatching { URLDecoder.decode(pair.substring(0, eq), "UTF-8") }.getOrNull() ?: continue
            if (k == "player") {
                val v = runCatching { URLDecoder.decode(pair.substring(eq + 1), "UTF-8") }.getOrNull()?.trim()?.lowercase()
                if (v == allowedMac) return true
            }
        }
        return false
    }

    private fun findHeaderEndIndex(buf: ByteArray, len: Int): Int {
        for (i in 0 until len) {
            if (i + 3 < len &&
                buf[i] == '\r'.code.toByte() &&
                buf[i + 1] == '\n'.code.toByte() &&
                buf[i + 2] == '\r'.code.toByte() &&
                buf[i + 3] == '\n'.code.toByte()
            ) {
                return i + 4
            }
            if (i + 1 < len &&
                buf[i] == '\n'.code.toByte() &&
                buf[i + 1] == '\n'.code.toByte()
            ) {
                return i + 2
            }
        }
        return -1
    }

    private fun sendForbidden(clientSocket: Socket) {
        try {
            val out = clientSocket.getOutputStream()
            out.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\nContent-Length: 0\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            out.flush()
        } catch (_: IOException) {
        }
    }

    private fun handleClient(clientSocket: Socket, isSlimPort: Boolean) {
        val mode = awaitReadyMode()
        if (mode is RouteMode.Disconnected || mode is RouteMode.Connecting) {
            activeClientSockets.remove(clientSocket)
            try {
                clientSocket.close()
            } catch (_: IOException) {
            }
            return
        }

        var upstream: TunnelStream? = null
        var countedSlimConn = false
        try {
            clientSocket.tcpNoDelay = true
            val preReadHttp: AuthorizedHttpHead? = if (isSlimPort) {
                if (!isPlayerActiveProvider() && activeSlimProbes.get() <= 0) {
                    return
                }
                val curSlim = activeSlimConnections.incrementAndGet()
                countedSlimConn = true
                if (curSlim > MAX_SLIM_CONNECTIONS) {
                    return
                }
                null
            } else {
                readAndAuthorizeHttpHead(clientSocket) ?: return
            }

            upstream = openUpstream(mode, isSlimPort, clientSocket.port)
            activeUpstreams.add(upstream)

            val pool = executor ?: throw IOException("Router executor stopped")
            val bothDone = CountDownLatch(2)
            val aborted = AtomicBoolean(false)

            val cIn = clientSocket.getInputStream()
            val cOut = clientSocket.getOutputStream()
            val uIn = upstream.inputStream
            val uOut = upstream.outputStream

            if (preReadHttp != null) {
                uOut.write(preReadHttp.forwardedHeaderBytes)
                if (preReadHttp.leftoverBodyBytes.isNotEmpty()) {
                    uOut.write(preReadHttp.leftoverBodyBytes)
                }
                uOut.flush()
            }

            pool.execute {
                try {
                    if (preReadHttp?.closeClientToUpstreamAfterHead != true) {
                        pump(cIn, uOut)
                    }
                    upstream.shutdownOutput()
                } catch (_: IOException) {
                    if (aborted.compareAndSet(false, true)) {
                        closeQuietly(clientSocket, upstream)
                    }
                } finally {
                    bothDone.countDown()
                }
            }

            pool.execute {
                try {
                    pump(uIn, cOut)
                    try {
                        if (!clientSocket.isClosed && !clientSocket.isOutputShutdown) {
                            clientSocket.shutdownOutput()
                        }
                    } catch (_: IOException) {
                    }
                } catch (_: IOException) {
                    if (aborted.compareAndSet(false, true)) {
                        closeQuietly(clientSocket, upstream)
                    }
                } finally {
                    bothDone.countDown()
                }
            }

            bothDone.await()
        } catch (e: Throwable) {
            if (mode is RouteMode.SshTunnel) {
                if (!mode.channelOpener.isSessionConnected) {
                    mode.onSessionDead?.invoke()
                } else if (isSlimPort) {
                    if (JschChannelOpener.isExplicitlyProhibited(e)) {
                        mode.onSlimPortBlocked?.invoke()
                    } else if (JschChannelOpener.isAmbiguousChannelOpenFailure(e, sessionStillConnected = true)) {
                        var httpError: Throwable? = null
                        val httpAlive = try {
                            mode.channelOpener.openDirectTcpIp(
                                targetHost = mode.remoteHost,
                                targetPort = mode.httpPort,
                                connectTimeoutMs = minOf(mode.connectTimeoutMs, 2_500),
                                originPort = clientSocket.port
                            ).use { true }
                        } catch (he: Throwable) {
                            httpError = he
                            false
                        }
                        if (httpAlive) {
                            mode.onSlimPortBlocked?.invoke()
                        } else if (httpError != null && !JschChannelOpener.isTargetConnectRefused(httpError)) {
                            mode.onSessionDead?.invoke()
                        }
                    } else if (!JschChannelOpener.isTargetConnectRefused(e)) {
                        mode.onSessionDead?.invoke()
                    }
                } else if (!JschChannelOpener.isExplicitlyProhibited(e) && !JschChannelOpener.isTargetConnectRefused(e)) {
                    mode.onSessionDead?.invoke()
                }
            }
        } finally {
            if (countedSlimConn) {
                activeSlimConnections.decrementAndGet()
            }
            activeClientSockets.remove(clientSocket)
            if (upstream != null) {
                activeUpstreams.remove(upstream)
            }
            closeQuietly(clientSocket, upstream)
        }
    }

    private fun openUpstream(mode: RouteMode, isSlimPort: Boolean, originPort: Int): TunnelStream {
        return when (mode) {
            is RouteMode.Disconnected, is RouteMode.Connecting -> throw IOException(CoreStrings.provider.routerDisconnected())
            is RouteMode.DirectLan -> {
                val targetPort = if (isSlimPort) mode.slimPort else mode.httpPort
                val sock = Socket()
                try {
                    sock.tcpNoDelay = true
                    sock.connect(InetSocketAddress(mode.host, targetPort), mode.connectTimeoutMs)
                    SocketTunnelStream(sock)
                } catch (e: Throwable) {
                    try {
                        sock.close()
                    } catch (_: IOException) {
                    }
                    throw e
                }
            }
            is RouteMode.SshTunnel -> {
                val targetPort = if (isSlimPort) mode.slimPort else mode.httpPort
                mode.channelOpener.openDirectTcpIp(
                    targetHost = mode.remoteHost,
                    targetPort = targetPort,
                    connectTimeoutMs = mode.connectTimeoutMs,
                    originPort = originPort
                )
            }
        }
    }

    private fun pump(input: InputStream, output: OutputStream) {
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (n > 0) {
                output.write(buf, 0, n)
                output.flush()
            }
        }
    }

    private fun closeQuietly(clientSocket: Socket, upstream: TunnelStream?) {
        try {
            clientSocket.close()
        } catch (_: IOException) {
        }
        try {
            upstream?.close()
        } catch (_: IOException) {
        }
    }

    companion object {
        const val LOOPBACK_HOST = "127.0.0.1"
        const val HTTP_PORT = 9000
        const val SLIM_PORT = 3483
        const val AUTH_HEADER = "X-TRM-Router-Token"

        private const val HTTP_HEADER_READ_TIMEOUT_MS = 4_000
        private const val MAX_HTTP_HEADER_BYTES = 16 * 1024
        private const val MAX_SLIM_CONNECTIONS = 2
        private val STREAM_PATH_REGEX = Regex("^/stream\\.[a-z0-9]{2,5}$", RegexOption.IGNORE_CASE)
        private val VIRTUAL_MAC_REGEX = Regex("^02:[0-9a-f]{2}(:[0-9a-f]{2}){4}$")
        private const val HEX_CHARS = "0123456789abcdef"

        val SHARED_AUTH_TOKEN: String by lazy { generateAuthToken() }

        private fun generateAuthToken(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            val sb = StringBuilder(32)
            for (b in bytes) {
                val v = b.toInt() and 0xFF
                sb.append(HEX_CHARS[v ushr 4])
                sb.append(HEX_CHARS[v and 0x0F])
            }
            return sb.toString()
        }
    }
}
