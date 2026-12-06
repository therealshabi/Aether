package com.technolifestyle.ai.interview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
import androidx.core.content.FileProvider
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CardShape = RoundedCornerShape(16.dp)

@Immutable
private data class NotebookColors(
	val background: Color,
	val text: Color,
	val primary: Color,
	val onPrimary: Color,
	val accent: Color,
	val warning: Color,
	val card: Color,
	val border: Color,
	val muted: Color
)

private val LightNotebook = NotebookColors(
	background = Color(0xFFFBF7EE),
	text = Color(0xFF073042),
	primary = Color(0xFF157447),
	onPrimary = Color(0xFFFBF7EE),
	accent = Color(0xFF2747D4),
	warning = Color(0xFFB3541E),
	card = Color(0xFFFFFCF7),
	border = Color(0x33073042),
	muted = Color(0xFF3E5C66)
)

private val DarkNotebook = NotebookColors(
	background = Color(0xFF121816),
	text = Color(0xFFE7F0EA),
	primary = Color(0xFF3DDC97),
	onPrimary = Color(0xFF06281A),
	accent = Color(0xFF9BB0FF),
	warning = Color(0xFFE39A72),
	card = Color(0xFF1C2420),
	border = Color(0x33E7F0EA),
	muted = Color(0xFFB7C6BE)
)

private val LocalNotebook = staticCompositionLocalOf { LightNotebook }

@Composable
private fun NotebookTheme(
	darkTheme: Boolean,
	content: @Composable () -> Unit
) {
	val notebook = if (darkTheme) DarkNotebook else LightNotebook
	val scheme = if (darkTheme) {
		darkColorScheme(
			primary = notebook.primary,
			onPrimary = notebook.onPrimary,
			background = notebook.background,
			onBackground = notebook.text,
			surface = notebook.card,
			onSurface = notebook.text
		)
	} else {
		lightColorScheme(
			primary = notebook.primary,
			onPrimary = notebook.onPrimary,
			background = notebook.background,
			onBackground = notebook.text,
			surface = notebook.card,
			onSurface = notebook.text
		)
	}
	
	MaterialTheme(colorScheme = scheme) {
		CompositionLocalProvider(LocalNotebook provides notebook, content = content)
	}
}

@Composable
fun InterviewRoute(
	uiState: InterviewUiState,
	isDarkTheme: Boolean,
	onTopic: (String) -> Unit,
	onLevel: (String) -> Unit,
	onStart: () -> Unit,
	onDraftChange: (String) -> Unit,
	onSubmit: () -> Unit,
	onBeginDictation: () -> Unit,
	onFinishDictation: () -> Unit,
	onRetry: () -> Unit,
	onNewInterview: () -> Unit,
	showResumeChoice: Boolean,
	onResume: () -> Unit,
	modifier: Modifier = Modifier
) {
	NotebookTheme(darkTheme = isDarkTheme) {
		if (showResumeChoice && uiState.step != InterviewStep.Setup) {
			ResumeScreen(
				state = uiState,
				onResume = onResume,
				onStartOver = onNewInterview,
				modifier = modifier
			)
			return@NotebookTheme
		}
		when (uiState.step) {
			InterviewStep.Setup -> SetupScreen(
				state = uiState,
				onTopic = onTopic,
				onLevel = onLevel,
				onStart = onStart,
				modifier = modifier
			)

			InterviewStep.Session -> SessionScreen(
				state = uiState,
				onDraftChange = onDraftChange,
				onSend = onSubmit,
				onBeginDictation = onBeginDictation,
				onFinishDictation = onFinishDictation,
				onRetry = onRetry,
				onRestart = onNewInterview,
				modifier = modifier
			)

			InterviewStep.Scorecard -> ScorecardScreen(
				state = uiState,
				onNewInterview = onNewInterview,
				modifier = modifier
			)
		}
	}
}

@Composable
private fun SetupScreen(
	state: InterviewUiState,
	onTopic: (String) -> Unit,
	onLevel: (String) -> Unit,
	onStart: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
	) {
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState())
				.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Text(
				text = "Ready for your interview?",
				style = titleStyle(colors)
			)
			Text(text = "Topic", style = bodyStyle(colors.text))
			ChoiceChips(
				options = InterviewTopics,
				selected = state.selectedTopic,
				onSelect = onTopic
			)
			Text(text = "Level", style = bodyStyle(colors.text))
			ChoiceChips(
				options = InterviewLevels,
				selected = state.selectedLevel,
				onSelect = onLevel
			)
		}
		Button(
			onClick = onStart,
			modifier = Modifier
				.fillMaxWidth()
				.padding(16.dp)
				.height(48.dp),
			shape = CardShape,
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.primary,
				contentColor = colors.onPrimary
			)
		) {
			Text(text = "Start interview", style = bodyStyle(colors.onPrimary))
		}
	}
}

@Composable
private fun ChoiceChips(
	options: List<String>,
	selected: String,
	onSelect: (String) -> Unit
) {
	val colors = LocalNotebook.current
	FlowRow(
		horizontalArrangement = Arrangement.spacedBy(12.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		options.forEach { option ->
			val isSelected = option == selected
			FilterChip(
				selected = isSelected,
				onClick = { onSelect(option) },
				label = {
					Text(
						text = option,
						style = bodyStyle(if (isSelected) colors.primary else colors.text)
					)
				},
				modifier = Modifier.heightIn(min = 48.dp),
				shape = CardShape,
				border = FilterChipDefaults.filterChipBorder(
					enabled = true,
					selected = isSelected,
					borderColor = colors.border,
					selectedBorderColor = colors.primary,
					borderWidth = 1.dp,
					selectedBorderWidth = 1.dp
				),
				colors = FilterChipDefaults.filterChipColors(
					containerColor = colors.card,
					labelColor = colors.text,
					selectedContainerColor = colors.primary.copy(alpha = 0.12f),
					selectedLabelColor = colors.primary
				)
			)
		}
	}
}

@Composable
private fun SessionScreen(
	state: InterviewUiState,
	onDraftChange: (String) -> Unit,
	onSend: () -> Unit,
	onBeginDictation: () -> Unit,
	onFinishDictation: () -> Unit,
	onRetry: () -> Unit,
	onRestart: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
	) {
		val transcript = rememberScrollState()
		LaunchedEffect(state.messages.size, state.isWaiting) {
			withFrameMillis { }
			transcript.scrollTo(transcript.maxValue)
		}
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(transcript)
				.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(
					text = "Question ${state.questionNumber} of ${state.questionTotal}",
					style = titleStyle(colors).copy(fontSize = 28.sp, lineHeight = 34.sp),
					modifier = Modifier.weight(1f)
				)
				Text(
					text = "Restart",
					modifier = Modifier
						.clip(RoundedCornerShape(8.dp))
						.clickable(role = Role.Button, onClick = onRestart)
						.padding(horizontal = 8.dp, vertical = 12.dp),
					style = bodyStyle(colors.accent)
				)
			}
			StepBar(filled = state.questionNumber, total = state.questionTotal)
			Text(text = state.tokenLabel, style = bodyStyle(colors.muted))
			RequestBars(fractions = state.requestFractions)
			state.messages.forEach { message ->
				MessageCard(message)
			}
			if (state.isWaiting) {
				WaitingDots()
			}
		}
		state.errorMessage?.let { message ->
			Column(
				modifier = Modifier.padding(horizontal = 16.dp),
				verticalArrangement = Arrangement.spacedBy(12.dp)
			) {
				Text(text = message, style = bodyStyle(colors.warning))
				if (!state.isWaiting) {
					OutlinedButton(
						onClick = onRetry,
						modifier = Modifier
							.fillMaxWidth()
							.height(48.dp),
						shape = CardShape,
						border = BorderStroke(1.dp, colors.border)
					) {
						Text(text = "Retry", style = bodyStyle(colors.text))
					}
				}
			}
		}
		AnswerBar(
			draft = state.draft,
			canSend = state.draft.isNotBlank() &&
				!state.isWaiting &&
				!state.isListening &&
				!state.isTranscribing,
			canDictate = !state.isWaiting && !state.isTranscribing,
			isListening = state.isListening,
			status = when {
				state.isListening -> "Listening… tap the mic when you finish"
				state.isTranscribing -> "Writing what you said…"
				else -> state.dictateError
			},
			statusIsError = state.dictateError != null && !state.isListening && !state.isTranscribing,
			onDraftChange = onDraftChange,
			onBeginDictation = onBeginDictation,
			onFinishDictation = onFinishDictation,
			onSend = onSend
		)
	}
}

@Composable
private fun StepBar(filled: Int, total: Int) {
	val colors = LocalNotebook.current
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		repeat(total) { index ->
			Box(
				modifier = Modifier
					.weight(1f)
					.height(8.dp)
					.clip(RoundedCornerShape(4.dp))
					.background(if (index < filled) colors.primary else colors.border)
			)
		}
	}
}

@Composable
private fun RequestBars(fractions: List<Float>) {
	val colors = LocalNotebook.current
	Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
		fractions.forEach { fraction ->
			val fill by animateFloatAsState(
				targetValue = fraction.coerceIn(0f, 1f),
				animationSpec = tween(durationMillis = 700),
				label = "request"
			)
			Box(
				modifier = Modifier
					.width(36.dp)
					.height(8.dp)
					.clip(RoundedCornerShape(4.dp))
					.background(colors.border)
			) {
				Box(
					modifier = Modifier
						.fillMaxWidth(fill)
						.height(8.dp)
						.background(colors.accent)
				)
			}
		}
	}
}

@Composable
private fun MessageCard(message: InterviewMessage) {
	val colors = LocalNotebook.current
	val mine = message.speaker == Speaker.Me
	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
	) {
		Surface(
			modifier = Modifier.fillMaxWidth(0.86f),
			shape = CardShape,
			color = if (mine) colors.primary else colors.card,
			border = if (mine) null else BorderStroke(1.dp, colors.border),
			shadowElevation = 0.dp
		) {
			if (mine) {
				Text(
					text = message.text,
					modifier = Modifier.padding(14.dp),
					style = bodyStyle(colors.onPrimary)
				)
			} else {
				SelectionContainer {
					Text(
						text = message.text,
						modifier = Modifier.padding(14.dp),
						style = bodyStyle(colors.text)
					)
				}
			}
		}
	}
}

@Composable
private fun WaitingDots() {
	val colors = LocalNotebook.current
	val transition = rememberInfiniteTransition(label = "dots")
	Row(
		modifier = Modifier
			.clip(CardShape)
			.background(colors.card)
			.padding(horizontal = 16.dp, vertical = 14.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		repeat(3) { index ->
			val alpha by transition.animateFloat(
				initialValue = 0.25f,
				targetValue = 1f,
				animationSpec = infiniteRepeatable(
					animation = tween(
						durationMillis = 420,
						delayMillis = index * 140,
						easing = LinearEasing
					),
					repeatMode = RepeatMode.Reverse
				),
				label = "dot$index"
			)
			Box(
				modifier = Modifier
					.size(8.dp)
					.clip(CircleShape)
					.background(colors.primary.copy(alpha = alpha))
			)
		}
	}
}

@Composable
private fun ResumeScreen(
	state: InterviewUiState,
	onResume: () -> Unit,
	onStartOver: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	val place = when (state.step) {
		InterviewStep.Scorecard -> "The scorecard is ready."
		else -> "Question ${state.questionNumber} of ${state.questionTotal} is in progress."
	}
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Text(text = "Continue this interview?", style = titleStyle(colors))
		Text(
			text = "${state.selectedTopic} · ${state.selectedLevel}. $place",
			style = bodyStyle(colors.text)
		)
		Spacer(Modifier.weight(1f))
		Button(
			onClick = onResume,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = CardShape,
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.primary,
				contentColor = colors.onPrimary
			)
		) {
			Text(text = "Resume", style = bodyStyle(colors.onPrimary))
		}
		OutlinedButton(
			onClick = onStartOver,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = CardShape,
			border = BorderStroke(1.dp, colors.border)
		) {
			Text(text = "Start over", style = bodyStyle(colors.text))
		}
	}
}

@Composable
private fun AnswerBar(
	draft: String,
	canSend: Boolean,
	canDictate: Boolean,
	isListening: Boolean,
	status: String?,
	statusIsError: Boolean,
	onDraftChange: (String) -> Unit,
	onBeginDictation: () -> Unit,
	onFinishDictation: () -> Unit,
	onSend: () -> Unit
) {
	val colors = LocalNotebook.current
	val context = LocalContext.current
	val focusManager = LocalFocusManager.current
	val keyboard = LocalSoftwareKeyboardController.current
	var permissionNote by remember { mutableStateOf<String?>(null) }
	val permissionLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.RequestPermission()
	) { granted ->
		if (granted) {
			permissionNote = null
			onBeginDictation()
		} else {
			permissionNote = "Microphone permission is needed to dictate an answer."
		}
	}
	val note = permissionNote ?: status
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 12.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		if (note != null) {
			val noteColor = if (permissionNote != null || statusIsError) colors.warning else colors.muted
			Text(text = note, style = bodyStyle(noteColor))
		}
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalAlignment = Alignment.Bottom
		) {
			OutlinedTextField(
				value = draft,
				onValueChange = onDraftChange,
				modifier = Modifier.weight(1f),
				textStyle = bodyStyle(colors.text),
				placeholder = { Text(text = "Your answer", style = bodyStyle(colors.muted)) },
				minLines = 1,
				maxLines = 5,
				shape = RoundedCornerShape(24.dp),
				colors = OutlinedTextFieldDefaults.colors(
					focusedTextColor = colors.text,
					unfocusedTextColor = colors.text,
					focusedBorderColor = colors.primary,
					unfocusedBorderColor = colors.border,
					cursorColor = colors.primary,
					focusedContainerColor = colors.card,
					unfocusedContainerColor = colors.card
				)
			)
			ComposerIcon(
				description = if (isListening) "Stop and write the answer" else "Speak your answer",
				background = if (isListening) colors.warning else colors.card,
				border = if (isListening) null else colors.border,
				enabled = canDictate,
				onClick = {
					if (isListening) {
						onFinishDictation()
						return@ComposerIcon
					}
					val allowed = ContextCompat.checkSelfPermission(
						context,
						Manifest.permission.RECORD_AUDIO
					) == PackageManager.PERMISSION_GRANTED
					if (allowed) onBeginDictation() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
				}
			) {
				MicGlyph(
					tint = when {
						isListening -> colors.onPrimary
						canDictate -> colors.text
						else -> colors.muted
					}
				)
			}
			ComposerIcon(
				description = "Send",
				background = if (canSend) colors.primary else colors.primary.copy(alpha = 0.35f),
				border = null,
				enabled = canSend,
				onClick = {
					focusManager.clearFocus()
					keyboard?.hide()
					onSend()
				}
			) {
				SendGlyph(tint = colors.onPrimary)
			}
		}
	}
}

@Composable
private fun ComposerIcon(
	description: String,
	background: Color,
	border: Color?,
	enabled: Boolean,
	onClick: () -> Unit,
	glyph: @Composable () -> Unit
) {
	Box(
		modifier = Modifier
			.size(48.dp)
			.clip(CircleShape)
			.background(background)
			.then(
				if (border != null) {
					Modifier.border(1.dp, border, CircleShape)
				} else {
					Modifier
				}
			)
			.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
			.semantics { contentDescription = description },
		contentAlignment = Alignment.Center
	) {
		glyph()
	}
}

@Composable
private fun SendGlyph(tint: Color) {
	Canvas(modifier = Modifier.size(22.dp)) {
		val path = Path().apply {
			moveTo(size.width * 0.08f, size.height * 0.86f)
			lineTo(size.width * 0.92f, size.height * 0.50f)
			lineTo(size.width * 0.08f, size.height * 0.14f)
			lineTo(size.width * 0.08f, size.height * 0.42f)
			lineTo(size.width * 0.58f, size.height * 0.50f)
			lineTo(size.width * 0.08f, size.height * 0.58f)
			close()
		}
		drawPath(path, tint)
	}
}

@Composable
private fun MicGlyph(tint: Color) {
	Canvas(modifier = Modifier.size(22.dp)) {
		drawRoundRect(
			color = tint,
			topLeft = Offset(size.width * 0.34f, size.height * 0.06f),
			size = Size(size.width * 0.32f, size.height * 0.48f),
			cornerRadius = CornerRadius(size.width * 0.16f, size.width * 0.16f)
		)
		drawArc(
			color = tint,
			startAngle = 0f,
			sweepAngle = 180f,
			useCenter = false,
			topLeft = Offset(size.width * 0.18f, size.height * 0.28f),
			size = Size(size.width * 0.64f, size.height * 0.42f),
			style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
		)
		drawLine(
			color = tint,
			start = Offset(size.width * 0.50f, size.height * 0.70f),
			end = Offset(size.width * 0.50f, size.height * 0.86f),
			strokeWidth = 1.8.dp.toPx(),
			cap = StrokeCap.Round
		)
		drawLine(
			color = tint,
			start = Offset(size.width * 0.34f, size.height * 0.86f),
			end = Offset(size.width * 0.66f, size.height * 0.86f),
			strokeWidth = 1.8.dp.toPx(),
			cap = StrokeCap.Round
		)
	}
}

@Composable
private fun ScorecardScreen(
	state: InterviewUiState,
	onNewInterview: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val scorecardLayer = rememberGraphicsLayer()
	var shareError by remember { mutableStateOf<String?>(null) }
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
			.verticalScroll(rememberScrollState())
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Box(Modifier.fillMaxWidth()) {
			ScorecardBody(
				state = state,
				trim = true,
				modifier = Modifier
					.clearAndSetSemantics { }
					.drawWithContent {
						scorecardLayer.record(size = size.toIntSize()) {
							this@drawWithContent.drawContent()
						}
					}
			)
			ScorecardBody(state = state, trim = false)
		}
		shareError?.let { message ->
			Text(text = message, style = bodyStyle(colors.warning))
		}
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			OutlinedButton(
				onClick = {
					scope.launch {
						shareError = null
						try {
							shareScorecard(context, scorecardLayer)
						} catch (error: Exception) {
							shareError = error.localizedMessage ?: "Could not share the scorecard."
						}
					}
				},
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = CardShape,
				border = BorderStroke(1.dp, colors.border)
			) {
				Text(text = "Share", style = bodyStyle(colors.text))
			}
			Button(
				onClick = onNewInterview,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = CardShape,
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.primary,
					contentColor = colors.onPrimary
				)
			) {
				Text(text = "Restart", style = bodyStyle(colors.onPrimary))
			}
		}
	}
}

@Composable
private fun ScorecardBody(
	state: InterviewUiState,
	trim: Boolean,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	val bodyLines = if (trim) 5 else Int.MAX_VALUE
	Column(
		modifier = modifier
			.fillMaxWidth()
			.background(colors.background)
			.padding(if (trim) 16.dp else 0.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		if (state.hasVerdict) {
			val animated = remember(trim) { Animatable(if (trim) state.score.toFloat() else 0f) }
			LaunchedEffect(state.score, trim) {
				if (trim) {
					animated.snapTo(state.score.toFloat())
				} else {
					animated.snapTo(0f)
					animated.animateTo(state.score.toFloat(), tween(durationMillis = 900))
				}
			}
			val shownScore = if (trim) state.score else animated.value.roundToInt()
			Text(
				text = "$shownScore/10",
				style = TextStyle(
					fontSize = 72.sp,
					lineHeight = 76.sp,
					fontWeight = FontWeight.SemiBold,
					color = colors.primary
				)
			)
			NoteCard(title = "Strongest answer", body = state.strongest, titleColor = colors.primary, maxLines = bodyLines)
			NoteCard(title = "Weakest answer", body = state.weakest, titleColor = colors.warning, maxLines = bodyLines)
			NoteCard(title = "Study next", body = state.studyNext, titleColor = colors.accent, maxLines = bodyLines)
		} else {
			Text(
				text = state.fullReply,
				style = bodyStyle(colors.text),
				maxLines = bodyLines,
				overflow = TextOverflow.Ellipsis
			)
		}
		Text(text = state.tokenLabel, style = bodyStyle(colors.muted))
		ComparisonCard(state, maxLines = bodyLines)
		Text(
			text = "Interviewed by my own AI app · #31DaysOfAndroidAI",
			modifier = Modifier.fillMaxWidth(),
			style = bodyStyle(colors.muted),
			textAlign = TextAlign.Center
		)
	}
}

@Composable
private fun rememberGraphicsLayer(): GraphicsLayer {
	val graphicsContext = LocalGraphicsContext.current
	val layer = remember { graphicsContext.createGraphicsLayer() }
	DisposableEffect(layer) {
		onDispose { graphicsContext.releaseGraphicsLayer(layer) }
	}
	return layer
}

private suspend fun shareScorecard(
	context: android.content.Context,
	layer: GraphicsLayer
) {
	val image = layer.toImageBitmap().asAndroidBitmap()
	val bitmap = image.copy(Bitmap.Config.ARGB_8888, false)
	val directory = File(context.cacheDir, "interviews").apply { mkdirs() }
	val file = File(directory, "interview-${System.currentTimeMillis()}.png")
	withContext(Dispatchers.IO) {
		FileOutputStream(file).use { stream ->
			if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
				error("Could not save the scorecard.")
			}
		}
	}
	
	val uri = FileProvider.getUriForFile(
		context,
		"${context.packageName}.fileprovider",
		file
	)
	
	val share = Intent(Intent.ACTION_SEND).apply {
		type = "image/png"
		putExtra(Intent.EXTRA_STREAM, uri)
		clipData = ClipData.newRawUri("Interview", uri)
		addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	}
	val resolved = context.packageManager.queryIntentActivities(
		share,
		PackageManager.MATCH_DEFAULT_ONLY
	)
	for (info in resolved) {
		context.grantUriPermission(
			info.activityInfo.packageName,
			uri,
			Intent.FLAG_GRANT_READ_URI_PERMISSION
		)
	}
	context.startActivity(Intent.createChooser(share, "Share interview"))
}

@Composable
private fun NoteCard(
	title: String,
	body: String,
	titleColor: Color,
	maxLines: Int = Int.MAX_VALUE
) {
	val colors = LocalNotebook.current
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = CardShape,
		color = colors.card,
		border = BorderStroke(1.dp, colors.border),
		shadowElevation = 0.dp
	) {
		Column(
			modifier = Modifier.padding(14.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp)
		) {
			Text(text = title, style = bodyStyle(titleColor).copy(fontWeight = FontWeight.SemiBold))
			Text(
				text = body,
				style = bodyStyle(colors.text),
				maxLines = maxLines,
				overflow = TextOverflow.Ellipsis
			)
		}
	}
}

@Composable
private fun ComparisonCard(
	state: InterviewUiState,
	maxLines: Int = Int.MAX_VALUE
) {
	val colors = LocalNotebook.current
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = CardShape,
		color = colors.card,
		border = BorderStroke(1.dp, colors.border),
		shadowElevation = 0.dp
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(14.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp)
		) {
			MemoryColumn(
				title = "Full memory",
				usage = state.fullMemoryTokens,
				body = state.fullReply,
				maxLines = maxLines,
				modifier = Modifier.weight(1f)
			)
			MemoryColumn(
				title = "Last 3 turns",
				usage = state.recentTokens,
				body = state.shortReply,
				maxLines = maxLines,
				modifier = Modifier.weight(1f)
			)
		}
	}
}

@Composable
private fun MemoryColumn(
	title: String,
	usage: String,
	body: String,
	maxLines: Int = Int.MAX_VALUE,
	modifier: Modifier = Modifier
) {
	val colors = LocalNotebook.current
	Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Text(text = title, style = bodyStyle(colors.muted))
		if (usage.isNotBlank()) {
			Text(text = usage, style = bodyStyle(colors.text).copy(fontWeight = FontWeight.SemiBold))
		}
		Text(
			text = body,
			style = bodyStyle(colors.text),
			maxLines = maxLines,
			overflow = TextOverflow.Ellipsis
		)
	}
}

private fun titleStyle(colors: NotebookColors) = TextStyle(
	fontSize = 32.sp,
	lineHeight = 38.sp,
	fontWeight = FontWeight.SemiBold,
	color = colors.text
)

private fun bodyStyle(color: Color) = TextStyle(
	fontSize = 16.sp,
	lineHeight = 22.sp,
	fontWeight = FontWeight.Normal,
	color = color
)

@Preview(name = "Setup light", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun SetupLightPreview() {
	NotebookTheme(darkTheme = false) {
		SetupScreen(
			state = previewSetup(),
			onTopic = {},
			onLevel = {},
			onStart = {}
		)
	}
}

@Preview(name = "Setup dark", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun SetupDarkPreview() {
	NotebookTheme(darkTheme = true) {
		SetupScreen(
			state = previewSetup(),
			onTopic = {},
			onLevel = {},
			onStart = {}
		)
	}
}

@Preview(name = "Interview light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SessionLightPreview() {
	NotebookTheme(darkTheme = false) {
		SessionScreen(
			state = previewSession().copy(isWaiting = true),
			onDraftChange = {},
			onSend = {},
			onBeginDictation = {},
			onFinishDictation = {},
			onRetry = {},
			onRestart = {}
		)
	}
}

@Preview(name = "Interview dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun SessionDarkPreview() {
	NotebookTheme(darkTheme = true) {
		SessionScreen(
			state = previewSession().copy(isWaiting = true),
			onDraftChange = {},
			onSend = {},
			onBeginDictation = {},
			onFinishDictation = {},
			onRetry = {},
			onRestart = {}
		)
	}
}

@Preview(name = "Scorecard light", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun ScorecardLightPreview() {
	NotebookTheme(darkTheme = false) {
		ScorecardScreen(
			state = previewScorecard(),
			onNewInterview = {}
		)
	}
}

@Preview(name = "Scorecard dark", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun ScorecardDarkPreview() {
	NotebookTheme(darkTheme = true) {
		ScorecardScreen(
			state = previewScorecard(),
			onNewInterview = {}
		)
	}
}

private fun previewSetup() = freshInterview()

private fun previewSession() = freshInterview().copy(
	step = InterviewStep.Session,
	questionNumber = 3,
	tokenLabel = "1,240 tokens · $0.0009",
	requestFractions = listOf(0.38f, 0.62f, 0.5f, 0.86f),
	messages = listOf(
		InterviewMessage(
			speaker = Speaker.Interviewer,
			text = "This composable shows a counter. What makes it recompose, and what can it skip?"
		),
		InterviewMessage(
			speaker = Speaker.Me,
			text = "It recomposes when the counter state changes. The parts that do not read that state can skip the work."
		),
		InterviewMessage(
			speaker = Speaker.Interviewer,
			text = "The draft disappears after rotation. Where should that state live?"
		)
	)
)

private fun previewScorecard() = previewSession().copy(
	step = InterviewStep.Scorecard,
	isWaiting = false,
	hasVerdict = true,
	score = 7,
	strongest = "2, it named rememberSaveable and why remember would lose the draft.",
	weakest = "1, it said the screen redraws and never named the state read.",
	studyNext = "Which state reads cause recomposition.",
	fullReply = "Score: 7/10\nStrongest: 2, it named rememberSaveable.\nWeakest: 1, it never named the state read.\nStudy next: recomposition.",
	shortReply = "Score: 6/10\nStrongest: 4, the later answers were specific.\nWeakest: answer 2 is missing.\nStudy next: rememberSaveable.",
	fullMemoryTokens = "412 input tokens",
	recentTokens = "180 input tokens"
)
