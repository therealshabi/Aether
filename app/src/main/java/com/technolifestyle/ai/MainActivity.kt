package com.technolifestyle.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.technolifestyle.ai.ui.theme.AITheme

class MainActivity : ComponentActivity() {

	private val viewModel: AIViewModel by viewModels()

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		enableEdgeToEdge()
		setContent {
			val systemDark = isSystemInDarkTheme()
			var darkThemeOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
			val isDarkTheme = darkThemeOverride ?: systemDark

			AITheme(darkTheme = isDarkTheme) {
				val uiState by viewModel.uiState.collectAsState()

				Scaffold(
					modifier = Modifier.fillMaxSize(),
					contentWindowInsets = WindowInsets.safeDrawing
				) { innerPadding ->
					PromptScreen(
						uiState = uiState,
						isDarkTheme = isDarkTheme,
						onToggleTheme = { darkThemeOverride = !isDarkTheme },
						onModelSelect = viewModel::onModelSelect,
						onLanguageSelect = viewModel::onLanguageSelect,
						onPromptChange = viewModel::onPromptChange,
						onSendClick = viewModel::sendPrompt,
						onCancel = viewModel::cancelStreaming,
						onClearChat = viewModel::clearConversation,
						contentPadding = innerPadding
					)
				}
			}
		}
	}
}
