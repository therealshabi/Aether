package com.technolifestyle.ai.quiz

import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.technolifestyle.ai.R
import com.technolifestyle.ai.ui.AiErrorCard
import com.technolifestyle.ai.ui.theme.LocalAiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val CardShape = RoundedCornerShape(16.dp)

@Immutable
private data class ShowColors(
	val background: Color,
	val card: Color,
	val gold: Color,
	val onGold: Color,
	val prize: Color,
	val correct: Color,
	val wrong: Color,
	val text: Color,
	val muted: Color,
	val border: Color
)

private val DarkShow = ShowColors(
	background = Color(0xFF061428),
	card = Color(0xFF13294B),
	gold = Color(0xFFF2C14E),
	onGold = Color(0xFF0B1D3A),
	prize = Color(0xFFF2C14E),
	correct = Color(0xFF2E9E62),
	wrong = Color(0xFFD9534F),
	text = Color.White,
	muted = Color(0xFFC5D4EA),
	border = Color(0xFF2A4570)
)

private val LightShow = ShowColors(
	background = Color(0xFFF3F6FB),
	card = Color.White,
	gold = Color(0xFFF2C14E),
	onGold = Color(0xFF0B1D3A),
	prize = Color(0xFF8A6414),
	correct = Color(0xFF2E9E62),
	wrong = Color(0xFFD9534F),
	text = Color(0xFF0B1D3A),
	muted = Color(0xFF4C6280),
	border = Color(0xFFD5DEEA)
)

private val LocalShow = staticCompositionLocalOf { DarkShow }

@Composable
private fun ShowTheme(
	darkTheme: Boolean,
	content: @Composable () -> Unit
) {
	val show = if (darkTheme) DarkShow else LightShow
	val scheme = if (darkTheme) {
		darkColorScheme(
			background = show.background,
			surface = show.card,
			primary = show.gold,
			onPrimary = show.onGold,
			onBackground = show.text,
			onSurface = show.text
		)
	} else {
		lightColorScheme(
			background = show.background,
			surface = show.card,
			primary = show.gold,
			onPrimary = show.onGold,
			onBackground = show.text,
			onSurface = show.text
		)
	}
	MaterialTheme(colorScheme = scheme) {
		CompositionLocalProvider(LocalShow provides show, content = content)
	}
}

@Composable
fun QuizRoute(
	uiState: QuizUiState,
	isDarkTheme: Boolean,
	onTopic: (String) -> Unit,
	onCustomTopic: (String) -> Unit,
	onNotes: (String) -> Unit,
	studyTopic: String,
	onStudy: () -> Unit,
	onStart: () -> Unit,
	onPick: (Int) -> Unit,
	onFifty: () -> Unit,
	onAsk: () -> Unit,
	onDip: () -> Unit,
	onReport: () -> Unit,
	onContinue: () -> Unit,
	onPlayAgain: () -> Unit,
	modifier: Modifier = Modifier
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	ShowTheme(darkTheme = isDarkTheme) {
		when (uiState.step) {
			QuizStep.Topic -> TopicScreen(
				state = uiState,
				onTopic = onTopic,
				onCustomTopic = onCustomTopic,
				onNotes = onNotes,
				studyTopic = studyTopic,
				onStudy = onStudy,
				onStart = onStart,
				modifier = modifier
			)

			QuizStep.Question -> QuestionScreen(
				state = uiState,
				onPick = onPick,
				onFifty = onFifty,
				onAsk = onAsk,
				onDip = onDip,
				onReport = onReport,
				onContinue = onContinue,
				modifier = modifier
			)

			QuizStep.Result -> ResultScreen(
				state = uiState,
				onShare = {
					val line = shareCaption(uiState.reached, uiState.topic)
					scope.launch {
						val file = withContext(Dispatchers.IO) { shareCard(context, uiState) }
						shareScore(context, file, line)
					}
				},
				onChallenge = {
					val share = Intent(Intent.ACTION_SEND).apply {
						type = "text/plain"
						putExtra(Intent.EXTRA_TEXT, challengeText(uiState))
					}
					context.startActivity(Intent.createChooser(share, "Challenge a friend"))
				},
				onPlayAgain = onPlayAgain,
				modifier = modifier
			)
		}
	}
}

@Composable
private fun TopicScreen(
	state: QuizUiState,
	onTopic: (String) -> Unit,
	onCustomTopic: (String) -> Unit,
	onNotes: (String) -> Unit,
	studyTopic: String,
	onStudy: () -> Unit,
	onStart: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalShow.current
	if (state.isWriting) {
		Column(
			modifier = modifier
				.fillMaxSize()
				.background(colors.background)
				.padding(24.dp),
			verticalArrangement = Arrangement.Center,
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			CircularProgressIndicator(
				color = colors.gold,
				strokeWidth = 2.dp,
				modifier = Modifier.size(36.dp)
			)
			Text(
				text = "Setting the ladder",
				modifier = Modifier.padding(top = 20.dp),
				style = TextStyle(
					fontSize = 22.sp,
					lineHeight = 28.sp,
					fontWeight = FontWeight.SemiBold,
					color = colors.text
				)
			)
			Text(
				text = state.topic,
				modifier = Modifier.padding(top = 8.dp),
				style = bodyStyle(colors.gold)
			)
			Text(
				text = "Ten questions, easy first, then harder.",
				modifier = Modifier.padding(top = 8.dp),
				style = bodyStyle(colors.muted),
				textAlign = TextAlign.Center
			)
		}
		return
	}
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
			.padding(horizontal = 20.dp, vertical = 16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState()),
			verticalArrangement = Arrangement.spacedBy(16.dp)
		) {
			Text(
				text = showName.uppercase(),
				style = titleStyle(colors).copy(letterSpacing = 3.sp)
			)
			Text(
				text = "Ten rungs. Two floors you keep. Seven crore at the top.",
				style = bodyStyle(colors.muted)
			)
			QuizTopics.chunked(2).forEach { row ->
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					row.forEach { topic ->
						TopicTile(
							name = topic,
							selected = state.notes.isBlank() &&
								state.customTopic.isBlank() &&
								topic == state.selectedTopic,
							onClick = { onTopic(topic) },
							modifier = Modifier.weight(1f)
						)
					}
					if (row.size == 1) {
						Box(modifier = Modifier.weight(1f))
					}
				}
			}
			OutlinedTextField(
				value = state.customTopic,
				onValueChange = onCustomTopic,
				modifier = Modifier.fillMaxWidth(),
				textStyle = bodyStyle(colors.text),
				label = { Text(text = "Your own topic", style = bodyStyle(colors.muted)) },
				singleLine = true,
				shape = RoundedCornerShape(12.dp),
				colors = fieldColors(colors)
			)
			Text(text = "From this challenge", style = bodyStyle(colors.muted))
			ChallengeNotes.forEach { note ->
				TopicTile(
					name = note.title,
					selected = state.notes.trim() == note.body,
					onClick = {
						onNotes(if (state.notes.trim() == note.body) "" else note.body)
					},
					modifier = Modifier.fillMaxWidth()
				)
			}
			OutlinedTextField(
				value = state.notes,
				onValueChange = onNotes,
				modifier = Modifier.fillMaxWidth(),
				textStyle = bodyStyle(colors.text),
				label = { Text(text = "Notes", style = bodyStyle(colors.muted)) },
				placeholder = {
					Text(
						text = "Or paste your own",
						style = bodyStyle(colors.muted)
					)
				},
				minLines = 2,
				maxLines = 6,
				shape = RoundedCornerShape(12.dp),
				colors = fieldColors(colors)
			)
			if (studyTopic.isNotBlank()) {
				Text(
					text = "From your interview: $studyTopic",
					modifier = Modifier
						.fillMaxWidth()
						.heightIn(min = 48.dp)
						.clickable(role = Role.Button, onClick = onStudy)
						.padding(vertical = 12.dp),
					style = bodyStyle(colors.gold)
				)
			}
			state.loadError?.let { message ->
				AiErrorCard(
					message = message,
					onRetry = onStart,
					showRetry = state.loadCanRetry,
					enabled = !state.isWriting
				)
			}
		}
		Button(
			onClick = onStart,
			enabled = !state.isWriting,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = RoundedCornerShape(24.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.gold,
				contentColor = colors.onGold
			)
		) {
			Text(
				text = when {
					state.loadError != null -> "Try again"
					state.notes.isNotBlank() && ChallengeNotes.none { it.body == state.notes.trim() } -> "Use my notes"
					else -> "Take the seat"
				},
				style = bodyStyle(colors.onGold).copy(fontWeight = FontWeight.SemiBold)
			)
		}
	}
}

@Composable
private fun fieldColors(colors: ShowColors) = OutlinedTextFieldDefaults.colors(
	focusedTextColor = colors.text,
	unfocusedTextColor = colors.text,
	disabledTextColor = colors.text,
	focusedBorderColor = colors.gold,
	unfocusedBorderColor = colors.border,
	cursorColor = colors.gold,
	focusedLabelColor = colors.gold,
	unfocusedLabelColor = colors.muted,
	focusedContainerColor = colors.card,
	unfocusedContainerColor = colors.card,
	disabledContainerColor = colors.card
)

@Composable
private fun TopicTile(
	name: String,
	selected: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalShow.current
	Surface(
		modifier = modifier
			.heightIn(min = 48.dp)
			.pressScaleClick(onClick = onClick),
		shape = RoundedCornerShape(14.dp),
		color = if (selected) colors.gold.copy(alpha = 0.16f) else colors.card,
		border = BorderStroke(1.dp, if (selected) colors.gold else colors.border)
	) {
		Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
			Text(
				text = name,
				style = bodyStyle(if (selected) colors.gold else colors.text)
					.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
				textAlign = TextAlign.Center,
				maxLines = 1
			)
		}
	}
}

@Composable
private fun TopicLine(
	index: Int,
	name: String,
	selected: Boolean,
	enabled: Boolean,
	onClick: () -> Unit
) {
	val colors = LocalShow.current
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.heightIn(min = 52.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(16.dp)
		) {
			Text(
				text = "%02d".format(index + 1),
				style = bodyStyle(if (selected) colors.gold else colors.muted).copy(letterSpacing = 1.sp)
			)
			Text(
				text = name,
				modifier = Modifier.weight(1f),
				style = bodyStyle(if (selected) colors.gold else colors.text)
					.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
			)
			if (selected) {
				Box(
					modifier = Modifier
						.size(6.dp)
						.clip(CircleShape)
						.background(colors.gold)
				)
			}
		}
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.height(1.dp)
				.background(if (selected) colors.gold.copy(alpha = 0.7f) else colors.border)
		)
	}
}

@Composable
private fun QuestionScreen(
	state: QuizUiState,
	onPick: (Int) -> Unit,
	onFifty: () -> Unit,
	onAsk: () -> Unit,
	onDip: () -> Unit,
	onReport: () -> Unit,
	onContinue: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalShow.current
	val question = state.questions.getOrNull(state.questionIndex)
	val prize = prizes.getOrElse(state.questionIndex) { "₹0" }
	CorrectApplause(
		questionIndex = state.questionIndex,
		picked = state.pickedIndex,
		correct = question?.answer
	)
	val answered = state.pickedIndex != null
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
			.padding(horizontal = 20.dp, vertical = 16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically
		) {
			Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Text(
					text = "QUESTION ${state.questionIndex + 1}  /  ${prizes.size}",
					style = bodyStyle(colors.muted).copy(letterSpacing = 1.2.sp)
				)
				Text(
					text = prize,
					style = TextStyle(
						fontSize = 32.sp,
						lineHeight = 38.sp,
						fontWeight = FontWeight.SemiBold,
						color = colors.prize
					)
				)
			}
			Surface(
				shape = RoundedCornerShape(12.dp),
				color = colors.card,
				border = BorderStroke(1.dp, if (state.secondsLeft <= 10) colors.wrong else colors.gold.copy(alpha = 0.7f))
			) {
				Text(
					text = clockLabel(state.secondsLeft),
					modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
					style = TextStyle(
						fontSize = 20.sp,
						lineHeight = 24.sp,
						fontWeight = FontWeight.SemiBold,
						color = if (state.secondsLeft <= 10) colors.wrong else colors.gold
					)
				)
			}
		}
		PrizeLadder(filled = state.questionIndex + 1, total = prizes.size)
		Text(
			text = "Guaranteed ${guaranteedPrize(state.questionIndex)}",
			style = bodyStyle(colors.muted)
		)
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState()),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Text(
				text = question?.question.orEmpty(),
				style = TextStyle(
					fontSize = 22.sp,
					lineHeight = 30.sp,
					fontWeight = FontWeight.SemiBold,
					color = colors.text
				)
			)
			question?.options?.forEachIndexed { index, text ->
				OptionButton(
					label = ('A' + index).toString(),
					text = text,
					index = index,
					hidden = index in state.hiddenIndices,
					picked = state.pickedIndex,
					correctIndex = question.answer,
					dipMiss = state.dipMiss,
					onPick = onPick
				)
			}
			if (!answered) {
				state.hint?.let { hint ->
					Text(text = hint, style = bodyStyle(colors.muted))
				}
			}
			if (state.dipArmed && !answered) {
				Text(
					text = if (state.dipMiss == null) {
						"First wrong answer stays. You get one more pick."
					} else {
						"One pick left."
					},
					style = bodyStyle(colors.muted)
				)
			}
			if (answered) {
				val fact = question?.explanation?.trim().orEmpty()
				if (fact.isNotEmpty()) {
					Text(text = fact, style = bodyStyle(colors.text))
				}
			}
		}
		if (state.askingHint && !answered) {
			Text(text = "Asking…", style = bodyStyle(colors.muted))
		}
		if (!answered) {
			state.loadError?.let { message ->
				AiErrorCard(
					message = message,
					onRetry = onAsk,
					showRetry = state.loadCanRetry,
					enabled = !state.askingHint
				)
			}
		}
		if (answered) {
			Text(
				text = if (state.reported) "Thanks, this answer was reported." else "Report a wrong answer",
				modifier = Modifier
					.heightIn(min = 48.dp)
					.clickable(
						enabled = !state.reported,
						role = Role.Button,
						onClick = onReport
					),
				style = bodyStyle(if (state.reported) colors.muted else colors.gold)
			)
			val correct = state.pickedIndex == question?.answer
			val last = state.questionIndex == state.questions.lastIndex
			Button(
				onClick = onContinue,
				modifier = Modifier
					.fillMaxWidth()
					.height(48.dp),
				shape = CardShape,
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.gold,
					contentColor = colors.onGold
				)
			) {
				Text(
					text = when {
						!correct -> "See result"
						last -> "Claim the prize"
						else -> "Next question"
					},
					style = bodyStyle(colors.onGold).copy(fontWeight = FontWeight.SemiBold)
				)
			}
		} else {
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				LifelineButton(
					text = "50:50",
					enabled = !state.usedFifty && state.dipMiss == null,
					onClick = onFifty,
					modifier = Modifier.weight(1f)
				)
				LifelineButton(
					text = "Ask AI",
					enabled = !state.usedAsk && !state.askingHint && state.dipMiss == null,
					onClick = onAsk,
					modifier = Modifier.weight(1f)
				)
				LifelineButton(
					text = "Double dip",
					enabled = !state.usedDip && state.dipMiss == null,
					onClick = onDip,
					modifier = Modifier.weight(1.35f)
				)
			}
		}
	}
}

@Composable
private fun PrizeLadder(filled: Int, total: Int) {
	val colors = LocalShow.current
	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(4.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		repeat(total) { index ->
			val current = index == filled - 1
			val passed = index < filled
			val safe = index in milestoneIndices
			Box(
				modifier = Modifier
					.weight(1f)
					.height(if (safe) 8.dp else 4.dp)
					.clip(RoundedCornerShape(4.dp))
					.background(
						when {
							current -> colors.gold
							passed -> colors.gold.copy(alpha = 0.45f)
							safe -> colors.gold.copy(alpha = 0.28f)
							else -> colors.border
						}
					)
					.semantics {
						contentDescription = if (safe) {
							"Safe level ${index + 1} of $total"
						} else {
							"Step ${index + 1} of $total"
						}
					}
			)
		}
	}
}

@Composable
private fun OptionButton(
	label: String,
	text: String,
	index: Int,
	hidden: Boolean,
	picked: Int?,
	correctIndex: Int,
	dipMiss: Int?,
	onPick: (Int) -> Unit
) {
	val colors = LocalShow.current
	val revealed = picked != null
	val isCorrect = index == correctIndex
	val isPicked = index == picked
	val isDipMiss = index == dipMiss
	val container = when {
		revealed && isCorrect -> colors.correct
		revealed && isPicked -> colors.wrong
		isDipMiss -> colors.wrong
		else -> colors.card
	}
	val marked = (revealed && (isCorrect || isPicked)) || isDipMiss
	val labelColor = when {
		marked -> Color.White
		hidden -> colors.muted
		else -> colors.text
	}
	Surface(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 52.dp)
			.pressScaleClick(
				enabled = !hidden && picked == null && !isDipMiss,
				onClick = { onPick(index) }
			),
		shape = RoundedCornerShape(28.dp),
		color = if (hidden && !revealed) colors.card.copy(alpha = 0.35f) else container,
		border = BorderStroke(
			width = if (marked) 0.dp else 1.5.dp,
			color = if (marked) container else colors.gold
		)
	) {
		Row(
			modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Box(
				modifier = Modifier
					.size(32.dp)
					.clip(CircleShape)
					.background(if (marked) Color.White.copy(alpha = 0.2f) else colors.gold),
				contentAlignment = Alignment.Center
			) {
				Text(
					text = label,
					style = bodyStyle(if (marked) Color.White else colors.onGold)
						.copy(fontWeight = FontWeight.SemiBold)
				)
			}
			Text(
				text = if (hidden && !revealed) "" else text,
				style = bodyStyle(labelColor)
			)
		}
	}
}

@Composable
private fun Modifier.pressScaleClick(
	enabled: Boolean = true,
	onClick: () -> Unit
): Modifier {
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val scale by animateFloatAsState(
		targetValue = if (pressed && enabled) 0.92f else 1f,
		animationSpec = spring(
			dampingRatio = Spring.DampingRatioMediumBouncy,
			stiffness = Spring.StiffnessMedium
		),
		label = "pressScale"
	)
	return this
		.graphicsLayer {
			scaleX = scale
			scaleY = scale
		}
		.clickable(
			interactionSource = interaction,
			indication = null,
			enabled = enabled,
			role = Role.Button,
			onClick = onClick
		)
}

@Composable
private fun LifelineButton(
	text: String,
	enabled: Boolean,
	onClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalShow.current
	OutlinedButton(
		onClick = onClick,
		enabled = enabled,
		modifier = modifier.height(48.dp),
		shape = RoundedCornerShape(24.dp),
		contentPadding = PaddingValues(horizontal = 8.dp),
		border = BorderStroke(1.dp, if (enabled) colors.gold else colors.border),
		colors = ButtonDefaults.outlinedButtonColors(
			contentColor = colors.gold,
			disabledContentColor = colors.muted
		)
	) {
		Text(
			text = text,
			maxLines = 1,
			style = bodyStyle(if (enabled) colors.gold else colors.muted)
		)
	}
}

@Composable
fun HowToPlayButton() {
	var open by rememberSaveable { mutableStateOf(false) }
	val accent = LocalAiColors.current.accent
	Box(
		modifier = Modifier
			.size(48.dp)
			.clip(CircleShape)
			.pressScaleClick(onClick = { open = true })
			.semantics { contentDescription = "How to play" },
		contentAlignment = Alignment.Center
	) {
		Text(
			text = "?",
			style = TextStyle(
				fontSize = 22.sp,
				fontWeight = FontWeight.SemiBold,
				color = accent
			)
		)
	}
	if (open) {
		AlertDialog(
			onDismissRequest = { open = false },
			confirmButton = {
				TextButton(onClick = { open = false }) {
					Text(text = "Got it")
				}
			},
			title = { Text(text = "How to play") },
			text = {
				Text(
					text = "Answer ten questions. Each one is harder than the last, and you have 20 seconds.\n\n" +
						"A wrong answer or a timeout drops you to the last safe floor you cleared: ₹50,000 after question 5, and ₹50,00,000 after question 8. Clear all ten and the prize is ₹7 crore.\n\n" +
						"50:50 hides two wrong answers. Once in the game.\n\n" +
						"Ask the AI gives one hint and does not name the answer. Once in the game.\n\n" +
						"Double dip lets you miss once. That answer stays, and you pick again. Once in the game."
				)
			}
		)
	}
}

@Composable
private fun ResultScreen(
	state: QuizUiState,
	onShare: () -> Unit,
	onChallenge: () -> Unit,
	onPlayAgain: () -> Unit,
	modifier: Modifier = Modifier
) {
	val colors = LocalShow.current
	Column(
		modifier = modifier
			.fillMaxSize()
			.background(colors.background)
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState()),
			verticalArrangement = Arrangement.spacedBy(16.dp)
		) {
			if (state.won) {
				WinGif(
					modifier = Modifier
						.fillMaxWidth()
						.aspectRatio(498f / 333f)
						.clip(RoundedCornerShape(16.dp))
						.semantics { contentDescription = "Seven crore celebration" }
				)
			}
			Surface(
				modifier = Modifier.fillMaxWidth(),
				shape = RoundedCornerShape(28.dp),
				color = colors.card,
				border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.7f))
			) {
				Column(
					modifier = Modifier.padding(20.dp),
					verticalArrangement = Arrangement.spacedBy(12.dp),
					horizontalAlignment = Alignment.CenterHorizontally
				) {
					if (state.isPersonalBest) {
						Text(
							text = "PERSONAL BEST",
							style = bodyStyle(colors.gold).copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
						)
					}
					Text(
						text = resultLead(state).uppercase(),
						style = bodyStyle(colors.muted).copy(letterSpacing = 1.2.sp),
						textAlign = TextAlign.Center
					)
					Text(
						text = state.reached,
						style = TextStyle(
							fontSize = 36.sp,
							lineHeight = 42.sp,
							fontWeight = FontWeight.SemiBold,
							color = colors.prize
						),
						textAlign = TextAlign.Center
					)
					Text(
						text = "Topic: ${state.topic}",
						style = bodyStyle(colors.text),
						textAlign = TextAlign.Center
					)
					if (!state.won) {
						Text(
							text = when {
								state.reached == "₹0" && state.timedOut -> "Time ran out before ${prizes[4]}."
								state.reached == "₹0" -> "The first safe level is ${prizes[4]}."
								state.timedOut -> "Time's up. You keep the last safe level."
								else -> "A wrong answer keeps the last safe level."
							},
							style = bodyStyle(colors.muted),
							textAlign = TextAlign.Center
						)
					}
					PrizeLadder(filled = prizeRung(state.reached), total = prizes.size)
					val games = if (state.gamesPlayed == 1) "1 game" else "${state.gamesPlayed} games"
					Text(
						text = when {
							state.gamesPlayed == 0 -> "Your first game is being saved"
							state.isPersonalBest -> "Best of $games"
							state.bestRung == 0 -> games
							else -> "Best so far ${state.bestPrize}"
						},
						style = bodyStyle(colors.muted),
						textAlign = TextAlign.Center
					)
				}
			}
			if (!state.won) {
				Surface(
					modifier = Modifier.fillMaxWidth(),
					shape = CardShape,
					color = colors.card,
					border = BorderStroke(1.dp, colors.border)
				) {
					Column(
						modifier = Modifier.padding(16.dp),
						verticalArrangement = Arrangement.spacedBy(12.dp)
					) {
						Text(text = state.missedPrompt, style = bodyStyle(colors.text).copy(fontWeight = FontWeight.SemiBold))
						Text(text = "Right answer: ${state.missedAnswer}", style = bodyStyle(colors.correct))
						Text(text = state.missedExplanation, style = bodyStyle(colors.muted))
					}
				}
			}
		}
		OutlinedButton(
			onClick = onChallenge,
			modifier = Modifier
				.fillMaxWidth()
				.heightIn(min = 48.dp),
			shape = CardShape,
			border = BorderStroke(1.dp, colors.gold)
		) {
			Text(text = "Challenge a friend", style = bodyStyle(colors.prize))
		}
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			OutlinedButton(
				onClick = onShare,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = CardShape,
				border = BorderStroke(1.dp, colors.border)
			) {
				Text(text = "Share", style = bodyStyle(colors.text))
			}
			Button(
				onClick = onPlayAgain,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = CardShape,
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.gold,
					contentColor = colors.onGold
				)
			) {
				Text(
					text = "Play again",
					style = bodyStyle(colors.onGold).copy(fontWeight = FontWeight.SemiBold),
					textAlign = TextAlign.Center
				)
			}
		}
	}
}

@Composable
private fun WinGif(modifier: Modifier = Modifier) {
	AndroidView(
		modifier = modifier,
		factory = { context ->
			if (Build.VERSION.SDK_INT >= 28) {
				ImageView(context).apply {
					scaleType = ImageView.ScaleType.FIT_CENTER
					val source = ImageDecoder.createSource(resources, R.raw.kbc_win)
					val drawable = ImageDecoder.decodeDrawable(source)
					setImageDrawable(drawable)
					if (drawable is AnimatedImageDrawable) {
						drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
						drawable.start()
					}
				}
			} else {
				GifMovieView(context)
			}
		},
		onRelease = { view ->
			val drawable = (view as? ImageView)?.drawable
			if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) drawable.stop()
		}
	)
}

@Suppress("DEPRECATION")
private class GifMovieView(context: android.content.Context) : View(context) {
	private val movie = resources.openRawResource(R.raw.kbc_win).use { Movie.decodeStream(it) }
	private val started = android.os.SystemClock.uptimeMillis()

	init {
		setLayerType(LAYER_TYPE_SOFTWARE, null)
	}

	override fun onDraw(canvas: android.graphics.Canvas) {
		val frames = movie ?: return
		val duration = frames.duration().takeIf { it > 0 } ?: 1_000
		frames.setTime(((android.os.SystemClock.uptimeMillis() - started) % duration).toInt())
		val scale = minOf(
			width / frames.width().toFloat().coerceAtLeast(1f),
			height / frames.height().toFloat().coerceAtLeast(1f)
		)
		canvas.save()
		canvas.translate(
			(width - frames.width() * scale) / 2f,
			(height - frames.height() * scale) / 2f
		)
		canvas.scale(scale, scale)
		frames.draw(canvas, 0f, 0f)
		canvas.restore()
		postInvalidateOnAnimation()
	}
}

@Composable
private fun CorrectApplause(questionIndex: Int, picked: Int?, correct: Int?) {
	val context = LocalContext.current
	var played by rememberSaveable { mutableStateOf("") }
	LaunchedEffect(questionIndex, picked, correct) {
		if (picked == null || correct == null || picked != correct) return@LaunchedEffect
		val key = "$questionIndex:$picked"
		if (played == key) return@LaunchedEffect
		played = key
		val player = runCatching { MediaPlayer.create(context, R.raw.applause) }.getOrNull()
			?: return@LaunchedEffect
		player.start()
		try {
			delay(2_200)
		} finally {
			runCatching {
				if (player.isPlaying) player.stop()
				player.release()
			}
		}
	}
}

private fun shareCaption(reached: String, topic: String): String {
	if (reached == "₹0") {
		return """
			I left $showName before the first safe level.
			Topic: $topic
			Can you clear ${prizes[4]}?
			#31DaysOfAndroidAI
		""".trimIndent()
	}
	return """
		I reached $reached on $showName 💰
		Topic: $topic
		Can you beat me?
		#31DaysOfAndroidAI
	""".trimIndent()
}

private fun resultLead(state: QuizUiState): String = when {
	state.won -> "You won"
	state.reached == "₹0" -> "No safe level"
	else -> "You leave with"
}

private fun challengeText(state: QuizUiState): String {
	val questions = state.questions.mapIndexed { index, question ->
		val options = question.options.mapIndexed { option, text -> "${'A' + option}. $text" }
		"${index + 1}. ${question.question}\n${options.joinToString("\n")}"
	}.joinToString("\n\n")
	val key = state.questions.mapIndexed { index, question ->
		"${index + 1}. ${'A' + question.answer}"
	}.joinToString("\n")
	return """
		Same 10 questions. ${if (state.reached == "₹0") "I did not reach the first safe level." else "I reached ${state.reached}."}
		Topic: ${state.topic}
		${if (state.reached == "₹0") "Can you clear ${prizes[4]}?" else "Can you beat me?"}
		#31DaysOfAndroidAI

		$questions

		Answer key, after you play:
		$key
	""".trimIndent()
}

private fun shareCard(context: android.content.Context, state: QuizUiState): File {
	val width = 1080
	val pad = 72f
	val still = if (state.won) {
		BitmapFactory.decodeResource(context.resources, R.drawable.kbc_seven_crore)
	} else {
		null
	}
	val photoHeight = if (still == null) 0 else ((width - pad * 2) * still.height / still.width).toInt()
	val photoBlock = if (still == null) 0 else photoHeight + 56
	val badgeBlock = if (state.isPersonalBest) 120 else 0
	val height = (pad + photoBlock + badgeBlock + 720 + pad).toInt()
	val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
	val canvas = android.graphics.Canvas(bitmap)
	canvas.drawColor(android.graphics.Color.parseColor("#061428"))
	val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#F2C14E") }
	val navy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#0B1D3A") }
	val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		color = android.graphics.Color.WHITE
		textAlign = Paint.Align.CENTER
	}
	val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		color = android.graphics.Color.parseColor("#C5D4EA")
		textAlign = Paint.Align.CENTER
		textSize = 42f
	}
	var top = pad
	if (still != null) {
		val dest = RectF(pad, top, width - pad, top + photoHeight)
		canvas.drawRoundRect(dest, 36f, 36f, gold)
		val inset = RectF(dest.left + 6f, dest.top + 6f, dest.right - 6f, dest.bottom - 6f)
		canvas.save()
		canvas.clipRect(inset)
		canvas.drawBitmap(still, null, inset, null)
		canvas.restore()
		still.recycle()
		top += photoHeight + 56f
	}
	if (state.isPersonalBest) {
		val badge = "Personal best"
		val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
			color = navy.color
			textAlign = Paint.Align.CENTER
			textSize = 42f
			typeface = Typeface.DEFAULT_BOLD
		}
		val badgeWidth = badgePaint.measureText(badge) + 120f
		val left = (width - badgeWidth) / 2f
		val rect = RectF(left, top, left + badgeWidth, top + 88f)
		canvas.drawRoundRect(rect, 44f, 44f, gold)
		val baseline = rect.centerY() - (badgePaint.fontMetrics.ascent + badgePaint.fontMetrics.descent) / 2f
		canvas.drawText(badge, width / 2f, baseline, badgePaint)
		top += 120f
	}
	white.textSize = 56f
	top = canvas.drawCentered(resultLead(state), top, white) + 16f
	gold.textAlign = Paint.Align.CENTER
	gold.textSize = 92f
	gold.typeface = Typeface.DEFAULT_BOLD
	top = canvas.drawCentered(state.reached, top, gold) + 28f
	white.textSize = 48f
	white.typeface = Typeface.DEFAULT
	top = canvas.drawCentered(state.topic, top, white) + 36f
	val rung = prizeRung(state.reached)
	val stepWidth = (width - pad * 2f) / prizes.size
	prizes.indices.forEach { index ->
		val paint = if (index < rung) gold else muted
		val bar = RectF(
			pad + index * stepWidth + 6f,
			top,
			pad + (index + 1) * stepWidth - 6f,
			top + if (index == rung - 1) 28f else 16f
		)
		canvas.drawRoundRect(bar, 8f, 8f, paint)
	}
	top += 72f
	val summary = when {
		state.isPersonalBest -> "Best of ${state.gamesPlayed} games"
		state.bestRung > 0 -> "Best so far ${state.bestPrize}"
		else -> showName
	}
	top = canvas.drawCentered(summary, top, muted) + 48f
	canvas.drawCentered("#31DaysOfAndroidAI", top, muted)
	val directory = File(context.cacheDir, "quizzes").apply { mkdirs() }
	val file = File(directory, "score.png")
	FileOutputStream(file).use { stream ->
		bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
	}
	bitmap.recycle()
	return file
}

private fun android.graphics.Canvas.drawCentered(text: String, top: Float, paint: Paint): Float {
	val baseline = top - paint.fontMetrics.ascent
	drawText(text, width / 2f, baseline, paint)
	return baseline + paint.fontMetrics.descent
}

private fun shareScore(context: android.content.Context, file: File, line: String) {
	val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
	val share = Intent(Intent.ACTION_SEND).apply {
		type = "image/png"
		putExtra(Intent.EXTRA_STREAM, uri)
		putExtra(Intent.EXTRA_TEXT, line)
		clipData = ClipData.newRawUri(showName, uri)
		addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	}
	val resolved = context.packageManager.queryIntentActivities(share, PackageManager.MATCH_DEFAULT_ONLY)
	for (info in resolved) {
		context.grantUriPermission(
			info.activityInfo.packageName,
			uri,
			Intent.FLAG_GRANT_READ_URI_PERMISSION
		)
	}
	context.startActivity(Intent.createChooser(share, "Share"))
}

private fun clockLabel(seconds: Int): String {
	val safe = seconds.coerceAtLeast(0)
	return "%d:%02d".format(safe / 60, safe % 60)
}

private fun titleStyle(colors: ShowColors) = TextStyle(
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

private fun previewQuestion() = Question(
	question = "Which planet is called the red planet?",
	options = listOf("Venus", "Mars", "Jupiter", "Saturn"),
	answer = 1,
	explanation = "Mars looks red because of iron oxide dust.",
	level = "easy"
)

@Preview(name = "Topic light", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun TopicLightPreview() {
	ShowTheme(darkTheme = false) {
		TopicScreen(
			state = freshQuiz(),
			onTopic = {},
			onCustomTopic = {},
			onNotes = {},
			studyTopic = "",
			onStudy = {},
			onStart = {}
		)
	}
}

@Preview(name = "Topic dark", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun TopicDarkPreview() {
	ShowTheme(darkTheme = true) {
		TopicScreen(
			state = freshQuiz().copy(isWriting = true),
			onTopic = {},
			onCustomTopic = {},
			onNotes = {},
			studyTopic = "",
			onStudy = {},
			onStart = {}
		)
	}
}

@Preview(name = "Question light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun QuestionLightPreview() {
	ShowTheme(darkTheme = false) {
		QuestionScreen(
			state = freshQuiz().copy(
				step = QuizStep.Question,
				topic = "Space",
				questionIndex = 6,
				questions = List(10) { previewQuestion() }
			),
			onPick = {},
			onFifty = {},
			onAsk = {},
			onDip = {},
			onReport = {},
			onContinue = {}
		)
	}
}

@Preview(name = "Question dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun QuestionDarkPreview() {
	ShowTheme(darkTheme = true) {
		QuestionScreen(
			state = freshQuiz().copy(
				step = QuizStep.Question,
				topic = "Space",
				questionIndex = 6,
				questions = List(10) { previewQuestion() },
				pickedIndex = 0,
				usedFifty = true,
				hiddenIndices = setOf(2, 3)
			),
			onPick = {},
			onFifty = {},
			onAsk = {},
			onDip = {},
			onReport = {},
			onContinue = {}
		)
	}
}

@Preview(name = "Result light", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun ResultLightPreview() {
	ShowTheme(darkTheme = false) {
		ResultScreen(
			state = freshQuiz().copy(
				step = QuizStep.Result,
				topic = "Space",
				won = true,
				reached = "₹7 crore",
				isPersonalBest = true,
				bestPrize = "₹7 crore",
				bestRung = 10,
				gamesPlayed = 2,
				recentGames = listOf(
					SavedGame("Space", "₹7 crore", 10),
					SavedGame("Cricket", "₹50,000", 5)
				)
			),
			onShare = {},
			onChallenge = {},
			onPlayAgain = {}
		)
	}
}

@Preview(name = "Result dark", showBackground = true, widthDp = 360, heightDp = 740)
@Composable
private fun ResultDarkPreview() {
	ShowTheme(darkTheme = true) {
		ResultScreen(
			state = freshQuiz().copy(
				step = QuizStep.Result,
				topic = "Space",
				won = false,
				reached = "₹50,000",
				bestPrize = "₹1,00,000",
				bestRung = 6,
				gamesPlayed = 3,
				recentGames = listOf(SavedGame("Space", "₹50,000", 5)),
				missedPrompt = "Which planet is called the red planet?",
				missedAnswer = "B. Mars",
				missedExplanation = "Mars looks red because of iron oxide dust."
			),
			onShare = {},
			onChallenge = {},
			onPlayAgain = {}
		)
	}
}
