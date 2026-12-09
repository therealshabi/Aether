package com.technolifestyle.ai

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.await

class NanoSummarizer(context: Context) {
	private val client = Summarization.getClient(
		SummarizerOptions.builder(context)
			.setInputType(SummarizerOptions.InputType.ARTICLE)
			.setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
			.setLanguage(SummarizerOptions.Language.ENGLISH)
			.build()
	)
	
	/** true when Nano is ready; false when this phone can't run it. */
	suspend fun ensureReady(onProgress: (Float) -> Unit): Boolean {
		when (client.checkFeatureStatus().await()) {
			FeatureStatus.AVAILABLE -> Unit
			FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> download(onProgress)
			else -> return false
		}
		
		client.prepareInferenceEngine().await()
		return true
	}
	
	private suspend fun download(onProgress: (Float) -> Unit) {
		var total = 0L
		client.downloadFeature(object : DownloadCallback {
			override fun onDownloadStarted(bytesToDownload: Long) {
				total = bytesToDownload
			}
			
			override fun onDownloadProgress(totalBytesDownloaded: Long) {
				if (total > 0) onProgress(totalBytesDownloaded.toFloat() / total)
			}
			
			override fun onDownloadCompleted() = onProgress(1f)
			override fun onDownloadFailed(e: GenAiException) = Unit // the await below throws
		}).await()
	}
	
	fun summarize(text: String): Flow<String> = callbackFlow {
		val request = SummarizationRequest.builder(text).build()
		val future = client.runInference(request) { piece -> trySend(piece) }
		future.addListener({
			try {
				future.get(); close()
			} catch (e: Exception) {
				close(e.cause ?: e)
			}
		}, Runnable::run)
		
		awaitClose { future.cancel(true) }
	}
	
	fun close() = client.close()
}

private val cloudModel = Firebase.ai(backend = GenerativeBackend.googleAI())
	.generativeModel("gemini-3.5-flash-lite")

fun summarizeInCloud(text: String): Flow<String> =
	cloudModel.generateContentStream(
		"Summarise this in up to three short bullets. Start each bullet with \"* \". " +
				"Use only facts from the text.\n\n" + text
	).map { it.text.orEmpty() }