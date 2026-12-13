package com.technolifestyle.ai.localchat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.ai.LocalLlm
import com.technolifestyle.ai.ReplyStats
import com.technolifestyle.ai.modelFile
import com.technolifestyle.ai.sendMeasured
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LoadPhase { Idle, Loading, Ready, Failed }

data class LocalTurn(
	val id: Long,
	val fromUser: Boolean,
	val text: String,
	val stats: ReplyStats? = null
)

data class LocalChatUiState(
	val phase: LoadPhase = LoadPhase.Idle,
	val backend: String = "",
	val loadMs: Long = 0,
	val notice: String? = null,
	val draft: String = "",
	val messages: List<LocalTurn> = emptyList(),
	val streaming: Boolean = false
)

class LocalChatViewModel(app: Application) : AndroidViewModel(app) {
	private val llm = LocalLlm(app.applicationContext)
	private val _uiState = MutableStateFlow(LocalChatUiState())
	val uiState: StateFlow<LocalChatUiState> = _uiState.asStateFlow()
	private var job: Job? = null
	private var nextId = 1L

	fun load() {
		val phase = _uiState.value.phase
		if (phase == LoadPhase.Loading || phase == LoadPhase.Ready) return
		val file = fileToLoad()
		if (!file.exists()) {
			_uiState.update { it.copy(phase = LoadPhase.Failed, notice = missingFile()) }
			return
		}
		
		_uiState.update { it.copy(phase = LoadPhase.Loading, notice = null) }
		viewModelScope.launch(Dispatchers.IO) {
			try {
				val ms = llm.load(file)
				_uiState.update {
					it.copy(
						phase = LoadPhase.Ready,
						backend = llm.backend,
						loadMs = ms,
						notice = null
					)
				}
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				_uiState.update { it.copy(phase = LoadPhase.Failed, notice = friendly(error, loading = true)) }
			}
		}
	}

	fun onDraft(text: String) {
		_uiState.update { it.copy(draft = text) }
	}

	fun send() {
		val state = _uiState.value
		if (state.phase != LoadPhase.Ready || state.streaming) return
		val text = state.draft.trim()
		if (text.isEmpty()) return
		val userId = nextId++
		val replyId = nextId++
		_uiState.update {
			it.copy(
				draft = "",
				streaming = true,
				notice = null,
				messages = it.messages +
					LocalTurn(userId, fromUser = true, text = text) +
					LocalTurn(replyId, fromUser = false, text = "")
			)
		}
		
		job = viewModelScope.launch {
			try {
				val stats = llm.sendMeasured(text) { piece ->
					_uiState.update { current ->
						current.copy(
							messages = current.messages.map { turn ->
								if (turn.id == replyId) turn.copy(text = turn.text + piece) else turn
							}
						)
					}
				}
				_uiState.update { current ->
					current.copy(
						streaming = false,
						messages = current.messages.map { turn ->
							if (turn.id == replyId) turn.copy(stats = stats) else turn
						}
					)
				}
			} catch (error: CancellationException) {
				_uiState.update { it.copy(streaming = false) }
			} catch (error: Throwable) {
				_uiState.update { it.copy(streaming = false, notice = friendly(error, loading = false)) }
			}
		}
	}

	fun stop() {
		job?.cancel()
	}

	fun newChat() {
		job?.cancel()
		if (_uiState.value.phase == LoadPhase.Ready) {
			runCatching { llm.newChat() }
		}
		_uiState.update { it.copy(messages = emptyList(), streaming = false) }
	}

	private fun fileToLoad(): File {
		val downloaded = modelFile(getApplication())
		return if (downloaded.exists()) downloaded else llm.modelFile
	}

	private fun missingFile(): String =
		"The model file isn't on this phone yet.\nadb push gemma.litertlm ${llm.modelFile.path}"

	private fun friendly(error: Throwable, loading: Boolean): String {
		val memory = generateSequence(error) { it.cause }.any { it is OutOfMemoryError }
		if (memory) return "This phone ran out of memory. Close other apps and tap Load."
		val missing = generateSequence(error) { it.cause }.any {
			it is IllegalArgumentException || it.message.orEmpty().contains("No model")
		}
		if (missing) return missingFile()
		return if (loading) "Gemma didn't load. Tap Load to try again." else "Gemma couldn't answer. Try again."
	}

	override fun onCleared() {
		job?.cancel()
		llm.close()
		super.onCleared()
	}
}
