package com.technolifestyle.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.chat.AIViewModel
import com.technolifestyle.ai.chat.PromptScreen
import com.technolifestyle.ai.home.AppDestination
import com.technolifestyle.ai.interview.InterviewRoute
import com.technolifestyle.ai.interview.InterviewStep
import com.technolifestyle.ai.interview.InterviewViewModel
import com.technolifestyle.ai.home.DestinationBar
import com.technolifestyle.ai.home.HomeScreen
import com.technolifestyle.ai.home.HomeTools
import com.technolifestyle.ai.roast.RoastScreen
import com.technolifestyle.ai.roast.RoastViewModel
import com.technolifestyle.ai.sampling.SamplingPlaygroundScreen
import com.technolifestyle.ai.sampling.SamplingPlaygroundViewModel
import com.technolifestyle.ai.ui.theme.AITheme

class MainActivity : ComponentActivity() {

	private val viewModel: AIViewModel by viewModels()
	private val samplingViewModel: SamplingPlaygroundViewModel by viewModels()
	private val roastViewModel: RoastViewModel by viewModels()
	private val interviewViewModel: InterviewViewModel by viewModels()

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
				val roastState by roastViewModel.uiState.collectAsState()
				val interviewState by interviewViewModel.uiState.collectAsState()
				var destinationName by rememberSaveable { mutableStateOf(AppDestination.Home.name) }
				var askToResume by rememberSaveable { mutableStateOf(false) }
				val destination = AppDestination.valueOf(destinationName)
				val openHome = {
					askToResume = false
					destinationName = AppDestination.Home.name
				}
				val openDestination = { next: AppDestination ->
					askToResume = next == AppDestination.Interview &&
						interviewState.step != InterviewStep.Setup
					destinationName = next.name
				}

				BackHandler(enabled = destination != AppDestination.Home, onBack = openHome)

				Scaffold(
					modifier = Modifier.fillMaxSize(),
					contentWindowInsets = WindowInsets.safeDrawing
				) { innerPadding ->
					Column(
						modifier = Modifier
							.fillMaxSize()
							.padding(innerPadding)
							.consumeWindowInsets(innerPadding)
					) {
						when (destination) {
							AppDestination.Home -> HomeScreen(
								isDarkTheme = isDarkTheme,
								onToggleTheme = { darkThemeOverride = !isDarkTheme },
								onOpen = openDestination,
								modifier = Modifier.weight(1f)
							)

							else -> ToolScreen(
								title = HomeTools.first { it.destination == destination }.title,
								onBack = openHome,
								modifier = Modifier.weight(1f)
							) {
								when (destination) {
									AppDestination.Chat -> PromptScreen(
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

									AppDestination.Sampling -> SamplingPlaygroundScreen(
										uiState = samplingState,
										onTemperatureChange = samplingViewModel::onTemperatureChange,
										onTopKChange = samplingViewModel::onTopKChange,
										onTopPChange = samplingViewModel::onTopPChange,
										onPickTwenty = samplingViewModel::pickTwenty,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Roast -> RoastScreen(
										uiState = roastState,
										onCodeChange = roastViewModel::onCodeChange,
										onStyleChange = roastViewModel::onStyleChange,
										onRoast = roastViewModel::roast,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Interview -> InterviewRoute(
										uiState = interviewState,
										isDarkTheme = isDarkTheme,
										onTopic = interviewViewModel::onTopic,
										onLevel = interviewViewModel::onLevel,
										onStart = interviewViewModel::start,
										onDraftChange = interviewViewModel::onDraftChange,
										onSubmit = interviewViewModel::submit,
										onBeginDictation = interviewViewModel::beginDictation,
										onFinishDictation = interviewViewModel::finishDictation,
										onRetry = interviewViewModel::retry,
										onNewInterview = {
											askToResume = false
											interviewViewModel.newInterview()
										},
										showResumeChoice = askToResume,
										onResume = { askToResume = false },
										modifier = Modifier.weight(1f)
									)

									AppDestination.Home -> Unit
								}
							}
						}
					}
				}
			}
		}
	}
}

@Composable
private fun ToolScreen(
	title: String,
	onBack: () -> Unit,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit
) {
	Column(modifier = modifier) {
		DestinationBar(
			title = title,
			onBack = onBack,
			modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)
		)
		content()
	}
}
