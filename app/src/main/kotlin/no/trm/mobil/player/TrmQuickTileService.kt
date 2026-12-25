package no.trm.mobil.player

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import no.trm.mobil.MainActivity
import no.trm.mobil.R
import no.trm.mobil.TrmMobilApp
import no.trm.mobil.lyrion.NowPlayingState

data class QuickTileStrings(
    val setupRequired: String = "Setup required",
    val remoteOnly: String = "Remote control only",
    val playingOnPhone: String = "Playing on phone",
    val connecting: String = "Connecting…",
    val paused: String = "Paused",
    val pausedWithTitleFormat: String = "Paused · %1\$s",
    val tapToRetry: String = "Tap to retry",
    val tapToPlay: String = "Tap to play"
) {
    fun formatPausedWithTitle(title: String): String =
        String.format(pausedWithTitleFormat, title)

    companion object {
        val DEFAULT_EN = QuickTileStrings()

        fun fromContext(context: Context): QuickTileStrings = QuickTileStrings(
            setupRequired = context.getString(R.string.playersvc_tile_setup_required),
            remoteOnly = context.getString(R.string.playersvc_tile_remote_only),
            playingOnPhone = context.getString(R.string.playersvc_tile_playing_on_phone),
            connecting = context.getString(R.string.playersvc_tile_connecting),
            paused = context.getString(R.string.playersvc_tile_paused),
            pausedWithTitleFormat = context.getString(R.string.playersvc_tile_paused_with_title),
            tapToRetry = context.getString(R.string.playersvc_tile_tap_to_retry),
            tapToPlay = context.getString(R.string.playersvc_tile_tap_to_play)
        )
    }
}

data class QuickTileUiModel(
    val tileState: Int,
    val subtitle: String,
    val opensAppOnTap: Boolean
)

object QuickTileUiStateResolver {
    fun resolve(
        hasProfile: Boolean,
        slimPortBlocked: Boolean,
        phase: PhonePlayerPhase,
        isPlayingAudio: Boolean,
        currentTitle: String,
        isDeviceLocked: Boolean = false,
        strings: QuickTileStrings = QuickTileStrings.DEFAULT_EN
    ): QuickTileUiModel {
        val cleanTitle = if (isDeviceLocked || NowPlayingState.isIdleTitle(currentTitle)) {
            ""
        } else {
            currentTitle.trim()
        }
        if (!hasProfile) {
            return QuickTileUiModel(
                tileState = Tile.STATE_INACTIVE,
                subtitle = strings.setupRequired,
                opensAppOnTap = true
            )
        }
        if (slimPortBlocked || phase == PhonePlayerPhase.BLOCKED_SLIM_PORT) {
            return QuickTileUiModel(
                tileState = Tile.STATE_INACTIVE,
                subtitle = strings.remoteOnly,
                opensAppOnTap = true
            )
        }
        if (isPlayingAudio || phase == PhonePlayerPhase.PLAYING) {
            return QuickTileUiModel(
                tileState = Tile.STATE_ACTIVE,
                subtitle = cleanTitle.ifEmpty { strings.playingOnPhone },
                opensAppOnTap = false
            )
        }
        return when (phase) {
            PhonePlayerPhase.STARTING -> QuickTileUiModel(
                tileState = Tile.STATE_ACTIVE,
                subtitle = strings.connecting,
                opensAppOnTap = false
            )
            PhonePlayerPhase.CONNECTED -> QuickTileUiModel(
                tileState = Tile.STATE_INACTIVE,
                subtitle = if (cleanTitle.isNotEmpty()) {
                    strings.formatPausedWithTitle(cleanTitle)
                } else {
                    strings.paused
                },
                opensAppOnTap = false
            )
            PhonePlayerPhase.ERROR -> QuickTileUiModel(
                tileState = Tile.STATE_INACTIVE,
                subtitle = strings.tapToRetry,
                opensAppOnTap = false
            )
            PhonePlayerPhase.OFF, PhonePlayerPhase.BLOCKED_SLIM_PORT, PhonePlayerPhase.PLAYING -> QuickTileUiModel(
                tileState = Tile.STATE_INACTIVE,
                subtitle = cleanTitle.ifEmpty { strings.tapToPlay },
                opensAppOnTap = false
            )
        }
    }
}

class TrmQuickTileService : TileService() {

    private val statusListener: (PhonePlayerStatus) -> Unit = {
        refreshTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        (application as? TrmMobilApp)?.phonePlayerController?.addStatusListener(statusListener)
        refreshTile()
    }

    override fun onStopListening() {
        (application as? TrmMobilApp)?.phonePlayerController?.removeStatusListener(statusListener)
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? TrmMobilApp ?: return
        val controller = app.phonePlayerController
        val model = buildCurrentModel(app)
        if (model.opensAppOnTap) {
            if (isLocked) {
                unlockAndRun { openMainActivityFromTile() }
            } else {
                openMainActivityFromTile()
            }
            return
        }
        controller.toggleFromQuickTile()
        refreshTile()
    }

    private fun buildCurrentModel(app: TrmMobilApp): QuickTileUiModel {
        val controller = app.phonePlayerController
        return QuickTileUiStateResolver.resolve(
            hasProfile = app.profileStore.load() != null,
            slimPortBlocked = controller.isSlimPortBlockedForQuickTile(),
            phase = controller.status.phase,
            isPlayingAudio = controller.isCurrentlyPlayingAudio(),
            currentTitle = controller.currentTitleForUi(),
            isDeviceLocked = isLocked,
            strings = QuickTileStrings.fromContext(this)
        )
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = application as? TrmMobilApp ?: return
        val model = buildCurrentModel(app)
        tile.label = getString(R.string.qs_tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_trm_r)
        tile.state = model.tileState
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = model.subtitle
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = model.subtitle
        }
        runCatching { tile.updateTile() }
    }

    private fun openMainActivityFromTile() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                2001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launchIntent)
        }
    }

    companion object {
        fun requestTileSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, TrmQuickTileService::class.java)
                )
            }
        }
    }
}
