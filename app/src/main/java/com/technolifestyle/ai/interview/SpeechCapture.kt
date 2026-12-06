package com.technolifestyle.ai.interview

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Records microphone audio as 16 kHz mono PCM and wraps it in a WAV so Gemini can read it.
 */
internal class SpeechCapture {
	private var recorder: AudioRecord? = null
	private var reader: Thread? = null
	@Volatile private var running = false
	private val pcm = java.io.ByteArrayOutputStream()

	fun start() {
		release()
		val sampleRate = 16_000
		val min = AudioRecord.getMinBufferSize(
			sampleRate,
			AudioFormat.CHANNEL_IN_MONO,
			AudioFormat.ENCODING_PCM_16BIT
		)
		if (min <= 0) error("The microphone is unavailable.")
		val record = AudioRecord.Builder()
			.setAudioSource(MediaRecorder.AudioSource.MIC)
			.setAudioFormat(
				AudioFormat.Builder()
					.setEncoding(AudioFormat.ENCODING_PCM_16BIT)
					.setSampleRate(sampleRate)
					.setChannelMask(AudioFormat.CHANNEL_IN_MONO)
					.build()
			)
			.setBufferSizeInBytes(min * 2)
			.build()
		if (record.state != AudioRecord.STATE_INITIALIZED) {
			record.release()
			error("The microphone is unavailable.")
		}
		pcm.reset()
		recorder = record
		running = true
		record.startRecording()
		reader = Thread {
			val buffer = ByteArray(min)
			while (running) {
				val read = record.read(buffer, 0, buffer.size)
				if (read > 0) pcm.write(buffer, 0, read)
			}
		}.apply { start() }
	}

	/** WAV bytes, or null when nothing was recording. */
	fun stop(): ByteArray? {
		val record = recorder ?: return null
		running = false
		try {
			record.stop()
		} catch (_: IllegalStateException) {
		}
		reader?.join(1_000)
		reader = null
		record.release()
		recorder = null
		return wav(pcm.toByteArray(), 16_000)
	}

	fun release() {
		val record = recorder ?: return
		running = false
		try {
			record.stop()
		} catch (_: IllegalStateException) {
		}
		reader?.join(500)
		reader = null
		record.release()
		recorder = null
	}
}

private fun wav(pcm: ByteArray, sampleRate: Int): ByteArray {
	val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
	header.put("RIFF".toByteArray(Charsets.US_ASCII))
	header.putInt(36 + pcm.size)
	header.put("WAVE".toByteArray(Charsets.US_ASCII))
	header.put("fmt ".toByteArray(Charsets.US_ASCII))
	header.putInt(16)
	header.putShort(1)
	header.putShort(1)
	header.putInt(sampleRate)
	header.putInt(sampleRate * 2)
	header.putShort(2)
	header.putShort(16)
	header.put("data".toByteArray(Charsets.US_ASCII))
	header.putInt(pcm.size)
	return header.array() + pcm
}
