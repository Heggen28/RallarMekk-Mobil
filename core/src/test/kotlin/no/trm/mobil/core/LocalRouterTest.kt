package no.trm.mobil.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class LocalRouterTest {

    @Test
    fun bindsFixedPorts9000And3483AndReportsBindExceptionInNorwegian() {
        val router = LocalRouter()
        router.start()
        try {
            assertTrue(router.isRunning())
            val secondRouter = LocalRouter()
            try {
                secondRouter.start()
                fail("Forventet RouterBindException når 127.0.0.1:9000 allerede er opptatt")
            } catch (e: RouterBindException) {
                assertEquals(9000, e.port)
                assertTrue(e.message!!.contains("9000"))
                assertTrue(e.message!!.contains("ConnectBot"))
            } finally {
                secondRouter.stop()
            }
        } finally {
            router.stop()
        }
    }

    @Test
    fun directLanProxiesTcpAndPreservesHalfClosePerDirection() {
        val upstreamServer = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val upstreamPort = upstreamServer.localPort
        val router = LocalRouter()

        val upstreamReceived = ByteArrayOutputStream()
        val serverThread = Thread {
            upstreamServer.accept().use { sock ->
                val buf = ByteArray(1024)
                while (true) {
                    val n = sock.getInputStream().read(buf)
                    if (n < 0) break // Vent på klientens half-close EOF før svar sendes
                    upstreamReceived.write(buf, 0, n)
                }
                sock.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 4\r\n\r\nPONG".toByteArray())
                sock.getOutputStream().flush()
                sock.shutdownOutput()
            }
        }.apply { isDaemon = true; start() }

        router.start()
        router.setMode(RouteMode.DirectLan("127.0.0.1", httpPort = upstreamPort, slimPort = upstreamPort))
        try {
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { client ->
                client.soTimeout = 3000
                val req = "GET /ping HTTP/1.1\r\n${LocalRouter.AUTH_HEADER}: ${LocalRouter.SHARED_AUTH_TOKEN}\r\n\r\n"
                client.getOutputStream().write(req.toByteArray())
                client.getOutputStream().flush()
                // Halvlukking fra klient skal nå server og gi EOF uten å drepe svaret tilbake!
                client.shutdownOutput()

                val resp = client.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertTrue(resp.endsWith("PONG"))
            }
            serverThread.join(2000)
            val sentToUpstream = upstreamReceived.toString(StandardCharsets.UTF_8)
            assertTrue(sentToUpstream.startsWith("GET /ping"))
            assertFalse("Router-token skal strippes før videresending", sentToUpstream.contains(LocalRouter.SHARED_AUTH_TOKEN))
        } finally {
            router.stop()
            upstreamServer.close()
        }
    }

    @Test
    fun sshTunnelUsesChannelDirectTcpIpAndSignalsSlimPortBlockedWithoutRetryLoop() {
        val router = LocalRouter()
        val openedPorts = mutableListOf<Int>()
        val slimBlockedLatch = CountDownLatch(1)
        val slimOpenCalls = AtomicInteger(0)

        val opener = SshChannelOpener { _, targetPort, _, _ ->
            synchronized(openedPorts) {
                openedPorts.add(targetPort)
            }
            if (targetPort == LocalRouter.SLIM_PORT) {
                slimOpenCalls.incrementAndGet()
                // Simuler JSch-unntak når permitopen mangler :3483
                throw IOException("channel is not opened.")
            }
            object : TunnelStream {
                override val inputStream: InputStream =
                    ByteArrayInputStream("SSH-HTTP-OK".toByteArray(StandardCharsets.UTF_8))
                override val outputStream: OutputStream = ByteArrayOutputStream()
                override fun shutdownOutput() {}
                override fun close() {}
            }
        }

        router.start()
        router.setMode(
            RouteMode.SshTunnel(
                channelOpener = opener,
                onSlimPortBlocked = { slimBlockedLatch.countDown() }
            )
        )
        try {
            // Test :9000 gjennom ChannelDirectTCPIP
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { client ->
                client.soTimeout = 3000
                val req = "GET / HTTP/1.0\r\n${LocalRouter.AUTH_HEADER}: ${LocalRouter.SHARED_AUTH_TOKEN}\r\n\r\n"
                client.getOutputStream().write(req.toByteArray())
                client.shutdownOutput()
                val body = client.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertEquals("SSH-HTTP-OK", body)
            }

            // Test :3483 sperret -> onSlimPortBlocked kalles én gang uten retry-loop
            Socket("127.0.0.1", LocalRouter.SLIM_PORT).use { slimClient ->
                slimClient.soTimeout = 3000
                val read = slimClient.getInputStream().read()
                assertEquals(-1, read)
            }

            assertTrue("Forventet onSlimPortBlocked callback", slimBlockedLatch.await(2, TimeUnit.SECONDS))
            assertEquals(1, slimOpenCalls.get())
            assertTrue(openedPorts.contains(LocalRouter.HTTP_PORT))
            assertTrue(openedPorts.contains(LocalRouter.SLIM_PORT))
        } finally {
            router.stop()
        }
    }

    @Test
    fun ambiguousSlimFailureTriggersSessionDeadAndNotBlockedWhenHttpAlsoFails() {
        val router = LocalRouter()
        val slimBlockedCalled = AtomicBoolean(false)
        val sessionDeadCalled = AtomicBoolean(false)
        val opener = SshChannelOpener { _, targetPort, _, _ ->
            throw IOException("channel is not opened. ($targetPort)")
        }

        router.start()
        router.setMode(
            RouteMode.SshTunnel(
                channelOpener = opener,
                onSlimPortBlocked = { slimBlockedCalled.set(true) },
                onSessionDead = { sessionDeadCalled.set(true) }
            )
        )
        try {
            Socket("127.0.0.1", LocalRouter.SLIM_PORT).use { slimClient ->
                slimClient.soTimeout = 3000
                assertEquals(-1, slimClient.getInputStream().read())
            }
            Thread.sleep(150)
            assertTrue(!slimBlockedCalled.get())
            assertTrue(sessionDeadCalled.get())
        } finally {
            router.stop()
        }
    }

    @Test
    fun targetConnectRefusedDoesNotTriggerSessionDead() {
        val router = LocalRouter()
        val slimBlockedCalled = AtomicBoolean(false)
        val sessionDeadCalled = AtomicBoolean(false)
        val opener = SshChannelOpener { _, targetPort, _, _ ->
            throw IOException("open failed: connect failed ($targetPort)")
        }

        router.start()
        router.setMode(
            RouteMode.SshTunnel(
                channelOpener = opener,
                onSlimPortBlocked = { slimBlockedCalled.set(true) },
                onSessionDead = { sessionDeadCalled.set(true) }
            )
        )
        try {
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { httpClient ->
                httpClient.soTimeout = 3000
                val req = "GET / HTTP/1.0\r\n${LocalRouter.AUTH_HEADER}: ${LocalRouter.SHARED_AUTH_TOKEN}\r\n\r\n"
                httpClient.getOutputStream().write(req.toByteArray())
                httpClient.shutdownOutput()
                assertEquals(-1, httpClient.getInputStream().read())
            }
            Thread.sleep(150)
            assertTrue(!slimBlockedCalled.get())
            assertTrue(!sessionDeadCalled.get())
        } finally {
            router.stop()
        }
    }

    @Test
    fun closeAllActiveConnectionsImmediatelyDropsOpenSockets() {
        val upstreamServer = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val upstreamPort = upstreamServer.localPort
        val router = LocalRouter()
        val connectedLatch = CountDownLatch(1)
        val serverSawEof = AtomicBoolean(false)

        val serverThread = Thread {
            upstreamServer.accept().use { sock ->
                connectedLatch.countDown()
                try {
                    while (sock.getInputStream().read() >= 0) {
                        // hold åpen
                    }
                    serverSawEof.set(true)
                } catch (_: IOException) {
                    serverSawEof.set(true)
                }
            }
        }.apply { isDaemon = true; start() }

        router.start()
        router.setMode(RouteMode.DirectLan("127.0.0.1", httpPort = upstreamPort, slimPort = upstreamPort))
        try {
            val client = Socket("127.0.0.1", LocalRouter.HTTP_PORT)
            client.soTimeout = 3000
            val req = "GET /stream HTTP/1.1\r\n${LocalRouter.AUTH_HEADER}: ${LocalRouter.SHARED_AUTH_TOKEN}\r\n\r\n"
            client.getOutputStream().write(req.toByteArray())
            client.getOutputStream().flush()
            assertTrue(connectedLatch.await(2, TimeUnit.SECONDS))
            Thread.sleep(50)
            assertTrue(router.activeConnectionCount() >= 1)

            router.closeAllActiveConnections()
            // Klient må få umiddelbar EOF / IOException uten 30-120s heng
            val res = try {
                client.getInputStream().read()
            } catch (_: IOException) {
                -1
            }
            assertEquals(-1, res)
            serverThread.join(2000)
            assertTrue(serverSawEof.get())
            assertEquals(0, router.activeConnectionCount())
            client.close()
        } finally {
            router.stop()
            upstreamServer.close()
        }
    }

    @Test
    fun connectingModeHoldsClientRequestUntilSshTunnelBecomesReady() {
        val router = LocalRouter()
        router.start()
        router.setMode(RouteMode.Connecting(maxWaitMs = 2_000L))

        val opener = SshChannelOpener { _, targetPort, _, _ ->
            if (targetPort == LocalRouter.HTTP_PORT) {
                object : TunnelStream {
                    override val inputStream: InputStream =
                        ByteArrayInputStream("SSH-HTTP-OK".toByteArray(StandardCharsets.UTF_8))
                    override val outputStream: OutputStream = ByteArrayOutputStream()
                    override fun shutdownOutput() {}
                    override fun close() {}
                }
            } else {
                throw IOException("unexpected port $targetPort")
            }
        }

        val switcher = Thread {
            Thread.sleep(150)
            router.setMode(RouteMode.SshTunnel(channelOpener = opener))
        }.apply { isDaemon = true; start() }

        try {
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { client ->
                client.soTimeout = 3_000
                val req = "GET / HTTP/1.0\r\n${LocalRouter.AUTH_HEADER}: ${LocalRouter.SHARED_AUTH_TOKEN}\r\n\r\n"
                client.getOutputStream().write(req.toByteArray())
                client.shutdownOutput()
                val body = client.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertEquals("SSH-HTTP-OK", body)
            }
            switcher.join(2_000)
        } finally {
            router.stop()
        }
    }

    @Test
    fun rejectsUnauthenticatedHttpAndWrongTokenWithoutOpeningUpstream() {
        val router = LocalRouter()
        val upstreamCalls = AtomicInteger(0)
        val opener = SshChannelOpener { _, _, _, _ ->
            upstreamCalls.incrementAndGet()
            throw IOException("should not open")
        }
        router.start()
        router.setMode(RouteMode.SshTunnel(channelOpener = opener))
        try {
            // 1) Uten token -> 403, 0 upstream
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write("POST /jsonrpc.js HTTP/1.1\r\nHost: 127.0.0.1:9000\r\n\r\n".toByteArray())
                val resp = c.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertTrue(resp.startsWith("HTTP/1.1 403 Forbidden"))
            }
            // 2) Feil token -> 403, 0 upstream
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write("POST /jsonrpc.js HTTP/1.1\r\n${LocalRouter.AUTH_HEADER}: wrong\r\n\r\n".toByteArray())
                val resp = c.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertTrue(resp.startsWith("HTTP/1.1 403 Forbidden"))
            }
            assertEquals(0, upstreamCalls.get())
        } finally {
            router.stop()
        }
    }

    @Test
    fun allowsSqueezeliteAudioStreamOnlyForOwnActiveVirtualMac() {
        val ownMac = "02:4c:11:22:33:44"
        val playerActive = AtomicBoolean(true)
        val router = LocalRouter(
            allowedStreamPlayerMacProvider = { ownMac },
            isPlayerActiveProvider = { playerActive.get() }
        )
        val upstreamCalls = AtomicInteger(0)
        val lastForwarded = AtomicInteger(0)
        var capturedPayload = ""
        val opener = SshChannelOpener { _, _, _, _ ->
            upstreamCalls.incrementAndGet()
            val baos = ByteArrayOutputStream()
            object : TunnelStream {
                override val inputStream: InputStream =
                    ByteArrayInputStream("AUDIO-OK".toByteArray(StandardCharsets.UTF_8))
                override val outputStream: OutputStream = baos
                override fun shutdownOutput() {
                    capturedPayload = baos.toString(StandardCharsets.UTF_8.name())
                    lastForwarded.incrementAndGet()
                }
                override fun close() {}
            }
        }
        router.start()
        router.setMode(RouteMode.SshTunnel(channelOpener = opener))
        try {
            // Gyldig GET /stream.mp3 med URL-kodet egen MAC når spiller er aktiv -> tillatt, og ekstra bytes etter header slippes ikke gjennom
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write(
                    (
                        "GET /stream.mp3?player=02%3A4c%3A11%3A22%3A33%3A44 HTTP/1.1\r\nHost: 127.0.0.1:9000\r\n\r\n" +
                            "POST /jsonrpc.js HTTP/1.1\r\nHost: 127.0.0.1:9000\r\n\r\n"
                        ).toByteArray()
                )
                c.shutdownOutput()
                val resp = c.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                assertEquals("AUDIO-OK", resp)
                // Svaret kan komme fram før den andre tråden er ferdig med å sende forespørselen videre.
                val deadline = System.currentTimeMillis() + 2_000L
                while (lastForwarded.get() == 0 && System.currentTimeMillis() < deadline) Thread.sleep(5L)
                assertTrue(capturedPayload.contains("Connection: close"))
                assertFalse(capturedPayload.contains("/jsonrpc.js"))
            }
            assertEquals(1, upstreamCalls.get())

            // Annen MAC -> 403
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write(
                    "GET /stream.mp3?player=02%3A4c%3A99%3A99%3A99%3A99 HTTP/1.1\r\n\r\n".toByteArray()
                )
                assertTrue(c.getInputStream().readBytes().toString(StandardCharsets.UTF_8).startsWith("HTTP/1.1 403 Forbidden"))
            }

            // /jsonrpc.js med player=egen MAC -> 403
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write(
                    "GET /jsonrpc.js?player=02%3A4c%3A11%3A22%3A33%3A44 HTTP/1.1\r\n\r\n".toByteArray()
                )
                assertTrue(c.getInputStream().readBytes().toString(StandardCharsets.UTF_8).startsWith("HTTP/1.1 403 Forbidden"))
            }

            // Spiller avslått -> også /stream.mp3?player=egen MAC gir 403
            playerActive.set(false)
            Socket("127.0.0.1", LocalRouter.HTTP_PORT).use { c ->
                c.soTimeout = 2000
                c.getOutputStream().write(
                    "GET /stream.mp3?player=02%3A4c%3A11%3A22%3A33%3A44 HTTP/1.1\r\n\r\n".toByteArray()
                )
                assertTrue(c.getInputStream().readBytes().toString(StandardCharsets.UTF_8).startsWith("HTTP/1.1 403 Forbidden"))
            }
            assertEquals(1, upstreamCalls.get())
        } finally {
            router.stop()
        }
    }

    @Test
    fun blocksSlimPortWhenLocalPlayerInactiveUnlessProbeAllowanceActive() {
        val playerActive = AtomicBoolean(false)
        val slimUpstreamCalls = AtomicInteger(0)
        val router = LocalRouter(isPlayerActiveProvider = { playerActive.get() })
        val opener = SshChannelOpener { _, _, _, _ ->
            slimUpstreamCalls.incrementAndGet()
            object : TunnelStream {
                override val inputStream: InputStream =
                    ByteArrayInputStream("SLIM-OK".toByteArray(StandardCharsets.UTF_8))
                override val outputStream: OutputStream = ByteArrayOutputStream()
                override fun shutdownOutput() {}
                override fun close() {}
            }
        }
        router.start()
        router.setMode(RouteMode.SshTunnel(channelOpener = opener))
        try {
            Socket("127.0.0.1", LocalRouter.SLIM_PORT).use { c ->
                c.soTimeout = 2000
                assertEquals(-1, c.getInputStream().read())
            }
            assertEquals(0, slimUpstreamCalls.get())

            router.withSlimProbeAllowance {
                Socket("127.0.0.1", LocalRouter.SLIM_PORT).use { c ->
                    c.soTimeout = 2000
                    val resp = c.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
                    assertEquals("SLIM-OK", resp)
                }
            }
            assertEquals(1, slimUpstreamCalls.get())
        } finally {
            router.stop()
        }
    }
}
