package com.technolifestyle.ai.interview

enum class Speaker { Interviewer, Me }

data class InterviewMessage(
	val speaker: Speaker,
	val text: String
)

sealed interface InterviewStep {
	data object Setup : InterviewStep
	data object Session : InterviewStep
	data object Scorecard : InterviewStep
}

data class InterviewUiState(
	val step: InterviewStep,
	val selectedTopic: String,
	val selectedLevel: String,
	val questionNumber: Int,
	val questionTotal: Int,
	val tokenLabel: String,
	val requestFractions: List<Float>,
	val messages: List<InterviewMessage>,
	val draft: String,
	val isWaiting: Boolean,
	val isListening: Boolean = false,
	val isTranscribing: Boolean = false,
	val dictateError: String? = null,
	val score: Int,
	val strongest: String,
	val weakest: String,
	val studyNext: String,
	val fullMemoryScore: String,
	val fullMemoryTokens: String,
	val recentScore: String,
	val recentTokens: String,
	val fullReply: String = "",
	val shortReply: String = "",
	val total: Usage = Usage(0, 0),
	val requestSizes: List<Int> = emptyList(),
	val errorMessage: String? = null,
	val errorCanRetry: Boolean = true,
	val hasVerdict: Boolean = false
)

val InterviewTopics = listOf(
	"Compose",
	"Coroutines",
	"Architecture",
	"Performance",
	"Testing"
)

val InterviewLevels = listOf("Junior", "Mid", "Senior")

fun InterviewUiState.addRequest(usage: Usage): InterviewUiState {
	val sizes = requestSizes + usage.input
	val largest = sizes.max().coerceAtLeast(1)
	val totalUsage = total + usage
	return copy(
		total = totalUsage,
		requestSizes = sizes,
		tokenLabel = totalUsage.label(),
		requestFractions = sizes.map { it / largest.toFloat() }
	)
}

fun freshInterview(topic: String = "Compose", level: String = "Mid") = InterviewUiState(
	step = InterviewStep.Setup,
	selectedTopic = topic,
	selectedLevel = level,
	questionNumber = 1,
	questionTotal = 5,
	tokenLabel = "0 tokens · $0.0000",
	requestFractions = emptyList(),
	messages = emptyList(),
	draft = "",
	isWaiting = false,
	score = 0,
	strongest = "",
	weakest = "",
	studyNext = "",
	fullMemoryScore = "",
	fullMemoryTokens = "",
	recentScore = "",
	recentTokens = ""
)
