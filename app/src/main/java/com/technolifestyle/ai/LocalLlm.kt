package com.technolifestyle.ai

import android.content.Context
import android.os.SystemClock
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class LocalLlm(private val context: Context) {
	val modelFile = File(context.getExternalFilesDir(null), "gemma.litertlm")
	
	private var engine: Engine? = null
	private var chat: Conversation? = null
	var backend = "none"
		private set
	
	/** Loads the model once: GPU first, then CPU. Returns the load time in ms. */
	suspend fun load(model: File): Long = withContext(Dispatchers.IO) {
		require(model.exists()) { "No model at ${model.path}" }
		val start = SystemClock.elapsedRealtime()
		for ((name, choice) in listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())) {
			val candidate = Engine(
				EngineConfig(
					modelPath = model.path,
					backend = choice,
					cacheDir = context.cacheDir.path
				)
			)
			
			try {
				candidate.initialize()
				engine = candidate
				backend = name
				break
			} catch (_: Exception) {
				runCatching { candidate.close() }
			}
		}
		
		checkNotNull(engine) { "The model didn't load on the GPU or the CPU" }
		newChat()
		SystemClock.elapsedRealtime() - start
	}
	
	/** Forgets the chat history. The model stays loaded. */
	fun newChat() {
		chat?.close()
		chat = checkNotNull(engine).createConversation(
			ConversationConfig(
				systemInstruction = Contents.of(
					"You are a helpful assistant for Android developers. Answer in at most five sentences."
				),
				samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7),
			)
		)
	}
	
	/** Streams the reply, piece by piece. */
	fun send(text: String): Flow<String> =
		checkNotNull(chat).sendMessageAsync(text)
			.map { it.toString() }
			.flowOn(Dispatchers.IO)
	
	fun close() {
		chat?.close()
		engine?.close()
	}
}

data class ReplyStats(val firstTokenMs: Long, val tokensPerSecond: Double)

suspend fun LocalLlm.sendMeasured(text: String, onPiece: (String) -> Unit): ReplyStats {
	val sent = SystemClock.elapsedRealtime()
	var first = 0L
	var chars = 0
	send(text).collect { piece ->
		if (first == 0L) first = SystemClock.elapsedRealtime()
		chars += piece.length
		onPiece(piece)
	}
	
	val decodeSeconds = (SystemClock.elapsedRealtime() - first).coerceAtLeast(1) / 1000.0
	return ReplyStats(firstTokenMs = first - sent, tokensPerSecond = (chars / 4.0) / decodeSeconds)
}