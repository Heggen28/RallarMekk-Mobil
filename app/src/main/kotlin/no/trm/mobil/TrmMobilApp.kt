package no.trm.mobil

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import no.trm.mobil.core.CoreMessages
import no.trm.mobil.core.CoreStrings
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.core.SshTunnelManager
import no.trm.mobil.lyrion.LyrionModelStrings
import no.trm.mobil.lyrion.LyrionRpcClient
import no.trm.mobil.lyrion.LyrionRpcStrings
import no.trm.mobil.player.PhonePlaybackPersistence
import no.trm.mobil.player.PhonePlayerController
import no.trm.mobil.player.RemoteZoneSessionController
import java.io.File

class TrmMobilApp : Application() {

    lateinit var keyManager: KeyManager
        private set
    lateinit var profileStore: ProfileStore
        private set
    lateinit var localRouter: LocalRouter
        private set
    lateinit var tunnelManager: SshTunnelManager
        private set
    lateinit var onboardingClient: OnboardingClient
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var phonePlayerController: PhonePlayerController
        private set
    lateinit var remoteZoneSessionController: RemoteZoneSessionController
        private set
    lateinit var playbackPersistence: PhonePlaybackPersistence
        private set

    override fun onCreate() {
        super.onCreate()
        if (currentProcessName().endsWith(":squeezelite")) {
            return
        }
        CoreStrings.provider = AndroidCoreMessages(this)
        LyrionRpcStrings.install(this)
        LyrionModelStrings.install(this)
        KeyManager.ensureSecurityProvider()
        LyrionRpcClient.bindPocketAccountPreferences(getSharedPreferences("trm_roon_ui", Context.MODE_PRIVATE))

        val storage = FileKeyStorage(noBackupFilesDir)
        val masterCipher = AndroidKeyStoreMasterCipher()
        keyManager = KeyManager(storage, masterCipher)
        profileStore = ProfileStore(noBackupFilesDir)
        localRouter = LocalRouter(
            allowedStreamPlayerMacProvider = {
                runCatching { keyManager.getOrCreateIdentity().virtualMac }.getOrNull()
            },
            isPlayerActiveProvider = {
                runCatching {
                    this@TrmMobilApp::phonePlayerController.isInitialized &&
                        phonePlayerController.isLocalPlayerActive()
                }.getOrDefault(false)
            }
        )
        tunnelManager = SshTunnelManager(
            router = localRouter,
            keyManager = keyManager
        )
        playbackPersistence = PhonePlaybackPersistence(this)
        phonePlayerController = PhonePlayerController(
            context = this,
            keyManager = keyManager,
            profileStore = profileStore,
            tunnelManager = tunnelManager,
            playbackPersistence = playbackPersistence
        )
        remoteZoneSessionController = RemoteZoneSessionController(
            context = this,
            keyManager = keyManager,
            tunnelManager = tunnelManager,
            isLocalPlayerActiveProvider = { phonePlayerController.isLocalPlayerActive() }
        )
        phonePlayerController.setOnLocalPlayerActivatedListener {
            remoteZoneSessionController.yieldToLocalOrAuto()
        }
        remoteZoneSessionController.setOnYieldToLocalListener {
            phonePlayerController.refreshMedia3FromLocalState()
        }
        onboardingClient = OnboardingClient(
            keyManager = keyManager,
            router = localRouter,
            profileStore = profileStore,
            tunnelManager = tunnelManager
        )

        profileStore.load()?.let { savedProfile ->
            tunnelManager.setProfile(savedProfile)
        }

        networkMonitor = NetworkMonitor(this) {
            tunnelManager.onNetworkChanged()
        }
        networkMonitor.start()

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                tunnelManager.onStart()
                phonePlayerController.onAppForegroundChanged(true)
                remoteZoneSessionController.onAppForegroundChanged(true)
            }

            override fun onStop(owner: LifecycleOwner) {
                phonePlayerController.onAppForegroundChanged(false)
                remoteZoneSessionController.onAppForegroundChanged(false)
                tunnelManager.onStop()
            }
        })

        // Rydd opp gammel WebView-cache fra tidlige versjoner uten å røre noBackupFilesDir/SharedPreferences
        Thread({
            runCatching { File(applicationInfo.dataDir, "app_webview").deleteRecursively() }
            runCatching { File(cacheDir, "WebView").deleteRecursively() }
        }, "TrmLegacyCleanup").apply { isDaemon = true }.start()
    }

    private fun currentProcessName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return getProcessName()
        }
        val cmdline = runCatching {
            File("/proc/self/cmdline").readText()
                .substringBefore('\u0000')
                .trim()
        }.getOrNull()
        if (!cmdline.isNullOrEmpty()) {
            return cmdline
        }
        val pid = Process.myPid()
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName.orEmpty()
    }
}

/**
 * Android resource-backed implementation of [CoreMessages], resolving strings dynamically
 * against [Context.getApplicationContext] so runtime locale changes take effect immediately.
 */
private class AndroidCoreMessages(context: Context) : CoreMessages {
    private val appContext: Context = context.applicationContext

    override fun keyStoreIncomplete(): String =
        appContext.getString(R.string.core_key_store_incomplete)

    override fun noSavedPrivateKey(): String =
        appContext.getString(R.string.core_no_saved_private_key)

    override fun invalidSshStringLength(len: Int): String =
        appContext.getString(R.string.core_invalid_ssh_string_length, len)

    override fun invalidOpenSshEd25519PublicKey(): String =
        appContext.getString(R.string.core_invalid_openssh_ed25519_public_key)

    override fun ed25519PublicKeyFormatInvalid(): String =
        appContext.getString(R.string.core_ed25519_public_key_format_invalid)

    override fun missingKeyTypeOrBase64Blob(): String =
        appContext.getString(R.string.core_missing_key_type_or_base64_blob)

    override fun invalidBase64InPublicKey(): String =
        appContext.getString(R.string.core_invalid_base64_in_public_key)

    override fun emptyKeyBlob(): String =
        appContext.getString(R.string.core_empty_key_blob)

    override fun expectedSshEd25519KeyType(actualType: String): String =
        appContext.getString(R.string.core_expected_ssh_ed25519_key_type, actualType)

    override fun slimPortBlockedOnSshServer(): String =
        appContext.getString(R.string.core_slim_port_blocked_on_ssh_server)

    override fun sshDirectTcpIpFailed(targetHost: String, targetPort: Int, detail: String): String =
        appContext.getString(R.string.core_ssh_direct_tcpip_failed, targetHost, targetPort, detail)

    override fun portAlreadyInUse(port: Int, loopbackHost: String): String =
        appContext.getString(R.string.core_port_already_in_use, port, loopbackHost)

    override fun routerDisconnected(): String =
        appContext.getString(R.string.core_router_disconnected)

    override fun invalidEndpointHost(host: String): String =
        appContext.getString(R.string.core_invalid_endpoint_host, host)

    override fun invalidEndpointPort(port: Int): String =
        appContext.getString(R.string.core_invalid_endpoint_port, port)

    override fun unknownGrantedMode(value: String): String =
        appContext.getString(R.string.core_unknown_granted_mode, value)

    override fun invalidQrJsonFormat(): String =
        appContext.getString(R.string.core_invalid_qr_json_format)

    override fun unsupportedQrVersion(version: Int): String =
        appContext.getString(R.string.core_unsupported_qr_version, version)

    override fun missingUteListInQr(): String =
        appContext.getString(R.string.core_missing_ute_list_in_qr)

    override fun minOneValidSshAddressRequired(): String =
        appContext.getString(R.string.core_min_one_valid_ssh_address_required)

    override fun missingServerUuidInQr(): String =
        appContext.getString(R.string.core_missing_server_uuid_in_qr)

    override fun invalidOrMissingOneTimeToken(): String =
        appContext.getString(R.string.core_invalid_or_missing_one_time_token)

    override fun invalidIpv6Address(rawHost: String): String =
        appContext.getString(R.string.core_invalid_ipv6_address, rawHost)

    override fun invalidHostOrIpv4(rawHost: String): String =
        appContext.getString(R.string.core_invalid_host_or_ipv4, rawHost)

    override fun invalidHostOrIp(rawHost: String): String =
        appContext.getString(R.string.core_invalid_host_or_ip, rawHost)

    override fun invalidPortForField(fieldName: String, port: Int): String =
        appContext.getString(R.string.core_invalid_port_for_field, fieldName, port)

    override fun emptySshEndpoint(): String =
        appContext.getString(R.string.core_empty_ssh_endpoint)

    override fun invalidIpv6Endpoint(raw: String): String =
        appContext.getString(R.string.core_invalid_ipv6_endpoint, raw)

    override fun endpointFormatHostPort(raw: String): String =
        appContext.getString(R.string.core_endpoint_format_host_port, raw)

    override fun ipv6MustUseBrackets(raw: String): String =
        appContext.getString(R.string.core_ipv6_must_use_brackets, raw)

    override fun invalidPortNumberInEndpoint(raw: String): String =
        appContext.getString(R.string.core_invalid_port_number_in_endpoint, raw)

    override fun invalidJsonResponseFromServer(detail: String): String =
        appContext.getString(R.string.core_invalid_json_response_from_server, detail)

    override fun jsonRpcError(error: String): String =
        appContext.getString(R.string.core_json_rpc_error, error)

    override fun missingResultInRegisterResponse(): String =
        appContext.getString(R.string.core_missing_result_in_register_response)

    override fun registrationRejectedByServer(): String =
        appContext.getString(R.string.core_registration_rejected_by_server)

    override fun incompleteRegisterResponse(): String =
        appContext.getString(R.string.core_incomplete_register_response)

    override fun sshAuthFailed(): String =
        appContext.getString(R.string.core_ssh_auth_failed)

    override fun hostKeyMismatch(endpoint: String): String =
        appContext.getString(R.string.core_host_key_mismatch, endpoint)

    override fun sshConnectFailed(endpoint: String, detail: String): String =
        appContext.getString(R.string.core_ssh_connect_failed, endpoint, detail)

    override fun portBusy(port: Int): String =
        appContext.getString(R.string.core_port_busy, port)

    override fun localRouterStartFailed(detail: String): String =
        appContext.getString(R.string.core_local_router_start_failed, detail)

    override fun lanUnreachable(host: String, port: Int): String =
        appContext.getString(R.string.core_lan_unreachable, host, port)

    override fun cryptoKeyError(detail: String): String =
        appContext.getString(R.string.core_crypto_key_error, detail)

    override fun noSshEndpointsResponded(): String =
        appContext.getString(R.string.core_no_ssh_endpoints_responded)

    override fun endpointConnectFailed(endpoint: String): String =
        appContext.getString(R.string.core_endpoint_connect_failed, endpoint)

    override fun sshConnectionDropped(): String =
        appContext.getString(R.string.core_ssh_connection_dropped)
}
