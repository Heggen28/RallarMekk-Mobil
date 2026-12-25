package no.trm.mobil.core

import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

sealed class TunnelState {
    data object Disconnected : TunnelState()
    data object ProbingLan : TunnelState()
    data class ConnectedLan(val serverUuid: String?) : TunnelState()
    data class ConnectingSsh(val endpoint: String, val attempt: Int) : TunnelState()
    data class ConnectedSsh(val endpoint: String, val slimPortBlocked: Boolean = false) : TunnelState()
    data class BackingOff(val delaySeconds: Int, val attempt: Int, val reason: String) : TunnelState()
    data class AuthFailed(val message: String) : TunnelState()
    data class HostKeyMismatch(val endpoint: String, val message: String) : TunnelState()
    data class PortConflict(val port: Int, val message: String) : TunnelState()
    data class Error(val message: String) : TunnelState()
}

class HostKeyMismatchException(message: String, cause: Throwable? = null) : IOException(message, cause)
class SshAuthFailedException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Streng pinned HostKeyRepository som dekoder Base64-nøkkelbloben fra `serverKey`
 * og sammenligner både nøkkeltype og eksakte nøkkelbytes mot serverens host key.
 */
class PinnedHostKeyRepository(expectedServerKey: String) : HostKeyRepository {
    private val expectedType: String
    private val expectedBlob: ByteArray

    init {
        val normalized = KeyManager.normalizeOpenSshEd25519(expectedServerKey)
        val (kType, blob) = KeyManager.decodeKeyBlob(normalized)
        expectedType = kType
        expectedBlob = blob
    }

    override fun check(host: String?, key: ByteArray?): Int {
        if (key == null || key.isEmpty()) return HostKeyRepository.NOT_INCLUDED
        val actualType = parseWireKeyType(key) ?: return HostKeyRepository.CHANGED
        if (actualType != expectedType) return HostKeyRepository.CHANGED
        return if (MessageDigest.isEqual(key, expectedBlob)) {
            HostKeyRepository.OK
        } else {
            HostKeyRepository.CHANGED
        }
    }

    override fun add(hostkey: HostKey?, ui: UserInfo?) {
        // Pinned host key kan ikke endres dynamisk.
    }

    override fun remove(host: String?, type: String?) {}
    override fun remove(host: String?, type: String?, key: ByteArray?) {}
    override fun getKnownHostsRepositoryID(): String = "trm-pinned-hostkey"
    override fun getHostKey(): Array<HostKey> = emptyArray()
    override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()

    companion object {
        fun parseWireKeyType(wireBlob: ByteArray): String? {
            return try {
                val dis = DataInputStream(ByteArrayInputStream(wireBlob))
                val len = dis.readInt()
                if (len <= 0 || len > 128 || len > wireBlob.size - 4) return null
                val bytes = ByteArray(len)
                dis.readFully(bytes)
                String(bytes, StandardCharsets.US_ASCII)
            } catch (_: IOException) {
                null
            }
        }
    }
}

fun interface LanTcpProbe {
    fun isReachable(host: String, port: Int, timeoutMs: Int): Boolean
}

fun interface ServerUuidVerifier {
    fun fetchServerUuid(host: String, httpPort: Int): String?
}

fun interface LanHostKeyVerifier {
    fun verifyLanHostKey(profile: ServerProfile): Boolean
}

interface ManagedSshSession : Closeable {
    val isConnected: Boolean
    fun createChannelOpener(): SshChannelOpener
    fun setOnDisconnect(listener: () -> Unit)
}

fun interface SshSessionFactory {
    fun connect(
        endpoint: SshEndpoint,
        username: String,
        identity: KeyIdentity,
        privateKeyBytes: ByteArray,
        pinnedServerKey: String,
        connectTimeoutMs: Int
    ): ManagedSshSession
}

interface TunnelScheduler {
    fun interface Cancellable {
        fun cancel()
    }

    fun execute(task: () -> Unit)
    fun schedule(delayMs: Long, task: () -> Unit): Cancellable
    fun shutdown()
}

class ExecutorTunnelScheduler : TunnelScheduler {
    private val pool: ScheduledExecutorService = Executors.newScheduledThreadPool(2) { r ->
        Thread(r, "TrmTunnelMgr").apply { isDaemon = true }
    }

    override fun execute(task: () -> Unit) {
        if (!pool.isShutdown) {
            pool.execute(task)
        }
    }

    override fun schedule(delayMs: Long, task: () -> Unit): TunnelScheduler.Cancellable {
        if (pool.isShutdown) return TunnelScheduler.Cancellable {}
        val f: ScheduledFuture<*> = pool.schedule(task, delayMs, TimeUnit.MILLISECONDS)
        return TunnelScheduler.Cancellable { f.cancel(false) }
    }

    override fun shutdown() {
        pool.shutdownNow()
    }
}

class DefaultJschSessionFactory : SshSessionFactory {
    override fun connect(
        endpoint: SshEndpoint,
        username: String,
        identity: KeyIdentity,
        privateKeyBytes: ByteArray,
        pinnedServerKey: String,
        connectTimeoutMs: Int
    ): ManagedSshSession {
        KeyManager.ensureSecurityProvider()
        val jsch = JSch()
        jsch.hostKeyRepository = PinnedHostKeyRepository(pinnedServerKey)
        val pubBytes = identity.publicKeyOpenSsh.toByteArray(StandardCharsets.UTF_8)
        jsch.addIdentity("trm-ed25519", privateKeyBytes, pubBytes, null)

        val session = jsch.getSession(username, endpoint.host, endpoint.port)
        session.setConfig("StrictHostKeyChecking", "yes")
        session.setConfig("PreferredAuthentications", "publickey")
        session.setConfig("server_host_key", "ssh-ed25519")
        session.setServerAliveInterval(15_000)
        session.setServerAliveCountMax(3)

        try {
            session.connect(connectTimeoutMs)
        } catch (e: JSchException) {
            try {
                session.disconnect()
            } catch (_: Throwable) {
            }
            val msg = e.message?.lowercase().orEmpty()
            if (msg.contains("auth fail") || msg.contains("userauth")) {
                throw SshAuthFailedException(
                    CoreStrings.provider.sshAuthFailed(),
                    e
                )
            }
            if (msg.contains("hostkey") || msg.contains("unknownhostkey") || msg.contains("reject hostkey")) {
                throw HostKeyMismatchException(
                    CoreStrings.provider.hostKeyMismatch(endpoint.toString()),
                    e
                )
            }
            throw IOException(CoreStrings.provider.sshConnectFailed(endpoint.toString(), e.message.orEmpty()), e)
        }

        val monitorStop = AtomicBoolean(false)
        val disconnectListener = AtomicReference<(() -> Unit)?>(null)
        val monitorThread = Thread({
            while (!monitorStop.get() && session.isConnected) {
                try {
                    Thread.sleep(1_000)
                } catch (_: InterruptedException) {
                    break
                }
            }
            if (!monitorStop.get()) {
                disconnectListener.get()?.invoke()
            }
        }, "TrmSshMonitor-${endpoint}").apply {
            isDaemon = true
            start()
        }

        return object : ManagedSshSession {
            override val isConnected: Boolean
                get() = session.isConnected

            override fun createChannelOpener(): SshChannelOpener = JschChannelOpener(session)

            override fun setOnDisconnect(listener: () -> Unit) {
                disconnectListener.set(listener)
                if (!session.isConnected && !monitorStop.get()) {
                    listener.invoke()
                }
            }

            override fun close() {
                monitorStop.set(true)
                monitorThread.interrupt()
                try {
                    session.disconnect()
                } catch (_: Throwable) {
                }
            }
        }
    }
}

object DefaultLanTcpProbe : LanTcpProbe {
    override fun isReachable(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: IOException) {
            false
        }
    }
}

class DirectHttpServerUuidVerifier(
    private val timeoutMs: Int = 1_500
) : ServerUuidVerifier {
    override fun fetchServerUuid(host: String, httpPort: Int): String? {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty() || httpPort !in 1..65535) return null
        val hostPart = if (cleanHost.contains(':') && !cleanHost.startsWith("[")) "[$cleanHost]" else cleanHost
        val bodyBytes = QrContract.buildServerUuidJsonRpc().toByteArray(StandardCharsets.UTF_8)
        val reqHeader = buildString {
            append("POST /jsonrpc.js HTTP/1.1\r\n")
            append("Host: ").append(hostPart).append(':').append(httpPort).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(StandardCharsets.ISO_8859_1)

        return try {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(cleanHost, httpPort), timeoutMs)
                sock.soTimeout = timeoutMs
                val out = sock.getOutputStream()
                out.write(reqHeader)
                out.write(bodyBytes)
                out.flush()

                val rawOut = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                val input = sock.getInputStream()
                while (rawOut.size() < MAX_UUID_RESPONSE_BYTES) {
                    val remaining = MAX_UUID_RESPONSE_BYTES - rawOut.size()
                    val n = input.read(buf, 0, minOf(buf.size, remaining))
                    if (n < 0) break
                    rawOut.write(buf, 0, n)
                }
                val rawText = rawOut.toString(StandardCharsets.UTF_8.name())
                val splitIdx = rawText.indexOf("\r\n\r\n")
                val sepLen = if (splitIdx >= 0) 4 else 2
                val hdrEnd = if (splitIdx >= 0) splitIdx else rawText.indexOf("\n\n")
                if (hdrEnd <= 0) return null

                val headerText = rawText.substring(0, hdrEnd)
                val statusLine = headerText.lineSequence().firstOrNull()?.trim().orEmpty()
                if (!statusLine.startsWith("HTTP/1.", ignoreCase = true)) return null
                val statusCode = statusLine.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: return null
                if (statusCode !in 200..299) return null

                val rawBody = rawText.substring(hdrEnd + sepLen)
                val decodedBody = if (headerText.contains("transfer-encoding:", ignoreCase = true) &&
                    headerText.contains("chunked", ignoreCase = true)
                ) {
                    decodeChunkedBody(rawBody) ?: rawBody
                } else {
                    rawBody
                }
                val jsonStart = decodedBody.indexOf('{')
                val jsonEnd = decodedBody.lastIndexOf('}')
                if (jsonStart < 0 || jsonEnd < jsonStart) return null
                QrContract.parseServerUuidResponse(decodedBody.substring(jsonStart, jsonEnd + 1))
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeChunkedBody(raw: String): String? {
        val sb = StringBuilder()
        var idx = 0
        while (idx < raw.length) {
            val lineEnd = raw.indexOf('\n', idx).takeIf { it >= 0 } ?: break
            val sizeHex = raw.substring(idx, lineEnd).trim().substringBefore(';').trim()
            val chunkSize = sizeHex.toIntOrNull(16) ?: return null
            if (chunkSize == 0) break
            val dataStart = lineEnd + 1
            val dataEnd = (dataStart + chunkSize).coerceAtMost(raw.length)
            sb.append(raw, dataStart, dataEnd)
            idx = dataEnd
            while (idx < raw.length && (raw[idx] == '\r' || raw[idx] == '\n')) {
                idx++
            }
        }
        return sb.toString()
    }

    companion object {
        private const val MAX_UUID_RESPONSE_BYTES = 32_768
    }
}

class DefaultJschLanHostKeyVerifier(
    private val keyManager: KeyManager,
    private val sessionFactory: SshSessionFactory = DefaultJschSessionFactory(),
    private val timeoutMs: Int = 2_000
) : LanHostKeyVerifier {
    override fun verifyLanHostKey(profile: ServerProfile): Boolean {
        if (profile.isManualLanOnly) return true
        val sshUser = profile.sshUser?.trim().orEmpty()
        val pinnedKey = profile.serverKey?.trim().orEmpty()
        if (sshUser.isEmpty() || pinnedKey.isEmpty()) return false
        val identity = runCatching { keyManager.getOrCreateIdentity() }.getOrNull() ?: return false
        val privBytes = try {
            keyManager.loadDecryptedPrivateKey()
        } catch (_: Throwable) {
            return false
        }
        return try {
            sessionFactory.connect(
                endpoint = SshEndpoint(profile.lanHost, profile.lanSshPort),
                username = sshUser,
                identity = identity,
                privateKeyBytes = privBytes,
                pinnedServerKey = pinnedKey,
                connectTimeoutMs = timeoutMs
            ).use { session ->
                session.isConnected
            }
        } catch (_: Throwable) {
            false
        } finally {
            privBytes.fill(0)
        }
    }
}

class SshTunnelManager(
    private val router: LocalRouter,
    private val keyManager: KeyManager,
    private val lanProbe: LanTcpProbe = DefaultLanTcpProbe,
    private val uuidVerifier: ServerUuidVerifier = DirectHttpServerUuidVerifier(),
    private val sessionFactory: SshSessionFactory = DefaultJschSessionFactory(),
    private val lanHostKeyVerifier: LanHostKeyVerifier = DefaultJschLanHostKeyVerifier(keyManager, sessionFactory),
    private val scheduler: TunnelScheduler = ExecutorTunnelScheduler(),
    private val lanProbeTimeoutMs: Int = 400,
    private val sshConnectTimeoutMs: Int = 8_000,
    private val idleDisconnectDelayMs: Long = 300_000L
) {
    private val stateRef = AtomicReference<TunnelState>(TunnelState.Disconnected)
    private val listeners = CopyOnWriteArrayList<(TunnelState) -> Unit>()

    private val profileRef = AtomicReference<ServerProfile?>(null)
    private val activeSession = AtomicReference<ManagedSshSession?>(null)
    private val keepAliveForPlayer = AtomicBoolean(false)
    private val keepAliveForBoundBrowser = AtomicBoolean(false)
    private val keepAliveForRemoteSession = AtomicBoolean(false)
    private val started = AtomicBoolean(false)
    private val connectingEpoch = AtomicInteger(0)

    private fun hasActiveConsumer(): Boolean {
        return started.get() ||
            keepAliveForPlayer.get() ||
            keepAliveForBoundBrowser.get() ||
            keepAliveForRemoteSession.get()
    }

    private var backoffTask: TunnelScheduler.Cancellable? = null
    private var idleStopTask: TunnelScheduler.Cancellable? = null
    private val backoffAttempt = AtomicInteger(0)

    fun currentState(): TunnelState = stateRef.get()

    fun addStateListener(listener: (TunnelState) -> Unit) {
        listeners.add(listener)
        listener(stateRef.get())
    }

    fun removeStateListener(listener: (TunnelState) -> Unit) {
        listeners.remove(listener)
    }

    private fun updateState(newState: TunnelState) {
        stateRef.set(newState)
        for (l in listeners) {
            l(newState)
        }
    }

    @Synchronized
    fun setProfile(profile: ServerProfile?) {
        profileRef.set(profile)
        backoffAttempt.set(0)
        cancelBackoff()
        closeSessionOnly()
        if (profile == null) {
            router.setMode(RouteMode.Disconnected)
            updateState(TunnelState.Disconnected)
        } else if (started.get()) {
            triggerConnectAttempt()
        }
    }

    @Synchronized
    fun updateGrantedModeInPlace(newMode: GrantedMode) {
        val cur = profileRef.get() ?: return
        profileRef.set(cur.copy(grantedMode = newMode))
    }

    @Synchronized
    fun setKeepAliveForPlayer(keepAlive: Boolean) {
        val prev = keepAliveForPlayer.getAndSet(keepAlive)
        if (keepAlive) {
            cancelIdleStop()
            ensureConnectedIfIdle()
        } else if (prev && !hasActiveConsumer()) {
            scheduleIdleDisconnect()
        }
    }

    @Synchronized
    fun setKeepAliveForBoundBrowser(keepAlive: Boolean) {
        val prev = keepAliveForBoundBrowser.getAndSet(keepAlive)
        if (keepAlive) {
            cancelIdleStop()
            ensureConnectedIfIdle()
        } else if (prev && !hasActiveConsumer()) {
            scheduleIdleDisconnect()
        }
    }

    @Synchronized
    fun setKeepAliveForRemoteSession(keepAlive: Boolean) {
        val prev = keepAliveForRemoteSession.getAndSet(keepAlive)
        if (keepAlive) {
            cancelIdleStop()
            ensureConnectedIfIdle()
        } else if (prev && !hasActiveConsumer()) {
            scheduleIdleDisconnect()
        }
    }

    @Synchronized
    private fun ensureConnectedIfIdle() {
        val state = stateRef.get()
        if (profileRef.get() == null) return
        if (state is TunnelState.AuthFailed || state is TunnelState.HostKeyMismatch) {
            // Ikke start ny batteriloop automatisk ved permanent AuthFail/HostKey-feil.
            return
        }
        val deadSsh = state is TunnelState.ConnectedSsh && activeSession.get()?.isConnected != true
        if (deadSsh ||
            state is TunnelState.Disconnected ||
            state is TunnelState.BackingOff ||
            state is TunnelState.Error ||
            state is TunnelState.PortConflict
        ) {
            backoffAttempt.set(0)
            cancelBackoff()
            if (deadSsh) {
                closeSessionOnly()
            }
            router.setMode(RouteMode.Connecting())
            triggerConnectAttempt()
        }
    }

    @Synchronized
    private fun scheduleIdleDisconnect() {
        cancelIdleStop()
        val epochAtStop = connectingEpoch.get()
        idleStopTask = scheduler.schedule(idleDisconnectDelayMs) {
            if (!hasActiveConsumer() && connectingEpoch.get() == epochAtStop) {
                disconnectGracefully()
            }
        }
    }

    @Synchronized
    fun onStart() {
        started.set(true)
        cancelIdleStop()
        ensureConnectedIfIdle()
    }

    @Synchronized
    fun onStop() {
        started.set(false)
        if (keepAliveForPlayer.get() || keepAliveForBoundBrowser.get() || keepAliveForRemoteSession.get()) return
        scheduleIdleDisconnect()
    }

    @Synchronized
    fun onNetworkChanged() {
        val profile = profileRef.get()
        if (profile == null) {
            router.closeAllActiveConnections()
            return
        }
        if (!hasActiveConsumer()) {
            closeSessionOnly()
            router.setMode(RouteMode.Disconnected)
            updateState(TunnelState.Disconnected)
            return
        }
        val state = stateRef.get()
        if (state is TunnelState.AuthFailed) {
            router.closeAllActiveConnections()
            // Ved AuthFail unngår vi auto-loop på nettbytte hvis vi ikke er på LAN;
            // men hvis brukeren faktisk kom hjem til LAN, tillat LAN-sjekk uten SSH.
            scheduler.execute {
                if (probeLanAndSwitchIfMatching(profile)) return@execute
            }
            return
        }
        router.setMode(RouteMode.Connecting())
        backoffAttempt.set(0)
        cancelBackoff()
        closeSessionOnly()
        triggerConnectAttempt()
    }

    @Synchronized
    fun retryNow() {
        connectingEpoch.incrementAndGet()
        backoffAttempt.set(0)
        cancelBackoff()
        closeSessionOnly()
        if (profileRef.get() != null) {
            started.set(true)
            triggerConnectAttempt()
        }
    }

    fun reconnectAndAwaitReady(timeoutMs: Long = 10_000L): TunnelState {
        if (profileRef.get() == null) return currentState()
        val latch = CountDownLatch(1)
        val listener: (TunnelState) -> Unit = { st ->
            when (st) {
                is TunnelState.ConnectedLan,
                is TunnelState.ConnectedSsh,
                is TunnelState.BackingOff,
                is TunnelState.AuthFailed,
                is TunnelState.HostKeyMismatch,
                is TunnelState.PortConflict,
                is TunnelState.Error -> latch.countDown()
                TunnelState.Disconnected,
                TunnelState.ProbingLan,
                is TunnelState.ConnectingSsh -> Unit
            }
        }
        listeners.add(listener)
        try {
            retryNow()
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            listeners.remove(listener)
        }
        return currentState()
    }

    @Synchronized
    fun disconnectGracefully() {
        connectingEpoch.incrementAndGet()
        cancelBackoff()
        cancelIdleStop()
        closeSessionOnly()
        router.setMode(RouteMode.Disconnected)
        updateState(TunnelState.Disconnected)
    }

    fun shutdown() {
        disconnectGracefully()
        scheduler.shutdown()
    }

    private fun triggerConnectAttempt() {
        val epoch = connectingEpoch.incrementAndGet()
        scheduler.execute {
            runConnectCycle(epoch)
        }
    }

    private fun runConnectCycle(epoch: Int) {
        if (epoch != connectingEpoch.get()) return
        val profile = profileRef.get() ?: return

        try {
            if (!router.isRunning()) {
                router.start()
            }
            if (router.currentMode() is RouteMode.Disconnected) {
                router.setMode(RouteMode.Connecting())
            }
        } catch (e: RouterBindException) {
            updateState(TunnelState.PortConflict(e.port, e.message ?: CoreStrings.provider.portBusy(e.port)))
            return
        } catch (e: Throwable) {
            updateState(TunnelState.Error(CoreStrings.provider.localRouterStartFailed(e.message.orEmpty())))
            return
        }

        if (epoch != connectingEpoch.get()) return
        updateState(TunnelState.ProbingLan)

        if (probeLanAndSwitchIfMatching(profile)) {
            backoffAttempt.set(0)
            return
        }

        if (epoch != connectingEpoch.get()) return

        if (profile.isManualLanOnly || profile.ute.isEmpty() ||
            profile.sshUser.isNullOrBlank() || profile.serverKey.isNullOrBlank()
        ) {
            router.setMode(RouteMode.Disconnected)
            scheduleBackoff(epoch, CoreStrings.provider.lanUnreachable(profile.lanHost, profile.lanHttpPort))
            return
        }

        val identity: KeyIdentity
        val privBytes: ByteArray
        try {
            identity = keyManager.getOrCreateIdentity()
            privBytes = keyManager.loadDecryptedPrivateKey()
        } catch (e: Throwable) {
            updateState(TunnelState.Error(CoreStrings.provider.cryptoKeyError(e.message.orEmpty())))
            return
        }

        val attemptNumber = backoffAttempt.get() + 1
        var lastError = CoreStrings.provider.noSshEndpointsResponded()
        try {
            for (endpoint in profile.ute) {
                if (epoch != connectingEpoch.get()) return
                val endpointStr = endpoint.toString()
                updateState(TunnelState.ConnectingSsh(endpointStr, attemptNumber))
                try {
                    val session = sessionFactory.connect(
                        endpoint = endpoint,
                        username = profile.sshUser,
                        identity = identity,
                        privateKeyBytes = privBytes,
                        pinnedServerKey = profile.serverKey,
                        connectTimeoutMs = sshConnectTimeoutMs
                    )
                    if (epoch != connectingEpoch.get()) {
                        session.close()
                        return
                    }
                    activeSession.getAndSet(session)?.close()
                    backoffAttempt.set(0)
                    val connectedAtMs = System.currentTimeMillis()
                    val dropHandled = AtomicBoolean(false)

                    router.setMode(
                        RouteMode.SshTunnel(
                            channelOpener = session.createChannelOpener(),
                            remoteHost = LocalRouter.LOOPBACK_HOST,
                            httpPort = profile.lanHttpPort,
                            slimPort = profile.lanSlimPort,
                            onSlimPortBlocked = {
                                if (epoch == connectingEpoch.get()) {
                                    updateState(TunnelState.ConnectedSsh(endpointStr, slimPortBlocked = true))
                                }
                            },
                            onSessionDead = {
                                handleUnexpectedSessionDrop(epoch, connectedAtMs, dropHandled)
                            }
                        )
                    )
                    updateState(TunnelState.ConnectedSsh(endpointStr, slimPortBlocked = false))

                    session.setOnDisconnect {
                        handleUnexpectedSessionDrop(epoch, connectedAtMs, dropHandled)
                    }
                    return
                } catch (e: SshAuthFailedException) {
                    closeSessionOnly()
                    router.setMode(RouteMode.Disconnected)
                    updateState(TunnelState.AuthFailed(e.message ?: "Auth fail"))
                    return
                } catch (e: HostKeyMismatchException) {
                    closeSessionOnly()
                    router.setMode(RouteMode.Disconnected)
                    updateState(TunnelState.HostKeyMismatch(endpointStr, e.message ?: "Host key mismatch"))
                    return
                } catch (e: Throwable) {
                    lastError = e.message ?: CoreStrings.provider.endpointConnectFailed(endpointStr)
                }
            }
        } finally {
            privBytes.fill(0)
        }

        if (epoch == connectingEpoch.get()) {
            router.setMode(RouteMode.Disconnected)
            scheduleBackoff(epoch, lastError)
        }
    }

    private fun probeLanAndSwitchIfMatching(profile: ServerProfile): Boolean {
        if (!lanProbe.isReachable(profile.lanHost, profile.lanHttpPort, lanProbeTimeoutMs)) {
            return false
        }
        val expectedUuid = profile.serverUuid?.trim()
        if (!expectedUuid.isNullOrEmpty()) {
            val actualUuid = uuidVerifier.fetchServerUuid(profile.lanHost, profile.lanHttpPort)?.trim()
            if (actualUuid == null || !actualUuid.equals(expectedUuid, ignoreCase = true)) {
                return false
            }
        }
        if (!lanHostKeyVerifier.verifyLanHostKey(profile)) {
            return false
        }
        router.setMode(
            RouteMode.DirectLan(
                host = profile.lanHost,
                httpPort = profile.lanHttpPort,
                slimPort = profile.lanSlimPort
            )
        )
        closeSessionOnly()
        updateState(TunnelState.ConnectedLan(expectedUuid))
        return true
    }

    private fun scheduleBackoff(epoch: Int, reason: String) {
        if (epoch != connectingEpoch.get()) return
        if (!hasActiveConsumer()) return
        val idx = backoffAttempt.getAndIncrement()
        val delaySec = BACKOFF_SECONDS[idx.coerceAtMost(BACKOFF_SECONDS.lastIndex)]
        updateState(TunnelState.BackingOff(delaySec, idx + 1, reason))
        cancelBackoff()
        backoffTask = scheduler.schedule(delaySec * 1_000L) {
            if (epoch == connectingEpoch.get() && hasActiveConsumer()) {
                runConnectCycle(epoch)
            }
        }
    }

    @Synchronized
    private fun handleUnexpectedSessionDrop(
        epoch: Int,
        connectedAtMs: Long,
        dropHandled: AtomicBoolean
    ) {
        if (epoch != connectingEpoch.get()) return
        if (!dropHandled.compareAndSet(false, true)) return
        closeSessionOnly()
        if (hasActiveConsumer()) {
            if (System.currentTimeMillis() - connectedAtMs >= 5_000L) {
                backoffAttempt.set(0)
                cancelBackoff()
                router.setMode(RouteMode.Connecting())
                triggerConnectAttempt()
            } else {
                router.setMode(RouteMode.Disconnected)
                scheduleBackoff(epoch, CoreStrings.provider.sshConnectionDropped())
            }
        } else {
            router.setMode(RouteMode.Disconnected)
            updateState(TunnelState.Disconnected)
        }
    }

    private fun closeSessionOnly() {
        activeSession.getAndSet(null)?.close()
    }

    private fun cancelBackoff() {
        backoffTask?.cancel()
        backoffTask = null
    }

    private fun cancelIdleStop() {
        idleStopTask?.cancel()
        idleStopTask = null
    }

    companion object {
        val BACKOFF_SECONDS = intArrayOf(2, 5, 15, 30)
    }
}
