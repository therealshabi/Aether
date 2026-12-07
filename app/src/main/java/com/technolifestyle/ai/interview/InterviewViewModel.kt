package com.technolifestyle.ai.interview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.type.content
import com.technolifestyle.ai.offlineMessage
import com.technolifestyle.ai.toAiError
import com.technolifestyle.ai.withRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class InterviewViewModel : ViewModel() {
	private val _uiState = MutableStateFlow(freshInterview())
	val uiState: StateFlow<InterviewUiState> = _uiState.asStateFlow()

	private var interview: Interview? = null
	private var completedAnswers = 0
	private var request: Job? = null
	private var retryAction: (() -> Unit)? = null
	private var listenLimit: Job? = null
	private var transcribeJob: Job? = null
	private val capture = SpeechCapture()
	private val speech by lazy { speechModel() }

	fun onTopic(topic: String) {
		if (_uiState.value.isWaiting || _uiState.value.step != InterviewStep.Setup) return
		_uiState.update { it.copy(selectedTopic = topic) }
	}

	fun onLevel(level: String) {
		if (_uiState.value.isWaiting || _uiState.value.step != InterviewStep.Setup) return
		_uiState.update { it.copy(selectedLevel = level) }
	}

	fun onDraftChange(draft: String) {
		val state = _uiState.value
		if (state.isWaiting || state.isTranscribing) return
		_uiState.update { it.copy(draft = draft, errorMessage = null, dictateError = null) }
	}

	fun start() {
		if (_uiState.value.isWaiting) return
		offlineMessage()?.let { message ->
			retryAction = { start() }
			_uiState.update { it.copy(isWaiting = false, errorMessage = message, errorCanRetry = true) }
			return
		}
		val topic = _uiState.value.selectedTopic
		val level = _uiState.value.selectedLevel
		val session = Interview(modelFor(topic, level))
		interview = session
		completedAnswers = 0
		_uiState.value = freshInterview(topic, level).copy(
			step = InterviewStep.Session,
			isWaiting = true
		)
		askOpening(session)
	}

	fun submit() {
		val state = _uiState.value
		val session = interview ?: return
		val answer = state.draft.trim()
		if (answer.isEmpty() || state.isWaiting || state.step != InterviewStep.Session) return
		offlineMessage()?.let { message ->
			retryAction = { submit() }
			_uiState.update { it.copy(isWaiting = false, errorMessage = message, errorCanRetry = true) }
			return
		}
		val number = completedAnswers + 1
		_uiState.update { current ->
			val shown = current.messages
			val pending = shown.lastOrNull()?.speaker == Speaker.Me
			val transcript = if (pending) shown.dropLast(1) else shown
			current.copy(
				draft = "",
				isWaiting = true,
				errorMessage = null,
				messages = transcript + InterviewMessage(Speaker.Me, answer)
			)
		}
		if (number < 5) {
			askAnswer(session, number, answer)
		} else {
			askFinal(session, answer)
		}
	}

	fun retry() {
		if (_uiState.value.isWaiting) return
		retryAction?.invoke()
	}

	fun beginDictation() {
		val state = _uiState.value
		if (state.step != InterviewStep.Session) return
		if (state.isWaiting || state.isTranscribing || state.isListening) return
		try {
			capture.start()
		} catch (_: Exception) {
			_uiState.update { it.copy(dictateError = "The microphone is unavailable.") }
			return
		}
		_uiState.update { it.copy(isListening = true, dictateError = null) }
		listenLimit?.cancel()
		listenLimit = viewModelScope.launch {
			delay(120_000.milliseconds)
			finishDictation()
		}
	}

	fun finishDictation() {
		if (!_uiState.value.isListening) return
		listenLimit?.cancel()
		val audio = try {
			capture.stop()
		} catch (_: Exception) {
			null
		}
		if (audio == null || audio.size < 44 + 16_000) {
			_uiState.update {
				it.copy(
					isListening = false,
					isTranscribing = false,
					dictateError = "That was too short. Try again."
				)
			}
			return
		}
		offlineMessage()?.let { message ->
			_uiState.update { it.copy(isListening = false, isTranscribing = false, dictateError = message) }
			return
		}
		_uiState.update { it.copy(isListening = false, isTranscribing = true, dictateError = null) }
		transcribeJob?.cancel()
		transcribeJob = viewModelScope.launch {
			try {
				val reply = withRetry {
					speech.generateContent(
						content {
							inlineData(audio, "audio/wav")
							text("Transcribe this spoken answer.")
						}
					)
				}
				
				val spoken = reply.text.orEmpty().trim().trim('"', '“', '”')
				if (spoken.isEmpty()) {
					_uiState.update {
						it.copy(
							isTranscribing = false,
							dictateError = "I couldn't make out that answer."
						)
					}
					return@launch
				}
				_uiState.update { current ->
					val existing = current.draft
					val combined = if (existing.isBlank()) spoken else "${existing.trimEnd()} $spoken"
					current.addRequest(reply.usage()).copy(
						draft = combined,
						isTranscribing = false,
						dictateError = null
					)
				}
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				_uiState.update {
					it.copy(isTranscribing = false, dictateError = error.toAiError().message)
				}
			}
		}
	}

	fun newInterview() {
		request?.cancel()
		listenLimit?.cancel()
		transcribeJob?.cancel()
		capture.release()
		retryAction = null
		interview = null
		completedAnswers = 0
		val topic = _uiState.value.selectedTopic
		val level = _uiState.value.selectedLevel
		_uiState.value = freshInterview(topic, level)
	}

	private fun askOpening(session: Interview) {
		retryAction = { askOpening(session) }
		request?.cancel()
		_uiState.update { it.copy(isWaiting = true, errorMessage = null) }
		request = viewModelScope.launch {
			val message = "I'm ready. Ask question 1."
			try {
				val reply = withRetry { session.ask(message, Memory.FULL) }
				session.remember(message, reply)
				_uiState.update {
					it.addRequest(reply.usage()).copy(
						isWaiting = false,
						errorMessage = null,
						questionNumber = 1,
						messages = listOf(
							InterviewMessage(Speaker.Interviewer, reply.text.orEmpty())
						)
					)
				}
				retryAction = null
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				_uiState.update {
					val failure = error.toAiError()
					it.copy(
						isWaiting = false,
						errorMessage = failure.message,
						errorCanRetry = failure.retry
					)
				}
			}
		}
	}

	private fun askAnswer(session: Interview, number: Int, answer: String) {
		retryAction = {
			_uiState.update { it.copy(draft = "", isWaiting = true, errorMessage = null) }
			askAnswer(session, number, answer)
		}
		request?.cancel()
		val message = "Answer $number of 5: $answer"
		request = viewModelScope.launch {
			try {
				val reply = withRetry { session.ask(message, Memory.FULL) }
				session.remember(message, reply)
				completedAnswers = number
				_uiState.update {
					it.addRequest(reply.usage()).copy(
						isWaiting = false,
						errorMessage = null,
						draft = "",
						questionNumber = number + 1,
						messages = it.messages + InterviewMessage(
							Speaker.Interviewer,
							reply.text.orEmpty()
						)
					)
				}
				retryAction = null
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				val failure = error.toAiError()
				_uiState.update {
					it.copy(
						isWaiting = false,
						draft = answer,
						errorMessage = failure.message,
						errorCanRetry = failure.retry
					)
				}
			}
		}
	}

	private fun askFinal(session: Interview, answer: String) {
		retryAction = {
			_uiState.update { it.copy(draft = "", isWaiting = true, errorMessage = null) }
			askFinal(session, answer)
		}
		request?.cancel()
		val message = "Answer 5 of 5: $answer"
		request = viewModelScope.launch {
			try {
				val full = withRetry { session.ask(message, Memory.FULL) }
				val short = withRetry { session.ask(message, Memory.LAST_3) }
				val verdict = parseVerdict(full.text.orEmpty())
				_uiState.update {
					it.addRequest(full.usage())
						.addRequest(short.usage())
						.copy(
							step = InterviewStep.Scorecard,
							isWaiting = false,
							errorMessage = null,
							draft = "",
							hasVerdict = verdict != null,
							score = verdict?.score ?: 0,
							strongest = verdict?.strongest.orEmpty(),
							weakest = verdict?.weakest.orEmpty(),
							studyNext = verdict?.studyNext.orEmpty(),
							fullReply = full.text.orEmpty(),
							shortReply = short.text.orEmpty(),
							fullMemoryTokens = inputTokenLabel(full.usage().input),
							recentTokens = inputTokenLabel(short.usage().input)
						)
				}
				retryAction = null
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				val failure = error.toAiError()
				_uiState.update {
					it.copy(
						isWaiting = false,
						draft = answer,
						errorMessage = failure.message,
						errorCanRetry = failure.retry
					)
				}
			}
		}
	}

	override fun onCleared() {
		listenLimit?.cancel()
		transcribeJob?.cancel()
		capture.release()
		super.onCleared()
	}
}

private fun inputTokenLabel(input: Int): String =
	"%,d input tokens".format(Locale.US, input)
