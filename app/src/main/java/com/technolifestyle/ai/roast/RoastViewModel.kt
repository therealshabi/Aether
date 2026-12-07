package com.technolifestyle.ai.roast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.GenerativeModel
import com.technolifestyle.ai.offlineMessage
import com.technolifestyle.ai.streamRetry
import com.technolifestyle.ai.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoastUiState(
	val code: String = "",
	val style: Prompts.Style = Prompts.Style.EXAMPLES,
	val submittedCode: String = "",
	val reply: String = "",
	val parsed: ParsedRoast = ParsedRoast(),
	val isRoasting: Boolean = false,
	val errorMessage: String? = null,
	val errorCanRetry: Boolean = true
)

class RoastViewModel : ViewModel() {
	private val prompts = Prompts()
	private val models: Map<Prompts.Style, GenerativeModel> by lazy {
		Prompts.Style.entries.associateWith { prompts.modelFor(it) }
	}

	private val _uiState = MutableStateFlow(RoastUiState())
	val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()
	private var roastJob: Job? = null

	fun onCodeChange(code: String) {
		_uiState.update { it.copy(code = code) }
	}

	fun onStyleChange(style: Prompts.Style) {
		if (_uiState.value.isRoasting) return
		_uiState.update { it.copy(style = style) }
	}

	fun roast() {
		val state = _uiState.value
		val code = state.code.trim().ifEmpty { state.submittedCode.trim() }
		if (code.isEmpty() || state.isRoasting) return
		offlineMessage()?.let { message ->
			_uiState.update {
				it.copy(
					isRoasting = false,
					errorMessage = message,
					errorCanRetry = true,
					submittedCode = code
				)
			}
			return
		}

		_uiState.update {
			it.copy(
				submittedCode = code,
				reply = "",
				parsed = ParsedRoast(),
				isRoasting = true,
				errorMessage = null
			)
		}

		roastJob = viewModelScope.launch {
			val buffer = StringBuilder()
			try {
				streamRetry(hasText = { buffer.isNotEmpty() }) {
					models.getValue(state.style).generateContentStream(code).collect { chunk ->
						buffer.append(chunk.text.orEmpty())
						val reply = buffer.toString()
						_uiState.update {
							it.copy(reply = reply, parsed = parseRoast(reply), errorMessage = null)
						}
					}
				}
			} catch (e: CancellationException) {
				throw e
			} catch (e: Throwable) {
				val failure = e.toAiError()
				_uiState.update {
					it.copy(errorMessage = failure.message, errorCanRetry = failure.retry)
				}
			} finally {
				_uiState.update { it.copy(isRoasting = false) }
			}
		}
	}
}
