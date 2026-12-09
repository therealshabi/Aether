package com.technolifestyle.ai.summary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.technolifestyle.ai.estimateTokens
import com.technolifestyle.ai.ui.theme.LocalAiColors
import kotlin.math.roundToInt

private val OnDeviceGreen = Color(0xFF34D399)
private val CloudBlue = Color(0xFF818CF8)
private val OverLimit = Color(0xFFF87171)

@Composable
fun SummaryScreen(
	state: SummaryUiState,
	onArticleChange: (String) -> Unit,
	onCloudAllowed: (Boolean) -> Unit,
	onSummarise: () -> Unit,
	onCancel: () -> Unit,
	modifier: Modifier = Modifier
) {
	val tokens = estimateTokens(state.article)
	val overLimit = tokens > 3_500
	val aiColors = LocalAiColors.current
	val pageScroll = rememberScrollState()
	var summaryTop by remember { mutableIntStateOf(0) }
	val showSummary = state.running || state.source != null || state.summary.isNotEmpty() || state.notice != null

	LaunchedEffect(state.source, state.notice, state.doneMs, state.running) {
		if (!showSummary) return@LaunchedEffect
		withFrameMillis { }
		pageScroll.animateScrollTo(summaryTop.coerceIn(0, pageScroll.maxValue))
	}

	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(pageScroll)
			.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
		verticalArrangement = Arrangement.spacedBy(14.dp)
	) {
		StatusChip(state)
		Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically
		) {
			Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Text(
					text = "Cloud fallback",
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = "Allow cloud when needed",
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			Switch(checked = state.cloudAllowed, onCheckedChange = onCloudAllowed)
		}
		ArticleField(
			article = state.article,
			tokens = tokens,
			overLimit = overLimit,
			compact = showSummary,
			onArticleChange = onArticleChange
		)
		Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			Button(
				onClick = onSummarise,
				enabled = state.article.isNotBlank() && !state.running,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = RoundedCornerShape(14.dp)
			) {
				Text("Summarise", style = MaterialTheme.typography.bodyLarge)
			}
			if (state.running) {
				OutlinedButton(
					onClick = onCancel,
					modifier = Modifier
						.weight(1f)
						.height(48.dp),
					shape = RoundedCornerShape(14.dp)
				) {
					Text("Cancel", style = MaterialTheme.typography.bodyLarge)
				}
			}
		}
		SummaryResult(
			state = state,
			onRetry = onSummarise,
			modifier = Modifier.onGloballyPositioned { coords ->
				summaryTop = coords.positionInParent().y.roundToInt()
			}
		)
	}
}

@Composable
private fun ArticleField(
	article: String,
	tokens: Int,
	overLimit: Boolean,
	compact: Boolean,
	onArticleChange: (String) -> Unit
) {
	val aiColors = LocalAiColors.current
	var focused by remember { mutableStateOf(false) }
	val border = when {
		overLimit -> OverLimit
		focused -> aiColors.accent
		else -> aiColors.cardBorder
	}
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(22.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(if (focused || overLimit) 1.5.dp else 1.dp, border)
	) {
		Column {
			Box(
				Modifier
					.fillMaxWidth()
					.height(4.dp)
					.background(border)
			)
			Text(
				text = "ARTICLE",
				modifier = Modifier.padding(start = 18.dp, top = 14.dp, end = 18.dp),
				color = if (overLimit) OverLimit else aiColors.accent,
				fontWeight = FontWeight.SemiBold,
				fontSize = 12.sp,
				letterSpacing = 1.6.sp
			)
			TextField(
				value = article,
				onValueChange = onArticleChange,
				modifier = Modifier
					.fillMaxWidth()
					.heightIn(min = if (compact) 72.dp else 132.dp)
					.onFocusChanged { focused = it.isFocused },
				placeholder = {
					Text(
						text = "Paste a few paragraphs",
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				},
				textStyle = TextStyle(
					fontSize = 16.sp,
					lineHeight = 24.sp,
					color = MaterialTheme.colorScheme.onSurface
				),
				minLines = if (compact) 2 else 5,
				maxLines = if (compact) 4 else 8,
				colors = TextFieldDefaults.colors(
					focusedContainerColor = Color.Transparent,
					unfocusedContainerColor = Color.Transparent,
					focusedIndicatorColor = Color.Transparent,
					unfocusedIndicatorColor = Color.Transparent,
					cursorColor = aiColors.accent
				)
			)
			HorizontalDivider(color = aiColors.cardBorder)
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 18.dp, vertical = 12.dp),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(
					text = "${article.length} characters",
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
				Text(
					text = if (overLimit) "≈ $tokens tokens · Will use the cloud" else "≈ $tokens tokens",
					style = MaterialTheme.typography.bodyLarge,
					fontWeight = if (overLimit) FontWeight.SemiBold else FontWeight.Normal,
					color = if (overLimit) OverLimit else aiColors.accent
				)
			}
		}
	}
}

@Composable
private fun SummaryResult(
	state: SummaryUiState,
	onRetry: () -> Unit,
	modifier: Modifier = Modifier
) {
	val aiColors = LocalAiColors.current
	val onDevice = state.source?.startsWith("On this phone") == true
	val accent = when {
		onDevice -> OnDeviceGreen
		state.source != null -> CloudBlue
		state.notice != null -> MaterialTheme.colorScheme.error
		else -> aiColors.accent
	}
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(22.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
	) {
		Column {
			Box(
				Modifier
					.fillMaxWidth()
					.height(4.dp)
					.background(accent)
			)
			if (state.running) {
				LinearProgressIndicator(
					modifier = Modifier.fillMaxWidth(),
					color = accent,
					trackColor = accent.copy(alpha = 0.18f)
				)
			}
			Column(
				modifier = Modifier.padding(18.dp),
				verticalArrangement = Arrangement.spacedBy(12.dp)
			) {
				Text(
					text = "SUMMARY",
					color = accent,
					fontWeight = FontWeight.SemiBold,
					fontSize = 12.sp,
					letterSpacing = 1.6.sp
				)
				state.source?.let { label ->
					Surface(
						modifier = Modifier.fillMaxWidth(),
						shape = RoundedCornerShape(12.dp),
						color = accent.copy(alpha = 0.16f)
					) {
						Text(
							text = label,
							modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
							style = MaterialTheme.typography.bodyLarge,
							fontWeight = FontWeight.SemiBold,
							color = accent
						)
					}
				}
				state.notice?.let { message ->
					Text(
						text = message,
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.error
					)
					if (state.noticeCanRetry) {
						Button(
							onClick = onRetry,
							enabled = !state.running,
							modifier = Modifier
								.fillMaxWidth()
								.height(48.dp),
							shape = RoundedCornerShape(12.dp)
						) {
							Text("Retry", style = MaterialTheme.typography.bodyLarge)
						}
					}
				}
				when {
					state.summary.isNotEmpty() -> Text(
						text = state.summary,
						style = TextStyle(
							fontSize = 16.sp,
							lineHeight = 26.sp,
							color = MaterialTheme.colorScheme.onSurface
						)
					)
					state.running && state.notice == null -> Text(
						text = "Reading the article. The summary will appear here.",
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					state.notice == null -> Text(
						text = "The summary stays in this panel, from the first line.",
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				timingLine(state.firstWordsMs, state.doneMs)?.let { line ->
					HorizontalDivider(color = aiColors.cardBorder)
					Text(
						text = line,
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
		}
	}
}

@Composable
private fun StatusChip(state: SummaryUiState) {
	val (label, color) = when (state.phase) {
		NanoPhase.Ready -> "Gemini Nano ready" to OnDeviceGreen
		NanoPhase.Downloading -> {
			val percent = (state.downloadProgress * 100).toInt().coerceIn(0, 100)
			"Downloading Gemini Nano… $percent%" to CloudBlue
		}
		NanoPhase.Checking -> "Checking Gemini Nano…" to MaterialTheme.colorScheme.onSurfaceVariant
		NanoPhase.Unavailable -> "No Gemini Nano on this phone" to MaterialTheme.colorScheme.onSurfaceVariant
	}
	Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.16f)) {
			Text(
				text = label,
				modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
				style = MaterialTheme.typography.bodyLarge,
				fontWeight = FontWeight.SemiBold,
				color = color
			)
		}
		if (state.phase == NanoPhase.Downloading) {
			LinearProgressIndicator(
				progress = { state.downloadProgress.coerceIn(0f, 1f) },
				modifier = Modifier.fillMaxWidth()
			)
		}
	}
}

private fun timingLine(firstWordsMs: Long?, doneMs: Long?): String? {
	val first = firstWordsMs ?: return null
	val done = doneMs ?: return "First words in $first ms"
	return "First words in $first ms · done in $done ms"
}
