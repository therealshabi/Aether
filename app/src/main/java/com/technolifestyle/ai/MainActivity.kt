package com.technolifestyle.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.chat.AIViewModel
import com.technolifestyle.ai.device.DeviceScreen
import com.technolifestyle.ai.device.DeviceViewModel
import com.technolifestyle.ai.chat.PromptScreen
import com.technolifestyle.ai.home.AppDestination
import com.technolifestyle.ai.bench.BenchScreen
import com.technolifestyle.ai.bench.BenchViewModel
import com.technolifestyle.ai.setup.ModelSetupScreen
import com.technolifestyle.ai.setup.ModelSetupViewModel
import com.technolifestyle.ai.harness.HarnessScreen
import com.technolifestyle.ai.harness.HarnessViewModel
import com.technolifestyle.ai.hybrid.CloudSettingsScreen
import com.technolifestyle.ai.hybrid.HybridChatScreen
import com.technolifestyle.ai.hybrid.HybridViewModel
import com.technolifestyle.ai.hybrid.RouteLogScreen
import com.technolifestyle.ai.localchat.LocalChatScreen
import com.technolifestyle.ai.localchat.LocalChatViewModel
import com.technolifestyle.ai.localchat.NewChatButton
import com.technolifestyle.ai.interview.InterviewRoute
import com.technolifestyle.ai.interview.InterviewStep
import com.technolifestyle.ai.interview.InterviewViewModel
import com.technolifestyle.ai.home.DestinationBar
import com.technolifestyle.ai.home.HomeScreen
import com.technolifestyle.ai.home.HomeTools
import com.technolifestyle.ai.quiz.HowToPlayButton
import com.technolifestyle.ai.quiz.QuizRoute
import com.technolifestyle.ai.quiz.QuizViewModel
import com.technolifestyle.ai.roast.RoastScreen
import com.technolifestyle.ai.roast.RoastViewModel
import com.technolifestyle.ai.sampling.SamplingPlaygroundScreen
import com.technolifestyle.ai.summary.SummaryScreen
import com.technolifestyle.ai.summary.SummaryViewModel
import com.technolifestyle.ai.sampling.SamplingPlaygroundViewModel
import com.technolifestyle.ai.ui.theme.AITheme

class MainActivity : ComponentActivity() {

	private val viewModel: AIViewModel by viewModels()
	private val samplingViewModel: SamplingPlaygroundViewModel by viewModels()
	private val roastViewModel: RoastViewModel by viewModels()
	private val interviewViewModel: InterviewViewModel by viewModels()
	private val quizViewModel: QuizViewModel by viewModels()
	private val deviceViewModel: DeviceViewModel by viewModels()
	private val summaryViewModel: SummaryViewModel by viewModels()
	private val localChatViewModel: LocalChatViewModel by viewModels()
	private val benchViewModel: BenchViewModel by viewModels()
	private val modelSetupViewModel: ModelSetupViewModel by viewModels()
	private val harnessViewModel: HarnessViewModel by viewModels()
	private val hybridViewModel: HybridViewModel by viewModels()

	override fun onStart() {
		super.onStart()
		hybridViewModel.onForeground()
	}

	override fun onStop() {
		hybridViewModel.onBackground()
		super.onStop()
	}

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
				val quizState by quizViewModel.uiState.collectAsState()
				val deviceState by deviceViewModel.uiState.collectAsState()
				val summaryState by summaryViewModel.uiState.collectAsState()
				val localChatState by localChatViewModel.uiState.collectAsState()
				val benchState by benchViewModel.uiState.collectAsState()
				val modelSetupState by modelSetupViewModel.uiState.collectAsState()
				val harnessState by harnessViewModel.uiState.collectAsState()
				val hybridState by hybridViewModel.uiState.collectAsState()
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

				val back = {
					if (destination == AppDestination.CloudSettings || destination == AppDestination.RouteLog) {
						destinationName = AppDestination.Hybrid.name
					} else {
						openHome()
					}
				}
				BackHandler(enabled = destination != AppDestination.Home, onBack = back)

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
								title = when (destination) {
									AppDestination.CloudSettings -> "Use the cloud"
									AppDestination.RouteLog -> "Route log"
									else -> HomeTools.first { it.destination == destination }.title
								},
								onBack = back,
								modifier = Modifier.weight(1f),
								action = when (destination) {
									AppDestination.Quiz -> {
										{ HowToPlayButton() }
									}
									AppDestination.LocalChat -> {
										{ NewChatButton(onClick = localChatViewModel::newChat) }
									}
									AppDestination.Hybrid -> {
										{
											Row {
												TextButton(onClick = { openDestination(AppDestination.CloudSettings) }) {
													Text("Settings")
												}
												TextButton(onClick = { openDestination(AppDestination.RouteLog) }) {
													Text("Log")
												}
											}
										}
									}
									else -> null
								}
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
										onRetryTurn = viewModel::retryTurn,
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

									AppDestination.Quiz -> QuizRoute(
										uiState = quizState,
										isDarkTheme = isDarkTheme,
										onTopic = quizViewModel::onTopic,
										onCustomTopic = quizViewModel::onCustomTopic,
										onNotes = quizViewModel::onNotes,
										studyTopic = interviewState.studyNext.trim(),
										onStudy = { quizViewModel.start(interviewState.studyNext, useNotes = false) },
										onStart = {
											val topic = quizState.customTopic.trim().ifEmpty { quizState.selectedTopic }
											quizViewModel.start(topic)
										},
										onPick = quizViewModel::answer,
										onFifty = quizViewModel::useFifty,
										onAsk = quizViewModel::askAi,
										onDip = quizViewModel::useDip,
										onReport = quizViewModel::report,
										onContinue = quizViewModel::continueGame,
										onPlayAgain = quizViewModel::playAgain,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Device -> DeviceScreen(
										state = deviceState,
										modifier = Modifier.weight(1f)
									)

									AppDestination.LocalChat -> LocalChatScreen(
										state = localChatState,
										onLoad = localChatViewModel::load,
										onDraft = localChatViewModel::onDraft,
										onSend = localChatViewModel::send,
										onStop = localChatViewModel::stop,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Bench -> BenchScreen(
										state = benchState,
										onChecked = benchViewModel::onChecked,
										onRun = benchViewModel::run,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Harness -> HarnessScreen(
										state = harnessState,
										onChecked = harnessViewModel::onChecked,
										onRuns = harnessViewModel::onRuns,
										onRun = harnessViewModel::run,
										onStop = harnessViewModel::stop,
										modifier = Modifier.weight(1f)
									)

									AppDestination.ModelSetup -> ModelSetupScreen(
										state = modelSetupState,
										onWifiOnly = modelSetupViewModel::onWifiOnly,
										onDownload = modelSetupViewModel::download,
										onCancel = modelSetupViewModel::cancel,
										onStartChat = {
											localChatViewModel.load()
											openDestination(AppDestination.LocalChat)
										},
										modifier = Modifier.weight(1f)
									)

									AppDestination.Hybrid -> HybridChatScreen(
										state = hybridState,
										onKind = hybridViewModel::onKind,
										onPrompt = hybridViewModel::onPrompt,
										onPrivate = hybridViewModel::onPrivate,
										onSend = hybridViewModel::send,
										onOpenSettings = { openDestination(AppDestination.CloudSettings) },
										onOpenDownload = { openDestination(AppDestination.ModelSetup) },
										modifier = Modifier.weight(1f)
									)

									AppDestination.CloudSettings -> CloudSettingsScreen(
										policy = hybridState.policy,
										onPolicy = hybridViewModel::onPolicy,
										modifier = Modifier.weight(1f)
									)

									AppDestination.RouteLog -> RouteLogScreen(
										decisions = hybridState.decisions,
										modifier = Modifier.weight(1f)
									)

									AppDestination.Summary -> SummaryScreen(
										state = summaryState,
										onArticleChange = summaryViewModel::onArticleChange,
										onCloudAllowed = summaryViewModel::onCloudAllowed,
										onSummarise = summaryViewModel::summarise,
										onCancel = summaryViewModel::cancel,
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
	action: (@Composable () -> Unit)? = null,
	content: @Composable () -> Unit
) {
	Column(modifier = modifier) {
		DestinationBar(
			title = title,
			onBack = onBack,
			modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp),
			action = action
		)
		content()
	}
}
