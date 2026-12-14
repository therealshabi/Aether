package com.technolifestyle.ai.bench

import kotlinx.coroutines.flow.Flow

enum class Where { DEVICE, CLOUD }

interface InferenceEngine {
	val name: String
	val where: Where
	
	suspend fun prepare()                    // load a model, open a connection…
	fun generate(prompt: String): Flow<String> // pieces of the answer, one at a time
	fun close()
}