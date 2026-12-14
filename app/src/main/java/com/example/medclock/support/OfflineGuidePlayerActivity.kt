package com.example.medclock.support

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.VideoView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

/**
 * Dedicated fullscreen Activity for playing bundled offline MP4 guide videos.
 * Operates completely offline without requiring network access.
 */
class OfflineGuidePlayerActivity : Activity() {
    companion object {
        internal const val EXTRA_GUIDE = "guide_id"

        /**
         * Launches the offline video player activity for a specific guide video.
         *
         * @param context Context launching the activity.
         * @param guide [GuideVideo] to play.
         * @return `true` if launch intent started; `false` otherwise.
         */
        internal fun open(context: Context, guide: GuideVideo): Boolean = runCatching {
            context.startActivity(
                Intent(context, OfflineGuidePlayerActivity::class.java)
                    .putExtra(EXTRA_GUIDE, guide.id)
                    .addFlags(if (context is Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    private var guide: GuideVideo? = null
    private lateinit var video: VideoView
    private lateinit var status: TextView
    private lateinit var clock: TextView
    private lateinit var play: Button
    private lateinit var seek: SeekBar
    private lateinit var retry: Button
    private var prepared = false
    private var loaded = false
    private var failed = false
    private var resumed = false
    private var dragging = false
    private var position = 0
    private var duration = 0
    private var autoPlay = true
    private val handler = Handler(Looper.getMainLooper())
    private val progress = object : Runnable {
        override fun run() {
            if (prepared && !dragging) {
                position = video.currentPosition.coerceAtLeast(0)
                seek.progress = position.coerceAtMost(seek.max)
                clock.text = "${format(position)} / ${format(duration)}"
            }
            if (resumed) handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        guide = OfflineGuideCatalog.find(intent.getStringExtra(EXTRA_GUIDE))
        position = savedInstanceState?.getInt("position") ?: 0
        autoPlay = savedInstanceState == null
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(12, 29, 21))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(safe.left + dp(8), safe.top, safe.right + dp(8), safe.bottom)
            insets
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val close = button("Back") { finish() }.apply { contentDescription = "Back to User Guide" }
        header.addView(close, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        header.addView(
            label(guide?.title ?: "User Guide", 16f).apply {
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 2
                setPadding(dp(12), 0, dp(8), 0)
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        root.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val stage = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        video = VideoView(this).apply { contentDescription = "Tutorial video" }
        stage.addView(video, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        status = label("Loading video…", 18f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(Color.rgb(12, 29, 21))
        }
        stage.addView(status, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
        root.addView(stage, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        play = button("Play") { togglePlayback() }.apply { isEnabled = false }
        retry = button("Retry") { loadVideo(true) }.apply { visibility = View.GONE }
        seek = SeekBar(this).apply { isEnabled = false; contentDescription = "Video position" }
        clock = label("0:00 / 0:00", 14f).apply { gravity = Gravity.CENTER; setPadding(dp(8), 0, dp(8), 0) }
        controls.addView(play, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        controls.addView(retry, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        controls.addView(seek, LinearLayout.LayoutParams(0, dp(48), 1f))
        controls.addView(clock, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        root.addView(controls, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        setContentView(root)
        ViewCompat.requestApplyInsets(root)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (fromUser && prepared) {
                    clock.text = "${format(value)} / ${format(duration)}"
                    if (!dragging) { position = value; video.seekTo(value); refreshPlayLabel() }
                }
            }

            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                if (prepared) { position = bar.progress; video.seekTo(position); refreshPlayLabel() }
            }
        })
        video.setOnPreparedListener { player ->
            prepared = true
            duration = player.duration.coerceAtLeast(1)
            seek.max = duration
            position = position.coerceIn(0, duration)
            seek.progress = position
            video.seekTo(position)
            clock.text = "${format(position)} / ${format(duration)}"
            status.visibility = View.GONE
            play.isEnabled = true
            seek.isEnabled = true
            if (autoPlay && resumed) startVideo() else refreshPlayLabel()
        }
        video.setOnCompletionListener {
            position = duration
            seek.progress = duration
            clock.text = "${format(duration)} / ${format(duration)}"
            autoPlay = false
            video.keepScreenOn = false
            play.text = "Replay"
        }
        video.setOnErrorListener { _, _, _ ->
            showError("Could not play this video. Try again or return to the User Guide.")
            true
        }
        if (guide == null) showError("Guide video is unavailable.")
    }

    override fun onStart() {
        super.onStart()
        if (!loaded && !failed && guide != null) loadVideo(autoPlay)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (prepared && autoPlay) startVideo()
        handler.removeCallbacks(progress)
        handler.post(progress)
    }

    override fun onPause() {
        resumed = false
        autoPlay = false
        handler.removeCallbacks(progress)
        if (prepared) {
            position = video.currentPosition.coerceAtLeast(0)
            video.pause()
            video.keepScreenOn = false
            refreshPlayLabel()
        }
        super.onPause()
    }

    override fun onStop() {
        prepared = false
        loaded = false
        video.stopPlayback()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("position", if (prepared) video.currentPosition else position)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        video.stopPlayback()
        super.onDestroy()
    }

    private fun loadVideo(startWhenReady: Boolean) {
        val selected = guide ?: return showError("Guide video is unavailable.")
        failed = false
        prepared = false
        loaded = true
        autoPlay = startWhenReady
        play.isEnabled = false
        seek.isEnabled = false
        retry.visibility = View.GONE
        status.text = "Loading video…"
        status.visibility = View.VISIBLE
        try {
            video.setVideoURI(Uri.parse("android.resource://$packageName/${selected.resourceId}"))
        } catch (_: RuntimeException) {
            showError("Could not open this video. Try again or return to the User Guide.")
        }
    }

    private fun togglePlayback() {
        if (!prepared) return
        if (video.isPlaying) {
            video.pause()
            video.keepScreenOn = false
            autoPlay = false
            refreshPlayLabel()
        } else {
            if (position >= duration - 250) { position = 0; video.seekTo(0) }
            startVideo()
        }
    }

    private fun startVideo() {
        if (!prepared || !resumed) return
        autoPlay = false
        video.start()
        video.keepScreenOn = true
        refreshPlayLabel()
    }

    private fun refreshPlayLabel() {
        play.text = when {
            video.isPlaying -> "Pause"
            duration > 0 && position >= duration - 250 -> "Replay"
            else -> "Play"
        }
    }

    private fun showError(message: String) {
        failed = true
        prepared = false
        autoPlay = false
        video.keepScreenOn = false
        play.isEnabled = false
        seek.isEnabled = false
        status.text = message
        status.visibility = View.VISIBLE
        retry.visibility = if (guide == null) View.GONE else View.VISIBLE
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun label(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
    }

    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        setAllCaps(false)
        textSize = 16f
        minHeight = dp(48)
        setOnClickListener { action() }
    }

    private fun format(ms: Int): String {
        val seconds = ms.coerceAtLeast(0) / 1000
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    }
}
