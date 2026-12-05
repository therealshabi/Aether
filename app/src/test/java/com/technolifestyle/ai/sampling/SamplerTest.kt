package com.technolifestyle.ai.sampling

import org.junit.Assert.assertEquals
import org.junit.Test

class SamplerTest {
	private val sampler = Sampler()

	@Test
	fun probabilitiesAddUpToOne() {
		listOf(0.1, 1.0, 2.0).forEach { temperature ->
			val total = sampler.probabilities(sampler.scores, temperature).sumOf { it.second }
			assertEquals(1.0, total, 1e-9)
		}
	}

	@Test
	fun topKOneAlwaysPicksFlexible() {
		val probabilities = sampler.probabilities(sampler.scores, temperature = 1.0)
		val shortlist = sampler.shortlist(probabilities, topK = 1, topP = 0.1)
		repeat(50) {
			assertEquals("flexible", sampler.pick(shortlist))
		}
	}
}
