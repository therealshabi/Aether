package com.technolifestyle.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.*
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.delay
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

sealed interface AiError {
	val message: String
	val retry: Boolean
}

data class Temporary(override val message: String) : AiError {
	override val retry = true
}

data class Permanent(override val message: String) : AiError {
	override val retry = false
}

fun Throwable.toAiError(): AiError = when {
	this is IOException || cause is IOException ->
		Temporary("No internet. Connect and tap Retry.")
	
	this is QuotaExceededException -> Temporary("Too many people are using this right now. Trying again…")
	this is ServerException -> when {
		isMissingModel() -> Permanent("That model name isn't available.")
		isTooLarge() -> Permanent("That article is too long for one cloud request.")
		else -> Temporary("The AI is busy. Trying again…")
	}
	this is RequestTimeoutException -> Temporary("This is taking too long. Check your internet.")
	this is PromptBlockedException -> Permanent("That request was blocked. Try different words.")
	this is ResponseStoppedException -> Permanent("The AI stopped before finishing. Try again.")
	this is InvalidAPIKeyException || this is ServiceDisabledException ->
		Permanent("The app isn't set up correctly. Please update it.")
	
	else -> Temporary("Something went wrong. Tap Retry.")
}

private fun Throwable.isMissingModel(): Boolean {
	val text = message.orEmpty()
	return text.contains("not found", ignoreCase = true) ||
		text.contains("not supported", ignoreCase = true) ||
		text.contains("invalid model", ignoreCase = true)
}

private fun Throwable.isTooLarge(): Boolean {
	val text = message.orEmpty()
	return text.contains("payload size", ignoreCase = true) ||
		text.contains("request too large", ignoreCase = true) ||
		text.contains("too many tokens", ignoreCase = true) ||
		(text.contains("token", ignoreCase = true) && text.contains("exceed", ignoreCase = true))
}

suspend fun <T> withRetry(times: Int = 3, block: suspend () -> T): T {
	var wait = 1_000L
	repeat(times - 1) {
		try {
			return block()
		} catch (e: Throwable) {
			if (e is CancellationException || !e.toAiError().retry) throw e
			delay((wait + Random.nextLong(250)).milliseconds)
			wait *= 2
		}
	}
	
	return block()
}

/** Retries a stream only while it has produced no text. */
suspend fun streamRetry(hasText: () -> Boolean, block: suspend () -> Unit) {
	var wait = 1_000L
	repeat(2) {
		try {
			block()
			return
		} catch (e: Throwable) {
			if (e is CancellationException || hasText() || !e.toAiError().retry) throw e
			delay((wait + Random.nextLong(250)).milliseconds)
			wait *= 2
		}
	}
	block()
}

private const val offline = "No internet. Connect and tap Retry."

private var appContext: Context? = null

fun rememberAppContext(context: Context) {
	appContext = context.applicationContext
}

fun safeModel(
	name: String,
	systemInstruction: Content? = null,
	generationConfig: GenerationConfig? = null,
): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
	modelName = name,
	systemInstruction = systemInstruction,
	generationConfig = generationConfig,
	requestOptions = RequestOptions(timeoutInMillis = 30_000),
)

fun offlineMessage(): String? {
	val context = appContext ?: return null
	val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
	val network = manager.activeNetwork ?: return offline
	val caps = manager.getNetworkCapabilities(network) ?: return offline
	val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
	return if (online) null else offline
}