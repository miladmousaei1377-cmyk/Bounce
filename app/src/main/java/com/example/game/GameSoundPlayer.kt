package com.example.game

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack

object GameSoundPlayer {
    private var isMuted = false

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun isMuted(): Boolean = isMuted

    fun playTone(frequency: Float, durationMs: Int, type: String = "sine") {
        if (isMuted) return
        Thread {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val sample = DoubleArray(numSamples)
                val generatedSnd = ByteArray(2 * numSamples)

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val angle = 2.0 * Math.PI * frequency * t
                    sample[i] = when (type) {
                        "sine" -> Math.sin(angle)
                        "square" -> if (Math.sin(angle) >= 0) 0.3 else -0.3
                        "triangle" -> {
                            val period = 1.0 / frequency
                            val x = (t % period) / period
                            if (x < 0.5) {
                                4.0 * x - 1.0
                            } else {
                                3.0 - 4.0 * x
                            } * 0.5
                        }
                        else -> Math.sin(angle)
                    }
                    // Apply ADSR envelope (simple fade out to avoid clicks)
                    val fadeOutStart = (numSamples * 0.7).toInt()
                    if (i > fadeOutStart) {
                        val factor = 1.0 - (i - fadeOutStart).toDouble() / (numSamples - fadeOutStart)
                        sample[i] *= factor
                    }
                }

                var idx = 0
                for (dVal in sample) {
                    val valInt = (dVal * 32767).toInt().coerceIn(-32768, 32767).toShort()
                    generatedSnd[idx++] = (valInt.toInt() and 0x00ff).toByte()
                    generatedSnd[idx++] = ((valInt.toInt() and 0xff00) ushr 8).toByte()
                }

                val audioTrack = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    generatedSnd.size,
                    AudioTrack.MODE_STATIC
                )
                audioTrack.write(generatedSnd, 0, generatedSnd.size)
                audioTrack.play()
                
                // Allow a small sleep to let it play, then release
                Thread.sleep(durationMs.toLong() + 20)
                audioTrack.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun playShoot() {
        if (isMuted) return
        Thread {
            try {
                val sampleRate = 22050
                val durationMs = 120
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val generatedSnd = ByteArray(2 * numSamples)
                
                for (i in 0 until numSamples) {
                    val progress = i.toDouble() / numSamples
                    val t = i.toDouble() / sampleRate
                    // Pitch sweep upwards (from 220Hz to 660Hz)
                    val freq = 220.0 + (660.0 - 220.0) * progress
                    val angle = 2.0 * Math.PI * freq * t
                    val sampleVal = Math.sin(angle) * 0.3 * (1.0 - progress) // fade out
                    val valInt = (sampleVal * 32767).toInt().coerceIn(-32768, 32767).toShort()
                    generatedSnd[2 * i] = (valInt.toInt() and 0x00ff).toByte()
                    generatedSnd[2 * i + 1] = ((valInt.toInt() and 0xff00) ushr 8).toByte()
                }
                
                val audioTrack = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    generatedSnd.size,
                    AudioTrack.MODE_STATIC
                )
                audioTrack.write(generatedSnd, 0, generatedSnd.size)
                audioTrack.play()
                Thread.sleep(durationMs.toLong() + 20)
                audioTrack.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun playBounce() {
        // High-pitched synth bounce
        playTone(523.25f, 100, "triangle") // C5 note, punchy
    }

    fun playBucket() {
        // Nice chime chord arpeggio
        Thread {
            try {
                playTone(523.25f, 80, "sine") // C5
                Thread.sleep(60)
                playTone(659.25f, 80, "sine") // E5
                Thread.sleep(60)
                playTone(783.99f, 150, "sine") // G5
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun playMiss() {
        // Low sound when ball falls off
        playTone(180f, 200, "square")
    }

    fun playWin() {
        // Glorious arpeggio fanfare!
        Thread {
            try {
                playTone(523.25f, 100, "sine")
                Thread.sleep(100)
                playTone(659.25f, 100, "sine")
                Thread.sleep(100)
                playTone(783.99f, 100, "sine")
                Thread.sleep(100)
                playTone(1046.50f, 350, "sine") // C6
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }
}
