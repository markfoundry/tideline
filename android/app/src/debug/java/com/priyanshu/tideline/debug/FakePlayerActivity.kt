package com.priyanshu.tideline.debug

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.data.LyricsRepository
import com.priyanshu.tideline.widget.TidelineWidgetReceiver

/**
 * Debug-only stand-in for Spotify: publishes a media session with invented metadata and lyrics, so the
 * tracker, widget and lyrics screen can be tested on an emulator that has no Spotify.
 *
 *   adb shell am start -n com.priyanshu.tideline/.debug.FakePlayerActivity --es mode lyrics
 *   adb shell am start -n com.priyanshu.tideline/.debug.FakePlayerActivity --es mode nolyrics
 */
class FakePlayerActivity : Activity() {
    private lateinit var session: MediaSession
    private var positionMs = 17_000L
    private var playing = true
    private var mode = "lyrics"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra("mode") ?: "lyrics"
        Prefs.setAnyPlayer(this, true)
        setContentView(TextView(this).apply { text = "Fake player ($mode)"; setPadding(48, 96, 48, 48) })

        val trackId = "fake:$mode"
        if (mode == "lyrics") LyricsRepository(this).seedCache(LyricsFile(trackId, synced = true, lines = LYRICS))

        session = MediaSession(this, "TidelineFake").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = setPlaying(true)
                override fun onPause() = setPlaying(false)
                override fun onSkipToNext() { positionMs = 0; publishState() }
                override fun onSkipToPrevious() { positionMs = 0; publishState() }
                override fun onSeekTo(pos: Long) { positionMs = pos; publishState() }
            })
            setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, trackId)
                    .putString(MediaMetadata.METADATA_KEY_TITLE, if (mode == "lyrics") "Slow Tide Signal" else "Quiet Instrumental")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "Halcyon Static")
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "Low Orbit Summer")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 228_000)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art())
                    .build(),
            )
            isActive = true
        }
        publishState()
        if (intent.hasExtra("lyrics")) {
            Prefs.setLyricsEnabled(this, intent.getBooleanExtra("lyrics", true))
            com.priyanshu.tideline.media.TrackerHolder.tracker?.onLyricsSettingChanged()
        }
        if (intent.getBooleanExtra("pin", false)) {
            val manager = AppWidgetManager.getInstance(this)
            val pinned = manager.requestPinAppWidget(ComponentName(this, TidelineWidgetReceiver::class.java), null, null)
            Log.i("Tideline", "FakePlayerActivity.onCreate: requestPinAppWidget=$pinned")
        }
        Log.i("Tideline", "FakePlayerActivity.onCreate: session active mode=$mode")
    }

    override fun onDestroy() {
        session.release()
        super.onDestroy()
    }

    private fun setPlaying(value: Boolean) {
        positionMs = currentPosition()
        playing = value
        publishState()
    }

    private fun currentPosition(): Long = if (playing) positionMs + (SystemClock.elapsedRealtime() - stamp) else positionMs
    private var stamp = SystemClock.elapsedRealtime()

    private fun publishState() {
        stamp = SystemClock.elapsedRealtime()
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, positionMs, if (playing) 1f else 0f, stamp)
                .build(),
        )
    }

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 512f, 512f, intArrayOf(0xFFFF7E5F.toInt(), 0xFFD6408F.toInt(), 0xFF3D2A86.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 512f, 512f, paint)
        paint.shader = null
        paint.color = 0xFFFFD98A.toInt()
        canvas.drawCircle(350f, 160f, 60f, paint)
        paint.color = 0xFF140F36.toInt()
        canvas.drawOval(-120f, 360f, 640f, 760f, paint)
        return bitmap
    }

    private companion object {
        val LYRICS = listOf(
            "Streetlights hum a borrowed tune", "Your window glows a quiet blue", "I keep the radio turned down low",
            "So only the two of us know", "Every wave that left the shore", "Comes back softer than before",
            "We count the boats along the bay", "Pretend the night won't fade away", "Hold the signal, hold it slow",
            "The morning leans against the glass", "And all our small hours start to pass", "Keep the lights on, let them show",
        ).mapIndexed { index, text -> LyricLine(index * 5000L, text) }
    }
}
