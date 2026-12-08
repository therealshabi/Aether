package com.technolifestyle.ai.chat

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.content
import com.technolifestyle.ai.toAiError
import com.technolifestyle.ai.withRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

enum class AiModelOption(
	val modelId: String,
	val displayName: String,
	val shortName: String,
	val description: String
) {
	GEMINI_3_5_FLASH_LITE(
		modelId = "gemini-3.5-flash-lite",
		displayName = "Gemini 3.5 Flash-Lite",
		shortName = "3.5 Flash-Lite",
		description = "Fast & lightweight (Recommended)"
	),
	GEMINI_3_8_FLASH(
		modelId = "gemini-3.8-flash",
		displayName = "Gemini 3.8 Flash",
		shortName = "3.8 Flash",
		description = "Latest balanced Flash model"
	),
	GEMINI_3_1_PRO(
		modelId = "gemini-3.1-pro-preview",
		displayName = "Gemini 3.1 Pro",
		shortName = "3.1 Pro",
		description = "Deep reasoning & complex coding"
	)
}

enum class QueryLanguage(
	val displayName: String,
	val shortCode: String
) {
	AUTO("Auto", "AUTO"),
	ENGLISH("English", "EN"),
	HINDI("Hindi", "HI"),
	SPANISH("Spanish", "ES"),
	FRENCH("French", "FR"),
	GERMAN("German", "DE"),
	JAPANESE("Japanese", "JA"),
	ARABIC("Arabic", "AR")
}

data class ChatTurn(
	val id: Long,
	val prompt: String,
	val modelLabel: String = AiModelOption.GEMINI_3_5_FLASH_LITE.shortName,
	val promptTokens: Int? = null,
	val responseTokens: Int? = null,
	val reply: String? = null,
	val timeToFirstToken: Duration? = null,
	val totalTime: Duration? = null,
	val isLoading: Boolean = false,
	val errorMessage: String? = null,
	val errorCanRetry: Boolean = true
)

data class AiUiState(
	val prompt: String = "",
	val turns: List<ChatTurn> = emptyList(),
	val selectedModel: AiModelOption = AiModelOption.GEMINI_3_5_FLASH_LITE,
	val selectedLanguage: QueryLanguage = QueryLanguage.AUTO,
	val isGenerating: Boolean = false
)

class AIViewModel : ViewModel() {
	private val _uiState = MutableStateFlow(AiUiState())
	val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()
	
	private val firebaseAi by lazy {
		Firebase.ai(backend = GenerativeBackend.googleAI())
	}
	
	private var cachedKey: Pair<AiModelOption, QueryLanguage>? = null
	private var cachedModel: GenerativeModel? = null
	private var nextTurnId = 1L
	private var streamJob: Job? = null

	fun cancelStreaming() {
		streamJob?.cancel()
	}
	
	fun onPromptChange(newPrompt: String) {
		_uiState.update { it.copy(prompt = newPrompt) }
	}
	
	fun onModelSelect(model: AiModelOption) {
		if (_uiState.value.isGenerating) return
		_uiState.update { it.copy(selectedModel = model) }
	}
	
	fun onLanguageSelect(language: QueryLanguage) {
		if (_uiState.value.isGenerating) return
		_uiState.update { it.copy(selectedLanguage = language) }
	}
	
	fun clearConversation() {
		if (_uiState.value.isGenerating) return
		_uiState.update { it.copy(turns = emptyList()) }
	}
	
	fun sendPrompt(overridePrompt: String? = null) {
		val currentState = _uiState.value
		val currentPrompt = (overridePrompt ?: currentState.prompt).trim()
		if (currentPrompt.isEmpty() || currentState.isGenerating) return
		startTurn(
			turnId = nextTurnId++,
			prompt = currentPrompt,
			append = true,
			clearComposer = overridePrompt == null,
			modelOption = currentState.selectedModel,
			language = currentState.selectedLanguage
		)
	}

	fun retryTurn(turnId: Long) {
		val currentState = _uiState.value
		val turn = currentState.turns.find { it.id == turnId } ?: return
		if (turn.prompt.isBlank() || currentState.isGenerating) return
		startTurn(
			turnId = turn.id,
			prompt = turn.prompt,
			append = false,
			clearComposer = false,
			modelOption = currentState.selectedModel,
			language = currentState.selectedLanguage
		)
	}

	private fun startTurn(
		turnId: Long,
		prompt: String,
		append: Boolean,
		clearComposer: Boolean,
		modelOption: AiModelOption,
		language: QueryLanguage
	) {
		val pendingTurn = ChatTurn(
			id = turnId,
			prompt = prompt,
			modelLabel = modelOption.shortName,
			isLoading = true
		)
		_uiState.update { state ->
			val turns = if (append) {
				state.turns + pendingTurn
			} else {
				state.turns.map { if (it.id == turnId) pendingTurn else it }
			}
			state.copy(
				prompt = if (clearComposer) "" else state.prompt,
				turns = turns,
				isGenerating = true
			)
		}

		streamJob = viewModelScope.launch {
			var ttft: Duration? = null
			var streamStart: TimeMark? = null
			
			try {
				val model = getGenerativeModel(modelOption, language)
				var replyText = ""
				var responseTokens: Int? = null
				withRetry {
					replyText = ""
					responseTokens = null
					ttft = null
					val tokenCount = model.countTokens(prompt).totalTokens
					updateTurn(turnId) { it.copy(promptTokens = tokenCount, reply = null, errorMessage = null) }

					val start = TimeSource.Monotonic.markNow()
					streamStart = start

					model.generateContentStream(prompt).collect { chunkedResponse ->
						if (ttft == null) ttft = start.elapsedNow()
						replyText += chunkedResponse.text.orEmpty()

						chunkedResponse.usageMetadata?.candidatesTokenCount
							?.takeIf { it > 0 }
							?.let { responseTokens = it }

						if (replyText.isNotBlank()) {
							updateTurn(turnId) {
								it.copy(
									isLoading = false,
									reply = replyText,
									responseTokens = responseTokens,
									timeToFirstToken = ttft,
									errorMessage = null
								)
							}
						}
					}
				}

				val total = streamStart?.elapsedNow()
				Log.d("AetherStream", "ttft=$ttft total=$total")

				val finalReply = replyText.trim().takeIf { it.isNotEmpty() }
				if (finalReply == null) {
					updateTurn(turnId) {
						it.copy(
							isLoading = false,
							responseTokens = responseTokens,
							timeToFirstToken = ttft,
							totalTime = total,
							errorMessage = "Aether received an empty response."
						)
					}
				} else {
					val countedResponseTokens = responseTokens
						?: model.countTokens(finalReply).totalTokens
					updateTurn(turnId) {
						it.copy(
							isLoading = false,
							reply = finalReply,
							responseTokens = countedResponseTokens,
							timeToFirstToken = ttft,
							totalTime = total,
							errorMessage = null
						)
					}
				}
			} catch (e: CancellationException) {
				updateTurn(turnId) { turn ->
					turn.copy(
						isLoading = false,
						timeToFirstToken = ttft,
						totalTime = streamStart?.elapsedNow(),
						errorMessage = if (turn.reply.isNullOrBlank()) "Reply stopped." else null
					)
				}
				throw e
			} catch (e: Throwable) {
				val failure = e.toAiError()
				updateTurn(turnId) {
					it.copy(
						isLoading = false,
						errorMessage = failure.message,
						errorCanRetry = failure.retry
					)
				}
			} finally {
				streamJob = null
				_uiState.update { it.copy(isGenerating = false) }
			}
		}
	}
	
	private fun getGenerativeModel(
		modelOption: AiModelOption,
		language: QueryLanguage
	): GenerativeModel {
		val key = modelOption to language
		cachedModel?.let { existing ->
			if (cachedKey == key) return existing
		}
		
		val instruction = when (language) {
			QueryLanguage.AUTO -> null
			else -> content {
				text(
					"The user has selected ${language.displayName} as their query and response language. " +
							"Understand the user's query accurately and respond clearly in ${language.displayName}."
				)
			}
		}
		
		val created = firebaseAi.generativeModel(
			modelName = modelOption.modelId,
			systemInstruction = instruction,
			requestOptions = RequestOptions(timeoutInMillis = 30_000),
		)
		
		cachedKey = key
		cachedModel = created
		return created
	}
	
	private fun updateTurn(turnId: Long, transform: (ChatTurn) -> ChatTurn) {
		_uiState.update { state ->
			state.copy(
				turns = state.turns.map { turn ->
					if (turn.id == turnId) transform(turn) else turn
				}
			)
		}
	}
}
