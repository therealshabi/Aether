package com.technolifestyle.ai.roast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class RoastReplyTest {
	@Test
	fun readsMultilineFixAndScore() {
		val parsed = parseRoast(
			"""
			Roast: Three !! in one line.
			Fix: val name = user?.profile?.name
			    ?: "Guest"
			Score: 2/10
			""".trimIndent()
		)

		assertEquals("Three !! in one line.", parsed.roast)
		assertEquals("val name = user?.profile?.name\n    ?: \"Guest\"", parsed.fix)
		assertEquals(2, parsed.score)
	}

	@Test
	fun stripsMarkdownFencesFromTheFix() {
		val parsed = parseRoast(
			"""
			Roast: This will freeze the screen.
			Fix: ```kotlin
			viewModelScope.launch { loadUsers() }
			```
			Score: 3/10
			""".trimIndent()
		)

		assertEquals("viewModelScope.launch { loadUsers() }", parsed.fix)
	}

	@Test
	fun missingLabelsFallBackToPlainReply() {
		val parsed = parseRoast("This is just a paragraph.")

		assertFalse(parsed.hasStructure)
		assertNull(parsed.roast)
		assertNull(parsed.fix)
		assertNull(parsed.score)
	}
}
