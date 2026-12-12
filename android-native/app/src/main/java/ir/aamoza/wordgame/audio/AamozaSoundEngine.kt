package ir.aamoza.wordgame.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import ir.aamoza.wordgame.R
import ir.aamoza.wordgame.domain.model.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

class AamozaSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sfxSemaphore = Semaphore(permits = 4)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPausedByLifecycle = false

    @Volatile
    private var settings: AudioSettings = AudioSettings()

    // Persian-inspired gentle scale frequencies matching original web soundEngine
    private val selectionScale = doubleArrayOf(293.66, 329.63, 349.23, 392.0, 440.0, 523.25, 587.33, 659.25)

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                mediaPlayer?.let { if (it.isPlaying) runCatching { it.pause() } }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (!isPausedByLifecycle && settings.musicEnabled) {
                    mediaPlayer?.let {
                        val vol = settings.musicVolume.coerceIn(0f, 1f)
                        it.setVolume(vol, vol)
                        if (!it.isPlaying) runCatching { it.start() }
                    }
                }
            }
        }
    }

    private fun requestFocus(): Boolean {
        val mgr = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { audioFocusRequest = it }
            mgr.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            mgr.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonFocus() {
        val mgr = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { mgr.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            mgr.abandonAudioFocus(focusListener)
        }
    }

    fun applySettings(next: AudioSettings) {
        settings = next
        val player = mediaPlayer
        if (player != null) {
            val vol = if (next.musicEnabled) next.musicVolume.coerceIn(0f, 1f) else 0f
            player.setVolume(vol, vol)
            if (next.musicEnabled && !player.isPlaying && !isPausedByLifecycle) {
                if (requestFocus()) runCatching { player.start() }
            } else if (!next.musicEnabled && player.isPlaying) {
                runCatching { player.pause() }
                abandonFocus()
            }
        } else if (next.musicEnabled && !isPausedByLifecycle) {
            startBackgroundMusic()
        }
    }

    @Synchronized
    fun startBackgroundMusic() {
        isPausedByLifecycle = false
        if (!settings.musicEnabled) return
        if (!requestFocus()) return

        val existing = mediaPlayer
        if (existing != null) {
            val vol = settings.musicVolume.coerceIn(0f, 1f)
            existing.setVolume(vol, vol)
            if (!existing.isPlaying) {
                runCatching { existing.start() }
            }
            return
        }

        val player = runCatching {
            MediaPlayer.create(context, R.raw.aamoza_bg_playlist)?.apply {
                isLooping = true
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    mediaPlayer = null
                    true
                }
                val vol = settings.musicVolume.coerceIn(0f, 1f)
                setVolume(vol, vol)
                start()
            }
        }.getOrNull()

        mediaPlayer = player
    }

    @Synchronized
    fun onHostPause() {
        isPausedByLifecycle = true
        mediaPlayer?.let {
            if (it.isPlaying) runCatching { it.pause() }
        }
        abandonFocus()
    }

    @Synchronized
    fun onHostResume() {
        isPausedByLifecycle = false
        if (settings.musicEnabled) {
            startBackgroundMusic()
        }
    }

    @Synchronized
    fun release() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        abandonFocus()
    }

    fun vibrate(durationMs: Long) {
        if (!settings.hapticsEnabled) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    fun playLetterSelect(stepIndex: Int) {
        val freq = selectionScale[min(stepIndex.coerceAtLeast(0), selectionScale.lastIndex)]
        playNotesAsync(listOf(ToneStep(freq, 130, 0, 0.85f)))
        vibrate(10L)
    }

    fun playWordConnect() {
        playNotesAsync(listOf(ToneStep(392.0, 90, 0, 0.55f)))
    }

    fun playCorrectWord() {
        playNotesAsync(
            listOf(
                ToneStep(523.25, 160, 0, 1.0f),
                ToneStep(659.25, 180, 70, 1.0f),
                ToneStep(783.99, 260, 140, 1.0f),
            )
        )
        vibrate(28L)
    }

    fun playBonusWord() {
        playNotesAsync(
            listOf(
                ToneStep(587.33, 140, 0, 0.9f),
                ToneStep(783.99, 160, 80, 0.9f),
                ToneStep(1046.50, 240, 160, 1.0f),
            )
        )
        vibrate(20L)
    }

    fun playInvalidWord() {
        playNotesAsync(
            listOf(
                ToneStep(185.0, 110, 0, 0.7f),
                ToneStep(155.0, 150, 70, 0.65f),
            )
        )
        vibrate(25L)
    }

    fun playCoinReward() {
        playNotesAsync(
            listOf(
                ToneStep(987.77, 110, 0, 0.8f),
                ToneStep(1318.50, 220, 70, 0.9f),
            )
        )
    }

    fun playLevelComplete() {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50)
        playNotesAsync(
            notes.mapIndexed { idx, f -> ToneStep(f, 320, idx * 90, 1.0f) }
        )
        vibrate(45L)
    }

    fun playButtonClick() {
        playNotesAsync(listOf(ToneStep(440.0, 55, 0, 0.45f)))
    }

    private data class ToneStep(
        val freqHz: Double,
        val durationMs: Int,
        val delayMs: Int,
        val gain: Float,
    )

    private fun playNotesAsync(steps: List<ToneStep>) {
        if (!settings.sfxEnabled) return
        val masterVol = (settings.sfxVolume * 0.35f).coerceIn(0f, 1f)
        if (masterVol <= 0.01f) return

        scope.launch {
            sfxSemaphore.withPermit {
                var track: AudioTrack? = null
                try {
                    val sampleRate = 22050
                    val totalMs = steps.maxOf { it.delayMs + it.durationMs } + 20
                    val totalSamples = (sampleRate * totalMs) / 1000
                    val mixBuffer = DoubleArray(totalSamples)

                    for (step in steps) {
                        val startSample = (sampleRate * step.delayMs) / 1000
                        val count = (sampleRate * step.durationMs) / 1000
                        val attack = (sampleRate * 0.012).toInt().coerceAtLeast(1)
                        for (i in 0 until count) {
                            val pos = startSample + i
                            if (pos >= totalSamples) break
                            val env = if (i < attack) {
                                i.toDouble() / attack
                            } else {
                                exp(-4.5 * (i - attack).toDouble() / (count - attack).coerceAtLeast(1))
                            }
                            val t = i.toDouble() / sampleRate
                            val wave = sin(2.0 * PI * step.freqHz * t)
                            mixBuffer[pos] += wave * env * step.gain * masterVol
                        }
                    }

                    val pcm = ShortArray(totalSamples) { idx ->
                        val clamped = mixBuffer[idx].coerceIn(-1.0, 1.0)
                        (clamped * Short.MAX_VALUE).toInt().toShort()
                    }

                    val created = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    track = created
                    created.write(pcm, 0, pcm.size)
                    created.play()
                    kotlinx.coroutines.delay(totalMs.toLong() + 50L)
                } catch (_: Throwable) {
                    // Fail safely without crashing gameplay if device audio server resets
                } finally {
                    track?.let { t ->
                        runCatching { t.stop() }
                        runCatching { t.release() }
                    }
                }
            }
        }
    }
}
