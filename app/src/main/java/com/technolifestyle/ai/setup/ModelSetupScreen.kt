package com.technolifestyle.ai.setup

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.technolifestyle.ai.ModelState
import com.technolifestyle.ai.ui.theme.LocalAiColors

@Composable
fun ModelSetupScreen(
	state: ModelSetupUiState,
	onWifiOnly: (Boolean) -> Unit,
	onDownload: () -> Unit,
	onCancel: () -> Unit,
	onStartChat: () -> Unit,
	modifier: Modifier = Modifier
) {
	val context = LocalContext.current
	val permissionLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.RequestPermission()
	) { onDownload() }
	val download = {
		val needsNotification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
			ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
			PackageManager.PERMISSION_GRANTED
		if (needsNotification) {
			permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
		} else {
			onDownload()
		}
	}

	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		when (val model = state.model) {
			ModelState.NotDownloaded -> {
				InfoCard("This feature needs a 584 MB AI model. It stays on your phone.")
				WifiSwitch(checked = state.wifiOnly, onChecked = onWifiOnly)
				Button(onClick = download, modifier = Modifier.fillMaxWidth()) {
					Text("Download")
				}
			}

			ModelState.Waiting -> {
				InfoCard(
					text = if (state.wifiOnly) "Waiting for Wi-Fi…" else "Waiting for network…",
					tone = CardTone.Warning
				)
				WifiSwitch(checked = state.wifiOnly, onChecked = onWifiOnly)
				Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
					Text("Cancel")
				}
			}

			is ModelState.Downloading -> {
				InfoCard("${model.doneMb} of ${model.totalMb} MB")
				LinearProgressIndicator(
					progress = {
						if (model.totalMb == 0L) 0f else model.doneMb / model.totalMb.toFloat()
					},
					modifier = Modifier.fillMaxWidth()
				)
				WifiSwitch(checked = state.wifiOnly, onChecked = onWifiOnly)
				Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
					Text("Cancel")
				}
			}

			ModelState.Checking -> {
				InfoCard("Checking the file…")
				LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
			}

			ModelState.Ready -> {
				val took = state.elapsedMs?.let { "Downloaded in ${formatDuration(it)}." }
				InfoCard(listOfNotNull("The model is on this phone.", took).joinToString("\n"))
				Button(onClick = onStartChat, modifier = Modifier.fillMaxWidth()) {
					Text("Start chatting")
				}
			}

			is ModelState.Failed -> {
				InfoCard(text = model.reason, tone = CardTone.Error)
				WifiSwitch(checked = state.wifiOnly, onChecked = onWifiOnly)
				Button(onClick = download, modifier = Modifier.fillMaxWidth()) {
					Text("Try again")
				}
			}
		}
	}
}

private fun formatDuration(ms: Long): String {
	val totalSec = (ms / 1000).coerceAtLeast(1)
	val hours = totalSec / 3600
	val minutes = (totalSec % 3600) / 60
	val seconds = totalSec % 60
	return when {
		hours > 0 -> "$hours hr $minutes min"
		minutes > 0 -> "$minutes min $seconds sec"
		else -> "$seconds sec"
	}
}

private enum class CardTone { Neutral, Warning, Error }

@Composable
private fun InfoCard(text: String, tone: CardTone = CardTone.Neutral) {
	val aiColors = LocalAiColors.current
	val container: Color
	val border: Color
	val content: Color
	when (tone) {
		CardTone.Neutral -> {
			container = aiColors.cardSurface
			border = aiColors.cardBorder
			content = MaterialTheme.colorScheme.onSurface
		}
		CardTone.Error -> {
			container = MaterialTheme.colorScheme.errorContainer
			border = aiColors.errorBorder
			content = MaterialTheme.colorScheme.onErrorContainer
		}
		CardTone.Warning -> if (aiColors.isDark) {
			container = Color(0xFF2A2208)
			border = Color(0xFF8A6A12)
			content = Color(0xFFFDE68A)
		} else {
			container = Color(0xFFFFFBEB)
			border = Color(0xFFF5D061)
			content = Color(0xFF92400E)
		}
	}
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = container,
		border = BorderStroke(1.dp, border)
	) {
		Text(
			text = text,
			modifier = Modifier.padding(16.dp),
			style = MaterialTheme.typography.bodyLarge,
			color = content
		)
	}
}

@Composable
private fun WifiSwitch(checked: Boolean, onChecked: (Boolean) -> Unit) {
	Row(
		modifier = Modifier.fillMaxWidth(),
		verticalAlignment = Alignment.CenterVertically
	) {
		Text(
			text = "Wi-Fi only",
			modifier = Modifier.weight(1f),
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.SemiBold
		)
		Switch(checked = checked, onCheckedChange = onChecked)
	}
}
