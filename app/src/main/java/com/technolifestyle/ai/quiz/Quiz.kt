package com.technolifestyle.ai.quiz

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject

data class Question(
	val question: String,
	val options: List<String>,
	val answer: Int,
	val explanation: String,
	val level: String,
)

fun parseQuiz(json: String): List<Question> {
	val list = JSONObject(json).getJSONArray("questions")
	return List(list.length()) { i ->
		val q = list.getJSONObject(i)
		val options = q.getJSONArray("options")
		Question(
			question = q.getString("question"),
			options = List(options.length()) { options.getString(it) },
			answer = q.getInt("answer"),
			explanation = q.getString("explanation"),
			level = q.getString("level"),
		)
	}
}

fun Question.isValid(): Boolean =
	question.isNotBlank() &&
			options.size == 4 &&
			options.map { it.trim().lowercase() }.distinct().size == 4 &&
			answer in 0..3

fun Question.shuffled(): Question {
	val order = options.indices.shuffled()
	return copy(options = order.map { options[it] }, answer = order.indexOf(answer))
}

suspend fun newGame(topic: String, notes: String = ""): List<Question>? {
	val request = if (notes.isBlank()) {
		"Topic: $topic"
	} else {
		"""
			Topic: $topic
			Study notes:
			${notes.take(6_000)}

			Write questions only from these notes.
			The correct option must be stated in the notes.
			Do not add a fact from outside the notes.
			Test the AI idea: what it does and how it works.
			Do not ask about price, cost, or money.
			The notes have five sections. Use all of them. Do not spend the quiz on only one section.
			Do not ask which app, screen, button, game, or product was built.
			Do not use the name of an app as the thing being tested.
		""".trimIndent()
	}
	repeat(2) {
		val json = quizModel.generateContent(request).text.orEmpty()
		val all = runCatching { parseQuiz(json) }.getOrDefault(emptyList())
		val good = all.filter { it.isValid() }
		println("Valid: ${good.size} of ${all.size}")
		if (good.size >= 10) {
			val letters = listOf("A", "B", "C", "D")
			val counts = good.groupingBy { letters[it.answer] }.eachCount()
			println("Answer seats: $counts of ${good.size}")
			val rank = mapOf("easy" to 0, "medium" to 1, "hard" to 2)
			val ordered = good.sortedBy { rank[it.level.lowercase()] ?: 1 }.take(10)
			println("Levels: ${ordered.joinToString { it.level }}")
			ordered.forEachIndexed { index, question ->
				println("${index + 1}. [${question.level}] ${question.question} -> ${question.options[question.answer]}")
			}
			
			return ordered.map { it.shuffled() }
		}
	}
	
	return null
}

val prizes = listOf(
	"₹1,000", "₹5,000", "₹10,000", "₹20,000", "₹50,000",
	"₹1,00,000", "₹12,50,000", "₹50,00,000", "₹1 crore", "₹7 crore",
)

const val questionSeconds = 20

const val showName = "Seat 7"

/** Question 5 and question 8. A miss falls back to the last one already cleared. */
val milestoneIndices = setOf(4, 7)

fun guaranteedPrize(questionIndex: Int): String {
	val cleared = milestoneIndices.filter { it < questionIndex }.maxOrNull()
	return if (cleared == null) "₹0" else prizes[cleared]
}

fun prizeRung(prize: String): Int {
	val index = prizes.indexOf(prize)
	return if (index < 0) 0 else index + 1
}

fun Question.fiftyFifty(): Set<Int> =
	(options.indices - answer).shuffled().take(2).toSet()

val quizSchema = Schema.obj(
	mapOf(
		"questions" to Schema.array(
			Schema.obj(
				mapOf(
					"question" to Schema.string(),
					"options" to Schema.array(Schema.string()),
					"answer" to Schema.integer(),
					"explanation" to Schema.string(),
					"level" to Schema.enumeration(listOf("easy", "medium", "hard")),
				)
			)
		)
	)
)

val quizMaster = """
    You write questions for a TV-style quiz game.
    - Write 12 questions on the player's topic, in this order: 4 easy, then 4 medium, then 4 hard.
    - Easy questions are facts a casual fan knows, but not the single most famous fact. For cricket, do not ask how many players are on a team. For any topic, skip the headcount, the capital, and the definition everyone quotes first.
    - Medium questions need a real fan: a rule, a record, or a lesser-known name.
    - Hard questions need a specific year, score, or full name that a casual fan would miss.
    - Question 10 must be harder than question 1. Do not repeat an idea. The "level" field must be easy, medium, or hard in that same order.
    - Each question has exactly 4 options, and only one is correct.
    - "answer" is the position of the correct option: 0, 1, 2 or 3.
    - "level" matches that question: easy, medium, or hard.
    - Use well-known facts only. If you are not sure, pick another question.
    - "explanation" is at most two short sentences, under 40 words, that state the correct fact. Name the right answer. Do not mention the wrong options.
    - If the topic is unsafe or makes no sense, use "General knowledge".
""".trimIndent()

val quizModel = Firebase.ai(backend = GenerativeBackend.googleAI())
	.generativeModel(
		modelName = "gemini-3.5-flash-lite",
		systemInstruction = content { text(quizMaster) },
		generationConfig = generationConfig {
			responseMimeType = "application/json"
			responseSchema = quizSchema
		},
	)

val hintModel = Firebase.ai(backend = GenerativeBackend.googleAI())
	.generativeModel(
		modelName = "gemini-3.5-flash-lite",
		systemInstruction = content {
			text("Give a one-line hint. Do not name or quote the correct answer.")
		},
	)