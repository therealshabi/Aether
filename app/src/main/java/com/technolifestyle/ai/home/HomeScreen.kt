package com.technolifestyle.ai.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.chat.ThemeToggleButton
import com.technolifestyle.ai.ui.theme.LocalAiColors

enum class AppDestination {
	Home,
	Chat,
	Sampling,
	Roast,
	Interview,
	Quiz,
	Device,
	Summary,
	LocalChat,
	Bench,
	ModelSetup,
	Harness,
	Hybrid,
	CloudSettings,
	RouteLog
}

data class HomeTool(
	val destination: AppDestination,
	val title: String,
	val detail: String
)

val HomeTools = listOf(
	HomeTool(
		destination = AppDestination.Chat,
		title = "Chat",
		detail = "Send a prompt and watch the reply stream in."
	),
	HomeTool(
		destination = AppDestination.Sampling,
		title = "Sampling",
		detail = "See how temperature, Top-K, and Top-P pick the next word."
	),
	HomeTool(
		destination = AppDestination.Roast,
		title = "Roast",
		detail = "Paste Kotlin and get a score, a roast, and a fix."
	),
	HomeTool(
		destination = AppDestination.Interview,
		title = "Mock Interviewer",
		detail = "Practice a short Android interview and read the scorecard."
	),
	HomeTool(
		destination = AppDestination.Quiz,
		title = "Seat 7",
		detail = "Ten questions, two floors you keep, seven crore at the top."
	),
	HomeTool(
		destination = AppDestination.Device,
		title = "Can my phone run AI?",
		detail = "Gemini Nano, free memory, and which local models fit."
	),
	HomeTool(
		destination = AppDestination.Summary,
		title = "Offline summariser",
		detail = "Summarise on this phone, and use the cloud only when Nano cannot."
	),
	HomeTool(
		destination = AppDestination.LocalChat,
		title = "On-device chat",
		detail = "Talk to Gemma running on this phone."
	),
	HomeTool(
		destination = AppDestination.Bench,
		title = "Model bench",
		detail = "Run the same probes on each local model, one at a time."
	),
	HomeTool(
		destination = AppDestination.ModelSetup,
		title = "Model setup",
		detail = "Download the on-device model, then start chatting."
	),
	HomeTool(
		destination = AppDestination.Harness,
		title = "Harness",
		detail = "Time the same tasks on each engine, on the phone and in the cloud."
	),
	HomeTool(
		destination = AppDestination.Hybrid,
		title = "Hybrid chat",
		detail = "Ask on the phone or in the cloud, based on the task."
	)
)

@Composable
fun HomeScreen(
	isDarkTheme: Boolean,
	onToggleTheme: () -> Unit,
	onOpen: (AppDestination) -> Unit,
	modifier: Modifier = Modifier
) {
	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 28.dp),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically
		) {
			Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
				Text(
					text = "Aether",
					style = MaterialTheme.typography.headlineSmall,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = "Tools for trying Gemini on Android.",
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			ThemeToggleButton(
				isDarkTheme = isDarkTheme,
				onClick = onToggleTheme
			)
		}

		Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
			HomeTools.forEach { tool ->
				ToolCard(tool = tool, onOpen = { onOpen(tool.destination) })
			}
		}
	}
}

@Composable
fun DestinationBar(
	title: String,
	onBack: () -> Unit,
	modifier: Modifier = Modifier,
	action: (@Composable () -> Unit)? = null
) {
	val aiColors = LocalAiColors.current
	Row(
		modifier = modifier,
		verticalAlignment = Alignment.CenterVertically
	) {
		Row(
			modifier = Modifier
				.weight(1f)
				.clip(RoundedCornerShape(12.dp))
				.clickable(role = Role.Button, onClick = onBack)
				.padding(vertical = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp)
		) {
			BackChevron(tint = aiColors.accent, modifier = Modifier.size(16.dp))
			Text(
				text = title,
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold
			)
		}
		action?.invoke()
	}
}

@Composable
private fun ToolCard(
	tool: HomeTool,
	onOpen: () -> Unit
) {
	val aiColors = LocalAiColors.current
	Surface(
		shape = RoundedCornerShape(18.dp),
		color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
		border = BorderStroke(1.dp, aiColors.cardBorder),
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(18.dp))
			.clickable(role = Role.Button, onClick = onOpen)
	) {
		Row(
			modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Column(
				modifier = Modifier.weight(1f),
				verticalArrangement = Arrangement.spacedBy(4.dp)
			) {
				Text(
					text = tool.title,
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = tool.detail,
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			ForwardChevron(
				tint = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.size(16.dp)
			)
		}
	}
}

@Composable
private fun BackChevron(tint: Color, modifier: Modifier = Modifier) {
	Canvas(modifier = modifier) {
		val path = Path().apply {
			moveTo(size.width * 0.62f, size.height * 0.18f)
			lineTo(size.width * 0.32f, size.height * 0.50f)
			lineTo(size.width * 0.62f, size.height * 0.82f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
		)
	}
}

@Composable
private fun ForwardChevron(tint: Color, modifier: Modifier = Modifier) {
	Canvas(modifier = modifier) {
		val path = Path().apply {
			moveTo(size.width * 0.38f, size.height * 0.18f)
			lineTo(size.width * 0.68f, size.height * 0.50f)
			lineTo(size.width * 0.38f, size.height * 0.82f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
		)
	}
}
