package com.technolifestyle.ai.bench

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.ai.Bench
import com.technolifestyle.ai.PROBES
import com.technolifestyle.ai.bench
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ListedModel(
	val path: String,
	val name: String,
	val sizeMb: Double,
	val checked: Boolean
)

data class BenchColumn(
	val name: String,
	val failure: String? = null,
	val bench: Bench? = null
)

data class BenchUiState(
	val models: List<ListedModel> = emptyList(),
	val pushCommand: String? = null,
	val running: Boolean = false,
	val status: String? = null,
	val probeDone: Int = 0,
	val probeTotal: Int = 0,
	val results: List<BenchColumn> = emptyList()
)

class BenchViewModel(app: Application) : AndroidViewModel(app) {
	private val _uiState = MutableStateFlow(BenchUiState())
	val uiState: StateFlow<BenchUiState> = _uiState.asStateFlow()

	init {
		refresh()
	}

	fun refresh() {
		val dir = getApplication<Application>().getExternalFilesDir(null)
		val files = dir
			?.listFiles { file -> file.isFile && file.extension.equals("litertlm", ignoreCase = true) }
			?.sortedBy { it.length() }
			.orEmpty()
		_uiState.update {
			it.copy(
				models = files.map { file ->
					ListedModel(
						path = file.path,
						name = file.name,
						sizeMb = file.length() / 1_000_000.0,
						checked = true
					)
				},
				pushCommand = if (files.size < 2 && dir != null) {
					"adb push model.litertlm ${dir.absolutePath}/"
				} else {
					null
				}
			)
		}
	}

	fun onChecked(path: String, checked: Boolean) {
		if (_uiState.value.running) return
		_uiState.update { state ->
			state.copy(
				models = state.models.map { model ->
					if (model.path == path) model.copy(checked = checked) else model
				}
			)
		}
	}

	fun run() {
		val state = _uiState.value
		if (state.running) return
		val chosen = state.models.filter { it.checked }
		if (chosen.isEmpty()) return
		viewModelScope.launch(Dispatchers.Default) {
			_uiState.update {
				it.copy(running = true, status = null, probeDone = 0, probeTotal = 0, results = emptyList())
			}
			val context = getApplication<Application>().applicationContext
			for ((path) in chosen) {
				val label = File(path).nameWithoutExtension
				_uiState.update {
					it.copy(
						status = "Loading $label…",
						probeDone = 0,
						probeTotal = PROBES.size
					)
				}
				val column = try {
					val result = bench(
						context,
						File(path),
						onProbe = { done, total ->
							_uiState.update {
								it.copy(
									status = "Probe $done of $total",
									probeDone = done,
									probeTotal = total
								)
							}
						},
						onSpeed = {
							_uiState.update { it.copy(status = "Measuring speed…") }
						}
					)
					BenchColumn(name = result.name, bench = result)
				} catch (error: CancellationException) {
					throw error
				} catch (error: Throwable) {
					BenchColumn(name = File(path).name, failure = failureOf(error))
				}
				_uiState.update { it.copy(results = it.results + column) }
			}
			_uiState.update { it.copy(running = false, status = null, probeDone = 0, probeTotal = 0) }
		}
	}

	private fun failureOf(error: Throwable): String {
		val text = generateSequence(error) { it.cause }.joinToString(" ") { it.message.orEmpty() }
		val memory = generateSequence(error) { it.cause }.any { it is OutOfMemoryError } ||
			text.contains("memory", ignoreCase = true)
		return when {
			memory -> "Out of memory"
			text.contains("didn't load", ignoreCase = true) -> "Didn't load"
			else -> "Didn't finish"
		}
	}
}
