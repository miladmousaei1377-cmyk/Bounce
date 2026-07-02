package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.File
import java.io.FileOutputStream

object GameSoundPlayer {
    private var soundPool: SoundPool? = null
    private var isMuted = false

    private var soundShootId = -1
    private var soundBounceId = -1
    private var soundBucketId = -1
    private var soundMissId = -1
    private var soundWinId = -1

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun isMuted(): Boolean = isMuted

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun initialize(context: Context) {
        if (soundPool != null) return

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attributes)
            .build()

        try {
            val cacheDir = context.cacheDir
            
            val fileShoot = File(cacheDir, "shoot.wav")
            if (!fileShoot.exists()) {
                generateShootWav(fileShoot)
            }
            soundShootId = soundPool?.load(fileShoot.absolutePath, 1) ?: -1

            val fileBounce = File(cacheDir, "bounce.wav")
            if (!fileBounce.exists()) {
                generateBounceWav(fileBounce)
            }
            soundBounceId = soundPool?.load(fileBounce.absolutePath, 1) ?: -1

            val fileBucket = File(cacheDir, "bucket.wav")
            if (!fileBucket.exists()) {
                generateBucketWav(fileBucket)
            }
            soundBucketId = soundPool?.load(fileBucket.absolutePath, 1) ?: -1

            val fileMiss = File(cacheDir, "miss.wav")
            if (!fileMiss.exists()) {
                generateMissWav(fileMiss)
            }
            soundMissId = soundPool?.load(fileMiss.absolutePath, 1) ?: -1

            val fileWin = File(cacheDir, "win.wav")
            if (!fileWin.exists()) {
                generateWinWav(fileWin)
            }
            soundWinId = soundPool?.load(fileWin.absolutePath, 1) ?: -1

            Log.d("GameSoundPlayer", "Sounds initialized successfully: shoot=$soundShootId, bounce=$soundBounceId, bucket=$soundBucketId, miss=$soundMissId, win=$soundWinId")
        } catch (e: Exception) {
            Log.e("GameSoundPlayer", "Failed to generate or load sounds", e)
        }
    }

    private fun play(soundId: Int) {
        if (isMuted || soundId == -1) return
        soundPool?.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f)
    }

    fun playShoot() {
        play(soundShootId)
    }

    fun playBounce() {
        play(soundBounceId)
    }

    fun playBucket() {
        play(soundBucketId)
    }

    fun playMiss() {
        play(soundMissId)
    }

    fun playWin() {
        play(soundWinId)
    }

    fun playTone(freq: Float, durationMs: Int, type: String = "sine") {
        // Use the preloaded shoot or bounce sound to avoid dynamic generation latency/leaks
        if (freq < 300f) {
            play(soundBounceId)
        } else {
            play(soundShootId)
        }
    }

    // Helper to generate a WAV header and write PCM audio
    private fun generateWav(file: File, sampleRate: Int, durationMs: Int, generator: (Double, Int) -> Double) {
        val channels: Short = 1
        val bitDepth: Short = 16
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val totalAudioLen = numSamples * 2

        FileOutputStream(file).use { out ->
            // Write WAV header
            val totalDataLen = totalAudioLen + 36
            val byteRate = sampleRate * channels * bitDepth / 8

            val header = ByteArray(44)
            header[0] = 'R'.toByte() // RIFF
            header[1] = 'I'.toByte()
            header[2] = 'F'.toByte()
            header[3] = 'F'.toByte()
            header[4] = (totalDataLen and 0xff).toByte()
            header[5] = ((totalDataLen shr 8) and 0xff).toByte()
            header[6] = ((totalDataLen shr 16) and 0xff).toByte()
            header[7] = ((totalDataLen shr 24) and 0xff).toByte()
            header[8] = 'W'.toByte() // WAVE
            header[9] = 'A'.toByte()
            header[10] = 'V'.toByte()
            header[11] = 'E'.toByte()
            header[12] = 'f'.toByte() // 'fmt ' chunk
            header[13] = 'm'.toByte()
            header[14] = 't'.toByte()
            header[15] = ' '.toByte()
            header[16] = 16 // size of fmt chunk
            header[17] = 0
            header[18] = 0
            header[19] = 0
            header[20] = 1 // format PCM = 1
            header[21] = 0
            header[22] = channels.toByte()
            header[23] = 0
            header[24] = (sampleRate and 0xff).toByte()
            header[25] = ((sampleRate shr 8) and 0xff).toByte()
            header[26] = ((sampleRate shr 16) and 0xff).toByte()
            header[27] = ((sampleRate shr 24) and 0xff).toByte()
            header[28] = (byteRate and 0xff).toByte()
            header[29] = ((byteRate shr 8) and 0xff).toByte()
            header[30] = ((byteRate shr 16) and 0xff).toByte()
            header[31] = ((byteRate shr 24) and 0xff).toByte()
            header[32] = (channels * bitDepth / 8).toByte()
            header[33] = 0
            header[34] = bitDepth.toByte()
            header[35] = 0
            header[36] = 'd'.toByte() // 'data' chunk
            header[37] = 'a'.toByte()
            header[38] = 't'.toByte()
            header[39] = 'a'.toByte()
            header[40] = (totalAudioLen and 0xff).toByte()
            header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
            header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
            header[43] = ((totalAudioLen shr 24) and 0xff).toByte()
            
            out.write(header, 0, 44)

            // Write PCM data
            val buffer = ByteArray(1024)
            var bufIdx = 0

            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val sampleVal = generator(t, i)
                val valInt = (sampleVal * 32767).toInt().coerceIn(-32768, 32767).toShort()
                
                buffer[bufIdx++] = (valInt.toInt() and 0x00ff).toByte()
                buffer[bufIdx++] = ((valInt.toInt() and 0xff00) ushr 8).toByte()

                if (bufIdx >= buffer.size) {
                    out.write(buffer, 0, bufIdx)
                    bufIdx = 0
                }
            }
            if (bufIdx > 0) {
                out.write(buffer, 0, bufIdx)
            }
        }
    }

    private fun generateShootWav(file: File) {
        val sampleRate = 22050
        val durationMs = 120
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        
        generateWav(file, sampleRate, durationMs) { t, i ->
            val progress = i.toDouble() / numSamples
            val freq = 220.0 + (660.0 - 220.0) * progress
            val angle = 2.0 * Math.PI * freq * t
            Math.sin(angle) * 0.3 * (1.0 - progress)
        }
    }

    private fun generateBounceWav(file: File) {
        val sampleRate = 22050
        val durationMs = 100
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val freq = 523.25 // C5

        generateWav(file, sampleRate, durationMs) { t, i ->
            val angle = 2.0 * Math.PI * freq * t
            val progress = i.toDouble() / numSamples
            // Triangle wave
            val period = 1.0 / freq
            val x = (t % period) / period
            val waveVal = if (x < 0.5) {
                4.0 * x - 1.0
            } else {
                3.0 - 4.0 * x
            } * 0.5
            
            // ADSR envelope (fade out)
            val envelope = if (progress > 0.7) 1.0 - (progress - 0.7) / 0.3 else 1.0
            waveVal * 0.35 * envelope
        }
    }

    private fun generateBucketWav(file: File) {
        val sampleRate = 22050
        val durationMs = 300
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()

        generateWav(file, sampleRate, durationMs) { t, i ->
            val progress = i.toDouble() / numSamples
            val freq = when {
                progress < 0.33 -> 523.25 // C5
                progress < 0.66 -> 659.25 // E5
                else -> 783.99 // G5
            }
            val noteProgress = (progress * 3) % 1.0
            val noteEnvelope = 1.0 - noteProgress * 0.6
            val angle = 2.0 * Math.PI * freq * t
            Math.sin(angle) * 0.3 * noteEnvelope
        }
    }

    private fun generateMissWav(file: File) {
        val sampleRate = 22050
        val durationMs = 200
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val freq = 180.0

        generateWav(file, sampleRate, durationMs) { t, i ->
            val progress = i.toDouble() / numSamples
            val angle = 2.0 * Math.PI * freq * t
            val waveVal = if (Math.sin(angle) >= 0) 0.3 else -0.3
            val envelope = 1.0 - progress
            waveVal * envelope
        }
    }

    private fun generateWinWav(file: File) {
        val sampleRate = 22050
        val durationMs = 650
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()

        generateWav(file, sampleRate, durationMs) { t, i ->
            val progress = i.toDouble() / numSamples
            val freq = when {
                progress < 0.2 -> 523.25
                progress < 0.4 -> 659.25
                progress < 0.6 -> 783.99
                else -> 1046.50
            }
            val noteProgress = if (progress >= 0.6) (progress - 0.6) / 0.4 else (progress % 0.2) / 0.2
            val noteEnvelope = if (progress >= 0.6) 1.0 - noteProgress * 0.3 else 1.0 - noteProgress * 0.5
            val angle = 2.0 * Math.PI * freq * t
            Math.sin(angle) * 0.35 * noteEnvelope
        }
    }
}
