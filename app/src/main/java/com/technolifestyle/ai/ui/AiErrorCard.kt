package com.technolifestyle.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AiErrorCard(
	message: String,
	onRetry: () -> Unit,
	showRetry: Boolean = true,
	enabled: Boolean = true,
	modifier: Modifier = Modifier
) {
	Card(
		modifier = modifier.fillMaxWidth(),
		colors = CardDefaults.cardColors(
			containerColor = MaterialTheme.colorScheme.errorContainer,
			contentColor = MaterialTheme.colorScheme.onErrorContainer
		)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Text(text = message, style = MaterialTheme.typography.bodyLarge)
			if (showRetry) {
				Button(
					onClick = onRetry,
					enabled = enabled,
					modifier = Modifier
						.fillMaxWidth()
						.height(48.dp)
				) {
					Text(text = "Retry")
				}
			}
		}
	}
}
