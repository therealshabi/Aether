package com.technolifestyle.ai.setup

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.technolifestyle.ai.ModelState
import com.technolifestyle.ai.WORK
import com.technolifestyle.ai.clearDownloadTiming
import com.technolifestyle.ai.downloadElapsedMs
import com.technolifestyle.ai.modelState
import com.technolifestyle.ai.startModelDownload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelSetupUiState(
	val model: ModelState = ModelState.NotDownloaded,
	val wifiOnly: Boolean = true,
	val elapsedMs: Long? = null
)

class ModelSetupViewModel(app: Application) : AndroidViewModel(app) {
	private val _uiState = MutableStateFlow(ModelSetupUiState())
	val uiState: StateFlow<ModelSetupUiState> = _uiState.asStateFlow()
	private val connectivity = app.getSystemService(ConnectivityManager::class.java)
	private var resumeJob: Job? = null
	private var lastResume = 0L
	private val networkCallback = object : ConnectivityManager.NetworkCallback() {
		override fun onAvailable(network: Network) = scheduleResume()
		override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
			scheduleResume()
		}
	}

	init {
		viewModelScope.launch {
			modelState(getApplication()).collect { model ->
				val elapsed = if (model is ModelState.Ready) downloadElapsedMs(getApplication()) else null
				_uiState.update { it.copy(model = model, elapsedMs = elapsed) }
				if (model is ModelState.Waiting) scheduleResume()
			}
		}
		connectivity.registerDefaultNetworkCallback(networkCallback)
	}

	fun onWifiOnly(wifiOnly: Boolean) {
		val active = _uiState.value.model.let { it is ModelState.Waiting || it is ModelState.Downloading || it is ModelState.Checking }
		_uiState.update { it.copy(wifiOnly = wifiOnly) }
		if (active) {
			startModelDownload(getApplication(), wifiOnly, replace = true)
		}
	}

	fun download() {
		startModelDownload(getApplication(), _uiState.value.wifiOnly)
	}

	fun cancel() {
		clearDownloadTiming(getApplication())
		WorkManager.getInstance(getApplication()).cancelUniqueWork(WORK)
	}

	override fun onCleared() {
		resumeJob?.cancel()
		connectivity.unregisterNetworkCallback(networkCallback)
		super.onCleared()
	}

	private fun scheduleResume() {
		resumeJob?.cancel()
		resumeJob = viewModelScope.launch {
			delay(300)
			resumeIfWaitingOnBackoff()
		}
	}

	private suspend fun resumeIfWaitingOnBackoff() {
		val state = _uiState.value
		if (state.model !is ModelState.Waiting || !networkReady(state.wifiOnly)) return
		val info = withContext(Dispatchers.IO) {
			WorkManager.getInstance(getApplication()).getWorkInfosForUniqueWork(WORK).get().firstOrNull()
		} ?: return
		val backedOff = info.state == WorkInfo.State.ENQUEUED &&
			info.nextScheduleTimeMillis > System.currentTimeMillis() + 1_000
		val stuck = info.state == WorkInfo.State.BLOCKED
		val now = SystemClock.elapsedRealtime()
		if ((backedOff || stuck) && now - lastResume >= 1_000) {
			lastResume = now
			startModelDownload(getApplication(), state.wifiOnly, replace = true)
		}
	}

	private fun networkReady(wifiOnly: Boolean): Boolean {
		val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
		if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
		return !wifiOnly || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
	}
}
