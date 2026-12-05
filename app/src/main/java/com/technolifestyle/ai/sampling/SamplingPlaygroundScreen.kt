@file:OptIn(ExperimentalMaterial3Api::class)

package com.technolifestyle.ai.sampling

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SamplingPlaygroundScreen(
	uiState: SamplingUiState,
	onTemperatureChange: (Float) -> Unit,
	onTopKChange: (Int) -> Unit,
	onTopPChange: (Float) -> Unit,
	onPickTwenty: () -> Unit,
	modifier: Modifier = Modifier
) {
	val aiColors = LocalAiColors.current

	Box(modifier = modifier.fillMaxSize()) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.background(
					Brush.verticalGradient(
						colors = listOf(aiColors.backgroundTop, aiColors.backgroundBottom)
					)
				)
		)

		Column(modifier = Modifier.fillMaxSize()) {
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState())
				.padding(horizontal = 16.dp, vertical = 12.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Surface(
				shape = RoundedCornerShape(18.dp),
				color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
				border = BorderStroke(1.dp, aiColors.cardBorder),
				modifier = Modifier.fillMaxWidth()
			) {
				Column(
					modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
					verticalArrangement = Arrangement.spacedBy(6.dp)
				) {
					Text(
						text = "Sampling playground",
						style = MaterialTheme.typography.labelMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					Text(
						text = "The best thing about Android is that it's ___",
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold,
						color = MaterialTheme.colorScheme.onSurface
					)
				}
			}

			ControlCard(
				label = "Temperature",
				hint = "0.1 stays on the favorite. 2.0 spreads the chance.",
				valueLabel = "%.1f".format(Locale.US, uiState.temperature),
				rangeLabel = "0.1 – 2.0",
				value = uiState.temperature,
				valueRange = 0.1f..2f,
				onValueChange = onTemperatureChange
			)
			ControlCard(
				label = "Top-K",
				hint = "Keep only this many of the most likely words.",
				valueLabel = uiState.topK.toString(),
				rangeLabel = "1 – 6",
				value = uiState.topK.toFloat(),
				valueRange = 1f..6f,
				steps = 4,
				onValueChange = { onTopKChange(it.roundToInt()) }
			)
			ControlCard(
				label = "Top-P",
				hint = "Stop once the kept words cover this share.",
				valueLabel = "%.2f".format(Locale.US, uiState.topP),
				rangeLabel = "0.10 – 1.00",
				value = uiState.topP,
				valueRange = 0.1f..1f,
				onValueChange = onTopPChange
			)

			Surface(
				shape = RoundedCornerShape(18.dp),
				color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
				border = BorderStroke(1.dp, aiColors.cardBorder),
				modifier = Modifier.fillMaxWidth()
			) {
				Column(
					modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
					verticalArrangement = Arrangement.spacedBy(12.dp)
				) {
					Text(
						text = "Dimmed words are removed by Top-K or Top-P.",
						style = MaterialTheme.typography.labelSmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					uiState.words.forEach { word ->
						WordProbabilityBar(word)
					}
				}
			}

			uiState.pickCounts?.let { counts ->
				Surface(
					shape = RoundedCornerShape(18.dp),
					color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
					border = BorderStroke(1.dp, aiColors.cardBorder),
					modifier = Modifier.fillMaxWidth()
				) {
					Column(
						modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
						verticalArrangement = Arrangement.spacedBy(8.dp)
					) {
						Text(
							text = "Times picked",
							style = MaterialTheme.typography.labelMedium,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
						counts.forEach { (word, count) ->
							Row(
								modifier = Modifier.fillMaxWidth(),
								horizontalArrangement = Arrangement.SpaceBetween,
								verticalAlignment = Alignment.CenterVertically
							) {
								Text(
									text = word,
									style = MaterialTheme.typography.bodyLarge,
									color = if (count == 0) {
										MaterialTheme.colorScheme.onSurfaceVariant
									} else {
										MaterialTheme.colorScheme.onSurface
									}
								)
								Text(
									text = count.toString(),
									style = MaterialTheme.typography.titleSmall,
									fontWeight = FontWeight.SemiBold,
									color = if (count == 0) {
										MaterialTheme.colorScheme.onSurfaceVariant
									} else {
										aiColors.accent
									}
								)
							}
						}
					}
				}
			}
		}
			Surface(
				color = aiColors.backgroundBottom,
				modifier = Modifier.fillMaxWidth()
			) {
				Surface(
					shape = RoundedCornerShape(16.dp),
					color = aiColors.accent,
					modifier = Modifier
						.fillMaxWidth()
						.padding(horizontal = 16.dp, vertical = 12.dp)
						.clip(RoundedCornerShape(16.dp))
						.clickable(role = Role.Button, onClick = onPickTwenty)
				) {
					Text(
						text = "Pick 20 words",
						modifier = Modifier
							.fillMaxWidth()
							.padding(vertical = 14.dp),
						style = MaterialTheme.typography.titleSmall,
						fontWeight = FontWeight.SemiBold,
						color = MaterialTheme.colorScheme.onPrimary,
						textAlign = androidx.compose.ui.text.style.TextAlign.Center
					)
				}
			}
		}
	}
}

@Composable
private fun ControlCard(
	label: String,
	hint: String,
	valueLabel: String,
	rangeLabel: String,
	value: Float,
	valueRange: ClosedFloatingPointRange<Float>,
	steps: Int = 0,
	onValueChange: (Float) -> Unit
) {
	val aiColors = LocalAiColors.current
	Surface(
		shape = RoundedCornerShape(18.dp),
		color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
		border = BorderStroke(1.dp, aiColors.cardBorder),
		modifier = Modifier.fillMaxWidth()
	) {
		Column(
			modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
			verticalArrangement = Arrangement.spacedBy(2.dp)
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically
			) {
				Text(
					text = label,
					style = MaterialTheme.typography.titleSmall,
					fontWeight = FontWeight.SemiBold
				)
				Surface(
					shape = RoundedCornerShape(8.dp),
					color = aiColors.accent.copy(alpha = 0.14f)
				) {
					Text(
						text = valueLabel,
						modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
						style = MaterialTheme.typography.labelMedium,
						fontWeight = FontWeight.SemiBold,
						color = aiColors.accent
					)
				}
			}
			Text(
				text = hint,
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			Slider(
				value = value,
				onValueChange = onValueChange,
				valueRange = valueRange,
				steps = steps,
				thumb = { FineSliderThumb() },
				track = { sliderState ->
					FineSliderTrack(sliderState)
				}
			)
			Text(
				text = rangeLabel,
				style = MaterialTheme.typography.labelSmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun FineSliderThumb() {
	val aiColors = LocalAiColors.current
	Box(
		modifier = Modifier
			.size(22.dp)
			.clip(CircleShape)
			.background(aiColors.cardSurface)
			.border(2.dp, aiColors.accent, CircleShape)
	)
}

@Composable
private fun FineSliderTrack(state: SliderState) {
	val aiColors = LocalAiColors.current
	val fraction = state.coercedValueAsFraction
	Canvas(
		modifier = Modifier
			.fillMaxWidth()
			.height(22.dp)
	) {
		val y = size.height / 2f
		val stroke = 4.dp.toPx()
		drawLine(
			color = aiColors.cardBorder,
			start = Offset(0f, y),
			end = Offset(size.width, y),
			strokeWidth = stroke,
			cap = StrokeCap.Round
		)
		drawLine(
			color = aiColors.accent,
			start = Offset(0f, y),
			end = Offset(size.width * fraction, y),
			strokeWidth = stroke,
			cap = StrokeCap.Round
		)
		val tickCount = state.steps + 2
		if (state.steps > 0) {
			repeat(tickCount) { index ->
				val x = size.width * index / (tickCount - 1).toFloat()
				val tickColor = if (index / (tickCount - 1).toFloat() <= fraction) {
					aiColors.accent
				} else {
					aiColors.cardBorder
				}
				drawCircle(
					color = tickColor,
					radius = 2.5.dp.toPx(),
					center = Offset(x, y)
				)
			}
		}
	}
}

@Composable
private fun WordProbabilityBar(word: WordChance) {
	val aiColors = LocalAiColors.current
	val color = if (word.kept) aiColors.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
	val track = if (word.kept) {
		aiColors.accent.copy(alpha = 0.16f)
	} else {
		MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
	}
	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp)
	) {
		Text(
			text = word.word,
			modifier = Modifier.width(92.dp),
			style = MaterialTheme.typography.bodyMedium,
			fontWeight = if (word.kept) FontWeight.Medium else FontWeight.Normal,
			color = color
		)
		Box(
			modifier = Modifier
				.weight(1f)
				.height(8.dp)
				.clip(RoundedCornerShape(8.dp))
				.background(track)
		) {
			Box(
				modifier = Modifier
					.fillMaxHeight()
					.fillMaxWidth(word.probability.toFloat().coerceIn(0f, 1f))
					.background(color)
			)
		}
		Text(
			text = "%.1f%%".format(Locale.US, word.probability * 100),
			modifier = Modifier.width(52.dp),
			style = MaterialTheme.typography.labelMedium,
			color = color
		)
	}
}
