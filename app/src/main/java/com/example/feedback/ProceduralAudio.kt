package com.example.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset procedural PCM audio synthesizer for Apex Sling.
 * Ducks gracefully with Spotify / YouTube Music via AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK.
 * All synthesis and playback run off the UI thread; call [release] in DisposableEffect onDispose.
 */
class ProceduralAudio(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "apex-audio-synth").apply { isDaemon = true }
    }

    @Volatile var isEnabled: Boolean = true
        private set
    @Volatile private var isReleased: Boolean = false
    @Volatile private var isPaused: Boolean = false
    @Volatile private var liveTensionRatio: Float = 0f
    @Volatile private var liveSpeedMps: Float = 0f
    @Volatile private var isTetherActive: Boolean = false

    private var focusRequest: AudioFocusRequest? = null
    private var continuousTrack: AudioTrack? = null
    @Volatile private var continuousRunning: Boolean = false

    // Pre-synthesized crisp one-shot PCM buffers (zero GC at runtime)
    private val latchPcm: ShortArray = synthLatchClick()
    private val bounceRubberPcm: ShortArray = synthBounce(freqStart = 180f, freqEnd = 360f, durMs = 95)
    private val bounceSteelPcm: ShortArray = synthBounce(freqStart = 580f, freqEnd = 420f, durMs = 80)
    private val bounceCushionPcm: ShortArray = synthBounce(freqStart = 140f, freqEnd = 85f, durMs = 75)
    private val snapPcm: ShortArray = synthSnapCrack()
    private val pbChimePcm: ShortArray = synthChord(floatArrayOf(523.25f, 659.25f, 783.99f), durMs = 260)

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun requestTransientDuckFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
                .also { focusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private fun abandonDuckFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }

    fun startLoop() {
        if (isReleased || continuousRunning || !isEnabled) return
        continuousRunning = true
        isPaused = false
        executor.execute {
            runContinuousBed()
        }
    }

    fun updateContinuousState(tensionRatio: Float, speedMps: Float, tetherAttached: Boolean) {
        liveTensionRatio = tensionRatio.coerceIn(0f, 1.4f)
        liveSpeedMps = speedMps.coerceIn(0f, 80f)
        isTetherActive = tetherAttached
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        if (!enabled) {
            stopContinuousBed()
            abandonDuckFocus()
        } else if (!isPaused && !isReleased) {
            startLoop()
        }
    }

    fun onPause() {
        isPaused = true
        liveTensionRatio = 0f
        liveSpeedMps = 0f
        isTetherActive = false
        stopContinuousBed()
        abandonDuckFocus()
    }

    fun onResume() {
        isPaused = false
        if (isEnabled && !isReleased) {
            startLoop()
        }
    }

    fun playLatch() {
        if (!canPlay()) return
        playOneShot(latchPcm)
    }

    fun playApexChime(combo: Int) {
        if (!canPlay()) return
        val semitones = (combo - 1).coerceIn(0, 7)
        val base = 523.25 * Math.pow(2.0, semitones / 12.0)
        executor.execute {
            if (!canPlay()) return@execute
            val pcm = synthTone(freqStart = base.toFloat(), freqEnd = (base * 1.25).toFloat(), durMs = 150, amp = 0.28f)
            writeStaticTrack(pcm)
        }
    }

    fun playBounce(restitution: Float) {
        if (!canPlay()) return
        val buf = when {
            restitution >= 0.85f -> bounceRubberPcm
            restitution >= 0.5f -> bounceSteelPcm
            else -> bounceCushionPcm
        }
        playOneShot(buf)
    }

    fun playSnap() {
        if (!canPlay()) return
        playOneShot(snapPcm)
    }

    fun playPersonalBestChime() {
        if (!canPlay()) return
        playOneShot(pbChimePcm)
    }

    fun release() {
        isReleased = true
        continuousRunning = false
        stopContinuousBed()
        abandonDuckFocus()
        executor.shutdownNow()
    }

    private fun canPlay(): Boolean = isEnabled && !isPaused && !isReleased

    private fun playOneShot(pcm: ShortArray) {
        requestTransientDuckFocus()
        executor.execute {
            if (!canPlay()) return@execute
            writeStaticTrack(pcm)
        }
    }

    private fun writeStaticTrack(pcm: ShortArray) {
        val byteLen = pcm.size * 2
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteLen)
                .build()
        }.getOrNull() ?: return

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val waitMs = (pcm.size * 1000L / SAMPLE_RATE) + 25L
            Thread.sleep(waitMs)
        } catch (_: Throwable) {
            // Interrupted during teardown or transient audio conflict
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun stopContinuousBed() {
        continuousRunning = false
        val t = continuousTrack
        continuousTrack = null
        if (t != null) {
            runCatching {
                t.pause()
                t.flush()
                t.release()
            }
        }
    }

    private fun runContinuousBed() {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(1024)
        val chunkSamples = 512
        val buf = ShortArray(chunkSamples)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(minBuf, chunkSamples * 4))
                .build()
        }.getOrNull() ?: run {
            continuousRunning = false
            return
        }

        continuousTrack = track
        val noiseRng = Random(1337)
        var creakPhase = 0.0
        var lpWind = 0f

        try {
            track.play()
            while (continuousRunning && !isReleased && !isPaused && isEnabled) {
                val tension = liveTensionRatio
                val speed = liveSpeedMps
                // Quadratic wind whoosh scaled by v^2 (matches quadratic air drag!)
                val speedNorm = (speed / 48f).coerceIn(0f, 1f)
                val windGain = speedNorm * speedNorm * 0.14f
                // Subtle tension-pitch-mapped creak rises sharply above 35% tension
                val creakGain = if (isTetherActive && tension > 0.25f) {
                    ((tension - 0.25f) / 0.85f).coerceIn(0f, 1f) * 0.11f
                } else {
                    0f
                }
                val creakFreq = 155.0 + (tension.coerceIn(0f, 1.2f) * 390.0)
                val phaseStep = (2.0 * PI * creakFreq) / SAMPLE_RATE

                for (i in 0 until chunkSamples) {
                    val rawNoise = noiseRng.nextFloat() * 2f - 1f
                    lpWind += (rawNoise - lpWind) * 0.12f
                    var sample = lpWind * windGain
                    if (creakGain > 0.001f) {
                        val harmonic = sin(creakPhase) * 0.75 + sin(creakPhase * 2.02) * 0.25
                        sample += (harmonic.toFloat() * creakGain)
                        creakPhase += phaseStep
                        if (creakPhase > TWO_PI) creakPhase -= TWO_PI
                    }
                    buf[i] = (sample.coerceIn(-0.9f, 0.9f) * Short.MAX_VALUE).toInt().toShort()
                }
                val written = track.write(buf, 0, chunkSamples)
                if (written < 0) break
            }
        } catch (_: Throwable) {
            // Gracefully end loop on shutdown
        } finally {
            continuousRunning = false
            runCatching {
                track.stop()
                track.release()
            }
            if (continuousTrack === track) continuousTrack = null
        }
    }

    private fun synthLatchClick(): ShortArray {
        val len = SAMPLE_RATE * 55 / 1000
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / len
            val freq = 340f + (1f - t) * 520f
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val env = exp(-t * 9.5f)
            val s = sin(phase).toFloat() * env * 0.34f
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthBounce(freqStart: Float, freqEnd: Float, durMs: Int): ShortArray {
        return synthTone(freqStart, freqEnd, durMs, amp = 0.26f)
    }

    private fun synthTone(freqStart: Float, freqEnd: Float, durMs: Int, amp: Float): ShortArray {
        val len = (SAMPLE_RATE * durMs / 1000).coerceAtLeast(1)
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / len
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val env = exp(-t * 5.2f)
            val s = sin(phase).toFloat() * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthSnapCrack(): ShortArray {
        val len = SAMPLE_RATE * 190 / 1000
        val out = ShortArray(len)
        val rng = Random(99)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / len
            val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 14f) * 0.45f
            val freq = 620f * (1f - t * 0.78f)
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val whip = sin(phase).toFloat() * exp(-t * 6.0f) * 0.28f
            out[i] = ((noise + whip).coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthChord(freqs: FloatArray, durMs: Int): ShortArray {
        val len = (SAMPLE_RATE * durMs / 1000).coerceAtLeast(1)
        val out = ShortArray(len)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until len) {
            val t = i.toFloat() / len
            val env = exp(-t * 4.2f)
            var sum = 0.0
            for (fIdx in freqs.indices) {
                phases[fIdx] += (2.0 * PI * freqs[fIdx]) / SAMPLE_RATE
                sum += sin(phases[fIdx])
            }
            val s = (sum / freqs.size).toFloat() * env * 0.34f
            out[i] = (s.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    companion object {
        private const val SAMPLE_RATE = 22_050
        private const val TWO_PI = PI * 2.0
    }
}
