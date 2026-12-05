package com.technolifestyle.ai.roast

data class ParsedRoast(
	val roast: String? = null,
	val fix: String? = null,
	val score: Int? = null
) {
	val hasStructure: Boolean
		get() = roast != null || fix != null || score != null
}

fun parseRoast(reply: String): ParsedRoast {
	var roast: String? = null
	val fix = StringBuilder()
	var readingFix = false
	var score: Int? = null
	var sawLabel = false

	for (line in reply.lineSequence()) {
		when {
			line.startsWith("Roast:") -> {
				sawLabel = true
				readingFix = false
				val body = line.removePrefix("Roast:").trim()
				roast = if (roast.isNullOrEmpty()) body else "$roast\n$body"
			}

			line.startsWith("Fix:") -> {
				sawLabel = true
				readingFix = true
				val body = line.removePrefix("Fix:").trim()
				if (body.isNotEmpty()) {
					if (fix.isNotEmpty()) fix.append('\n')
					fix.append(body)
				}
			}

			line.startsWith("Score:") -> {
				sawLabel = true
				readingFix = false
				score = line.removePrefix("Score:")
					.substringBefore("/")
					.trim()
					.toIntOrNull()
			}

			readingFix -> {
				if (fix.isNotEmpty()) fix.append('\n')
				fix.append(line)
			}
		}
	}

	if (!sawLabel) return ParsedRoast()
	return ParsedRoast(
		roast = roast?.takeIf { it.isNotBlank() },
		fix = fix.toString().let(::stripCodeMarkdown).takeIf { it.isNotEmpty() },
		score = score
	)
}

fun stripCodeMarkdown(text: String): String {
	return text.lineSequence()
		.filterNot { it.trim().startsWith("```") }
		.joinToString("\n")
		.replace("`", "")
		.trim()
}
