package com.technolifestyle.ai

import com.google.mlkit.genai.common.GenAiException
import kotlinx.coroutines.flow.flow

sealed interface Route {
	data object OnDevice : Route
	data class Cloud(val why: String) : Route
	data class Blocked(val why: String) : Route
}

fun estimateTokens(text: String) = text.length / 4

fun chooseRoute(text: String, nanoReady: Boolean, cloudAllowed: Boolean): Route {
	if (text.length < 400) return Route.Blocked("Too short. Paste at least a few paragraphs.")
	val why = when {
		!nanoReady -> "Gemini Nano isn't available on this phone"
		estimateTokens(text) > 3_500 -> "Too long for on-device (limit about 4,000 tokens)"
		else -> return Route.OnDevice
	}
	
	return if (cloudAllowed) Route.Cloud(why) else Route.Blocked("$why, and the cloud is off.")
}

sealed interface Event {
	data class Source(val label: String) : Event
	data class Piece(val text: String) : Event
	data object Reset : Event
}

fun fallbackReason(e: GenAiException): String? = when (e.errorCode) {
	GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED -> null
	GenAiException.ErrorCode.BUSY -> "Gemini Nano was busy"
	GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> "On-device quota used up"
	GenAiException.ErrorCode.REQUEST_TOO_LARGE -> "Too long for on-device"
	else -> "On-device error ${e.errorCode}"
}

fun summarizeWithFallback(text: String, nano: NanoSummarizer, cloudAllowed: Boolean) = flow {
	emit(Event.Source("On this phone · Gemini Nano"))
	try {
		nano.summarize(text).collect { emit(Event.Piece(it)) }
	} catch (e: GenAiException) {
		val why = fallbackReason(e)
		if (why == null || !cloudAllowed) throw e
		emit(Event.Reset)
		emit(Event.Source("Cloud · $why"))
		summarizeInCloud(text).collect { this.emit(Event.Piece(it)) }
	}
}