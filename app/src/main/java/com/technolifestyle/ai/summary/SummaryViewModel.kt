package com.technolifestyle.ai.summary

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.GenAiException
import com.technolifestyle.ai.Event
import com.technolifestyle.ai.NanoSummarizer
import com.technolifestyle.ai.Route
import com.technolifestyle.ai.chooseRoute
import com.technolifestyle.ai.fallbackReason
import android.util.Log
import com.google.firebase.ai.type.ServerException
import com.technolifestyle.ai.summarizeInCloud
import com.technolifestyle.ai.summarizeWithFallback
import com.technolifestyle.ai.Permanent
import com.technolifestyle.ai.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NanoPhase { Checking, Downloading, Ready, Unavailable }

data class SummaryUiState(
	val phase: NanoPhase = NanoPhase.Checking,
	val downloadProgress: Float = 0f,
	val cloudAllowed: Boolean = true,
	val article: String = "",
	val running: Boolean = false,
	val source: String? = null,
	val summary: String = "",
	val notice: String? = null,
	val noticeCanRetry: Boolean = false,
	val firstWordsMs: Long? = null,
	val doneMs: Long? = null
)

class SummaryViewModel(app: Application) : AndroidViewModel(app) {
	private val nano = NanoSummarizer(app.applicationContext)
	private val _uiState = MutableStateFlow(SummaryUiState())
	val uiState: StateFlow<SummaryUiState> = _uiState.asStateFlow()
	private var job: Job? = null
	
	init {
		viewModelScope.launch(Dispatchers.IO) {
			val ready = try {
				nano.ensureReady { progress ->
					_uiState.update {
						it.copy(phase = NanoPhase.Downloading, downloadProgress = progress)
					}
				}
			} catch (error: CancellationException) {
				throw error
			} catch (_: Exception) {
				false
			}
			_uiState.update {
				it.copy(phase = if (ready) NanoPhase.Ready else NanoPhase.Unavailable)
			}
		}
	}
	
	fun onArticleChange(text: String) {
		_uiState.update { it.copy(article = text, notice = null, noticeCanRetry = false) }
	}
	
	fun onCloudAllowed(allowed: Boolean) {
		_uiState.update { it.copy(cloudAllowed = allowed) }
	}
	
	fun summarise() {
		val state = _uiState.value
		if (state.running) return
		val text = state.article
		when (val route = chooseRoute(text, state.phase == NanoPhase.Ready, state.cloudAllowed)) {
			is Route.Blocked -> _uiState.update {
				it.copy(
					notice = route.why,
					noticeCanRetry = false,
					source = null,
					summary = "",
					firstWordsMs = null,
					doneMs = null
				)
			}
			
			is Route.Cloud -> runSummary(text, cloudWhy = route.why)
			is Route.Device -> runSummary(text, cloudWhy = null)
		}
	}
	
	fun cancel() {
		job?.cancel()
	}
	
	private fun runSummary(text: String, cloudWhy: String?) {
		job?.cancel()
		_uiState.update {
			it.copy(
				running = true,
				notice = null,
				noticeCanRetry = false,
				source = cloudWhy?.let { why -> "Cloud · $why" },
				summary = "",
				firstWordsMs = null,
				doneMs = null
			)
		}
		val started = SystemClock.elapsedRealtime()
		job = viewModelScope.launch(Dispatchers.IO) {
			try {
				if (cloudWhy == null) {
					summarizeWithFallback(
						text,
						nano,
						_uiState.value.cloudAllowed
					).collect { event ->
						when (event) {
							is Event.Source -> _uiState.update { it.copy(source = event.label) }
							Event.Reset -> _uiState.update {
								it.copy(summary = "", firstWordsMs = null)
							}
							
							is Event.Piece -> appendPiece(event.text, started)
							is Event.Blocked -> _uiState.update {
								it.copy(
									running = false,
									notice = event.why,
									noticeCanRetry = false,
									doneMs = null
								)
							}
						}
					}
				} else {
					summarizeInCloud(text).collect { piece -> appendPiece(piece, started) }
				}
				_uiState.update {
					it.copy(running = false, doneMs = SystemClock.elapsedRealtime() - started)
				}
			} catch (error: CancellationException) {
				_uiState.update { it.copy(running = false) }
			} catch (error: Throwable) {
				val failure = explained(error)
				_uiState.update {
					it.copy(
						running = false,
						notice = failure.message,
						noticeCanRetry = failure.retry,
						doneMs = null
					)
				}
			}
		}
	}
	
	private fun appendPiece(piece: String, started: Long) {
		if (piece.isEmpty()) return
		_uiState.update { state ->
			state.copy(
				summary = state.summary + piece,
				firstWordsMs = state.firstWordsMs
					?: (SystemClock.elapsedRealtime() - started)
			)
		}
	}
	
	private fun explained(error: Throwable): com.technolifestyle.ai.AiError {
		val cause = generateSequence(error) { it.cause }.firstOrNull { it is GenAiException }
		if (cause is GenAiException) {
			val message =
				fallbackReason(cause) ?: "Gemini Nano only runs while this screen is open."
			return Permanent(message)
		}
		val server = generateSequence(error) { it.cause }
			.firstOrNull { it is ServerException }
			?.message
			?.lineSequence()
			?.firstOrNull { it.isNotBlank() }
			?.take(180)
		Log.e("AetherSummary", server ?: error.toString(), error)
		if (!server.isNullOrBlank()) return com.technolifestyle.ai.Temporary(server)
		return error.toAiError()
	}
	
	override fun onCleared() {
		job?.cancel()
		nano.close()
		super.onCleared()
	}
}
