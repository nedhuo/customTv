package com.nedhuo.customtv.presentation.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ExoPlayer controller with full playback control
 */
@Singleton
class VideoPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private var exoPlayer: ExoPlayer? = null
    private var controllerListener: ControllerListener? = null

    interface ControllerListener {
        fun onPlaybackStateChanged(state: Int)
        fun onPlaybackError(error: String)
        fun onProgressUpdate(currentPosition: Long, duration: Long, bufferedPosition: Long)
        fun onIsPlayingChanged(isPlaying: Boolean)
    }

    /**
     * Initialize the player
     */
    fun initialize() {
        if (exoPlayer != null) return

        exoPlayer = ExoPlayer.Builder(context)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        controllerListener?.onPlaybackStateChanged(playbackState)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        controllerListener?.onPlaybackError(error.message ?: "Playback error")
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        controllerListener?.onIsPlayingChanged(isPlaying)
                    }
                })
            }
    }

    /**
     * Play video from URL
     */
    fun playVideo(url: String) {
        exoPlayer?.let { player ->
            val mediaItem = MediaItem.fromUri(Uri.parse(url))
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    /**
     * Play local file
     */
    fun playLocalFile(filePath: String) {
        exoPlayer?.let { player ->
            val mediaItem = MediaItem.fromUri(Uri.parse(filePath))
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    /**
     * Toggle play/pause
     */
    fun togglePlayPause() {
        exoPlayer?.let { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        }
    }

    /**
     * Play
     */
    fun play() {
        exoPlayer?.play()
    }

    /**
     * Pause
     */
    fun pause() {
        exoPlayer?.pause()
    }

    /**
     * Stop
     */
    fun stop() {
        exoPlayer?.stop()
    }

    /**
     * Seek to position
     */
    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
    }

    /**
     * Seek forward (default 10 seconds)
     */
    fun seekForward(seconds: Int = 10) {
        exoPlayer?.let { player ->
            val newPosition = player.currentPosition + (seconds * 1000)
            player.seekTo(minOf(newPosition, player.duration))
        }
    }

    /**
     * Seek backward (default 10 seconds)
     */
    fun seekBackward(seconds: Int = 10) {
        exoPlayer?.let { player ->
            val newPosition = player.currentPosition - (seconds * 1000)
            player.seekTo(maxOf(newPosition, 0))
        }
    }

    /**
     * Set volume (0.0 - 1.0)
     */
    fun setVolume(volume: Float) {
        exoPlayer?.volume = volume.coerceIn(0f, 1f)
    }

    /**
     * Mute/unmute
     */
    fun setMuted(muted: Boolean) {
        exoPlayer?.volume = if (muted) 0f else 1f
    }

    /**
     * Set playback speed
     */
    fun setPlaybackSpeed(speed: Float) {
        exoPlayer?.setPlaybackSpeed(speed)
    }

    /**
     * Get current position
     */
    fun getCurrentPosition(): Long = exoPlayer?.currentPosition ?: 0L

    /**
     * Get total duration
     */
    fun getDuration(): Long = exoPlayer?.duration ?: 0L

    /**
     * Get buffered position
     */
    fun getBufferedPosition(): Long = exoPlayer?.bufferedPosition ?: 0L

    /**
     * Check if playing
     */
    fun isPlaying(): Boolean = exoPlayer?.isPlaying ?: false

    /**
     * Get player instance
     */
    fun getPlayer(): ExoPlayer? = exoPlayer

    /**
     * Set controller listener
     */
    fun setControllerListener(listener: ControllerListener?) {
        controllerListener = listener
    }

    /**
     * Release player
     */
    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        controllerListener = null
    }
}
