package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural 8-bit chiptune sound effects engine.
 * Synthesizes retro square/triangle/noise PCM buffers once at startup.
 */
class RetroAudio {

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private var flapPcm: ShortArray = synthesizeFlap()
    private var scorePcm: ShortArray = synthesizeScore()
    private var hitPcm: ShortArray = synthesizeHit()
    private var fallPcm: ShortArray = synthesizeFall()
    private var newBestPcm: ShortArray = synthesizeNewBest()
    private var clickPcm: ShortArray = synthesizeClick()

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    private var released: Boolean = false

    fun playFlap() = play(flapPcm, volume = 0.28f)
    fun playScore() = play(scorePcm, volume = 0.30f)
    fun playHit() = play(hitPcm, volume = 0.38f)
    fun playFall() = play(fallPcm, volume = 0.24f)
    fun playNewBest() = play(newBestPcm, volume = 0.32f)
    fun playClick() = play(clickPcm, volume = 0.20f)

    private fun play(pcm: ShortArray, volume: Float) {
        if (isMuted || released) return
        executor.execute {
            if (isMuted || released) return@execute
            try {
                val byteCount = pcm.size * 2
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteCount)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(volume)
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate + 60L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/muted environments
            }
        }
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }

    private fun synthesizeFlap(): ShortArray {
        val duration = 0.11f
        val count = (sampleRate * duration).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 260.0 + 480.0 * (1.0 - (1.0 - t) * (1.0 - t))
            phase += freq / sampleRate
            val tri = triangle(phase)
            val env = (1f - t) * exp(-t * 2.2f)
            data[i] = (tri * env * Short.MAX_VALUE * 0.8f).toInt().toShort()
        }
        return data
    }

    private fun synthesizeScore(): ShortArray {
        val note1Len = (sampleRate * 0.065f).toInt()
        val note2Len = (sampleRate * 0.16f).toInt()
        val data = ShortArray(note1Len + note2Len)
        var phase = 0.0
        for (i in data.indices) {
            val isFirst = i < note1Len
            val freq = if (isFirst) 987.77 else 1318.51 // B5 -> E6
            val localT = if (isFirst) i.toFloat() / note1Len else (i - note1Len).toFloat() / note2Len
            phase += freq / sampleRate
            val wave = if (square(phase) > 0) 0.7f else -0.7f
            val env = if (isFirst) (1f - localT * 0.25f) else exp(-localT * 4.5f)
            data[i] = (wave * env * Short.MAX_VALUE * 0.6f).toInt().toShort()
        }
        return data
    }

    private fun synthesizeHit(): ShortArray {
        val duration = 0.19f
        val count = (sampleRate * duration).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 155.0 * (1.0 - t * 0.72)
            phase += freq / sampleRate
            val noise = (rng.nextFloat() * 2f - 1f) * 0.55f
            val thud = square(phase) * 0.65f
            val env = exp(-t * 8.5f)
            data[i] = ((noise + thud) * env * Short.MAX_VALUE * 0.7f).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return data
    }

    private fun synthesizeFall(): ShortArray {
        val duration = 0.22f
        val count = (sampleRate * duration).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 520.0 * (1.0 - t * 0.75)
            phase += freq / sampleRate
            val wave = triangle(phase)
            val env = (1f - t) * 0.85f
            data[i] = (wave * env * Short.MAX_VALUE * 0.65f).toInt().toShort()
        }
        return data
    }

    private fun synthesizeNewBest(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6
        val perNote = (sampleRate * 0.08f).toInt()
        val lastNote = (sampleRate * 0.22f).toInt()
        val total = perNote * 3 + lastNote
        val data = ShortArray(total)
        var phase = 0.0
        var idx = 0
        for (n in notes.indices) {
            val len = if (n == notes.lastIndex) lastNote else perNote
            val freq = notes[n]
            for (j in 0 until len) {
                val localT = j.toFloat() / len
                phase += freq / sampleRate
                val wave = square(phase) * 0.55f + triangle(phase) * 0.45f
                val env = if (n == notes.lastIndex) exp(-localT * 3.8f) else (1f - localT * 0.2f)
                data[idx++] = (wave * env * Short.MAX_VALUE * 0.65f).toInt().toShort()
            }
        }
        return data
    }

    private fun synthesizeClick(): ShortArray {
        val count = (sampleRate * 0.035f).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            phase += 820.0 / sampleRate
            val wave = square(phase)
            val env = (1f - t)
            data[i] = (wave * env * Short.MAX_VALUE * 0.45f).toInt().toShort()
        }
        return data
    }

    private fun square(phase: Double): Float = if ((phase % 1.0) < 0.5) 1f else -1f

    private fun triangle(phase: Double): Float {
        val p = phase % 1.0
        return (if (p < 0.5) 4.0 * p - 1.0 else 3.0 - 4.0 * p).toFloat()
    }
}
