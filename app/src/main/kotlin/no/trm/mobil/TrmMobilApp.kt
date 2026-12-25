package no.trm.mobil

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import no.trm.mobil.core.KeyManager
import no.trm.mobil.core.LocalRouter
import no.trm.mobil.core.SshTunnelManager
import no.trm.mobil.lyrion.LyrionRpcClient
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
