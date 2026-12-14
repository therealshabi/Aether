package com.technolifestyle.ai.hybrid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.Kind
import com.technolifestyle.ai.ui.theme.LocalAiColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HybridChatScreen(
	state: HybridUiState,
	onKind: (Kind) -> Unit,
	onPrompt: (String) -> Unit,
	onPrivate: (Boolean) -> Unit,
	onSend: () -> Unit,
	onOpenSettings: () -> Unit,
	onOpenDownload: () -> Unit,
	modifier: Modifier = Modifier
) {
	val focus = LocalFocusManager.current
	val keyboard = LocalSoftwareKeyboardController.current
	val resultRequester = remember { BringIntoViewRequester() }
	val showResult = state.running || state.source != null || state.reply.isNotEmpty() || state.blocked != null
	LaunchedEffect(showResult, state.source, state.blocked) {
		if (showResult) resultRequester.bringIntoView()
	}
	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Text(
			text = "Task",
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.SemiBold
		)
		FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			Kind.entries.forEach { kind ->
				FilterChip(
					selected = state.kind == kind,
					onClick = { onKind(kind) },
					label = { Text(kind.title()) }
				)
			}
		}
		OutlinedTextField(
			value = state.prompt,
			onValueChange = onPrompt,
			modifier = Modifier.fillMaxWidth(),
			label = { Text("Message") },
			minLines = 1,
			maxLines = 4,
			trailingIcon = if (state.prompt.isNotEmpty()) {
				{
					IconButton(onClick = { onPrompt("") }) {
						ClearMark(
							modifier = Modifier
								.size(20.dp)
								.semantics { contentDescription = "Clear message" }
						)
					}
				}
			} else {
				null
			}
		)
		Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.SpaceBetween
		) {
			Text(text = "Keep this private", style = MaterialTheme.typography.bodyLarge)
			Switch(checked = state.private, onCheckedChange = onPrivate)
		}
		Button(
			onClick = {
				focus.clearFocus()
				keyboard?.hide()
				onSend()
			},
			enabled = !state.running && state.prompt.isNotBlank(),
			modifier = Modifier.fillMaxWidth()
		) {
			Text(if (state.running) "Sending" else "Send")
		}
		if (state.running || state.source != null || state.reply.isNotEmpty()) {
			ReplyBox(
				source = state.source,
				reply = state.reply,
				running = state.running,
				modifier = Modifier
					.fillMaxWidth()
					.bringIntoViewRequester(resultRequester)
			)
		}
		state.blocked?.let { why ->
			Surface(
				modifier = Modifier
					.fillMaxWidth()
					.bringIntoViewRequester(resultRequester),
				shape = RoundedCornerShape(18.dp),
				color = MaterialTheme.colorScheme.errorContainer
			) {
				Column(
					modifier = Modifier.padding(16.dp),
					verticalArrangement = Arrangement.spacedBy(12.dp)
				) {
					Text(
						text = why,
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onErrorContainer
					)
					Button(
						onClick = if (state.blockedNeedsModel) onOpenDownload else onOpenSettings,
						modifier = Modifier.fillMaxWidth()
					) {
						Text(if (state.blockedNeedsModel) "Download the model" else "Cloud settings")
					}
				}
			}
		}
	}
}

@Composable
private fun ReplyBox(
	source: String?,
	reply: String,
	running: Boolean,
	modifier: Modifier = Modifier
) {
	val colors = LocalAiColors.current
	Surface(
		modifier = modifier,
		shape = RoundedCornerShape(18.dp),
		color = colors.cardSurface,
		border = BorderStroke(1.dp, colors.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Text(
				text = "Reply",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold
			)
			source?.let {
				AssistChip(
					onClick = {},
					label = { Text(it) },
					leadingIcon = {
						SourceMark(
							onPhone = it.startsWith("On this phone"),
							modifier = Modifier.size(16.dp)
						)
					}
				)
			}
			Text(
				text = reply.ifEmpty { if (running) "Writing…" else "" },
				style = MaterialTheme.typography.bodyLarge
			)
		}
	}
}

@Composable
private fun ClearMark(modifier: Modifier = Modifier) {
	val color = LocalContentColor.current
	Canvas(modifier) {
		val inset = size.minDimension * 0.22f
		val stroke = size.minDimension * 0.12f
		drawLine(
			color = color,
			start = Offset(inset, inset),
			end = Offset(size.width - inset, size.height - inset),
			strokeWidth = stroke,
			cap = StrokeCap.Round
		)
		drawLine(
			color = color,
			start = Offset(size.width - inset, inset),
			end = Offset(inset, size.height - inset),
			strokeWidth = stroke,
			cap = StrokeCap.Round
		)
	}
}

@Composable
private fun SourceMark(onPhone: Boolean, modifier: Modifier = Modifier) {
	val color = LocalContentColor.current
	Canvas(modifier) {
		if (onPhone) {
			drawRoundRect(
				color = color,
				topLeft = Offset(size.width * 0.28f, size.height * 0.08f),
				size = Size(size.width * 0.44f, size.height * 0.72f),
				cornerRadius = CornerRadius(size.width * 0.08f),
				style = Stroke(width = size.width * 0.08f)
			)
			drawLine(
				color = color,
				start = Offset(size.width * 0.38f, size.height * 0.88f),
				end = Offset(size.width * 0.62f, size.height * 0.88f),
				strokeWidth = size.width * 0.08f
			)
		} else {
			drawCircle(color, radius = size.minDimension * 0.22f, center = Offset(size.width * 0.38f, size.height * 0.58f))
			drawCircle(color, radius = size.minDimension * 0.28f, center = Offset(size.width * 0.62f, size.height * 0.48f))
		}
	}
}

private fun Kind.title() = when (this) {
	Kind.SHORT -> "Short answer"
	Kind.SUMMARY -> "Summary"
	Kind.JSON -> "JSON"
}
