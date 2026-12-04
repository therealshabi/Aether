package com.technolifestyle.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.ui.theme.AITheme
import com.technolifestyle.ai.ui.theme.LocalAiColors

private enum class AppTab { Chat, Sampling }

class MainActivity : ComponentActivity() {

	private val viewModel: AIViewModel by viewModels()
	private val samplingViewModel: SamplingPlaygroundViewModel by viewModels()

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		enableEdgeToEdge()
		setContent {
			val systemDark = isSystemInDarkTheme()
			var darkThemeOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
			val isDarkTheme = darkThemeOverride ?: systemDark

			AITheme(darkTheme = isDarkTheme) {
				val uiState by viewModel.uiState.collectAsState()
				val samplingState by samplingViewModel.uiState.collectAsState()
				var tab by rememberSaveable { mutableStateOf(AppTab.Chat) }

				Scaffold(
					modifier = Modifier.fillMaxSize(),
					contentWindowInsets = WindowInsets.safeDrawing
				) { innerPadding ->
					Column(modifier = Modifier.padding(innerPadding)) {
						AppTabSwitcher(
							selected = tab,
							onSelect = { tab = it },
							modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)
						)
						when (tab) {
							AppTab.Chat -> PromptScreen(
								uiState = uiState,
								isDarkTheme = isDarkTheme,
								onToggleTheme = { darkThemeOverride = !isDarkTheme },
								onModelSelect = viewModel::onModelSelect,
								onLanguageSelect = viewModel::onLanguageSelect,
								onPromptChange = viewModel::onPromptChange,
								onSendClick = viewModel::sendPrompt,
								onCancel = viewModel::cancelStreaming,
								onClearChat = viewModel::clearConversation,
								modifier = Modifier.weight(1f)
							)
							AppTab.Sampling -> SamplingPlaygroundScreen(
								uiState = samplingState,
								onTemperatureChange = samplingViewModel::onTemperatureChange,
								onTopKChange = samplingViewModel::onTopKChange,
								onTopPChange = samplingViewModel::onTopPChange,
								onPickTwenty = samplingViewModel::pickTwenty,
								modifier = Modifier.weight(1f)
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun AppTabSwitcher(
	selected: AppTab,
	onSelect: (AppTab) -> Unit,
	modifier: Modifier = Modifier
) {
	val aiColors = LocalAiColors.current
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(14.dp),
		color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Row(
			modifier = Modifier.padding(4.dp),
			horizontalArrangement = Arrangement.spacedBy(4.dp)
		) {
			AppTab.entries.forEach { tab ->
				val isSelected = tab == selected
				Box(
					modifier = Modifier
						.weight(1f)
						.clip(RoundedCornerShape(10.dp))
						.background(if (isSelected) aiColors.accent else Color.Transparent)
						.clickable(role = Role.Button) { onSelect(tab) }
						.padding(vertical = 9.dp),
					contentAlignment = Alignment.Center
				) {
					Text(
						text = if (tab == AppTab.Chat) "Chat" else "Sampling",
						style = MaterialTheme.typography.labelLarge,
						fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
						color = if (isSelected) {
							MaterialTheme.colorScheme.onPrimary
						} else {
							MaterialTheme.colorScheme.onSurfaceVariant
						}
					)
				}
			}
		}
	}
}
