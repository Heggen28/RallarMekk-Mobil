package no.trm.mobil.core

import com.jcraft.jsch.HostKeyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

class SshTunnelManagerTest {

    private class FakeStorage : KeyStorage {
        var enc: ByteArray? = null
        var pub: String? = null
        override fun readEncryptedPrivateKey(): ByteArray? = enc
        override fun writeEncryptedPrivateKey(data: ByteArray) { enc = data }
        override fun readPublicKey(): String? = pub
        override fun writePublicKey(openSshPubKey: String) { pub = openSshPubKey }
        override fun clear() { enc = null; pub = null }
    }

    private class FakeCipher : MasterCipher {
        private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        override fun encrypt(plain: ByteArray): ByteArray {
            val iv = ByteArray(12)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            return c.doFinal(plain)
        }
        override fun decrypt(blob: ByteArray): ByteArray {
            val iv = ByteArray(12)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return c.doFinal(blob)
        }
    }

    private class DeterministicScheduler : TunnelScheduler {
        data class ScheduledItem(val delayMs: Long, val task: () -> Unit, var cancelled: Boolean = false)

        val scheduled = mutableListOf<ScheduledItem>()

        override fun execute(task: () -> Unit) {
            task()
        }

        override fun schedule(delayMs: Long, task: () -> Unit): TunnelScheduler.Cancellable {
            val item = ScheduledItem(delayMs, task)
            scheduled.add(item)
            return TunnelScheduler.Cancellable { item.cancelled = true }
        }

        override fun shutdown() {}

        fun runNextScheduled(): Boolean {
            val item = scheduled.firstOrNull { !it.cancelled } ?: return false
            scheduled.remove(item)
            item.task()
            return true
        }
    }

    private fun buildWireEd25519Blob(seed: Byte): ByteArray {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        val typeBytes = "ssh-ed25519".toByteArray()
        dos.writeInt(typeBytes.size)
        dos.write(typeBytes)
        dos.writeInt(32)
        dos.write(ByteArray(32) { seed })
        dos.flush()
        return baos.toByteArray()
    }

    private fun buildProfile(): ServerProfile {
        val hostBlob = buildWireEd25519Blob(7)
        val serverKey = "ssh-ed25519 " + Base64.getEncoder().encodeToString(hostBlob)
        return ServerProfile(
            lanHost = "10.0.0.10",
            lanHttpPort = 9000,
            lanSlimPort = 3483,
            lanSshPort = 2222,
            // Syntetiske testporter
            ute = listOf(SshEndpoint("example.invalid", 10022), SshEndpoint("example.invalid", 10443)),
            serverKey = serverKey,
            serverUuid = "home-uuid-123",
            sshUser = "trmmob1",
            grantedMode = GrantedMode.MODE_3483_9000
        )
    }

    @Test
    fun pinnedHostKeyRepositoryAcceptsExactMatchAndRejectsMismatch() {
        val expectedBlob = buildWireEd25519Blob(9)
        val expectedStr = "ssh-ed25519 " + Base64.getEncoder().encodeToString(expectedBlob)
        val repo = PinnedHostKeyRepository(expectedStr)

        assertEquals(HostKeyRepository.OK, repo.check("example.invalid", expectedBlob))
        assertEquals(HostKeyRepository.CHANGED, repo.check("example.invalid", buildWireEd25519Blob(10)))
        assertEquals(HostKeyRepository.NOT_INCLUDED, repo.check("example.invalid", byteArrayOf()))
    }

    @Test
    fun fallsBackToSshWhenLanServerUuidDoesNotMatch() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sshCalled = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> true }, // F.eks. fremmed 192.168.1.x-nett
            uuidVerifier = { _, _ -> "foreign-uuid-999" },
            sessionFactory = { endpoint, _, _, _, _, _ ->
                sshCalled++
                object : ManagedSshSession {
                    override val isConnected: Boolean = true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {}
                    override fun close() {}
                }
            },
            scheduler = scheduler
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()

            assertEquals(1, sshCalled)
            val state = mgr.currentState()
            assertTrue(state is TunnelState.ConnectedSsh)
            assertEquals("example.invalid:10022", (state as TunnelState.ConnectedSsh).endpoint)
            assertTrue(router.currentMode() is RouteMode.SshTunnel)
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun usesDirectLanWhenServerUuidMatches() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sshCalled = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> true },
            uuidVerifier = { _, _ -> "home-uuid-123" },
            sessionFactory = { _, _, _, _, _, _ ->
                sshCalled++
                error("Skal ikke starte SSH når LAN serverUuid stemmer")
            },
            lanHostKeyVerifier = { true },
            scheduler = scheduler
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()

            assertEquals(0, sshCalled)
            assertEquals(TunnelState.ConnectedLan("home-uuid-123"), mgr.currentState())
            assertTrue(router.currentMode() is RouteMode.DirectLan)
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun rejectsSpoofedLanWithMatchingUuidWhenHostKeyFailsAndNeverExposesDirectLan() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sshCalled = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> true },
            uuidVerifier = { _, _ ->
                assertTrue("DirectLan must not be set before UUID verification", router.currentMode() !is RouteMode.DirectLan)
                "home-uuid-123"
            },
            sessionFactory = { _, _, _, _, _, _ ->
                sshCalled++
                object : ManagedSshSession {
                    override val isConnected: Boolean = true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {}
                    override fun close() {}
                }
            },
            lanHostKeyVerifier = {
                assertTrue("DirectLan must not be set before host-key verification", router.currentMode() !is RouteMode.DirectLan)
                false
            },
            scheduler = scheduler
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()

            assertEquals(1, sshCalled)
            val state = mgr.currentState()
            assertTrue(state is TunnelState.ConnectedSsh)
            assertEquals("example.invalid:10022", (state as TunnelState.ConnectedSsh).endpoint)
            assertTrue(router.currentMode() is RouteMode.SshTunnel)
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun backoffFollows2_5_15_30AndAuthFailStopsImmediately() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var throwAuthFail = false

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> false },
            uuidVerifier = { _, _ -> null },
            sessionFactory = { _, _, _, _, _, _ ->
                if (throwAuthFail) {
                    throw SshAuthFailedException("Auth fail")
                }
                throw IOException("Network unreachable")
            },
            scheduler = scheduler
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()

            // Forsøk 1 feiler -> 2s backoff
            assertEquals(TunnelState.BackingOff(2, 1, "Network unreachable"), mgr.currentState())
            assertEquals(2_000L, scheduler.scheduled.last().delayMs)

            scheduler.runNextScheduled() // Forsøk 2 -> 5s
            assertEquals(TunnelState.BackingOff(5, 2, "Network unreachable"), mgr.currentState())

            scheduler.runNextScheduled() // Forsøk 3 -> 15s
            assertEquals(TunnelState.BackingOff(15, 3, "Network unreachable"), mgr.currentState())

            scheduler.runNextScheduled() // Forsøk 4 -> 30s
            assertEquals(TunnelState.BackingOff(30, 4, "Network unreachable"), mgr.currentState())

            // Forsøk 5 gir AuthFail -> umiddelbar stopp uten ny backoff!
            throwAuthFail = true
            scheduler.runNextScheduled()
            assertTrue(mgr.currentState() is TunnelState.AuthFailed)
            assertTrue("Ingen ny backoff etter AuthFail", scheduler.scheduled.none { !it.cancelled })
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun onStopSchedules60sTeardownCancelledByOnStart() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> true },
            uuidVerifier = { _, _ -> "home-uuid-123" },
            lanHostKeyVerifier = { true },
            scheduler = scheduler,
            idleDisconnectDelayMs = 60_000L
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()
            assertEquals(TunnelState.ConnectedLan("home-uuid-123"), mgr.currentState())

            mgr.onStop()
            val stopTimer = scheduler.scheduled.last()
            assertEquals(60_000L, stopTimer.delayMs)

            // Bruker kommer tilbake før 60 sek -> nedkobling avbrytes
            mgr.onStart()
            assertTrue(stopTimer.cancelled)
            assertEquals(TunnelState.ConnectedLan("home-uuid-123"), mgr.currentState())

            // Bruker går ut igjen og 60 sek passerer -> kobler ned ryddig
            mgr.onStop()
            assertTrue(scheduler.runNextScheduled())
            assertEquals(TunnelState.Disconnected, mgr.currentState())
            assertEquals(RouteMode.Disconnected, router.currentMode())
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun reconnectAndAwaitReadyEstablishesFreshSshSessionAndClearsSlimPortBlocked() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sessionCount = 0
        var closedCount = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> false },
            uuidVerifier = { _, _ -> null },
            sessionFactory = { _, _, _, _, _, _ ->
                sessionCount++
                object : ManagedSshSession {
                    override val isConnected: Boolean = true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {}
                    override fun close() { closedCount++ }
                }
            },
            scheduler = scheduler
        )

        try {
            val initialProfile = buildProfile().copy(grantedMode = GrantedMode.MODE_9000)
            mgr.setProfile(initialProfile)
            mgr.onStart()
            assertEquals(1, sessionCount)

            val modeBefore = router.currentMode() as RouteMode.SshTunnel
            modeBefore.onSlimPortBlocked?.invoke()
            val blockedState = mgr.currentState() as TunnelState.ConnectedSsh
            assertTrue(blockedState.slimPortBlocked)

            val ready = mgr.reconnectAndAwaitReady()
            assertEquals(2, sessionCount)
            assertEquals(1, closedCount)
            assertTrue(ready is TunnelState.ConnectedSsh)
            assertEquals(false, (ready as TunnelState.ConnectedSsh).slimPortBlocked)

            mgr.updateGrantedModeInPlace(GrantedMode.MODE_3483_9000)
            assertEquals(2, sessionCount)
            assertEquals(1, closedCount)
            assertEquals(false, (mgr.currentState() as TunnelState.ConnectedSsh).slimPortBlocked)
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun zombieDisconnectedSshSessionWhileStoppedAutoReconnectsOnStart() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sessionCount = 0
        var session1Alive = true
        var disconnectCb: (() -> Unit)? = null

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> false },
            uuidVerifier = { _, _ -> null },
            sessionFactory = { _, _, _, _, _, _ ->
                val idx = ++sessionCount
                object : ManagedSshSession {
                    override val isConnected: Boolean
                        get() = if (idx == 1) session1Alive else true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {
                        if (idx == 1) disconnectCb = listener
                    }
                    override fun close() {
                        if (idx == 1) session1Alive = false
                    }
                }
            },
            scheduler = scheduler,
            idleDisconnectDelayMs = 60_000L
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()
            assertEquals(1, sessionCount)
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)

            mgr.onStop()
            // 5G NAT / OS dreper SSH-socketen i bakgrunnen før 60s-timeren går ut
            session1Alive = false
            disconnectCb?.invoke()

            assertEquals(TunnelState.Disconnected, mgr.currentState())
            assertEquals(RouteMode.Disconnected, router.currentMode())

            // Når brukeren kommer tilbake, kobler onStart() opp ny sesjon med én gang
            mgr.onStart()
            assertEquals(2, sessionCount)
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun boundBrowserKeepAliveWakesTunnelSurvivesUiStopAndDisconnectsOnUnbind() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sessionCount = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> false },
            uuidVerifier = { _, _ -> null },
            sessionFactory = { _, _, _, _, _, _ ->
                sessionCount++
                object : ManagedSshSession {
                    override val isConnected: Boolean = true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {}
                    override fun close() {}
                }
            },
            scheduler = scheduler,
            idleDisconnectDelayMs = 60_000L
        )

        try {
            mgr.setProfile(buildProfile())
            assertEquals(TunnelState.Disconnected, mgr.currentState())

            // Android Auto / MediaBrowser binder mens UI aldri har kalt onStart()
            mgr.setKeepAliveForBoundBrowser(true)
            assertEquals(1, sessionCount)
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)

            // UI onStop() og nettbytte (Wi-Fi -> 5G) holder/reiser tunnelen når nettleser er bundet
            mgr.onStop()
            assertEquals(0, scheduler.scheduled.count { !it.cancelled })
            mgr.onNetworkChanged()
            assertEquals(2, sessionCount)
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)

            // Når Android Auto / MediaBrowser frigjør tjenesten, planlegges vanlig nedpakking
            mgr.setKeepAliveForBoundBrowser(false)
            assertEquals(1, scheduler.scheduled.count { !it.cancelled })
            assertTrue(scheduler.runNextScheduled())
            assertEquals(TunnelState.Disconnected, mgr.currentState())
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun remoteSessionKeepAliveSurvivesUiStopAndDisconnectsWhenReleased() {
        val router = LocalRouter()
        val km = KeyManager(FakeStorage(), FakeCipher())
        val scheduler = DeterministicScheduler()
        var sessionCount = 0

        val mgr = SshTunnelManager(
            router = router,
            keyManager = km,
            lanProbe = { _, _, _ -> false },
            uuidVerifier = { _, _ -> null },
            sessionFactory = { _, _, _, _, _, _ ->
                sessionCount++
                object : ManagedSshSession {
                    override val isConnected: Boolean = true
                    override fun createChannelOpener(): SshChannelOpener =
                        SshChannelOpener { _, _, _, _ -> throw IOException("unused") }
                    override fun setOnDisconnect(listener: () -> Unit) {}
                    override fun close() {}
                }
            },
            scheduler = scheduler,
            idleDisconnectDelayMs = 60_000L
        )

        try {
            mgr.setProfile(buildProfile())
            mgr.onStart()
            assertEquals(1, sessionCount)
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)

            mgr.setKeepAliveForRemoteSession(true)
            mgr.onStop()
            assertEquals(0, scheduler.scheduled.count { !it.cancelled })
            assertTrue(mgr.currentState() is TunnelState.ConnectedSsh)

            mgr.setKeepAliveForRemoteSession(false)
            assertEquals(1, scheduler.scheduled.count { !it.cancelled })
            assertTrue(scheduler.runNextScheduled())
            assertEquals(TunnelState.Disconnected, mgr.currentState())
        } finally {
            mgr.shutdown()
            router.stop()
        }
    }

    @Test
    fun directHttpServerUuidVerifierReadsPlainChunkedAndRejectsNon200OverRawSocket() {
        val jsonBody = """{"id":1,"method":"slim.request","result":{"_p2":"11111111-2222-3333-4444-555555555555"}}"""
        val verifier = DirectHttpServerUuidVerifier(timeoutMs = 1_500)

        // 1) Vanlig HTTP 200 med Content-Length
        java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1")).use { srv ->
            val t = Thread {
                srv.accept().use { s ->
                    s.soTimeout = 1_000
                    val bytes = ByteArray(1024)
                    s.getInputStream().read(bytes)
                    val hdr = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${jsonBody.length}\r\nConnection: close\r\n\r\n"
                    s.getOutputStream().write((hdr + jsonBody).toByteArray(Charsets.UTF_8))
                }
            }.apply { isDaemon = true; start() }
            assertEquals("11111111-2222-3333-4444-555555555555", verifier.fetchServerUuid("127.0.0.1", srv.localPort))
            t.join(1_000)
        }

        // 2) Chunked HTTP 200
        java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1")).use { srv ->
            val t = Thread {
                srv.accept().use { s ->
                    s.soTimeout = 1_000
                    s.getInputStream().read(ByteArray(1024))
                    val chunkHex = Integer.toHexString(jsonBody.length)
                    val resp = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n\r\n" +
                        "$chunkHex\r\n$jsonBody\r\n0\r\n\r\n"
                    s.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                }
            }.apply { isDaemon = true; start() }
            assertEquals("11111111-2222-3333-4444-555555555555", verifier.fetchServerUuid("127.0.0.1", srv.localPort))
            t.join(1_000)
        }

        // 3) HTTP 500 -> null
        java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1")).use { srv ->
            val t = Thread {
                srv.accept().use { s ->
                    s.soTimeout = 1_000
                    s.getInputStream().read(ByteArray(1024))
                    val resp = "HTTP/1.1 500 Error\r\nContent-Length: ${jsonBody.length}\r\nConnection: close\r\n\r\n$jsonBody"
                    s.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
                }
            }.apply { isDaemon = true; start() }
            assertEquals(null, verifier.fetchServerUuid("127.0.0.1", srv.localPort))
            t.join(1_000)
        }
    }
}
