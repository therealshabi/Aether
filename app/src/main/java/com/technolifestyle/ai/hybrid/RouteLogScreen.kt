package com.technolifestyle.ai.hybrid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.Decision
import com.technolifestyle.ai.Kind
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale

@Composable
fun RouteLogScreen(
	decisions: List<Decision>,
	modifier: Modifier = Modifier
) {
	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		if (decisions.isEmpty()) {
			Text(
				text = "No routes yet. Send a message first.",
				style = MaterialTheme.typography.bodyLarge
			)
		}
		decisions.forEach { decision ->
			Surface(
				modifier = Modifier.fillMaxWidth(),
				shape = RoundedCornerShape(16.dp),
				color = LocalAiColors.current.cardSurface,
				border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
			) {
				Column(
					modifier = Modifier.padding(16.dp),
					verticalArrangement = Arrangement.spacedBy(4.dp)
				) {
					Text(
						text = decision.kind.title(),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
					Text(text = "Route: ${decision.route.place()}", style = MaterialTheme.typography.bodyMedium)
					Text(text = "Reason: ${decision.why}", style = MaterialTheme.typography.bodyMedium)
					Text(
						text = "Fell back: ${if (decision.fellBack) "Yes" else "No"}",
						style = MaterialTheme.typography.bodyMedium
					)
					Text(
						text = "Time: ${String.format(Locale.US, "%,d ms", decision.totalMs)}",
						style = MaterialTheme.typography.bodyMedium
					)
				}
			}
		}
	}
}

private fun Kind.title() = when (this) {
	Kind.SHORT -> "Short answer"
	Kind.SUMMARY -> "Summary"
	Kind.JSON -> "JSON"
}

private fun String.place() = when (this) {
	"DEVICE" -> "On this phone"
	"CLOUD" -> "Cloud"
	else -> this
}
