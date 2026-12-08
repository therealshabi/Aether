package com.technolifestyle.ai.chat

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.ui.theme.AITheme
import com.technolifestyle.ai.ui.AiErrorCard
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SuggestedPrompts = listOf(
	"Explain quantum computing in simple terms",
	"Summarize how large language models use tokens",
	"Give me 3 concise tips for clean Kotlin architecture"
)

@Composable
fun PromptScreen(
	uiState: AiUiState,
	isDarkTheme: Boolean,
	onToggleTheme: () -> Unit,
	onModelSelect: (AiModelOption) -> Unit,
	onLanguageSelect: (QueryLanguage) -> Unit,
	onPromptChange: (String) -> Unit,
	onSendClick: (String?) -> Unit,
	onRetryTurn: (Long) -> Unit,
	onCancel: () -> Unit,
	onClearChat: () -> Unit,
	modifier: Modifier = Modifier,
	contentPadding: PaddingValues = PaddingValues(0.dp)
) {
	val aiColors = LocalAiColors.current
	val focusManager = LocalFocusManager.current
	val listState = rememberLazyListState()

	val lastTurn = uiState.turns.lastOrNull()
	LaunchedEffect(uiState.turns.size, lastTurn?.reply, lastTurn?.errorMessage, lastTurn?.promptTokens) {
		if (uiState.turns.isNotEmpty()) {
			listState.animateScrollToItem(uiState.turns.lastIndex)
		}
	}

	Box(modifier = modifier.fillMaxSize()) {
		ClassyBackdrop(
			backgroundTop = aiColors.backgroundTop,
			backgroundBottom = aiColors.backgroundBottom,
			ambientGlow = aiColors.ambientGlow,
			modifier = Modifier.fillMaxSize()
		)

		Column(
			modifier = Modifier
				.fillMaxSize()
				.padding(contentPadding)
				.consumeWindowInsets(contentPadding)
				.padding(horizontal = 16.dp, vertical = 10.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			AetherTopBar(
				isDarkTheme = isDarkTheme,
				isGenerating = uiState.isGenerating,
				selectedModel = uiState.selectedModel,
				hasMessages = uiState.turns.isNotEmpty(),
				onModelSelect = onModelSelect,
				onToggleTheme = onToggleTheme,
				onClearChat = onClearChat
			)

			Box(
				modifier = Modifier
					.weight(1f)
					.fillMaxWidth()
			) {
				if (uiState.turns.isEmpty()) {
					WelcomeHero(
						onSelectSuggestion = { suggestion ->
							focusManager.clearFocus()
							onSendClick(suggestion)
						},
						modifier = Modifier.align(Alignment.Center)
					)
				} else {
					LazyColumn(
						state = listState,
						modifier = Modifier.fillMaxSize(),
						verticalArrangement = Arrangement.spacedBy(16.dp),
						contentPadding = PaddingValues(vertical = 8.dp)
					) {
						items(
							items = uiState.turns,
							key = { it.id }
						) { turn ->
							ChatTurnItem(
								turn = turn,
								onRetry = { onRetryTurn(turn.id) },
								retryEnabled = !uiState.isGenerating
							)
						}
					}
				}
			}

			ComposerBar(
				prompt = uiState.prompt,
				isGenerating = uiState.isGenerating,
				selectedLanguage = uiState.selectedLanguage,
				onLanguageSelect = onLanguageSelect,
				onPromptChange = onPromptChange,
				onSend = {
					focusManager.clearFocus()
					onSendClick(null)
				},
				onCancel = onCancel
			)
		}
	}
}

@Composable
private fun ClassyBackdrop(
	backgroundTop: Color,
	backgroundBottom: Color,
	ambientGlow: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		drawRect(
			brush = Brush.verticalGradient(
				colors = listOf(backgroundTop, backgroundBottom)
			)
		)

		// Whisper-soft top atmospheric sheen for subtle depth
		drawCircle(
			brush = Brush.radialGradient(
				colors = listOf(ambientGlow, Color.Transparent),
				center = Offset(size.width * 0.5f, size.height * 0.05f),
				radius = size.maxDimension * 0.6f
			),
			center = Offset(size.width * 0.5f, size.height * 0.05f),
			radius = size.maxDimension * 0.6f
		)
	}
}

@Composable
private fun AetherTopBar(
	isDarkTheme: Boolean,
	isGenerating: Boolean,
	selectedModel: AiModelOption,
	hasMessages: Boolean,
	onModelSelect: (AiModelOption) -> Unit,
	onToggleTheme: () -> Unit,
	onClearChat: () -> Unit
) {
	val aiColors = LocalAiColors.current
	var modelMenuExpanded by remember { mutableStateOf(false) }

	Surface(
		shape = RoundedCornerShape(18.dp),
		color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
		border = BorderStroke(1.dp, aiColors.cardBorder),
		modifier = Modifier.fillMaxWidth()
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 14.dp, vertical = 10.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.SpaceBetween
		) {
			Box {
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					modifier = Modifier
						.clip(RoundedCornerShape(12.dp))
						.clickable(
							enabled = !isGenerating,
							role = Role.Button
						) { modelMenuExpanded = true }
						.padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
				) {
					AetherEmblem(
						size = 34.dp,
						animate = isGenerating
					)

					Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
						Text(
							text = "Aether",
							style = MaterialTheme.typography.titleMedium,
							fontWeight = FontWeight.SemiBold,
							color = MaterialTheme.colorScheme.onSurface
						)

						Row(
							verticalAlignment = Alignment.CenterVertically,
							horizontalArrangement = Arrangement.spacedBy(6.dp)
						) {
							Box(
								modifier = Modifier
									.size(6.dp)
									.clip(CircleShape)
									.background(
										if (isGenerating) aiColors.accent else aiColors.statusOnline
									)
							)
							Text(
								text = if (isGenerating) "Thinking…" else selectedModel.displayName,
								style = MaterialTheme.typography.labelSmall,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
							if (!isGenerating) {
								ChevronDownGlyph(
									tint = MaterialTheme.colorScheme.onSurfaceVariant,
									modifier = Modifier.size(11.dp)
								)
							}
						}
					}
				}

				DropdownMenu(
					expanded = modelMenuExpanded,
					onDismissRequest = { modelMenuExpanded = false },
					containerColor = aiColors.cardSurface,
					border = BorderStroke(1.dp, aiColors.cardBorder)
				) {
					AiModelOption.entries.forEach { option ->
						val isSelected = option == selectedModel
						DropdownMenuItem(
							text = {
								Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
									Text(
										text = option.displayName,
										style = MaterialTheme.typography.bodyMedium,
										fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
										color = if (isSelected) aiColors.accent else MaterialTheme.colorScheme.onSurface
									)
									Text(
										text = option.description,
										style = MaterialTheme.typography.labelSmall,
										color = MaterialTheme.colorScheme.onSurfaceVariant
									)
								}
							},
							trailingIcon = {
								if (isSelected) {
									CheckGlyph(
										tint = aiColors.accent,
										modifier = Modifier.size(14.dp)
									)
								}
							},
							onClick = {
								modelMenuExpanded = false
								onModelSelect(option)
							}
						)
					}
				}
			}

			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(8.dp)
			) {
				AnimatedVisibility(
					visible = hasMessages && !isGenerating,
					enter = fadeIn(),
					exit = fadeOut()
				) {
					ClearChatButton(onClick = onClearChat)
				}

				ThemeToggleButton(
					isDarkTheme = isDarkTheme,
					onClick = onToggleTheme
				)
			}
		}
	}
}

@Composable
private fun ClearChatButton(onClick: () -> Unit) {
	val aiColors = LocalAiColors.current
	Surface(
		shape = RoundedCornerShape(10.dp),
		color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
		border = BorderStroke(1.dp, aiColors.cardBorder),
		modifier = Modifier
			.clip(RoundedCornerShape(10.dp))
			.clickable(role = Role.Button, onClick = onClick)
	) {
		Text(
			text = "New chat",
			style = MaterialTheme.typography.labelSmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
		)
	}
}

@Composable
internal fun ThemeToggleButton(
	isDarkTheme: Boolean,
	onClick: () -> Unit
) {
	val aiColors = LocalAiColors.current
	val iconTint = MaterialTheme.colorScheme.onSurfaceVariant

	Box(
		modifier = Modifier
			.size(34.dp)
			.clip(CircleShape)
			.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
			.border(1.dp, aiColors.cardBorder, CircleShape)
			.clickable(role = Role.Button, onClick = onClick),
		contentAlignment = Alignment.Center
	) {
		Canvas(modifier = Modifier.size(16.dp)) {
			val center = Offset(size.width / 2f, size.height / 2f)
			if (isDarkTheme) {
				drawCircle(
					color = iconTint,
					radius = size.minDimension * 0.22f,
					center = center
				)
				val rayInner = size.minDimension * 0.34f
				val rayOuter = size.minDimension * 0.46f
				for (i in 0 until 8) {
					val angle = Math.toRadians((i * 45).toDouble())
					val start = Offset(
						x = center.x + (rayInner * cos(angle)).toFloat(),
						y = center.y + (rayInner * sin(angle)).toFloat()
					)
					val end = Offset(
						x = center.x + (rayOuter * cos(angle)).toFloat(),
						y = center.y + (rayOuter * sin(angle)).toFloat()
					)
					drawLine(
						color = iconTint,
						start = start,
						end = end,
						strokeWidth = 1.6.dp.toPx(),
						cap = StrokeCap.Round
					)
				}
			} else {
				val r = size.minDimension * 0.38f
				val moonPath = Path().apply {
					addOval(Rect(center.x - r, center.y - r, center.x + r, center.y + r))
				}
				val cutoutPath = Path().apply {
					addOval(
						Rect(
							center.x - r * 0.28f,
							center.y - r * 1.15f,
							center.x + r * 1.25f,
							center.y + r * 0.55f
						)
					)
				}
				val crescent = Path.combine(PathOperation.Difference, moonPath, cutoutPath)
				drawPath(path = crescent, color = iconTint)
			}
		}
	}
}

@Composable
private fun WelcomeHero(
	onSelectSuggestion: (String) -> Unit,
	modifier: Modifier = Modifier
) {
	val aiColors = LocalAiColors.current

	Column(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(20.dp)
	) {
		AetherEmblem(size = 68.dp, animate = false)

		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(6.dp)
		) {
			Text(
				text = "How can Aether help?",
				style = MaterialTheme.typography.headlineSmall,
				color = MaterialTheme.colorScheme.onBackground,
				textAlign = TextAlign.Center
			)
			Text(
				text = "Ask a question or pick a prompt below. Request and response tokens are counted for each reply.",
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
				modifier = Modifier.widthIn(max = 310.dp)
			)
		}

		Column(
			modifier = Modifier.fillMaxWidth(),
			verticalArrangement = Arrangement.spacedBy(8.dp),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			SuggestedPrompts.forEach { suggestion ->
				Surface(
					shape = RoundedCornerShape(14.dp),
					color = aiColors.cardSurface,
					border = BorderStroke(1.dp, aiColors.cardBorder),
					modifier = Modifier
						.fillMaxWidth()
						.widthIn(max = 380.dp)
						.clip(RoundedCornerShape(14.dp))
						.clickable(role = Role.Button) { onSelectSuggestion(suggestion) }
				) {
					Row(
						modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
						verticalAlignment = Alignment.CenterVertically,
						horizontalArrangement = Arrangement.SpaceBetween
					) {
						Text(
							text = suggestion,
							style = MaterialTheme.typography.bodyMedium,
							color = MaterialTheme.colorScheme.onSurface,
							modifier = Modifier.weight(1f)
						)
						Spacer(modifier = Modifier.width(10.dp))
						ChevronRightGlyph(
							tint = MaterialTheme.colorScheme.onSurfaceVariant,
							modifier = Modifier.size(14.dp)
						)
					}
				}
			}
		}
	}
}

@Composable
private fun ChatTurnItem(turn: ChatTurn, onRetry: () -> Unit, retryEnabled: Boolean) {
	Column(
		modifier = Modifier.fillMaxWidth(),
		verticalArrangement = Arrangement.spacedBy(10.dp)
	) {
		UserPromptBubble(prompt = turn.prompt)
		AetherResponseCard(turn = turn, onRetry = onRetry, retryEnabled = retryEnabled)
	}
}

@Composable
private fun UserPromptBubble(prompt: String) {
	val aiColors = LocalAiColors.current
	Box(
		modifier = Modifier.fillMaxWidth(),
		contentAlignment = Alignment.CenterEnd
	) {
		Surface(
			shape = RoundedCornerShape(
				topStart = 18.dp,
				topEnd = 18.dp,
				bottomStart = 18.dp,
				bottomEnd = 6.dp
			),
			color = aiColors.userBubble,
			border = BorderStroke(1.dp, aiColors.userBubbleBorder),
			modifier = Modifier.widthIn(max = 300.dp)
		) {
			SelectionContainer {
				Text(
					text = prompt,
					style = MaterialTheme.typography.bodyLarge,
					color = aiColors.userBubbleText,
					modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
				)
			}
		}
	}
}

@Composable
private fun AetherResponseCard(turn: ChatTurn, onRetry: () -> Unit, retryEnabled: Boolean) {
	val aiColors = LocalAiColors.current
	val clipboard = LocalClipboard.current
	val coroutineScope = rememberCoroutineScope()
	var copied by remember(turn.id) { mutableStateOf(false) }

	LaunchedEffect(copied) {
		if (copied) {
			delay(1.8.seconds)
			copied = false
		}
	}

	val isError = turn.errorMessage != null
	val containerColor = if (isError) {
		MaterialTheme.colorScheme.errorContainer
	} else {
		aiColors.cardSurface
	}
	val borderColor = if (isError) aiColors.errorBorder else aiColors.cardBorder

	Surface(
		shape = RoundedCornerShape(
			topStart = 6.dp,
			topEnd = 18.dp,
			bottomStart = 18.dp,
			bottomEnd = 18.dp
		),
		color = containerColor,
		border = BorderStroke(1.dp, borderColor),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically
			) {
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.spacedBy(8.dp)
				) {
					AetherEmblem(
						size = 20.dp,
						animate = turn.isLoading
					)
					Text(
						text = if (isError) "Request failed" else "Aether • ${turn.modelLabel}",
						style = MaterialTheme.typography.labelMedium,
						fontWeight = FontWeight.SemiBold,
						color = if (isError) {
							MaterialTheme.colorScheme.onErrorContainer
						} else {
							MaterialTheme.colorScheme.onSurface
						}
					)
				}

				if (turn.reply != null) {
					Surface(
						shape = RoundedCornerShape(8.dp),
						color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
						modifier = Modifier
							.clip(RoundedCornerShape(8.dp))
							.clickable(role = Role.Button) {
								coroutineScope.launch {
									clipboard.setClipEntry(
										ClipEntry(ClipData.newPlainText("Aether Reply", turn.reply))
									)
									copied = true
								}
							}
					) {
						Text(
							text = if (copied) "Copied" else "Copy",
							style = MaterialTheme.typography.labelSmall,
							color = if (copied) aiColors.statusOnline else MaterialTheme.colorScheme.onSurfaceVariant,
							modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
						)
					}
				}
			}

			if (turn.promptTokens != null || turn.responseTokens != null) {
				Row(
					horizontalArrangement = Arrangement.spacedBy(6.dp),
					verticalAlignment = Alignment.CenterVertically
				) {
					turn.promptTokens?.let { count ->
						TokenCountChip(
							text = "$count request",
							containerColor = MaterialTheme.colorScheme.secondaryContainer,
							contentColor = MaterialTheme.colorScheme.onSecondaryContainer
						)
					}
					turn.responseTokens?.let { count ->
						TokenCountChip(
							text = "$count response",
							containerColor = MaterialTheme.colorScheme.tertiaryContainer,
							contentColor = MaterialTheme.colorScheme.onTertiaryContainer
						)
					}
				}
			}

			when {
				turn.isLoading -> {
					Row(
						verticalAlignment = Alignment.CenterVertically,
						horizontalArrangement = Arrangement.spacedBy(10.dp),
						modifier = Modifier.padding(vertical = 4.dp)
					) {
						SubtleThinkingDots()
						Text(
							text = if (turn.promptTokens != null) {
								"Generating reply…"
							} else {
								"Counting request tokens…"
							},
							style = MaterialTheme.typography.bodyMedium,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}

				turn.errorMessage != null -> {
					AiErrorCard(
						message = turn.errorMessage,
						onRetry = onRetry,
						showRetry = turn.errorCanRetry,
						enabled = retryEnabled
					)
				}

				turn.reply != null -> {
					SelectionContainer {
						Text(
							text = turn.reply,
							style = MaterialTheme.typography.bodyLarge,
							color = MaterialTheme.colorScheme.onSurface
						)
					}
					streamTimingLabel(turn.timeToFirstToken, turn.totalTime)?.let { label ->
						Text(
							text = label,
							style = MaterialTheme.typography.labelSmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
			}
		}
	}
}

@Composable
private fun TokenCountChip(
	text: String,
	containerColor: Color,
	contentColor: Color
) {
	Surface(
		shape = RoundedCornerShape(8.dp),
		color = containerColor,
		contentColor = contentColor
	) {
		Text(
			text = text,
			style = MaterialTheme.typography.labelSmall,
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
		)
	}
}

@Composable
private fun ComposerBar(
	prompt: String,
	isGenerating: Boolean,
	selectedLanguage: QueryLanguage,
	onLanguageSelect: (QueryLanguage) -> Unit,
	onPromptChange: (String) -> Unit,
	onSend: () -> Unit,
	onCancel: () -> Unit
) {
	val aiColors = LocalAiColors.current
	val canSend = prompt.isNotBlank() && !isGenerating
	var languageMenuExpanded by remember { mutableStateOf(false) }

	val placeholderText = if (selectedLanguage == QueryLanguage.AUTO) {
		"Message Aether…"
	} else {
		"Message Aether (${selectedLanguage.displayName})…"
	}

	Surface(
		shape = RoundedCornerShape(24.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(
			width = 1.dp,
			color = if (canSend) aiColors.accent.copy(alpha = 0.55f) else aiColors.cardBorder
		),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(modifier = Modifier.fillMaxWidth()) {
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.padding(start = 8.dp, end = 8.dp, top = 4.dp),
				verticalAlignment = Alignment.Bottom,
				horizontalArrangement = Arrangement.spacedBy(8.dp)
			) {
				TextField(
					value = prompt,
					onValueChange = onPromptChange,
					modifier = Modifier.weight(1f),
					placeholder = {
						Text(
							text = placeholderText,
							style = MaterialTheme.typography.bodyMedium,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					},
					enabled = !isGenerating,
					maxLines = 4,
					colors = TextFieldDefaults.colors(
						focusedContainerColor = Color.Transparent,
						unfocusedContainerColor = Color.Transparent,
						disabledContainerColor = Color.Transparent,
						focusedIndicatorColor = Color.Transparent,
						unfocusedIndicatorColor = Color.Transparent,
						disabledIndicatorColor = Color.Transparent
					),
					keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
					keyboardActions = KeyboardActions(
						onSend = {
							if (canSend) onSend()
						}
					)
				)

				Box(
					modifier = Modifier
						.padding(bottom = 5.dp)
						.size(42.dp)
						.clip(CircleShape)
						.background(
							if (canSend || isGenerating) {
								MaterialTheme.colorScheme.primary
							} else {
								MaterialTheme.colorScheme.surfaceVariant
							}
						)
						.clickable(
							enabled = canSend || isGenerating,
							role = Role.Button,
							onClick = { if (isGenerating) onCancel() else onSend() }
						),
					contentAlignment = Alignment.Center
				) {
					if (isGenerating) {
						StopGlyph(
							tint = MaterialTheme.colorScheme.onPrimary,
							modifier = Modifier.size(14.dp)
						)
					} else {
						UpArrowGlyph(
							tint = if (canSend) {
								MaterialTheme.colorScheme.onPrimary
							} else {
								MaterialTheme.colorScheme.onSurfaceVariant
							},
							modifier = Modifier.size(18.dp)
						)
					}
				}
			}

			HorizontalDivider(
				color = aiColors.cardBorder.copy(alpha = 0.65f),
				thickness = 1.dp,
				modifier = Modifier.padding(horizontal = 14.dp)
			)

			Row(
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 14.dp, vertical = 8.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.SpaceBetween
			) {
				Box {
					val isCustomLanguage = selectedLanguage != QueryLanguage.AUTO
					Surface(
						shape = RoundedCornerShape(10.dp),
						color = if (isCustomLanguage) {
							MaterialTheme.colorScheme.secondaryContainer
						} else {
							MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
						},
						border = BorderStroke(
							1.dp,
							if (isCustomLanguage) aiColors.accent.copy(alpha = 0.45f) else aiColors.cardBorder
						),
						modifier = Modifier
							.clip(RoundedCornerShape(10.dp))
							.clickable(enabled = !isGenerating, role = Role.Button) {
								languageMenuExpanded = true
							}
					) {
						Row(
							modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
							verticalAlignment = Alignment.CenterVertically,
							horizontalArrangement = Arrangement.spacedBy(6.dp)
						) {
							GlobeGlyph(
								tint = if (isCustomLanguage) {
									MaterialTheme.colorScheme.onSecondaryContainer
								} else {
									MaterialTheme.colorScheme.onSurfaceVariant
								},
								modifier = Modifier.size(13.dp)
							)
							Text(
								text = "Query language: ${selectedLanguage.displayName}",
								style = MaterialTheme.typography.labelSmall,
								color = if (isCustomLanguage) {
									MaterialTheme.colorScheme.onSecondaryContainer
								} else {
									MaterialTheme.colorScheme.onSurfaceVariant
								}
							)
							ChevronDownGlyph(
								tint = if (isCustomLanguage) {
									MaterialTheme.colorScheme.onSecondaryContainer
								} else {
									MaterialTheme.colorScheme.onSurfaceVariant
								},
								modifier = Modifier.size(11.dp)
							)
						}
					}

					DropdownMenu(
						expanded = languageMenuExpanded,
						onDismissRequest = { languageMenuExpanded = false },
						containerColor = aiColors.cardSurface,
						border = BorderStroke(1.dp, aiColors.cardBorder)
					) {
						QueryLanguage.entries.forEach { language ->
							val isSelected = language == selectedLanguage
							DropdownMenuItem(
								text = {
									Row(
										verticalAlignment = Alignment.CenterVertically,
										horizontalArrangement = Arrangement.spacedBy(10.dp)
									) {
										Text(
											text = language.shortCode,
											style = MaterialTheme.typography.labelSmall,
											fontWeight = FontWeight.SemiBold,
											color = if (isSelected) aiColors.accent else MaterialTheme.colorScheme.onSurfaceVariant
										)
										Text(
											text = if (language == QueryLanguage.AUTO) {
												"Auto (Match query)"
											} else {
												language.displayName
											},
											style = MaterialTheme.typography.bodyMedium,
											fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
											color = if (isSelected) aiColors.accent else MaterialTheme.colorScheme.onSurface
										)
									}
								},
								trailingIcon = {
									if (isSelected) {
										CheckGlyph(
											tint = aiColors.accent,
											modifier = Modifier.size(14.dp)
										)
									}
								},
								onClick = {
									languageMenuExpanded = false
									onLanguageSelect(language)
								}
							)
						}
					}
				}

				if (selectedLanguage != QueryLanguage.AUTO && !isGenerating) {
					Text(
						text = "Reset",
						style = MaterialTheme.typography.labelSmall,
						color = aiColors.accent,
						modifier = Modifier
							.clip(RoundedCornerShape(6.dp))
							.clickable(role = Role.Button) {
								onLanguageSelect(QueryLanguage.AUTO)
							}
							.padding(horizontal = 6.dp, vertical = 4.dp)
					)
				}
			}
		}
	}
}

@Composable
private fun AetherEmblem(
	size: Dp,
	animate: Boolean
) {
	val aiColors = LocalAiColors.current
	val pulse = if (animate) {
		val transition = rememberInfiniteTransition(label = "aether_emblem")
		transition.animateFloat(
			initialValue = 0.88f,
			targetValue = 1.04f,
			animationSpec = infiniteRepeatable(
				animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
				repeatMode = RepeatMode.Reverse
			),
			label = "emblem_pulse"
		).value
	} else {
		1f
	}

	val accent = aiColors.accent
	val ringColor = aiColors.cardBorder

	Canvas(modifier = Modifier.size(size)) {
		val center = Offset(this.size.width / 2f, this.size.height / 2f)
		val radius = this.size.minDimension / 2f

		drawCircle(
			brush = Brush.radialGradient(
				colors = listOf(
					accent.copy(alpha = if (animate) 0.22f else 0.12f),
					Color.Transparent
				),
				center = center,
				radius = radius * pulse
			),
			center = center,
			radius = radius * pulse
		)

		drawCircle(
			color = ringColor,
			radius = radius * 0.88f,
			center = center,
			style = Stroke(width = 1.2.dp.toPx())
		)

		val starR = radius * 0.48f * (if (animate) pulse else 1f)
		val starPath = Path().apply {
			moveTo(center.x, center.y - starR)
			quadraticTo(center.x, center.y, center.x + starR, center.y)
			quadraticTo(center.x, center.y, center.x, center.y + starR)
			quadraticTo(center.x, center.y, center.x - starR, center.y)
			quadraticTo(center.x, center.y, center.x, center.y - starR)
			close()
		}
		drawPath(path = starPath, color = accent)
	}
}

@Composable
private fun SubtleThinkingDots() {
	val aiColors = LocalAiColors.current
	val transition = rememberInfiniteTransition(label = "thinking_dots")
	val alphas = List(3) { index ->
		transition.animateFloat(
			initialValue = 0.25f,
			targetValue = 1f,
			animationSpec = infiniteRepeatable(
				animation = tween(
					durationMillis = 560,
					delayMillis = index * 140,
					easing = FastOutSlowInEasing
				),
				repeatMode = RepeatMode.Reverse
			),
			label = "dot_$index"
		)
	}

	Row(
		horizontalArrangement = Arrangement.spacedBy(5.dp),
		verticalAlignment = Alignment.CenterVertically
	) {
		alphas.forEach { alphaState ->
			Box(
				modifier = Modifier
					.size(6.dp)
					.clip(CircleShape)
					.background(aiColors.accent.copy(alpha = alphaState.value))
			)
		}
	}
}

private fun streamTimingLabel(ttft: Duration?, total: Duration?): String? {
	if (ttft == null || total == null) return null
	val seconds = total.inWholeMilliseconds / 1000.0
	return "TTFT: ${ttft.inWholeMilliseconds} ms · Total: ${"%.1f".format(Locale.US, seconds)} s"
}

@Composable
private fun StopGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		drawRoundRect(
			color = tint,
			cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
		)
	}
}

@Composable
private fun UpArrowGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val w = size.width
		val h = size.height
		val stroke = 2.dp.toPx()
		drawLine(
			color = tint,
			start = Offset(w * 0.5f, h * 0.82f),
			end = Offset(w * 0.5f, h * 0.20f),
			strokeWidth = stroke,
			cap = StrokeCap.Round
		)
		val head = Path().apply {
			moveTo(w * 0.24f, h * 0.44f)
			lineTo(w * 0.5f, h * 0.18f)
			lineTo(w * 0.76f, h * 0.44f)
		}
		drawPath(
			path = head,
			color = tint,
			style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
		)
	}
}

@Composable
private fun ChevronRightGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val w = size.width
		val h = size.height
		val path = Path().apply {
			moveTo(w * 0.32f, h * 0.18f)
			lineTo(w * 0.68f, h * 0.50f)
			lineTo(w * 0.32f, h * 0.82f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
		)
	}
}

@Composable
private fun ChevronDownGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val w = size.width
		val h = size.height
		val path = Path().apply {
			moveTo(w * 0.18f, h * 0.34f)
			lineTo(w * 0.50f, h * 0.66f)
			lineTo(w * 0.82f, h * 0.34f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
		)
	}
}

@Composable
private fun CheckGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val w = size.width
		val h = size.height
		val path = Path().apply {
			moveTo(w * 0.18f, h * 0.52f)
			lineTo(w * 0.42f, h * 0.76f)
			lineTo(w * 0.84f, h * 0.26f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
		)
	}
}

@Composable
private fun GlobeGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val w = size.width
		val h = size.height
		val stroke = 1.3.dp.toPx()
		val center = Offset(w / 2f, h / 2f)
		val radius = size.minDimension * 0.42f

		drawCircle(
			color = tint,
			radius = radius,
			center = center,
			style = Stroke(width = stroke)
		)
		drawOval(
			color = tint,
			topLeft = Offset(center.x - radius * 0.48f, center.y - radius),
			size = androidx.compose.ui.geometry.Size(radius * 0.96f, radius * 2f),
			style = Stroke(width = stroke)
		)
		drawLine(
			color = tint,
			start = Offset(center.x - radius, center.y),
			end = Offset(center.x + radius, center.y),
			strokeWidth = stroke
		)
	}
}

@Preview(showBackground = true)
@Composable
private fun PromptScreenDarkChatPreview() {
	AITheme(darkTheme = true) {
		PromptScreen(
			uiState = AiUiState(
				prompt = "",
				turns = listOf(
					ChatTurn(
						id = 1L,
						prompt = "Explain what a token is in one sentence.",
						modelLabel = "3.5 Flash-Lite",
						promptTokens = 10,
						responseTokens = 28,
						reply = "A token is a small chunk of text—such as a word or part of a word—that a language model processes as a single unit."
					),
					ChatTurn(
						id = 2L,
						prompt = "How does Compose StateFlow work?",
						modelLabel = "3.8 Flash",
						promptTokens = 7,
						isLoading = true
					)
				),
				selectedModel = AiModelOption.GEMINI_3_8_FLASH,
				selectedLanguage = QueryLanguage.SPANISH,
				isGenerating = true
			),
			isDarkTheme = true,
			onToggleTheme = {},
			onModelSelect = {},
			onLanguageSelect = {},
			onPromptChange = {},
			onSendClick = {},
			onRetryTurn = {},
			onCancel = {},
			onClearChat = {}
		)
	}
}

//@Preview(showBackground = true)
@Composable
private fun PromptScreenLightChatPreview() {
	AITheme(darkTheme = false) {
		PromptScreen(
			uiState = AiUiState(
				prompt = "Tell me more about Gemini 2.5 Flash",
				turns = listOf(
					ChatTurn(
						id = 1L,
						prompt = "Explain what a token is in one sentence.",
						promptTokens = 10,
						responseTokens = 28,
						reply = "A token is a small chunk of text—such as a word or part of a word—that a language model processes as a single unit."
					)
				)
			),
			isDarkTheme = false,
			onToggleTheme = {},
			onModelSelect = {},
			onLanguageSelect = {},
			onPromptChange = {},
			onSendClick = {},
			onRetryTurn = {},
			onCancel = {},
			onClearChat = {}
		)
	}
}

//@Preview(showBackground = true)
@Composable
private fun PromptScreenWelcomeDarkPreview() {
	AITheme(darkTheme = true) {
		PromptScreen(
			uiState = AiUiState(),
			isDarkTheme = true,
			onToggleTheme = {},
			onModelSelect = {},
			onLanguageSelect = {},
			onPromptChange = {},
			onSendClick = {},
			onRetryTurn = {},
			onCancel = {},
			onClearChat = {}
		)
	}
}

//@Preview(showBackground = true)
@Composable
private fun PromptScreenErrorDarkPreview() {
	AITheme(darkTheme = true) {
		PromptScreen(
			uiState = AiUiState(
				turns = listOf(
					ChatTurn(
						id = 1L,
						prompt = "Hello Aether",
						errorMessage = "Network request failed. Please check your connection and Firebase configuration."
					)
				)
			),
			isDarkTheme = true,
			onToggleTheme = {},
			onModelSelect = {},
			onLanguageSelect = {},
			onPromptChange = {},
			onSendClick = {},
			onRetryTurn = {},
			onCancel = {},
			onClearChat = {}
		)
	}
}
