package com.softify.android

import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.softify.playback.SoftifyPlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground Media3 MediaSessionService exposing Rust playback to Android lock-screen,
 * Bluetooth headset buttons, and media notifications.
 */
@UnstableApi
class SoftifyMediaService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var serviceScope: CoroutineScope? = null

    override fun onCreate() {
        super.onCreate()
        val controller = SoftifyAndroidApp.controller ?: return
        val player = RustBridgePlayer(controller)
        mediaSession = MediaSession.Builder(this, player).build()
        val mainHandler = Handler(Looper.getMainLooper())
        serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also { scope ->
            scope.launch {
                controller.state.collect {
                    mainHandler.post { player.notifyStateChanged() }
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        serviceScope?.cancel()
        serviceScope = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private class RustBridgePlayer(
        private val controller: SoftifyPlaybackController,
    ) : SimpleBasePlayer(Looper.getMainLooper()) {
        fun notifyStateChanged() {
            invalidateState()
        }

        override fun getState(): State {
            val s = controller.state.value
            val meta = MediaMetadata.Builder()
                .setTitle(s.currentTrack?.title ?: "Softify")
                .setArtist(s.currentTrack?.artist ?: "")
                .build()
            val item = MediaItemData.Builder("current")
                .setMediaMetadata(meta)
                .setDurationUs((s.durationMs * 1000L).coerceAtLeast(0L))
                .build()
            val commands = Player.Commands.Builder()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                )
                .build()
            return State.Builder()
                .setAvailableCommands(commands)
                .setPlaylist(if (s.currentTrack != null) listOf(item) else emptyList())
                .setPlayWhenReady(s.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(if (s.isBuffering) Player.STATE_BUFFERING else Player.STATE_READY)
                .setContentPositionMs(s.positionMs)
                .build()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            val curPlaying = controller.state.value.isPlaying
            if (playWhenReady != curPlaying) controller.togglePlayPause()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            when (seekCommand) {
                Player.COMMAND_SEEK_TO_NEXT -> controller.skipNext()
                Player.COMMAND_SEEK_TO_PREVIOUS -> controller.skipPrevious()
                else -> controller.seekTo(positionMs.coerceAtLeast(0L))
            }
            return Futures.immediateVoidFuture()
        }
    }
}
