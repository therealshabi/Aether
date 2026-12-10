package com.technolifestyle.ai.localchat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NewChatButton(onClick: () -> Unit) {
	TextButton(onClick = onClick) {
		Text(text = "New chat")
	}
}

@Composable
fun LocalChatScreen(
	state: LocalChatUiState,
	onLoad: () -> Unit,
	onDraft: (String) -> Unit,
	onSend: () -> Unit,
	onStop: () -> Unit,
	modifier: Modifier = Modifier
) {
	val listState = rememberLazyListState()
	val tail = state.messages.lastOrNull()?.text.orEmpty()
	LaunchedEffect(state.messages.size, tail) {
		if (state.messages.isNotEmpty()) {
			listState.animateScrollToItem(state.messages.lastIndex)
		}
	}

	Column(
		modifier = modifier
			.fillMaxSize()
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		ModelCard(state = state, onLoad = onLoad)
		LazyColumn(
			state = listState,
			modifier = Modifier.weight(1f),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			items(state.messages, key = { it.id }) { turn ->
				TurnBubble(turn = turn, waiting = state.streaming && turn.id == state.messages.last().id)
			}
		}
		if (state.phase == LoadPhase.Ready && state.notice != null) {
			Text(
				text = state.notice,
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.error
			)
		}
		Composer(
			draft = state.draft,
			canSend = state.phase == LoadPhase.Ready && !state.streaming && state.draft.isNotBlank(),
			streaming = state.streaming,
			onDraft = onDraft,
			onSend = onSend,
			onStop = onStop
		)
	}
}

@Composable
private fun ModelCard(state: LocalChatUiState, onLoad: () -> Unit) {
	val aiColors = LocalAiColors.current
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			when (state.phase) {
				LoadPhase.Idle -> {
					Text(
						text = "Model not loaded",
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
					Button(onClick = onLoad) { Text(text = "Load") }
				}

				LoadPhase.Loading -> {
					Text(
						text = "Loading… (this can take upto 10 seconds or more)",
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
					CircularProgressIndicator()
				}

				LoadPhase.Ready -> {
					val ms = String.format(Locale.US, "%,d", state.loadMs)
					Text(
						text = "Gemma · ${state.backend} · loaded in $ms ms",
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
				}

				LoadPhase.Failed -> {
					val missing = state.notice.orEmpty().contains("adb push")
					Text(
						text = if (missing) "The model file isn't on this phone yet." else state.notice.orEmpty(),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.error
					)
					if (missing) {
						SelectionContainer {
							Text(
								text = state.notice.orEmpty().substringAfter('\n'),
								style = MaterialTheme.typography.bodySmall,
								fontFamily = FontFamily.Monospace,
								color = MaterialTheme.colorScheme.onSurface
							)
						}
					}
					Button(onClick = onLoad) { Text(text = "Load") }
				}
			}
		}
	}
}

@Composable
private fun TurnBubble(turn: LocalTurn, waiting: Boolean) {
	val aiColors = LocalAiColors.current
	Column(
		modifier = Modifier.fillMaxWidth(),
		horizontalAlignment = if (turn.fromUser) Alignment.End else Alignment.Start
	) {
		Surface(
			modifier = Modifier.widthIn(max = 300.dp),
			shape = RoundedCornerShape(
				topStart = 16.dp,
				topEnd = 16.dp,
				bottomStart = if (turn.fromUser) 16.dp else 4.dp,
				bottomEnd = if (turn.fromUser) 4.dp else 16.dp
			),
			color = if (turn.fromUser) aiColors.userBubble else aiColors.cardSurface,
			border = BorderStroke(
				1.dp,
				if (turn.fromUser) aiColors.userBubbleBorder else aiColors.cardBorder
			)
		) {
			if (!turn.fromUser && turn.text.isEmpty() && waiting) {
				Box(modifier = Modifier.padding(14.dp)) {
					CircularProgressIndicator(
						modifier = Modifier.size(18.dp),
						strokeWidth = 2.dp
					)
				}
			} else {
				Text(
					text = turn.text,
					modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
					style = MaterialTheme.typography.bodyLarge,
					color = if (turn.fromUser) aiColors.userBubbleText else MaterialTheme.colorScheme.onSurface
				)
			}
		}
		val stats = turn.stats
		if (!turn.fromUser && stats != null) {
			val rate = stats.tokensPerSecond.roundToInt()
			Text(
				text = "First token ${stats.firstTokenMs.coerceAtLeast(0)} ms · ≈ $rate tokens/s",
				modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
				style = MaterialTheme.typography.labelSmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun Composer(
	draft: String,
	canSend: Boolean,
	streaming: Boolean,
	onDraft: (String) -> Unit,
	onSend: () -> Unit,
	onStop: () -> Unit
) {
	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.Bottom
	) {
		OutlinedTextField(
			value = draft,
			onValueChange = onDraft,
			modifier = Modifier.weight(1f),
			enabled = !streaming,
			placeholder = { Text(text = "Message Gemma") },
			maxLines = 4
		)
		if (streaming) {
			Button(onClick = onStop) { Text(text = "Stop") }
		} else {
			Button(onClick = onSend, enabled = canSend) { Text(text = "Send") }
		}
	}
}
