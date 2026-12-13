package com.technolifestyle.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import androidx.core.content.edit

class ModelDownloadWorker(context: Context, params: WorkerParameters) :
	CoroutineWorker(context, params) {
	
	override suspend fun doWork(): Result {
		val target = modelFile(applicationContext)
		if (target.exists()) return Result.success()
		
		val part = File(target.parentFile, target.name + ".part")
		
		val needed = MODEL.sizeBytes - part.length() + 100_000_000L // 100 MB spare
		if (target.parentFile!!.usableSpace < needed) {
			return Result.failure(workDataOf("error" to "Not enough space: free ${needed / 1_000_000} MB"))
		}
		
		setForeground(foregroundInfo(part.length()))
		
		return try {
			download(part)
			setProgress(workDataOf("stage" to "checking"))
			if (sha256(part) != MODEL.sha256) {
				part.delete()
				return Result.failure(workDataOf("error" to "The file was damaged. Try again."))
			}
			
			if (!part.renameTo(target)) throw IOException("Rename failed")
			noteDownloadFinished(applicationContext)
			Result.success()
		} catch (e: IOException) {
			if (runAttemptCount < 5) Result.retry()
			else Result.failure(workDataOf("error" to "Network problem: ${e.message}"))
		}
	}
	
	private suspend fun download(part: File) = withContext(Dispatchers.IO) {
		if (part.length() >= MODEL.sizeBytes) return@withContext
		var stalls = 0
		while (part.length() < MODEL.sizeBytes) {
			ensureActive()
			waitForRequiredNetwork()
			val before = part.length()
			try {
				stream(part)
			} catch (error: IOException) {
				if (isStopped) throw error
				if (part.length() == before) stalls++ else stalls = 0
				val gaveUp = stalls >= 5 && requiredNetworkAvailable()
				if (gaveUp || error.message?.startsWith("HTTP") == true) throw error
			}
		}
	}

	private suspend fun stream(part: File) {
		val have = part.length()
		val conn = (URL(MODEL.url).openConnection() as HttpURLConnection).apply {
			connectTimeout = 15_000
			readTimeout = 3_000
			if (have > 0) setRequestProperty("Range", "bytes=$have-")
		}
		val stopWatching = abortWhenThisNetworkDrops(conn)
		try {
			val append = when (conn.responseCode) {
				206 -> true
				200 -> false
				else -> throw IOException("HTTP ${conn.responseCode}")
			}
			var done = if (append) have else 0L
			var reported = done
			setProgress(workDataOf("done" to done))
			conn.inputStream.use { input ->
				FileOutputStream(part, append).use { out ->
					val buffer = ByteArray(256 * 1024)
					while (true) {
						currentCoroutineContext().ensureActive()
						val n = input.read(buffer)
						if (n < 0) break
						out.write(buffer, 0, n)
						done += n
						if (done - reported >= 4_000_000) {
							reported = done
							setProgress(workDataOf("done" to done))
							setForeground(foregroundInfo(done))
						}
					}
				}
			}
			if (done != MODEL.sizeBytes) throw IOException("Got $done of ${MODEL.sizeBytes} bytes")
		} finally {
			stopWatching()
			conn.disconnect()
		}
	}

	private suspend fun waitForRequiredNetwork() {
		if (requiredNetworkAvailable()) return
		setProgress(workDataOf("stage" to "waiting"))
		val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
		val wifiOnly = inputData.getBoolean("wifiOnly", true)
		suspendCancellableCoroutine { cont ->
			val resumed = AtomicBoolean(false)
			val request = NetworkRequest.Builder()
				.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
				.apply {
					if (wifiOnly) addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
				}
				.build()
			val callback = object : ConnectivityManager.NetworkCallback() {
				override fun onAvailable(network: Network) = finish()
				override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = finish()
				private fun finish() {
					if (!requiredNetworkAvailable() || !cont.isActive) return
					if (!resumed.compareAndSet(false, true)) return
					runCatching { manager.unregisterNetworkCallback(this) }
					runCatching { cont.resume(Unit) }
				}
			}
			manager.registerNetworkCallback(request, callback)
			cont.invokeOnCancellation { runCatching { manager.unregisterNetworkCallback(callback) } }
			if (requiredNetworkAvailable() && resumed.compareAndSet(false, true)) {
				runCatching { manager.unregisterNetworkCallback(callback) }
				runCatching { cont.resume(Unit) }
			}
		}
	}

	private fun abortWhenThisNetworkDrops(conn: HttpURLConnection): () -> Unit {
		val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
		val bound = manager.activeNetwork
		val callback = object : ConnectivityManager.NetworkCallback() {
			override fun onLost(network: Network) {
				if (network == bound) conn.disconnect()
			}
		}
		manager.registerDefaultNetworkCallback(callback)
		return { runCatching { manager.unregisterNetworkCallback(callback) } }
	}

	private fun requiredNetworkAvailable(): Boolean {
		val wifiOnly = inputData.getBoolean("wifiOnly", true)
		val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
		val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
		if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
		return !wifiOnly || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
	}
	
	private fun foregroundInfo(done: Long): ForegroundInfo {
		val ctx = applicationContext
		ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
			NotificationChannel("model", "Model download", NotificationManager.IMPORTANCE_LOW)
		)
		
		val notification = NotificationCompat.Builder(ctx, "model")
			.setSmallIcon(android.R.drawable.stat_sys_download)
			.setContentTitle("Downloading the AI model")
			.setContentText("${done / 1_000_000} of ${MODEL.sizeBytes / 1_000_000} MB")
			.setProgress(100, (done * 100 / MODEL.sizeBytes).toInt(), false)
			.setOngoing(true)
			.addAction(0, "Cancel", WorkManager.getInstance(ctx).createCancelPendingIntent(id))
			.build()
		
		return if (Build.VERSION.SDK_INT >= 29) {
			ForegroundInfo(42, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
		} else {
			ForegroundInfo(42, notification)
		}
	}
}

suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
	val digest = MessageDigest.getInstance("SHA-256")
	file.inputStream().use { input ->
		val buffer = ByteArray(1024 * 1024)
		while (true) {
			val n = input.read(buffer)
			if (n < 0) break
			digest.update(buffer, 0, n)
		}
	}
	
	digest.digest().joinToString("") { "%02x".format(it) }
}

const val WORK = "model-download"

private const val TIMING_PREFS = "model-download"
private const val STARTED_AT = "startedAt"
private const val ELAPSED_MS = "elapsedMs"

fun noteDownloadStarted(context: Context, fresh: Boolean) {
	val prefs = context.getSharedPreferences(TIMING_PREFS, Context.MODE_PRIVATE)
	if (!fresh && prefs.getLong(STARTED_AT, 0L) != 0L) return
	prefs.edit { putLong(STARTED_AT, System.currentTimeMillis()).remove(ELAPSED_MS) }
}

fun noteDownloadFinished(context: Context) {
	val prefs = context.getSharedPreferences(TIMING_PREFS, Context.MODE_PRIVATE)
	val started = prefs.getLong(STARTED_AT, 0L)
	if (started == 0L) return
	prefs.edit().putLong(ELAPSED_MS, System.currentTimeMillis() - started).commit()
}

fun clearDownloadTiming(context: Context) {
	context.getSharedPreferences(TIMING_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
}

fun downloadElapsedMs(context: Context): Long? {
	val prefs = context.getSharedPreferences(TIMING_PREFS, Context.MODE_PRIVATE)
	if (!prefs.contains(ELAPSED_MS)) return null
	return prefs.getLong(ELAPSED_MS, 0L)
}

fun startModelDownload(context: Context, wifiOnly: Boolean, replace: Boolean = false) {
	noteDownloadStarted(context, fresh = !replace)
	val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
		.setConstraints(
			Constraints.Builder()
				.setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
				.setRequiresStorageNotLow(true)
				.build()
		)
		.setInputData(workDataOf("wifiOnly" to wifiOnly))
		.setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
		.build()
	
	WorkManager.getInstance(context).enqueueUniqueWork(
		WORK, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request
	)
}

sealed interface ModelState {
	data object NotDownloaded : ModelState
	data object Waiting : ModelState
	data class Downloading(val doneMb: Long, val totalMb: Long) : ModelState
	data object Checking : ModelState
	data object Ready : ModelState
	data class Failed(val reason: String) : ModelState
}

fun modelState(context: Context): Flow<ModelState> =
	WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(WORK).map { infos ->
		val info = infos.firstOrNull()
		when {
			modelFile(context).exists() -> ModelState.Ready
			info == null -> ModelState.NotDownloaded
			info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED -> ModelState.Waiting
			info.state == WorkInfo.State.RUNNING -> when (info.progress.getString("stage")) {
				"checking" -> ModelState.Checking
				"waiting" -> ModelState.Waiting
				else -> ModelState.Downloading(
					info.progress.getLong("done", 0) / 1_000_000,
					MODEL.sizeBytes / 1_000_000
				)
			}
			
			info.state == WorkInfo.State.FAILED ->
				ModelState.Failed(info.outputData.getString("error") ?: "Unknown error")
			
			else -> ModelState.NotDownloaded // cancelled
		}
	}
