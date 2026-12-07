package com.technolifestyle.ai.quiz

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.technolifestyle.ai.offlineMessage
import com.technolifestyle.ai.toAiError
import com.technolifestyle.ai.withRetry
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class QuizViewModel(app: Application) : AndroidViewModel(app) {
	private val games = QuizDatabase.get(app).games()
	private val _uiState = MutableStateFlow(freshQuiz())
	val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

	private val reports = mutableListOf<Pair<String, Question>>()
	private var writing: Job? = null
	private var hintRequest: Job? = null
	private var clock: Job? = null

	init {
		viewModelScope.launch {
			games.observe().collect { played ->
				val best = played.maxByOrNull { it.rung }
				_uiState.update { state ->
					val rung = prizeRung(state.reached)
					state.copy(
						gamesPlayed = played.size,
						bestPrize = best?.prize ?: "₹0",
						bestRung = best?.rung ?: 0,
						recentGames = played.take(5).map { SavedGame(it.topic, it.prize, it.rung) },
						isPersonalBest = state.step == QuizStep.Result &&
							rung > 0 &&
							rung >= (best?.rung ?: 0)
					)
				}
			}
		}
	}

	fun onTopic(topic: String) {
		if (_uiState.value.step != QuizStep.Topic || _uiState.value.isWriting) return
		_uiState.update {
			it.copy(selectedTopic = topic, customTopic = "", notes = "", loadError = null)
		}
	}

	fun onCustomTopic(text: String) {
		if (_uiState.value.step != QuizStep.Topic || _uiState.value.isWriting) return
		_uiState.update {
			it.copy(
				customTopic = text,
				notes = if (text.isNotBlank()) "" else it.notes,
				loadError = null
			)
		}
	}

	fun onNotes(text: String) {
		if (_uiState.value.step != QuizStep.Topic || _uiState.value.isWriting) return
		val preset = ChallengeNotes.any { it.body == text.trim() }
		_uiState.update {
			it.copy(
				notes = text,
				customTopic = if (preset) "" else it.customTopic,
				loadError = null
			)
		}
	}

	fun start(topic: String, useNotes: Boolean = true) {
		val notes = if (useNotes) _uiState.value.notes.trim() else ""
		val preset = ChallengeNotes.find { it.body == notes }
		val chosen = when {
			preset != null -> preset.title
			notes.isNotEmpty() -> "My notes"
			else -> topic.trim()
		}
		if (chosen.isEmpty() || _uiState.value.isWriting) return
		offlineMessage()?.let { message ->
			_uiState.update { it.copy(isWriting = false, loadError = message, loadCanRetry = true) }
			return
		}
		writing?.cancel()
		clock?.cancel()
		_uiState.update {
			it.copy(
				isWriting = true,
				loadError = null,
				topic = chosen,
				step = QuizStep.Topic
			)
		}
		writing = viewModelScope.launch {
			val questions = try {
				newGame(chosen, notes)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				_uiState.update {
					val failure = error.toAiError()
					it.copy(
						isWriting = false,
						loadError = failure.message,
						loadCanRetry = failure.retry
					)
				}
				return@launch
			}
			_uiState.update { current ->
				if (questions == null) {
					current.copy(
						isWriting = false,
						loadError = "Those questions didn't pass our checks. Try again.",
						loadCanRetry = true
					)
				} else {
					current.copy(
						isWriting = false,
						loadError = null,
						step = QuizStep.Question,
						topic = chosen,
						questions = questions,
						questionIndex = 0,
						hiddenIndices = emptySet(),
						pickedIndex = null,
						usedFifty = false,
						usedAsk = false,
						usedDip = false,
						dipArmed = false,
						dipMiss = null,
						askingHint = false,
						hint = null,
						reported = false,
						won = false,
						reached = "₹0",
						missedPrompt = "",
						missedAnswer = "",
						missedExplanation = "",
						secondsLeft = questionSeconds,
						timedOut = false
					)
				}
			}
			if (questions != null) armClock()
		}
	}

	fun answer(index: Int) {
		val state = _uiState.value
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		if (state.step != QuizStep.Question || state.pickedIndex != null) return
		if (index !in question.options.indices || index in state.hiddenIndices || index == state.dipMiss) return
		val wrongFirstTry = state.dipArmed && state.dipMiss == null && index != question.answer
		if (wrongFirstTry) {
			_uiState.update { it.copy(dipMiss = index) }
			return
		}
		_uiState.update { it.copy(pickedIndex = index, loadError = null) }
		clock?.cancel()
	}

	fun useFifty() {
		val state = _uiState.value
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		if (state.usedFifty || state.pickedIndex != null || state.dipMiss != null || state.step != QuizStep.Question) return
		_uiState.update { it.copy(usedFifty = true, hiddenIndices = question.fiftyFifty()) }
	}

	fun askAi() {
		val state = _uiState.value
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		if (state.usedAsk || state.askingHint || state.pickedIndex != null || state.dipMiss != null) return
		offlineMessage()?.let { message ->
			_uiState.update { it.copy(askingHint = false, loadError = message, loadCanRetry = true) }
			return
		}
		_uiState.update { it.copy(askingHint = true, hint = null, loadError = null) }
		hintRequest?.cancel()
		hintRequest = viewModelScope.launch {
			try {
				val reply = withRetry {
					hintModel.generateContent(hintPrompt(state.topic, question, state.notes))
				}
				val spoken = reply.text.orEmpty().trim().lineSequence().firstOrNull().orEmpty()
				val answerText = question.options[question.answer]
				val letter = ('A' + question.answer).toString()
				val safe = spoken
					.replace(answerText, "that idea", ignoreCase = true)
					.replace(Regex("\\b$letter\\b")) { "that idea" }
					.trim()
				val leaked = answerText.length > 8 &&
					safe.contains(answerText.take(24), ignoreCase = true)
				val pointsAtSource = Regex("\\b(notes?|paragraphs?|sections?)\\b", RegexOption.IGNORE_CASE)
					.containsMatchIn(safe)
				_uiState.update {
					it.copy(
						askingHint = false,
						usedAsk = true,
						hint = if (safe.isBlank() || leaked || pointsAtSource) {
							"Think about how it works, not what it is called."
						} else {
							safe
						}
					)
				}
			} catch (error: CancellationException) {
				throw error
			} catch (error: Throwable) {
				_uiState.update {
					val failure = error.toAiError()
					it.copy(
						askingHint = false,
						loadError = failure.message,
						loadCanRetry = failure.retry
					)
				}
			}
		}
	}

	fun useDip() {
		val state = _uiState.value
		if (state.usedDip || state.pickedIndex != null || state.dipMiss != null || state.step != QuizStep.Question) return
		_uiState.update { it.copy(usedDip = true, dipArmed = true) }
	}

	fun report() {
		val state = _uiState.value
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		if (state.step != QuizStep.Question || state.reported) return
		reports += state.topic to question
		_uiState.update { it.copy(reported = true) }
	}

	fun continueGame() {
		val state = _uiState.value
		if (state.step != QuizStep.Question) return
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		val picked = state.pickedIndex ?: return
		if (picked != question.answer) {
			finish(
				state,
				won = false,
				reached = guaranteedPrize(state.questionIndex),
				missedPrompt = question.question,
				missedAnswer = "${'A' + question.answer}. ${question.options[question.answer]}",
				missedExplanation = question.explanation
			)
			return
		}
		if (state.questionIndex == prizes.lastIndex) {
			finish(state, won = true, reached = prizes.last())
			return
		}
		_uiState.update {
			it.copy(
				questionIndex = state.questionIndex + 1,
				hiddenIndices = emptySet(),
				pickedIndex = null,
				hint = null,
				askingHint = false,
				reported = false,
				dipArmed = false,
				dipMiss = null,
				secondsLeft = questionSeconds,
				timedOut = false
			)
		}
		armClock()
	}

	private fun armClock() {
		clock?.cancel()
		clock = viewModelScope.launch {
			var left = questionSeconds
			while (left > 0) {
				delay(1_000)
				val state = _uiState.value
				if (state.step != QuizStep.Question || state.pickedIndex != null) return@launch
				if (state.askingHint) continue
				left -= 1
				if (left == 0) {
					timeUp()
					return@launch
				}
				_uiState.update { current ->
					if (current.step != QuizStep.Question || current.pickedIndex != null) current
					else current.copy(secondsLeft = left)
				}
			}
		}
	}

	private fun timeUp() {
		val state = _uiState.value
		if (state.step != QuizStep.Question || state.pickedIndex != null) return
		val question = state.questions.getOrNull(state.questionIndex) ?: return
		finish(
			state,
			won = false,
			reached = guaranteedPrize(state.questionIndex),
			missedPrompt = question.question,
			missedAnswer = "${'A' + question.answer}. ${question.options[question.answer]}",
			missedExplanation = question.explanation,
			timedOut = true
		)
	}

	private fun finish(
		state: QuizUiState,
		won: Boolean,
		reached: String,
		missedPrompt: String = "",
		missedAnswer: String = "",
		missedExplanation: String = "",
		timedOut: Boolean = false
	) {
		clock?.cancel()
		val rung = prizeRung(reached)
		val personalBest = rung > 0 && rung >= state.bestRung
		_uiState.update {
			it.copy(
				step = QuizStep.Result,
				won = won,
				reached = reached,
				missedPrompt = missedPrompt,
				missedAnswer = missedAnswer,
				missedExplanation = missedExplanation,
				timedOut = timedOut,
				isPersonalBest = personalBest,
				bestPrize = if (personalBest) reached else it.bestPrize,
				bestRung = maxOf(it.bestRung, rung),
				gamesPlayed = it.gamesPlayed + 1,
				recentGames = listOf(SavedGame(state.topic, reached, rung)) + it.recentGames.take(4)
			)
		}
		viewModelScope.launch {
			games.insert(
				PlayedGame(
					topic = state.topic,
					prize = reached,
					rung = rung,
					won = won,
					playedAt = System.currentTimeMillis()
				)
			)
		}
	}

	fun playAgain() {
		writing?.cancel()
		hintRequest?.cancel()
		clock?.cancel()
		val kept = _uiState.value
		_uiState.value = freshQuiz().copy(
			selectedTopic = kept.selectedTopic,
			customTopic = kept.customTopic,
			topic = kept.selectedTopic,
			notes = kept.notes
		)
	}
}

private fun hintPrompt(topic: String, question: Question, notes: String): String {
	val options = question.options.mapIndexed { index, text -> "${'A' + index}. $text" }
	val source = if (notes.isBlank()) {
		""
	} else {
		"""
		Private source. Use it only to stay accurate. The player cannot see it:
		${notes.take(6_000)}

		""".trimIndent()
	}
	return """
		Topic: $topic
		$source
		Question: ${question.question}
		Options:
		${options.joinToString("\n")}
		The correct option is ${'A' + question.answer}.
		Write one short hint about how the idea works.
		The player has no notes on screen. Do not mention notes, a paragraph, or a section, and do not tell them to look anything up.
		Do not name the correct option or quote it.
	""".trimIndent()
}
