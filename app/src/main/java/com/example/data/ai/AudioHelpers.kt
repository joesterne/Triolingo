package com.example.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

private const val TAG = "AudioHelpers"

class HebrewAudioPlayer(context: Context) {
    private var localTts: TextToSpeech? = null
    private var ttsReady = false

    init {
        localTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = localTts?.setLanguage(Locale("he", "IL"))
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    suspend fun playPcm24k(pcmBytes: ByteArray) = playPcm(pcmBytes, sampleRate = 24000)

    suspend fun playPcm16k(pcmBytes: ByteArray) = playPcm(pcmBytes, sampleRate = 16000)

    private suspend fun playPcm(pcmBytes: ByteArray, sampleRate: Int) = withContext(Dispatchers.IO) {
        if (pcmBytes.isEmpty()) return@withContext
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
            AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            maxOf(minBuf, pcmBytes.size),
            AudioTrack.MODE_STREAM,
            AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        try {
            track.play()
            var offset = 0
            while (offset < pcmBytes.size) {
                val written = track.write(pcmBytes, offset, pcmBytes.size - offset)
                if (written <= 0) break
                offset += written
            }
            val durationMs = (pcmBytes.size.toLong() * 1000L) / (sampleRate * 2L)
            kotlinx.coroutines.delay(durationMs.coerceIn(150L, 12_000L))
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack playback failed", e)
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    fun speakOfflineFallback(text: String) {
        if (ttsReady) {
            localTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ivrit_tts_${System.currentTimeMillis()}")
        } else {
            Log.w(TAG, "Local Hebrew TTS not ready on device.")
        }
    }

    fun release() {
        try {
            localTts?.stop()
            localTts?.shutdown()
        } catch (_: Exception) {
        }
        localTts = null
    }
}

class AudioRecorderHelper {
    private val isRecording = AtomicBoolean(false)
    private var audioRecord: AudioRecord? = null
    private val pcmStream = ByteArrayOutputStream()
    private var lastRecordedPcm: ByteArray = ByteArray(0)
    private var recordThread: Thread? = null

    private val _amplitudeFlow = MutableStateFlow(0f)
    val amplitudeFlow: StateFlow<Float> = _amplitudeFlow.asStateFlow()

    private val _recordingDurationMsFlow = MutableStateFlow(0L)
    val recordingDurationMsFlow: StateFlow<Long> = _recordingDurationMsFlow.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        if (isRecording.get()) return false
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            recorder.release()
            return false
        }

        synchronized(pcmStream) {
            pcmStream.reset()
        }
        _amplitudeFlow.value = 0f
        _recordingDurationMsFlow.value = 0L
        audioRecord = recorder
        isRecording.set(true)
        recorder.startRecording()
        val startTimeMs = System.currentTimeMillis()

        recordThread = Thread {
            val buffer = ByteArray(minBuf)
            while (isRecording.get()) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    synchronized(pcmStream) {
                        pcmStream.write(buffer, 0, read)
                    }
                    _amplitudeFlow.value = computeNormalizedAmplitude(buffer, read)
                    _recordingDurationMsFlow.value = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
                }
            }
            _amplitudeFlow.value = 0f
        }.apply { start() }

        return true
    }

    fun stopAndBuildWav(): ByteArray {
        isRecording.set(false)
        try {
            recordThread?.join(600)
        } catch (_: InterruptedException) {
        }
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        recordThread = null
        _amplitudeFlow.value = 0f

        val pcmData = synchronized(pcmStream) { pcmStream.toByteArray() }
        lastRecordedPcm = pcmData
        return encodeWavHeader(pcmData, sampleRate = 16000, channels = 1, bitsPerSample = 16)
    }

    fun getLastRecordedPcm(): ByteArray = lastRecordedPcm

    private fun computeNormalizedAmplitude(buffer: ByteArray, bytesRead: Int): Float {
        val sampleCount = bytesRead / 2
        if (sampleCount <= 0) return 0f
        var sumSquares = 0.0
        var i = 0
        while (i + 1 < bytesRead) {
            val low = buffer[i].toInt() and 0xFF
            val high = buffer[i + 1].toInt()
            val sample = (high shl 8) or low
            val normalized = sample / 32768.0
            sumSquares += normalized * normalized
            i += 2
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()
        return (rms * 3.5f).coerceIn(0f, 1f)
    }

    private fun encodeWavHeader(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return header + pcmData
    }
}
