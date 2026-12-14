package com.technolifestyle.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.google.mlkit.genai.common.GenAiException
import com.technolifestyle.ai.bench.InferenceEngine
import com.technolifestyle.ai.bench.Where
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.coroutines.cancellation.CancellationException

sealed interface Route {
	val why: String
	
	data class Device(override val why: String) : Route
	data class Cloud(override val why: String) : Route
	data class Blocked(override val why: String) : Route
}

fun estimateTokens(text: String) = text.length / 4

fun chooseRoute(text: String, nanoReady: Boolean, cloudAllowed: Boolean): Route {
	if (text.length < 400) return Route.Blocked("Too short. Paste at least a few paragraphs.")
	val why = when {
		!nanoReady -> "Gemini Nano isn't available on this phone"
		estimateTokens(text) > 3_500 -> "Too long for on-device (limit about 4,000 tokens)"
		else -> return Route.Device("")
	}
	
	return if (cloudAllowed) Route.Cloud(why) else Route.Blocked("$why, and the cloud is off.")
}

sealed interface Event {
	data class Source(val label: String) : Event
	data class Piece(val text: String) : Event
	data object Reset : Event
	data class Blocked(val why: String) : Event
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

enum class Kind { SHORT, SUMMARY, JSON }
enum class CloudPolicy { NEVER, WIFI_ONLY, ALLOWED }

data class AiRequest(val kind: Kind, val prompt: String, val private: Boolean = false)

data class Conditions(
	val deviceReady: Boolean,
	val online: Boolean,
	val metered: Boolean,
	val powerSave: Boolean,
	val thermal: Int,
	val cloudPolicy: CloudPolicy,
)

fun readConditions(context: Context, deviceReady: Boolean, policy: CloudPolicy): Conditions {
	val cm = context.getSystemService(ConnectivityManager::class.java)
	val caps = cm.getNetworkCapabilities(cm.activeNetwork)
	val pm = context.getSystemService(PowerManager::class.java)
	return Conditions(
		deviceReady = deviceReady,
		online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
		metered = cm.isActiveNetworkMetered,
		powerSave = pm.isPowerSaveMode,
		thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pm.currentThermalStatus else -1,
		cloudPolicy = policy,
	)
}

data class RoutingRules(
	// gemma3-1b-it-int4.litertlm is compiled for 2,048 tokens. 256 stay free for the reply.
	val deviceMaxInputTokens: Int = 2_048 - 256,
	val deviceWins: Set<Kind> = setOf(Kind.SHORT, Kind.JSON),
)

fun cloudOk(req: AiRequest, c: Conditions): Boolean =
	!req.private && c.online && when (c.cloudPolicy) {
		CloudPolicy.NEVER -> false
		CloudPolicy.WIFI_ONLY -> !c.metered
		CloudPolicy.ALLOWED -> true
	}

fun deviceOk(req: AiRequest, c: Conditions, rules: RoutingRules): Boolean =
	c.deviceReady && req.prompt.length / 4 <= rules.deviceMaxInputTokens

fun route(req: AiRequest, c: Conditions, rules: RoutingRules): Route {
	val cloud = cloudOk(req, c)
	val device = deviceOk(req, c, rules)
	return when {
		!device && !cloud -> Route.Blocked(
			if (!c.deviceReady) "The on-device model isn't downloaded yet, and the cloud isn't available."
			else "Too long for the on-device model, and the cloud isn't available."
		)
		
		!cloud -> Route.Device(
			when {
				req.private -> "private, stays on this phone"
				!c.online -> "offline"
				else -> "cloud is off in settings"
			}
		)
		
		!device -> Route.Cloud(if (!c.deviceReady) "on-device model not ready" else "too long for on-device")
		c.thermal >= PowerManager.THERMAL_STATUS_SEVERE -> Route.Cloud("phone is hot")
		c.powerSave -> Route.Cloud("battery saver is on")
		req.kind in rules.deviceWins -> Route.Device("faster here for this task")
		else -> Route.Cloud("better in the cloud for this task")
	}
}

data class Decision(
	val kind: Kind,
	val route: String,
	val why: String,
	val fellBack: Boolean,
	val totalMs: Long
)

fun label(engine: InferenceEngine, why: String) =
	(if (engine.where == Where.DEVICE) "On this phone" else "Cloud") + " · " + why

fun answer(
	req: AiRequest, c: Conditions, rules: RoutingRules,
	device: InferenceEngine, cloud: InferenceEngine,
	onDecision: (Decision) -> Unit,
): Flow<Event> = flow {
	val start = SystemClock.elapsedRealtime()
	val route = route(req, c, rules)
	if (route is Route.Blocked) {
		emit(Event.Blocked(route.why))
		return@flow
	}
	
	val (first, backup) =
		if (route is Route.Device) device to cloud.takeIf { cloudOk(req, c) }
		else cloud to device.takeIf { deviceOk(req, c, rules) }
	
	var fellBack = false
	emit(Event.Source(label(first, route.why)))
	
	try {
		first.generate(req.prompt).collect { emit(Event.Piece(it)) }
	} catch (e: CancellationException) {
		throw e
	} catch (e: Exception) {
		if (backup == null) throw e
		fellBack = true
		emit(Event.Reset)
		val failed = if (first.where == Where.DEVICE) "on-device failed" else "cloud failed"
		emit(Event.Source(label(backup, failed)))
		backup.generate(req.prompt).collect { emit(Event.Piece(it)) }
	}
	
	onDecision(
		Decision(
			req.kind, first.where.name, route.why, fellBack,
			SystemClock.elapsedRealtime() - start
		)
	)
}