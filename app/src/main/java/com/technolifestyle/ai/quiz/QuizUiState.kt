package com.technolifestyle.ai.quiz

sealed interface QuizStep {
	data object Topic : QuizStep
	data object Question : QuizStep
	data object Result : QuizStep
}

data class QuizUiState(
	val step: QuizStep,
	val selectedTopic: String,
	val customTopic: String,
	val topic: String,
	val notes: String,
	val isWriting: Boolean,
	val loadError: String?,
	val loadCanRetry: Boolean = true,
	val questionIndex: Int,
	val secondsLeft: Int,
	val timedOut: Boolean,
	val questions: List<Question>,
	val hiddenIndices: Set<Int>,
	val pickedIndex: Int?,
	val usedFifty: Boolean,
	val usedAsk: Boolean,
	val usedDip: Boolean,
	val dipArmed: Boolean,
	val dipMiss: Int?,
	val askingHint: Boolean,
	val hint: String?,
	val reported: Boolean,
	val won: Boolean,
	val reached: String,
	val missedPrompt: String,
	val missedAnswer: String,
	val missedExplanation: String,
	val isPersonalBest: Boolean,
	val bestPrize: String,
	val bestRung: Int,
	val gamesPlayed: Int,
	val recentGames: List<SavedGame>
)

data class SavedGame(
	val topic: String,
	val prize: String,
	val rung: Int
)

val QuizTopics = listOf(
	"Cricket",
	"Bollywood",
	"Space",
	"Indian history",
	"Food",
	"Geography"
)

data class StudyNote(val title: String, val body: String)

/** One set of AI ideas from this challenge. Questions must test the concepts, not an app or a screen. */
val ChallengeNotes = listOf(
	StudyNote(
		title = "My notes",
		body = """
			Streaming. A model can return a whole reply at once, or stream it as tokens arrive. A stream yields chunks, and the client appends each chunk instead of waiting for the full reply. Time to first token is the wait until the first chunk. Total time runs until the stream ends. countTokens measures the prompt before the request is sent. Cancelling the stream stops generation. An empty stream means the model returned no text. A Flash model trades depth for speed. A Pro model spends more time on harder reasoning.

			Sampling. Before a model picks the next token, it gives every candidate a score. Softmax turns scores into probabilities: exp(score / temperature), then divide each weight by the total. Temperature below 1 makes the highest score dominate. Temperature above 1 flattens the probabilities so rarer tokens can win. A negative score means that token is already less likely, before temperature is applied. Top-K keeps only the K highest probabilities, then those are divided by their new total. Top-P walks the tokens from most likely to least and stops when their running probability reaches P, then that shortlist is renormalized. The next token is drawn at random from the shortlist.

			Prompting. A system instruction sets the role and the rules for every turn. The user message is the task for this turn. With no system instruction, the model answers from its default behavior. A system instruction can also force the reply language. A persona is a system instruction that fixes voice and boundaries, such as criticizing the work and never the person. Few-shot prompting adds example input and output pairs so the model copies that shape. An output contract asks for a fixed shape, such as a comment, a corrected snippet, and a score. If the work is already correct, the contract should say so and must not invent a flaw.

			Memory. A chat model does not keep memory by itself. The client resends earlier turns as the history of the next request. Full memory sends every user message and every model reply. A short window sends only recent turns. The last 3 turns are 3 user messages and 3 replies, which is 6 contents. The model can follow up on, or judge, only the turns present in that history. A speech model that transcribes should correct near-miss technical words and must not answer the spoken question.

			Schemas. A response schema makes the model return JSON with named fields instead of free prose. An enum field allows only a fixed set of values, such as easy, medium, and hard. The client still checks the JSON. A quiz item needs text, exactly 4 distinct options, and an answer index from 0 to 3. Asking for more items than you will keep lets you drop blanks, duplicates, and an answer index outside 0 to 3. Sort the kept items by a difficulty field so the set gets harder, then shuffle each item's options so the correct index moves. A second model call with no schema can write a hint, if that call is told not to name the correct answer.
		""".trimIndent()
	)
)

fun freshQuiz() = QuizUiState(
	step = QuizStep.Topic,
	selectedTopic = QuizTopics.first(),
	customTopic = "",
	topic = QuizTopics.first(),
	notes = "",
	isWriting = false,
	loadError = null,
	questionIndex = 0,
	secondsLeft = questionSeconds,
	timedOut = false,
	questions = emptyList(),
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
	isPersonalBest = false,
	bestPrize = "₹0",
	bestRung = 0,
	gamesPlayed = 0,
	recentGames = emptyList()
)
