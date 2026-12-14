package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    RIFLE_SHOT,
    SHOTGUN_SHOT,
    SNIPER_SHOT,
    HITMARKER,
    HEADSHOT,
    RELOAD,
    GLOO_WALL,
    EXPLOSION,
    SKILL,
    ZONE_WARN,
    BOOYAH,
}

class GameSoundEngine {
    @Volatile
    var enabled: Boolean = true

    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050
    private val cache = mutableMapOf<SoundEffect, ShortArray>()

    init {
        executor.execute {
            cache[SoundEffect.RIFLE_SHOT] = synthGunshot(durationMs = 95, baseFreq = 190f, decay = 28f)
            cache[SoundEffect.SHOTGUN_SHOT] = synthGunshot(durationMs = 175, baseFreq = 115f, decay = 15f)
            cache[SoundEffect.SNIPER_SHOT] = synthGunshot(durationMs = 220, baseFreq = 140f, decay = 11f)
            cache[SoundEffect.HITMARKER] = synthTone(durationMs = 55, freqStart = 1200f, freqEnd = 900f, amp = 0.45f)
            cache[SoundEffect.HEADSHOT] = synthTone(durationMs = 110, freqStart = 1550f, freqEnd = 2100f, amp = 0.6f)
            cache[SoundEffect.RELOAD] = synthTone(durationMs = 90, freqStart = 420f, freqEnd = 680f, amp = 0.35f)
            cache[SoundEffect.GLOO_WALL] = synthTone(durationMs = 140, freqStart = 320f, freqEnd = 840f, amp = 0.5f)
            cache[SoundEffect.EXPLOSION] = synthGunshot(durationMs = 340, baseFreq = 75f, decay = 7f)
            cache[SoundEffect.SKILL] = synthTone(durationMs = 190, freqStart = 520f, freqEnd = 1040f, amp = 0.5f)
            cache[SoundEffect.ZONE_WARN] = synthTone(durationMs = 160, freqStart = 760f, freqEnd = 620f, amp = 0.38f)
            cache[SoundEffect.BOOYAH] = synthChord(durationMs = 450)
        }
    }

    fun play(effect: SoundEffect) {
        if (!enabled) return
        executor.execute {
            val samples = cache[effect] ?: return@execute
            try {
                val track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L / sampleRate) + 25L)
                track.release()
            } catch (_: Throwable) {
                // Ignore audio hardware issues on headless/emulator audio backends
            }
        }
    }

    private fun synthGunshot(durationMs: Int, baseFreq: Float, decay: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(durationMs)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-decay * t)
            val punch = sin(2.0 * PI * baseFreq * (1f - t * 2f).coerceAtLeast(0.3f) * t).toFloat()
            val noise = (rng.nextFloat() * 2f - 1f) * 0.7f
            val v = ((punch * 0.65f + noise * 0.55f) * env * 0.7f).coerceIn(-1f, 1f)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthTone(durationMs: Int, freqStart: Float, freqEnd: Float, amp: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val t = i.toFloat() / sampleRate
            val freq = freqStart + (freqEnd - freqStart) * p
            val env = (1f - p) * (1f - p)
            val v = (sin(2.0 * PI * freq * t).toFloat() * env * amp).coerceIn(-1f, 1f)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthChord(durationMs: Int): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val freqs = listOf(523.25f, 659.25f, 783.99f, 1046.50f)
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val t = i.toFloat() / sampleRate
            val env = exp(-4.5f * t)
            var sum = 0f
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t).toFloat()
            }
            val v = ((sum / freqs.size) * env * 0.65f * (1f - p * 0.3f)).coerceIn(-1f, 1f)
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
