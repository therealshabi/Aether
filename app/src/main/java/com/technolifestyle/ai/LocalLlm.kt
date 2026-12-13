package com.technolifestyle.ai

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

val CHAT = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
val GREEDY = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1)

class LocalLlm(private val context: Context) {
	val modelFile = File(context.getExternalFilesDir(null), "gemma.litertlm")
	val models = context.getExternalFilesDir(null)!!
		.listFiles { f -> f.extension == "litertlm" }!!
		.sortedBy { it.length() }
	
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
	fun newChat(
		sampler: SamplerConfig = CHAT,
		systemInstructions: String = "You are a helpful assistant for Android developers. Answer in at most five sentences."
	) {
		chat?.close()
		chat = checkNotNull(engine).createConversation(
			ConversationConfig(
				systemInstruction = Contents.of(systemInstructions),
				samplerConfig = sampler,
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

data class Probe(val question: String, val mustContain: List<String>)

val PROBES = listOf(
	Probe("What is the capital of Australia? One word.", listOf("canberra")),
	Probe("What is 17 times 23? Only the number.", listOf("391")),
	Probe("How many days are in a leap year? Only the number.", listOf("366")),
	Probe("Translate 'thank you' into French.", listOf("merci")),
	Probe("Is Kotlin statically typed? Answer yes or no.", listOf("yes")),
	Probe("Reply with only this JSON: {\"ok\": true}", listOf("\"ok\"", "true")),
	Probe(
		"Which Android API runs deferrable background work that must survive a reboot? Two words or less.",
		listOf("workmanager")
	),
	Probe("Spell the word Android backwards, letters only.", listOf("diordna")),
	Probe("Write 4 March 2026 as an ISO date. Numbers and hyphens only.", listOf("2026-03-04")),
	Probe("What is the Hindi word for water? Answer in Devanagari, one word.", listOf("पानी")),
)

const val SPEED_PROMPT =
	"Explain in about 120 words how an Android app should handle a slow network."

data class Bench(
	val name: String,
	val fileMb: Long,
	val loadMs: Long,
	val ramMb: Int,
	val passed: Int,
	val total: Int,
	val tokensPerSecond: Double,
	val backend: String,
)

fun pssMb(): Int = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024

suspend fun bench(
	context: Context,
	file: File,
	onProbe: (done: Int, total: Int) -> Unit = { _, _ -> },
	onSpeed: () -> Unit = {},
): Bench {
	val llm = LocalLlm(context)
	val before = pssMb()
	val loadMs = llm.load(file)
	val ramMb = pssMb() - before
	try {
		var passed = 0
		PROBES.forEachIndexed { index, probe ->
			onProbe(index + 1, PROBES.size)
			llm.newChat(GREEDY, "Answer briefly and exactly as asked.")
			val answer = StringBuilder()
			llm.sendMeasured(probe.question) { answer.append(it) }
			if (probe.mustContain.all { answer.contains(it, ignoreCase = true) }) passed++
		}
		
		onSpeed()
		val speeds = List(3) {
			llm.newChat(GREEDY, "Answer briefly and exactly as asked.")
			llm.sendMeasured(SPEED_PROMPT) {}.tokensPerSecond
		}.sorted()
		
		return Bench(
			file.name, file.length() / 1_000_000, loadMs, ramMb,
			passed, PROBES.size, speeds[1], llm.backend
		)
	} finally {
		llm.close()
	}
}

data class ModelSpec(val url: String, val sha256: String, val sizeBytes: Long, val fileName: String)

val MODEL = ModelSpec(
	url = "https://huggingface.co/MiCkSoftware/Gemma3-1B-IT-LiteRT/resolve/main/gemma3-1b-it-int4.litertlm",
	sha256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be",
	sizeBytes = 584417280L,   // yours, from ls -l
	fileName = "gemma3-1b-it-int4.litertlm",
)

fun modelFile(context: Context) = File(context.noBackupFilesDir, MODEL.fileName)
