package com.technolifestyle.ai.sampling

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WordChance(
	val word: String,
	val probability: Double,
	val kept: Boolean
)

data class SamplingUiState(
	val temperature: Float = 1f,
	val topK: Int = 6,
	val topP: Float = 1f,
	val words: List<WordChance> = emptyList(),
	val pickCounts: List<Pair<String, Int>>? = null
)

class SamplingPlaygroundViewModel : ViewModel() {
	private val sampler = Sampler()
	private val _uiState = MutableStateFlow(SamplingUiState())
	val uiState: StateFlow<SamplingUiState> = _uiState.asStateFlow()

	init {
		publish(_uiState.value)
	}

	fun onTemperatureChange(value: Float) {
		publish(_uiState.value.copy(temperature = value.coerceIn(0.1f, 2f), pickCounts = null))
	}

	fun onTopKChange(value: Int) {
		publish(_uiState.value.copy(topK = value.coerceIn(1, 6), pickCounts = null))
	}

	fun onTopPChange(value: Float) {
		publish(_uiState.value.copy(topP = value.coerceIn(0.1f, 1f), pickCounts = null))
	}

	fun pickTwenty() {
		val state = _uiState.value
		val shortlist = sampler.shortlist(
			sampler.probabilities(sampler.scores, state.temperature.toDouble()),
			state.topK,
			state.topP.toDouble()
		)
		val counts = mutableMapOf<String, Int>()
		repeat(20) {
			val word = sampler.pick(shortlist)
			counts[word] = counts.getOrDefault(word, 0) + 1
		}
		val ordered = state.words.map { it.word to counts.getOrDefault(it.word, 0) }
		_uiState.update { it.copy(pickCounts = ordered) }
	}

	private fun publish(state: SamplingUiState) {
		val probabilities = sampler.probabilities(sampler.scores, state.temperature.toDouble())
		val kept = sampler.shortlist(probabilities, state.topK, state.topP.toDouble())
			.map { it.first }
			.toSet()
		_uiState.value = state.copy(
			words = probabilities.map { (word, probability) ->
				WordChance(word, probability, word in kept)
			}
		)
	}
}
