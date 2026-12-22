package com.arrowescape.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.arrowescape.game.R
import com.arrowescape.game.data.Settings

enum class Sfx(val res: Int) {
    TAP(R.raw.sfx_tap),
    ESCAPE(R.raw.sfx_escape),
    BLOCKED(R.raw.sfx_blocked),
    WIN(R.raw.sfx_win),
    FAIL(R.raw.sfx_fail),
    COIN(R.raw.sfx_coin),
}

/**
 * Sound effects (SoundPool), looping background music (MediaPlayer) and haptics.
 * Respects the player's settings and pauses music while the app is in the background.
 */
class SoundManager(private val context: Context) : DefaultLifecycleObserver {
    private var settings = Settings()
    private var foreground = false
    private val pool: SoundPool by lazy {
        SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
    }
    private val ids = HashMap<Sfx, Int>()
    private var music: MediaPlayer? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun apply(newSettings: Settings) {
        settings = newSettings
        updateMusic()
    }

    fun play(sfx: Sfx) {
        if (!settings.sfxOn) return
        val id = ids.getOrPut(sfx) { pool.load(context, sfx.res, 1) }
        pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    fun vibrate(strong: Boolean = false) {
        if (!settings.vibrationOn) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val ms = if (strong) 60L else 20L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        foreground = true
        updateMusic()
    }

    override fun onStop(owner: LifecycleOwner) {
        foreground = false
        updateMusic()
    }

    private fun updateMusic() {
        val shouldPlay = settings.musicOn && foreground
        if (shouldPlay) {
            val player = music ?: runCatching { MediaPlayer.create(context, R.raw.music_loop) }.getOrNull()?.apply {
                isLooping = true
                setVolume(0.35f, 0.35f)
            }.also { music = it }
            if (player != null && !player.isPlaying) runCatching { player.start() }
        } else {
            music?.let { if (it.isPlaying) runCatching { it.pause() } }
        }
    }

    fun preload() {
        Sfx.entries.forEach { s -> ids.getOrPut(s) { pool.load(context, s.res, 1) } }
    }
}
