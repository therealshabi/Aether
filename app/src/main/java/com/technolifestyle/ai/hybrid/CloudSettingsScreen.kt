package com.technolifestyle.ai.hybrid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.CloudPolicy

@Composable
fun CloudSettingsScreen(
	policy: CloudPolicy,
	onPolicy: (CloudPolicy) -> Unit,
	modifier: Modifier = Modifier
) {
	Column(
		modifier = modifier
			.fillMaxSize()
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(4.dp)
	) {
		Text(
			text = "Use the cloud",
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.SemiBold,
			modifier = Modifier.padding(bottom = 8.dp)
		)
		CloudPolicy.entries.forEach { option ->
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.selectable(
						selected = policy == option,
						role = Role.RadioButton,
						onClick = { onPolicy(option) }
					)
					.padding(vertical = 4.dp),
				verticalAlignment = Alignment.CenterVertically
			) {
				RadioButton(selected = policy == option, onClick = { onPolicy(option) })
				Text(text = option.label(), style = MaterialTheme.typography.bodyLarge)
			}
		}
	}
}

private fun CloudPolicy.label() = when (this) {
	CloudPolicy.NEVER -> "Never"
	CloudPolicy.WIFI_ONLY -> "Wi-Fi only"
	CloudPolicy.ALLOWED -> "Allowed"
}
