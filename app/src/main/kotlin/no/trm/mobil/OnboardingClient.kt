package no.trm.mobil

import android.content.Context
import no.trm.mobil.core.GrantedMode
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.core.QrContract
import no.trm.mobil.core.RouteMode
import no.trm.mobil.core.ServerProfile
import no.trm.mobil.core.SshTunnelManager
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets

class OnboardingClient(
    private val keyManager: KeyManager,
    private val router: LocalRouter,
    private val profileStore: ProfileStore,
    private val tunnelManager: SshTunnelManager,
    private val context: Context? = null
) {
    fun registerWithQr(
        rawQrJson: String,
        deviceName: String,
        context: Context? = null
    ): ServerProfile {
        val effectiveContext = context ?: this.context
        val qr = QrContract.parseQrJson(rawQrJson)
        val identity = keyManager.getOrCreateIdentity()

        tunnelManager.disconnectGracefully()
        if (!router.isRunning()) {
            router.start()
        }
        router.setMode(
            RouteMode.DirectLan(
                host = qr.lanHost,
                httpPort = qr.lanHttpPort,
                slimPort = qr.lanSlimPort
            )
        )

        val requestJson = QrContract.buildRegisterJsonRpc(
            token = qr.token,
            publicKey = identity.publicKeyOpenSsh,
            mac = identity.virtualMac,
            deviceName = deviceName
        )

        val responseJson = postRegisterViaLocalRouter(requestJson, effectiveContext)
        val resp = QrContract.parseRegisterResponse(responseJson)
        val sshUser = resp.sshUser
        val grantedMode = resp.grantedMode
        if (!resp.ok || sshUser == null || grantedMode == null) {
            val defaultError = effectiveContext?.getString(R.string.act_onboarding_rejected)
                ?: "Registration rejected by the Lyrion server"
            throw IOException(resp.error ?: defaultError)
        }

        val profile = ServerProfile(
            lanHost = qr.lanHost,
            lanHttpPort = qr.lanHttpPort,
            lanSlimPort = qr.lanSlimPort,
            lanSshPort = qr.lanSshPort,
            ute = qr.ute,
            serverKey = qr.serverKey,
            serverUuid = qr.serverUuid,
            sshUser = sshUser,
            grantedMode = grantedMode,
            isManualLanOnly = false
        )
        profileStore.save(profile)
        tunnelManager.setProfile(profile)
        tunnelManager.retryNow()
        return profile
    }

    fun configureManualServer(lanHost: String, httpPort: Int, slimPort: Int): ServerProfile {
        val validHost = QrContract.validateHost(lanHost)
        val validHttp = QrContract.validatePort(httpPort, "lanHttpPort")
        val validSlim = QrContract.validatePort(slimPort, "lanSlimPort")

        val profile = ServerProfile(
            lanHost = validHost,
            lanHttpPort = validHttp,
            lanSlimPort = validSlim,
            isManualLanOnly = true
        )
        profileStore.save(profile)
        tunnelManager.setProfile(profile)
        tunnelManager.retryNow()
        return profile
    }

    /**
     * Tester om :3483 kan nås gjennom aktiv LocalRouter-rute (uten retry-loop).
     * Brukes av den gjenprøvbare spillerbryteren dersom brukeren oppgraderer modus til 3483+9000.
     * Merk: Lyrion stenger en passiv TCP-tilkobling uten HELO etter ~5,0s, så readWaitMs (3800ms)
     * ligger over LocalRouter connectTimeoutMs (3000ms), men under Lyrions 5s-tidsavbrudd.
     */
    fun probeSlimPortThroughRouter(timeoutMs: Int = 2_500, readWaitMs: Int = 3_800): Boolean {
        if (!router.isRunning()) return false
        return router.withSlimProbeAllowance {
            try {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(LocalRouter.LOOPBACK_HOST, LocalRouter.SLIM_PORT), timeoutMs)
                    sock.soTimeout = readWaitMs
                    // Hvis SSH-serveren sperrer :3483 (permitopen="127.0.0.1:9000"), lukker LocalRouter umiddelbart -> EOF (-1).
                    // readWaitMs > LocalRouter connectTimeoutMs (4000 ms) så treg 5G-kanalåpning ikke gir falsk positiv.
                    try {
                        val b = sock.getInputStream().read()
                        b >= 0
                    } catch (_: java.net.SocketTimeoutException) {
                        true
                    }
                }
            } catch (_: IOException) {
                false
            }
        }
    }

    fun updateProfileGrantedMode(newMode: GrantedMode, reconnect: Boolean = false): ServerProfile? {
        val existing = profileStore.load() ?: return null
        if (existing.grantedMode == newMode) return existing
        val updated = existing.copy(grantedMode = newMode)
        profileStore.save(updated)
        if (reconnect) {
            tunnelManager.setProfile(updated)
        } else {
            tunnelManager.updateGrantedModeInPlace(newMode)
        }
        return updated
    }

    private fun postRegisterViaLocalRouter(body: String, context: Context? = null): String {
        val url = URL("http://${LocalRouter.LOOPBACK_HOST}:${LocalRouter.HTTP_PORT}${QrContract.REGISTER_HTTP_PATH}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5_000
            readTimeout = 8_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty(LocalRouter.AUTH_HEADER, LocalRouter.SHARED_AUTH_TOKEN)
        }
        try {
            conn.outputStream.use { os ->
                os.write(body.toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val errMsg = context?.getString(R.string.act_onboarding_http_error, code, text)
                    ?: "HTTP $code from Lyrion: $text"
                throw IOException(errMsg)
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
