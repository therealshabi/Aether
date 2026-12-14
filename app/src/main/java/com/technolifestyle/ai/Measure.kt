package com.technolifestyle.ai

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.technolifestyle.ai.bench.InferenceEngine
import com.technolifestyle.ai.bench.Where
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

data class Task(val name: String, val prompt: String)

data class RunResult(
	val engine: String,
	val task: String,
	val ttftMs: Long?,
	val totalMs: Long,
	val tokensPerSecond: Double?,
	val outTokens: Int,
	val error: String?,
	val thermal: Int,
)

suspend fun measure(context: Context, engine: InferenceEngine, task: Task): RunResult {
	val start = SystemClock.elapsedRealtime()
	var first = 0L
	var chars = 0
	var firstChars = 0
	val error = try {
		withTimeout(60_000.milliseconds) {
			engine.generate(task.prompt).collect { piece ->
				if (first == 0L) {
					first = SystemClock.elapsedRealtime()
					firstChars = piece.length
				}
				
				chars += piece.length
			}
		}
		null
	} catch (_: TimeoutCancellationException) {
		"timeout"
	} catch (e: CancellationException) {
		throw e // the harness was stopped: don't record it
	} catch (e: Exception) {
		e.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(160)
			?: e.javaClass.simpleName
	}
	
	val end = SystemClock.elapsedRealtime()
	val decodeSeconds = (end - first).coerceAtLeast(1) / 1000.0
	return RunResult(
		engine = engine.name, task = task.name,
		ttftMs = if (first > 0) first - start else null,
		totalMs = end - start,
		tokensPerSecond = if (first > 0) ((chars - firstChars) / 4.0) / decodeSeconds else null,
		outTokens = chars / 4,
		error = error,
		thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.getSystemService(
			PowerManager::class.java
		).currentThermalStatus else -1
	)
}

val TASKS = listOf(
	Task("short", "In one sentence, what does a ViewModel do in Android?"),
	Task("summary", """Summarise in three bullets: Software engineering is undergoing a significant transformation with the rapid advancement of Artificial Intelligence. Traditionally, software development involved writing code, debugging applications, designing architectures, and maintaining systems through largely manual processes. Today, AI is reshaping how engineers approach these responsibilities.
One of the most impactful developments is the emergence of AI-powered coding assistants and autonomous agents. These tools can generate code, identify potential bugs, write test cases, and assist with documentation. This allows developers to focus more on problem-solving, system design, and building scalable products rather than repetitive tasks.
However, the integration of AI into software engineering extends far beyond code generation. Modern applications increasingly leverage Large Language Models (LLMs), Retrieval-Augmented Generation (RAG), vector databases, and intelligent agents to deliver personalized and context-aware experiences. For instance, an AI-powered application can understand user queries, retrieve relevant information from internal knowledge bases, and generate meaningful responses in real time.
Mobile and backend engineering are also evolving. Android applications are becoming more intelligent through on-device AI capabilities, while backend systems are incorporating sophisticated AI pipelines to process data, manage workflows, and automate decisions. This creates new challenges involving latency, scalability, security, observability, and evaluation.
Despite these advancements, AI is not a replacement for sound engineering principles. Reliable software still requires clean architecture, robust testing, efficient data structures, thoughtful API design, and strong security practices. Engineers must also understand how to evaluate AI-generated outputs, manage hallucinations, and ensure consistent system behaviour.
The future belongs to engineers who can combine foundational programming expertise with an understanding of AI systems. The ability to design intelligent, scalable, and dependable products will become increasingly valuable.
Ultimately, AI will not eliminate the need for software engineers. Instead, it will redefine their role, shifting the focus from writing every line of code to designing better systems, solving complex problems, and delivering meaningful technological innovation."""),
	Task(
		"json", "Reply with only JSON with keys name, city, date: " +
				"'Shahbaz flies to Hyderabad on 31st March.'"
	),
)

data class EngineReport(val engine: String, val prepareMs: Long, val runs: List<RunResult>)

suspend fun runHarness(
	context: Context, engines: List<InferenceEngine>, runs: Int = 5,
	onProgress: (String) -> Unit,
): List<EngineReport> = engines.map { engine ->
	val prepareStart = SystemClock.elapsedRealtime()
	engine.prepare()
	val prepareMs = SystemClock.elapsedRealtime() - prepareStart
	try {
		val results = mutableListOf<RunResult>()
		var nextCloudAt = 0L
		suspend fun take(task: Task, label: () -> Unit): RunResult {
			nextCloudAt = waitForCloudSlot(engine, nextCloudAt, onProgress)
			label()
			val first = measure(context, engine, task)
			val quota = engine.where == Where.CLOUD &&
				first.error?.contains("quota", ignoreCase = true) == true
			if (!quota) return first
			onProgress("${engine.name} · quota hit, retrying in ${QUOTA_RETRY_MS / 1000}s")
			delay(QUOTA_RETRY_MS)
			nextCloudAt = waitForCloudSlot(engine, 0L, onProgress)
			label()
			return measure(context, engine, task)
		}
		for (task in TASKS) {
			take(task) { onProgress("${engine.name} · ${task.name} · warm-up") }
			repeat(runs) { i ->
				results += take(task) {
					onProgress("${engine.name} · ${task.name} · run ${i + 1} of $runs")
				}
			}
		}
		
		EngineReport(engine.name, prepareMs, results)
	} finally {
		engine.close()
	}
}

private const val CLOUD_GAP_MS = 4_500L
private const val QUOTA_RETRY_MS = 25_000L

private suspend fun waitForCloudSlot(
	engine: InferenceEngine,
	nextCloudAt: Long,
	onProgress: (String) -> Unit,
): Long {
	if (engine.where != Where.CLOUD) return nextCloudAt
	val wait = nextCloudAt - SystemClock.elapsedRealtime()
	if (wait > 0) {
		val seconds = (wait + 999) / 1000
		onProgress("${engine.name} · waiting ${seconds}s for the free-tier limit")
		delay(wait)
	}
	return SystemClock.elapsedRealtime() + CLOUD_GAP_MS
}

fun <T : Comparable<T>> List<T>.pct(p: Double): T? =
	if (isEmpty()) null else sorted()[((size - 1) * p).roundToInt()]

data class Row(
	val engine: String, val task: String,
	val ttftMedian: Long?, val ttftP90: Long?, val tpsMedian: Double?,
	val totalMedian: Long?, val errors: Int, val runs: Int,
)

fun EngineReport.rows(): List<Row> = runs.groupBy { it.task }.map { (task, rs) ->
	val ok = rs.filter { it.error == null }
	Row(
		engine, task,
		ttftMedian = ok.mapNotNull { it.ttftMs }.pct(0.5),
		ttftP90 = ok.mapNotNull { it.ttftMs }.pct(0.9),
		tpsMedian = ok.mapNotNull { it.tokensPerSecond }.pct(0.5),
		totalMedian = ok.map { it.totalMs }.pct(0.5),
		errors = rs.size - ok.size, runs = rs.size,
	)
}

fun List<EngineReport>.toCsv(): String =
	"engine,task,ttft_ms,total_ms,tokens_per_s,out_tokens,error,thermal\n" +
			flatMap { it.runs }.joinToString("\n") {
				"${it.engine},${it.task},${it.ttftMs ?: ""},${it.totalMs}," +
						"${it.tokensPerSecond?.let { s -> "%.1f".format(s) } ?: ""}," +
						"${it.outTokens},${csv(it.error)},${it.thermal}"
			}

private fun csv(value: String?): String {
	if (value.isNullOrEmpty()) return ""
	val escaped = value.replace("\"", "\"\"")
	return if (escaped.any { it == ',' || it == '"' || it == '\n' }) "\"$escaped\"" else escaped
}