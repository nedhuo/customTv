package com.nedhuo.customtv.presentation.ui.activity

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import com.nedhuo.customtv.databinding.ActivityVideoPlayerBinding
import com.nedhuo.customtv.domain.model.Video
import com.nedhuo.customtv.presentation.player.VideoPlayerController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Full-screen video player activity
 */
@AndroidEntryPoint
class VideoPlayerActivity : AppCompatActivity(), VideoPlayerController.ControllerListener {

    companion object {
        private const val EXTRA_VIDEO_URL = "video_url"
        private const val EXTRA_VIDEO_TITLE = "video_title"

        fun createIntent(context: android.content.Context, video: Video): android.content.Intent {
            return android.content.Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, video.playUrl ?: video.url)
                putExtra(EXTRA_VIDEO_TITLE, video.title)
            }
        }
    }

    @Inject
    lateinit var playerController: VideoPlayerController

    private lateinit var binding: ActivityVideoPlayerBinding

    private var controlsVisible = true
    private val controlsHideRunnable = Runnable { hideControls() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityVideoPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupPlayer()
        setupControls()

        val videoUrl = intent.getStringExtra(EXTRA_VIDEO_URL)
        val videoTitle = intent.getStringExtra(EXTRA_VIDEO_TITLE)

        if (videoUrl != null) {
            binding.videoTitle.text = videoTitle
            playerController.playVideo(videoUrl)
        } else {
            finish()
        }
    }

    private fun setupPlayer() {
        playerController.initialize()
        playerController.setControllerListener(this)
        binding.playerView.player = playerController.getPlayer()
    }

    private fun setupControls() {
        binding.btnPlayPause.setOnClickListener {
            playerController.togglePlayPause()
        }

        binding.btnForward.setOnClickListener {
            playerController.seekForward()
        }
        binding.btnBackward.setOnClickListener {
            playerController.seekBackward()
        }

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.playerView.setOnClickListener {
            toggleControls()
        }
    }

    private fun toggleControls() {
        if (controlsVisible) {
            hideControls()
        } else {
            showControls()
        }
    }

    private fun showControls() {
        controlsVisible = true
        binding.controlsContainer.isVisible = true
        binding.btnBack.isVisible = true
        window.addFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
        binding.playerView.useController = true
        binding.root.postDelayed(controlsHideRunnable, 5000)
    }

    private fun hideControls() {
        controlsVisible = false
        binding.controlsContainer.isVisible = false
        binding.btnBack.isVisible = false
        binding.playerView.useController = false
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    override fun onPlaybackStateChanged(state: Int) {
        runOnUiThread {
            when (state) {
                Player.STATE_BUFFERING -> binding.loadingProgress.isVisible = true
                Player.STATE_READY -> binding.loadingProgress.isVisible = false
                Player.STATE_ENDED -> showControls()
                else -> {}
            }
        }
    }

    override fun onPlaybackError(error: String) {
        runOnUiThread {
            binding.loadingProgress.isVisible = false
        }
    }

    override fun onProgressUpdate(currentPosition: Long, duration: Long, bufferedPosition: Long) {
        runOnUiThread {
            binding.currentPosition.text = formatDuration(currentPosition)
            binding.totalDuration.text = formatDuration(duration)
            binding.seekBar.max = duration.toInt()
            binding.seekBar.progress = currentPosition.toInt()
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        runOnUiThread {
            binding.btnPlayPause.setImageResource(
                if (isPlaying) android.R.drawable.ic_media_pause
                else android.R.drawable.ic_media_play
            )
        }
    }

    private fun formatDuration(durationMs: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(durationMs)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMs) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    override fun onStart() {
        super.onStart()
        if (!playerController.isPlaying()) playerController.play()
    }

    override fun onPause() {
        super.onPause()
        playerController.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        playerController.release()
    }
}
