package com.technolifestyle.ai.harness

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.ai.CloudEngine
import com.technolifestyle.ai.DeviceEngine
import com.technolifestyle.ai.EngineReport
import com.technolifestyle.ai.runHarness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ListedEngine(
	val id: String,
	val label: String,
	val detail: String,
	val checked: Boolean
)

data class HarnessUiState(
	val engines: List<ListedEngine> = emptyList(),
	val runs: Int = 5,
	val running: Boolean = false,
	val status: String? = null,
	val reports: List<EngineReport> = emptyList()
)

class HarnessViewModel(app: Application) : AndroidViewModel(app) {
	private val _uiState = MutableStateFlow(HarnessUiState())
	val uiState: StateFlow<HarnessUiState> = _uiState.asStateFlow()
	private var job: Job? = null
	
	init {
		refresh()
	}
	
	fun refresh() {
		val files = getApplication<Application>().noBackupFilesDir
			.listFiles { file -> file.isFile && file.extension.equals("litertlm", true) }
			?.sortedBy { it.length() }
			.orEmpty()
			.toMutableList()
		
		val localLlmFile = File(getApplication<Application>().getExternalFilesDir(null), "gemma.litertlm")
		if (localLlmFile.isFile && localLlmFile.extension.equals("litertlm", true)) {
			files.add(localLlmFile)
		}
		
		_uiState.update { state ->
			state.copy(
				engines = files.map { file ->
					Log.d("Harness", "File name: ${file.name}")
					ListedEngine(
						id = file.path,
						label = file.name,
						detail = String.format(
							java.util.Locale.US,
							"%.1f MB",
							file.length() / 1_000_000.0
						),
						checked = true
					)
				} + ListedEngine(
					id = CLOUD,
					label = "Cloud",
					detail = "gemini-3.5-flash-lite",
					checked = true
				)
			)
		}
	}
	
	fun onChecked(id: String, checked: Boolean) {
		if (_uiState.value.running) return
		_uiState.update { state ->
			state.copy(
				engines = state.engines.map { engine ->
					if (engine.id == id) engine.copy(checked = checked) else engine
				}
			)
		}
	}
	
	fun onRuns(runs: Int) {
		if (_uiState.value.running) return
		_uiState.update { it.copy(runs = runs.coerceIn(3, 10)) }
	}
	
	fun run() {
		val state = _uiState.value
		if (state.running) return
		val chosen = state.engines.filter { it.checked }
		if (chosen.isEmpty()) return
		job = viewModelScope.launch(Dispatchers.Default) {
			_uiState.update { it.copy(running = true, status = null, reports = emptyList()) }
			val context = getApplication<Application>().applicationContext
			try {
				val engines = chosen.map { listed ->
					if (listed.id == CLOUD) CloudEngine()
					else DeviceEngine(context, File(listed.id))
				}
				val reports = runHarness(context, engines, runs = state.runs) { step ->
					_uiState.update { it.copy(status = step) }
				}
				_uiState.update { it.copy(running = false, status = null, reports = reports) }
			} catch (error: CancellationException) {
				_uiState.update { it.copy(running = false, status = null) }
				throw error
			} catch (error: Throwable) {
				_uiState.update {
					it.copy(running = false, status = error.message ?: "Didn't finish")
				}
			}
		}
	}
	
	fun stop() {
		job?.cancel()
	}
	
	private companion object {
		const val CLOUD = "cloud"
	}
}
