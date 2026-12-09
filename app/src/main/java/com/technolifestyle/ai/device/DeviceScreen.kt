package com.technolifestyle.ai.device

import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.core.content.FileProvider
import com.technolifestyle.ai.Fit
import com.technolifestyle.ai.NanoStatus
import com.technolifestyle.ai.ui.theme.LocalAiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private val CardShape = RoundedCornerShape(18.dp)
private val FitsGreen = Color(0xFF1B7F4E)
private val TightAmber = Color(0xFFB86E00)
private val NoRoomRed = Color(0xFFB42318)
private val UnavailableGrey = Color(0xFF6B7280)
private val Slip = Color(0xFF161A2E)
private val SlipInset = Color(0xFF0E1224)
private val SlipInk = Color(0xFFF4F6FF)
private val SlipMuted = Color(0xFFA8B0C8)
private val SlipAccent = Color(0xFF818CF8)

@Composable
fun DeviceScreen(
	state: DeviceUiState,
	modifier: Modifier = Modifier
) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val reportLayer = rememberGraphicsLayer()
	var shareError by remember { mutableStateOf<String?>(null) }
	val facts = state.facts

	Column(modifier = modifier.fillMaxSize()) {
		Column(
			modifier = Modifier
				.weight(1f)
				.verticalScroll(rememberScrollState())
				.padding(horizontal = 16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			if (facts == null) {
				CircularProgressIndicator(
					modifier = Modifier
						.padding(top = 48.dp)
						.align(Alignment.CenterHorizontally)
				)
			} else {
				HeaderCard(name = facts.name, chip = facts.chip, android = facts.android)
				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(8.dp)
				) {
					StatTile("Total RAM", facts.totalRamGb, Modifier.weight(1f))
					StatTile("Free RAM", facts.freeRamGb, Modifier.weight(1f))
					StatTile("Free storage", facts.freeStorageGb, Modifier.weight(1f))
				}
				NanoBadge(status = state.nano)
				state.models.forEach { rated ->
					ModelRow(rated)
				}
				Text(
					text = "Rule of thumb: model + KV cache ≈ 1.3 × file size; one app should use at most about a third of RAM.",
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
				Text(
					text = "Report card",
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				ReportCard(
					state = state,
					modifier = Modifier.drawWithContent {
						reportLayer.record(size = size.toIntSize()) {
							this@drawWithContent.drawContent()
						}
						drawLayer(reportLayer)
					}
				)
			}
			Spacer(Modifier.height(12.dp))
		}
		Column(
			modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp)
		) {
			shareError?.let { message ->
				Text(
					text = message,
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.error
				)
			}
			Button(
				onClick = {
					scope.launch {
						shareError = null
						try {
							shareReport(context, reportLayer)
						} catch (error: Exception) {
							shareError = error.localizedMessage ?: "Could not share the report."
						}
					}
				},
				enabled = facts != null,
				modifier = Modifier
					.fillMaxWidth()
					.height(52.dp),
				shape = RoundedCornerShape(14.dp)
			) {
				Text(
					text = "Share report card",
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
			}
		}
	}
}

@Composable
private fun HeaderCard(name: String, chip: String, android: Int) {
	val aiColors = LocalAiColors.current
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = CardShape,
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(4.dp)
		) {
			Text(
				text = name,
				style = MaterialTheme.typography.titleLarge,
				fontWeight = FontWeight.SemiBold
			)
			Text(
				text = chip,
				style = MaterialTheme.typography.bodyLarge,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			Text(
				text = "Android $android",
				style = MaterialTheme.typography.bodyLarge,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun StatTile(label: String, gigabytes: Double, modifier: Modifier = Modifier) {
	val aiColors = LocalAiColors.current
	Surface(
		modifier = modifier,
		shape = CardShape,
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(12.dp),
			verticalArrangement = Arrangement.spacedBy(4.dp)
		) {
			Text(
				text = label,
				style = MaterialTheme.typography.labelLarge,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
			Text(
				text = gigabytes.gb(),
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold
			)
		}
	}
}

@Composable
private fun NanoBadge(status: NanoStatus?) {
	val color = when (status) {
		NanoStatus.AVAILABLE -> FitsGreen
		NanoStatus.DOWNLOADABLE, NanoStatus.DOWNLOADING -> TightAmber
		NanoStatus.UNAVAILABLE -> UnavailableGrey
		null -> UnavailableGrey
	}
	Column(
		modifier = Modifier.fillMaxWidth(),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		Surface(
			modifier = Modifier
				.fillMaxWidth()
				.height(88.dp),
			shape = RoundedCornerShape(24.dp),
			color = color
		) {
			Row(
				modifier = Modifier.fillMaxSize(),
				horizontalArrangement = Arrangement.Center,
				verticalAlignment = Alignment.CenterVertically
			) {
				if (status == null) {
					CircularProgressIndicator(color = Color.White)
				} else {
					Text(
						text = "Gemini Nano",
						style = MaterialTheme.typography.headlineSmall,
						fontWeight = FontWeight.SemiBold,
						color = Color.White
					)
				}
			}
		}
		Text(
			text = status?.label ?: "Checking this phone…",
			style = MaterialTheme.typography.bodyLarge,
			textAlign = TextAlign.Center
		)
	}
}

@Composable
private fun ModelRow(rated: RatedModel) {
	val aiColors = LocalAiColors.current
	val (label, color) = when (rated.fit) {
		Fit.FITS -> "Fits" to FitsGreen
		Fit.TIGHT -> "Tight" to TightAmber
		Fit.NO_ROOM -> "No room" to NoRoomRed
	}
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = CardShape,
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Row(
			modifier = Modifier.padding(14.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Column(
				modifier = Modifier.weight(1f),
				verticalArrangement = Arrangement.spacedBy(2.dp)
			) {
				Text(
					text = rated.model.name,
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = rated.model.fileGb.gb(),
					style = MaterialTheme.typography.bodyLarge
				)
				Text(
					text = rated.model.measured,
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			Surface(shape = RoundedCornerShape(999.dp), color = color) {
				Text(
					text = label,
					modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
					style = MaterialTheme.typography.labelLarge,
					color = Color.White
				)
			}
		}
	}
}

@Composable
private fun ReportCard(state: DeviceUiState, modifier: Modifier = Modifier) {
	val facts = state.facts
	val biggest = state.biggestFit
	val signal = when (state.nano) {
		NanoStatus.AVAILABLE -> FitsGreen
		NanoStatus.DOWNLOADABLE, NanoStatus.DOWNLOADING -> TightAmber
		NanoStatus.UNAVAILABLE, null -> UnavailableGrey
	}
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = RoundedCornerShape(22.dp),
		color = Slip
	) {
		Column {
			Box(
				Modifier
					.fillMaxWidth()
					.height(6.dp)
					.background(signal)
			)
			Column(
				modifier = Modifier.padding(18.dp),
				verticalArrangement = Arrangement.spacedBy(14.dp)
			) {
				Text(
					text = "Aether field note",
					color = SlipAccent,
					style = MaterialTheme.typography.labelLarge,
					fontWeight = FontWeight.SemiBold
				)
				Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
					Text(
						text = facts?.name ?: "This phone",
						color = SlipInk,
						style = MaterialTheme.typography.headlineSmall,
						fontWeight = FontWeight.SemiBold
					)
					if (facts != null) {
						Text(
							text = "${facts.chip} · Android ${facts.android}",
							color = SlipMuted,
							style = MaterialTheme.typography.bodyLarge
						)
					}
				}
				Row(
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.spacedBy(10.dp)
				) {
					if (state.nano == null) {
						CircularProgressIndicator(
							modifier = Modifier.size(16.dp),
							color = SlipAccent,
							strokeWidth = 2.dp
						)
					} else {
						Box(
							Modifier
								.size(10.dp)
								.background(signal, CircleShape)
						)
					}
					Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
						Text(
							text = "Gemini Nano",
							color = SlipInk,
							style = MaterialTheme.typography.titleMedium,
							fontWeight = FontWeight.SemiBold
						)
						Text(
							text = state.nano?.label ?: "Checking this phone…",
							color = SlipMuted,
							style = MaterialTheme.typography.bodyLarge
						)
					}
				}
				Surface(
					modifier = Modifier.fillMaxWidth(),
					shape = RoundedCornerShape(14.dp),
					color = SlipInset
				) {
					Column(
						modifier = Modifier.padding(14.dp),
						verticalArrangement = Arrangement.spacedBy(4.dp)
					) {
						Text(
							text = "Largest model with room",
							color = SlipMuted,
							style = MaterialTheme.typography.bodyLarge
						)
						Text(
							text = biggest?.model?.name ?: "None of these fit",
							color = SlipInk,
							style = MaterialTheme.typography.titleLarge,
							fontWeight = FontWeight.SemiBold
						)
						if (biggest != null) {
							Text(
								text = biggest.model.fileGb.fileGb(),
								color = SlipAccent,
								style = MaterialTheme.typography.titleMedium,
								fontWeight = FontWeight.SemiBold
							)
						}
					}
				}
				Text(
					text = "Checked by my own AI app · #31DaysOfAndroidAI",
					modifier = Modifier.fillMaxWidth(),
					color = SlipMuted,
					style = MaterialTheme.typography.bodyMedium,
					textAlign = TextAlign.Center
				)
			}
		}
	}
}

@Composable
private fun rememberGraphicsLayer(): GraphicsLayer {
	val graphicsContext = LocalGraphicsContext.current
	val layer = remember { graphicsContext.createGraphicsLayer() }
	DisposableEffect(layer) {
		onDispose { graphicsContext.releaseGraphicsLayer(layer) }
	}
	return layer
}

private suspend fun shareReport(context: android.content.Context, layer: GraphicsLayer) {
	val image = layer.toImageBitmap().asAndroidBitmap()
	val bitmap = image.copy(Bitmap.Config.ARGB_8888, false)
	val directory = File(context.cacheDir, "devices").apply { mkdirs() }
	val file = File(directory, "device-${System.currentTimeMillis()}.png")
	withContext(Dispatchers.IO) {
		FileOutputStream(file).use { stream ->
			if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
				error("Could not save the report.")
			}
		}
	}
	val uri = FileProvider.getUriForFile(
		context,
		"${context.packageName}.fileprovider",
		file
	)
	val share = Intent(Intent.ACTION_SEND).apply {
		type = "image/png"
		putExtra(Intent.EXTRA_STREAM, uri)
		clipData = ClipData.newRawUri("Can my phone run AI?", uri)
		addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	}
	context.packageManager.queryIntentActivities(share, PackageManager.MATCH_DEFAULT_ONLY)
		.forEach { info ->
			context.grantUriPermission(
				info.activityInfo.packageName,
				uri,
				Intent.FLAG_GRANT_READ_URI_PERMISSION
			)
		}
	context.startActivity(Intent.createChooser(share, "Share report"))
}

private fun Double.gb(): String = "%.1f GB".format(Locale.US, this)

private fun Double.fileGb(): String = "%.2f GB".format(Locale.US, this)
