package com.technolifestyle.ai

import android.content.Context
import android.os.SystemClock
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.technolifestyle.ai.bench.InferenceEngine
import com.technolifestyle.ai.bench.Where
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class DeviceEngine(context: Context, private val file: File) : InferenceEngine {
	private val llm = LocalLlm(context)
	override val name get() = "Device · ${file.nameWithoutExtension} (${llm.backend})"
	override val where = Where.DEVICE
	override suspend fun prepare() {
		llm.load(file)
	}
	
	override fun generate(prompt: String): Flow<String> {
		llm.newChat(GREEDY)
		return llm.send(prompt)
	}
	
	override fun close() = llm.close()
}

class CloudEngine(private val modelName: String = "gemini-3.5-flash-lite") : InferenceEngine {
	private val model = Firebase.ai(backend = GenerativeBackend.googleAI())
		.generativeModel(
			modelName = modelName,
			generationConfig = generationConfig {
				temperature = 0.1f
				maxOutputTokens = 512
				thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
			},
		)
	
	override val name get() = "Cloud · $modelName"
	override val where = Where.CLOUD
	override suspend fun prepare() = Unit
	override fun generate(prompt: String) =
		model.generateContentStream(prompt).map { it.text.orEmpty() }
	
	override fun close() = Unit
}