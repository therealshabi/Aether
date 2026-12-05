package com.technolifestyle.ai.roast

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

data class KotlinColors(
	val keyword: Color,
	val string: Color,
	val comment: Color,
	val number: Color,
	val function: Color,
	val type: Color
)

private val Keywords = setOf(
	"as", "break", "by", "catch", "class", "companion", "const", "constructor",
	"continue", "data", "do", "else", "enum", "false", "for", "fun", "if", "import",
	"in", "init", "interface", "internal", "is", "lateinit", "null", "object",
	"override", "package", "private", "protected", "public", "return", "sealed",
	"super", "suspend", "this", "throw", "true", "try", "typealias", "val", "var",
	"when", "while"
)

fun highlightKotlin(source: String, colors: KotlinColors): AnnotatedString {
	return buildAnnotatedString {
		var index = 0
		while (index < source.length) {
			val char = source[index]
			val next = source.getOrNull(index + 1)
			when {
				char == '/' && next == '/' -> {
					val end = source.indexOf('\n', index).let { if (it < 0) source.length else it }
					colored(colors.comment, source.substring(index, end))
					index = end
				}

				char == '/' && next == '*' -> {
					val close = source.indexOf("*/", index + 2)
					val end = if (close < 0) source.length else close + 2
					colored(colors.comment, source.substring(index, end))
					index = end
				}

				source.startsWith("\"\"\"", index) -> {
					val close = source.indexOf("\"\"\"", index + 3)
					val end = if (close < 0) source.length else close + 3
					colored(colors.string, source.substring(index, end))
					index = end
				}

				char == '"' || char == '\'' -> {
					var cursor = index + 1
					while (cursor < source.length) {
						when (source[cursor]) {
							'\\' -> cursor += 2
							char -> {
								cursor += 1
								break
							}
							'\n' -> break
							else -> cursor += 1
						}
					}
					colored(colors.string, source.substring(index, cursor.coerceAtMost(source.length)))
					index = cursor.coerceAtMost(source.length)
				}

				char.isDigit() -> {
					var cursor = index + 1
					if (char == '0' && (next == 'x' || next == 'X')) cursor += 1
					while (cursor < source.length && source[cursor].isHexDigit()) cursor += 1
					colored(colors.number, source.substring(index, cursor))
					index = cursor
				}

				char.isLetter() || char == '_' -> {
					var cursor = index + 1
					while (cursor < source.length && (source[cursor].isLetterOrDigit() || source[cursor] == '_')) {
						cursor += 1
					}
					val word = source.substring(index, cursor)
					val after = source.drop(cursor).firstOrNull { it != ' ' && it != '\t' }
					val color = when {
						word in Keywords -> colors.keyword
						after == '(' -> colors.function
						word.first().isUpperCase() -> colors.type
						else -> null
					}
					if (color == null) append(word) else colored(color, word)
					index = cursor
				}

				else -> {
					append(char)
					index += 1
				}
			}
		}
	}
}

private fun AnnotatedString.Builder.colored(color: Color, text: String) {
	withStyle(SpanStyle(color = color)) { append(text) }
}

private fun Char.isHexDigit(): Boolean =
	isDigit() || this in 'a'..'f' || this in 'A'..'F' || this == '_' || this == '.'
