package com.technolifestyle.ai.device

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.ai.DeviceFacts
import com.technolifestyle.ai.Fit
import com.technolifestyle.ai.LocalModel
import com.technolifestyle.ai.NanoStatus
import com.technolifestyle.ai.catalogue
import com.technolifestyle.ai.checkNano
import com.technolifestyle.ai.fitOf
import com.technolifestyle.ai.readDeviceFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RatedModel(val model: LocalModel, val fit: Fit)

data class DeviceUiState(
	val facts: DeviceFacts? = null,
	val nano: NanoStatus? = null,
	val models: List<RatedModel> = emptyList()
) {
	val biggestFit: RatedModel?
		get() = models.filter { it.fit == Fit.FITS }.maxByOrNull { it.model.fileGb }
}

class DeviceViewModel(app: Application) : AndroidViewModel(app) {
	private val _uiState = MutableStateFlow(DeviceUiState())
	val uiState: StateFlow<DeviceUiState> = _uiState.asStateFlow()

	init {
		val context = app.applicationContext
		viewModelScope.launch(Dispatchers.IO) {
			val facts = readDeviceFacts(context)
			_uiState.update {
				it.copy(
					facts = facts,
					models = catalogue.map { model -> RatedModel(model, fitOf(model, facts)) }
				)
			}
		}
		
		viewModelScope.launch(Dispatchers.IO) {
			_uiState.update { it.copy(nano = checkNano(context)) }
		}
	}
}
