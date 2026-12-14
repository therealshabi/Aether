package com.technolifestyle.ai.hybrid

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.ai.CloudEngine
import com.technolifestyle.ai.CloudPolicy
import com.technolifestyle.ai.Decision
import com.technolifestyle.ai.DeviceEngine
import com.technolifestyle.ai.Event
import com.technolifestyle.ai.Kind
import com.technolifestyle.ai.ModelState
import com.technolifestyle.ai.RoutingRules
import com.technolifestyle.ai.AiRequest
import com.technolifestyle.ai.answer
import com.technolifestyle.ai.modelFile
import com.technolifestyle.ai.modelState
import com.technolifestyle.ai.readConditions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HybridUiState(
	val policy: CloudPolicy = CloudPolicy.WIFI_ONLY,
	val kind: Kind = Kind.SHORT,
	val prompt: String = "",
	val private: Boolean = false,
	val running: Boolean = false,
	val source: String? = null,
	val reply: String = "",
	val blocked: String? = null,
	val blockedNeedsModel: Boolean = false,
	val decisions: List<Decision> = emptyList()
)

class HybridViewModel(app: Application) : AndroidViewModel(app) {
	private val _uiState = MutableStateFlow(HybridUiState())
	val uiState: StateFlow<HybridUiState> = _uiState.asStateFlow()
	private val cloud = CloudEngine()
	private var device: DeviceEngine? = null
	private var modelReady = false
	private var inForeground = false
	private var prepareJob: Job? = null
	private var sendJob: Job? = null
	
	init {
		viewModelScope.launch {
			cloudPolicy(getApplication()).collect { policy ->
				_uiState.update { it.copy(policy = policy) }
			}
		}
		viewModelScope.launch {
			modelState(getApplication()).collect { state ->
				modelReady = state is ModelState.Ready
				if (modelReady) prepareIfNeeded() else releaseDevice()
			}
		}
	}
	
	fun onForeground() {
		inForeground = true
		prepareIfNeeded()
	}
	
	fun onBackground() {
		inForeground = false
		prepareJob?.cancel()
		prepareJob = null
		releaseDevice()
	}
	
	fun onPolicy(policy: CloudPolicy) {
		viewModelScope.launch { setCloudPolicy(getApplication(), policy) }
	}
	
	fun onKind(kind: Kind) {
		_uiState.update { it.copy(kind = kind) }
	}
	
	fun onPrompt(prompt: String) {
		_uiState.update { it.copy(prompt = prompt) }
	}
	
	fun onPrivate(private: Boolean) {
		_uiState.update { it.copy(private = private) }
	}
	
	fun send() {
		val state = _uiState.value
		val prompt = state.prompt.trim()
		if (prompt.isEmpty() || state.running) return
		val deviceReady = device != null
		val request = AiRequest(state.kind, prompt, state.private)
		sendJob?.cancel()
		_uiState.update {
			it.copy(running = true, reply = "", source = null, blocked = null, blockedNeedsModel = false)
		}
		sendJob = viewModelScope.launch {
			val prepared = device
			val local = prepared ?: DeviceEngine(getApplication(), modelFile(getApplication()))
			try {
				val conditions = readConditions(getApplication(), deviceReady, _uiState.value.policy)
				answer(request, conditions, RoutingRules(), local, cloud) { decision ->
					_uiState.update { ui ->
						ui.copy(decisions = (listOf(decision) + ui.decisions).take(50))
					}
				}.collect { event ->
					when (event) {
						is Event.Source -> _uiState.update {
							it.copy(source = event.label, reply = "", blocked = null)
						}
						is Event.Piece -> _uiState.update { it.copy(reply = it.reply + event.text) }
						Event.Reset -> _uiState.update { it.copy(reply = "") }
						is Event.Blocked -> _uiState.update {
							it.copy(blocked = event.why, blockedNeedsModel = !deviceReady, source = null, reply = "")
						}
					}
				}
				_uiState.update { it.copy(running = false) }
			} catch (error: CancellationException) {
				_uiState.update { it.copy(running = false) }
				throw error
			} catch (error: Exception) {
				_uiState.update {
					it.copy(running = false, blocked = error.message ?: "The reply failed.", blockedNeedsModel = false)
				}
			} finally {
				if (prepared == null) local.close()
			}
		}
	}
	
	private fun prepareIfNeeded() {
		if (!inForeground || !modelReady || device != null || prepareJob?.isActive == true) return
		val file = modelFile(getApplication())
		if (!file.isFile) return
		val engine = DeviceEngine(getApplication(), file)
		prepareJob = viewModelScope.launch(Dispatchers.IO) {
			try {
				engine.prepare()
				if (!inForeground || !modelReady) engine.close()
				else device = engine
			} catch (error: CancellationException) {
				engine.close()
				throw error
			} catch (_: Exception) {
				engine.close()
			}
		}
	}
	
	private fun releaseDevice() {
		device?.close()
		device = null
	}
	
	override fun onCleared() {
		prepareJob?.cancel()
		releaseDevice()
		cloud.close()
	}
}
