package com.technolifestyle.ai.roast

import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Picture
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.technolifestyle.ai.ui.AiErrorCard
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val CardBackground = Color(0xFF0E1117)
private val CardText = Color(0xFFF8FAFC)
private val CardMuted = Color(0xFF64748B)
private val CardCodeBlock = Color(0xFF1B202C)
private val ScoreRed = Color(0xFFF87171)
private val ScoreAmber = Color(0xFFFBBF24)
private val ScoreGreen = Color(0xFF34D399)

@Composable
fun RoastScreen(
	uiState: RoastUiState,
	onCodeChange: (String) -> Unit,
	onStyleChange: (Prompts.Style) -> Unit,
	onRoast: () -> Unit,
	modifier: Modifier = Modifier
) {
	val aiColors = LocalAiColors.current
	val context = LocalContext.current
	val focusManager = LocalFocusManager.current
	val keyboard = LocalSoftwareKeyboardController.current
	val scope = rememberCoroutineScope()
	val cardPicture = remember { RoastCardPicture() }
	val canRoast = uiState.code.isNotBlank() && !uiState.isRoasting
	var shareError by remember { mutableStateOf<String?>(null) }
	val editorHorizontal = rememberScrollState()
	val editorVertical = rememberScrollState()
	val highlight = remember(aiColors.isDark) {
		KotlinHighlightTransformation(editorColors(aiColors.isDark))
	}

	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp),
		verticalArrangement = Arrangement.spacedBy(20.dp)
	) {
		StyleSwitcher(
			selected = uiState.style,
			enabled = !uiState.isRoasting,
			onSelect = onStyleChange
		)

		Surface(
			shape = RoundedCornerShape(18.dp),
			color = aiColors.cardSurface.copy(alpha = if (aiColors.isDark) 0.92f else 0.96f),
			border = BorderStroke(1.dp, aiColors.cardBorder),
			modifier = Modifier.fillMaxWidth()
		) {
			Column {
				Row(
					modifier = Modifier
						.fillMaxWidth()
						.padding(start = 14.dp, top = 8.dp, end = 8.dp),
					horizontalArrangement = Arrangement.SpaceBetween,
					verticalAlignment = Alignment.CenterVertically
				) {
					Text(
						text = "Kotlin",
						style = MaterialTheme.typography.labelMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					val canClear = uiState.code.isNotEmpty() && !uiState.isRoasting
					Text(
						text = "Clear",
						modifier = Modifier
							.clip(RoundedCornerShape(8.dp))
							.clickable(enabled = canClear, role = Role.Button) {
								onCodeChange("")
							}
							.padding(horizontal = 8.dp, vertical = 6.dp),
						style = MaterialTheme.typography.labelLarge,
						fontWeight = FontWeight.SemiBold,
						color = if (canClear) {
							aiColors.accent
						} else {
							MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
						}
					)
				}
				BasicTextField(
				value = uiState.code,
				onValueChange = onCodeChange,
				modifier = Modifier
					.fillMaxWidth()
					.height(148.dp)
					.horizontalScroll(editorHorizontal)
					.verticalScroll(editorVertical)
					.padding(14.dp),
				textStyle = TextStyle(
					fontFamily = FontFamily.Monospace,
					fontSize = 13.sp,
					lineHeight = 22.sp,
					color = MaterialTheme.colorScheme.onSurface
				),
				visualTransformation = highlight,
				cursorBrush = SolidColor(aiColors.accent),
				decorationBox = { inner ->
					Box {
						if (uiState.code.isEmpty()) {
							Text(
								text = "Paste Kotlin",
								style = TextStyle(
									fontFamily = FontFamily.Monospace,
									fontSize = 13.sp,
									lineHeight = 22.sp,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
							)
						}
						inner()
					}
				}
			)
			}
		}

		if (uiState.isRoasting) {
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.padding(vertical = 16.dp),
				horizontalArrangement = Arrangement.Center,
				verticalAlignment = Alignment.CenterVertically
			) {
				CircularProgressIndicator(
					modifier = Modifier
						.padding(end = 10.dp)
						.size(18.dp),
					strokeWidth = 2.dp,
					color = aiColors.accent
				)
				Text(
					text = "Roasting…",
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		} else {
			Surface(
				shape = RoundedCornerShape(16.dp),
				color = if (canRoast) aiColors.accent else MaterialTheme.colorScheme.surfaceVariant,
				modifier = Modifier
					.fillMaxWidth()
					.clip(RoundedCornerShape(16.dp))
					.clickable(enabled = canRoast, role = Role.Button) {
						focusManager.clearFocus()
						keyboard?.hide()
						onRoast()
					}
			) {
				Text(
					text = "Roast me",
					modifier = Modifier
						.fillMaxWidth()
						.padding(vertical = 16.dp),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold,
					color = if (canRoast) {
						MaterialTheme.colorScheme.onPrimary
					} else {
						MaterialTheme.colorScheme.onSurfaceVariant
					},
					textAlign = TextAlign.Center
				)
			}
		}

		uiState.errorMessage?.let { message ->
			AiErrorCard(
				message = message,
				onRetry = onRoast,
				showRetry = uiState.errorCanRetry,
				enabled = !uiState.isRoasting
			)
		}
		shareError?.let { message ->
			Text(
				text = message,
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.error
			)
		}

		if (uiState.submittedCode.isNotBlank() && uiState.reply.isNotBlank()) {
			RoastCard(
				code = uiState.submittedCode,
				reply = uiState.reply,
				parsed = uiState.parsed,
				modifier = Modifier.drawWithContent {
					recordCardPicture(cardPicture)
					drawContent()
				}
			)

			if (!uiState.isRoasting && uiState.reply.isNotBlank()) {
				Surface(
					shape = RoundedCornerShape(14.dp),
					color = aiColors.cardSurface,
					border = BorderStroke(1.dp, aiColors.cardBorder),
					modifier = Modifier
						.fillMaxWidth()
						.clip(RoundedCornerShape(14.dp))
						.clickable(role = Role.Button) {
							scope.launch {
								try {
									shareError = null
									shareRoastCard(context, cardPicture)
								} catch (e: Exception) {
									shareError = e.localizedMessage
										?: "Could not share this roast."
								}
							}
						}
				) {
					Text(
						text = "Share",
						modifier = Modifier
							.fillMaxWidth()
							.padding(vertical = 12.dp),
						style = MaterialTheme.typography.titleSmall,
						fontWeight = FontWeight.SemiBold,
						color = aiColors.accent,
						textAlign = TextAlign.Center
					)
				}
			}
		}
	}
}

@Composable
private fun StyleSwitcher(
	selected: Prompts.Style,
	enabled: Boolean,
	onSelect: (Prompts.Style) -> Unit
) {
	val aiColors = LocalAiColors.current
	var expanded by remember { mutableStateOf(false) }
	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.SpaceBetween,
		verticalAlignment = Alignment.CenterVertically
	) {
		Text(
			text = "Style",
			style = MaterialTheme.typography.labelLarge,
			color = MaterialTheme.colorScheme.onSurfaceVariant
		)
		Box {
			Row(
				modifier = Modifier
					.clip(RoundedCornerShape(8.dp))
					.clickable(enabled = enabled, role = Role.Button) { expanded = true }
					.padding(vertical = 4.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(6.dp)
			) {
				Text(
					text = selected.label,
					style = MaterialTheme.typography.bodyMedium,
					fontWeight = FontWeight.SemiBold,
					color = if (enabled) aiColors.accent else MaterialTheme.colorScheme.onSurfaceVariant
				)
				ChevronDownGlyph(
					tint = if (enabled) aiColors.accent else MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.height(12.dp).width(12.dp)
				)
			}
			DropdownMenu(
				expanded = expanded,
				onDismissRequest = { expanded = false },
				containerColor = aiColors.cardSurface,
				border = BorderStroke(1.dp, aiColors.cardBorder)
			) {
				Prompts.Style.entries.forEach { style ->
					val isSelected = style == selected
					DropdownMenuItem(
						text = {
							Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
								Text(
									text = style.label,
									style = MaterialTheme.typography.bodyMedium,
									fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
									color = if (isSelected) aiColors.accent else MaterialTheme.colorScheme.onSurface
								)
								Text(
									text = style.detail,
									style = MaterialTheme.typography.labelSmall,
									color = MaterialTheme.colorScheme.onSurfaceVariant
								)
							}
						},
						onClick = {
							expanded = false
							onSelect(style)
						}
					)
				}
			}
		}
	}
}

private val Prompts.Style.label: String
	get() = when (this) {
		Prompts.Style.PLAIN -> "Plain"
		Prompts.Style.PERSONA -> "Persona"
		Prompts.Style.EXAMPLES -> "Persona + examples"
	}

private val Prompts.Style.detail: String
	get() = when (this) {
		Prompts.Style.PLAIN -> "No extra instructions"
		Prompts.Style.PERSONA -> "The roast reviewer voice"
		Prompts.Style.EXAMPLES -> "Voice, plus sample replies"
	}

@Composable
private fun RoastCard(
	code: String,
	reply: String,
	parsed: ParsedRoast,
	modifier: Modifier = Modifier
) {
	val lines = code.lines()
	val shownCode = lines.take(6).joinToString("\n") + if (lines.size > 6) "\n…" else ""
	val shownFix = parsed.fix?.let { fix ->
		val fixLines = fix.lines()
		fixLines.take(5).joinToString("\n") + if (fixLines.size > 5) "\n…" else ""
	}

	val accent = parsed.score?.let { scoreColor(it.coerceIn(0, 10)) } ?: ScoreRed

	Column(
		modifier = modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(24.dp))
			.background(
				Brush.verticalGradient(
					listOf(Color(0xFF2A1016), CardBackground)
				)
			)
			.padding(18.dp),
		verticalArrangement = Arrangement.spacedBy(18.dp)
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically
		) {
			Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Text(
					text = "AI ROAST",
					style = TextStyle(
						fontSize = 12.sp,
						fontWeight = FontWeight.Black,
						letterSpacing = 1.6.sp,
						color = accent
					)
				)
				Text(
					text = parsed.score?.let { verdict(it.coerceIn(0, 10)) } ?: "Incoming",
					style = TextStyle(
						fontSize = 20.sp,
						fontWeight = FontWeight.Black,
						color = CardText
					)
				)
			}
			parsed.score?.let { score ->
				ScoreStamp(score = score.coerceIn(0, 10))
			}
		}

		if (parsed.hasStructure) {
			parsed.roast?.let { roast ->
				Text(
					text = "“$roast”",
					modifier = Modifier
						.fillMaxWidth()
						.clip(RoundedCornerShape(16.dp))
						.background(Color(0xFF1A0E12))
						.padding(horizontal = 14.dp, vertical = 14.dp),
					style = TextStyle(
						fontSize = 24.sp,
						lineHeight = 30.sp,
						fontWeight = FontWeight.Bold,
						color = CardText
					)
				)
			}
		} else if (reply.isNotBlank()) {
			Text(
				text = reply,
				style = TextStyle(
					fontSize = 20.sp,
					lineHeight = 26.sp,
					fontWeight = FontWeight.Bold,
					color = CardText
				)
			)
		}

		Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Text(
				text = "THE CRIME",
				style = TextStyle(
					fontSize = 11.sp,
					fontWeight = FontWeight.Bold,
					letterSpacing = 1.2.sp,
					color = CardMuted
				)
			)
			FormattedCode(text = shownCode)
		}

		if (parsed.hasStructure) {
			shownFix?.let { fix ->
				Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					Text(
						text = "FINE. THE FIX",
						style = TextStyle(
							fontSize = 11.sp,
							fontWeight = FontWeight.Bold,
							letterSpacing = 1.2.sp,
							color = ScoreGreen
						)
					)
					FormattedCode(text = fix)
				}
			}
		}

		Text(
			text = "Roasted by my own AI app · #31DaysOfAndroidAI",
			modifier = Modifier.fillMaxWidth(),
			style = MaterialTheme.typography.labelSmall,
			color = CardMuted,
			textAlign = TextAlign.Center
		)
	}
}

private val CardKotlinColors = KotlinColors(
	keyword = Color(0xFFA5B4FC),
	string = Color(0xFF86EFAC),
	comment = Color(0xFF64748B),
	number = Color(0xFFFDBA74),
	function = Color(0xFF7DD3FC),
	type = Color(0xFFF9A8D4)
)

private fun editorColors(isDark: Boolean): KotlinColors = if (isDark) {
	CardKotlinColors
} else {
	KotlinColors(
		keyword = Color(0xFF4F46E5),
		string = Color(0xFF047857),
		comment = Color(0xFF94A3B8),
		number = Color(0xFFC2410C),
		function = Color(0xFF0369A1),
		type = Color(0xFF9D174D)
	)
}

@Composable
private fun FormattedCode(text: String) {
	val highlighted = remember(text) { highlightKotlin(text, CardKotlinColors) }
	val lineCount = text.lines().size.coerceAtLeast(1)
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(12.dp))
			.background(CardCodeBlock)
			.padding(horizontal = 14.dp, vertical = 14.dp)
	) {
		Column(
			modifier = Modifier.padding(end = 12.dp),
			verticalArrangement = Arrangement.spacedBy(0.dp)
		) {
			repeat(lineCount) { index ->
				Text(
					text = "${index + 1}",
					modifier = Modifier.width(16.dp),
					style = TextStyle(
						fontFamily = FontFamily.Monospace,
						fontSize = 12.sp,
						lineHeight = 20.sp,
						color = CardMuted,
						textAlign = TextAlign.End
					)
				)
			}
		}
		Text(
			text = highlighted,
			softWrap = false,
			modifier = Modifier
				.weight(1f)
				.horizontalScroll(rememberScrollState()),
			style = TextStyle(
				fontFamily = FontFamily.Monospace,
				fontSize = 12.sp,
				lineHeight = 20.sp,
				color = CardText
			)
		)
	}
}

private class KotlinHighlightTransformation(
	private val colors: KotlinColors
) : VisualTransformation {
	override fun filter(text: androidx.compose.ui.text.AnnotatedString): TransformedText {
		return TransformedText(highlightKotlin(text.text, colors), OffsetMapping.Identity)
	}
}

@Composable
private fun ScoreStamp(score: Int) {
	val color = scoreColor(score)
	Column(
		modifier = Modifier
			.clip(RoundedCornerShape(18.dp))
			.background(color.copy(alpha = 0.14f))
			.padding(horizontal = 14.dp, vertical = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally
	) {
		Text(
			text = score.toString(),
			style = TextStyle(
				fontSize = 40.sp,
				lineHeight = 40.sp,
				fontWeight = FontWeight.Black,
				color = color
			)
		)
		Text(
			text = "OUT OF 10",
			style = TextStyle(
				fontSize = 9.sp,
				fontWeight = FontWeight.Bold,
				letterSpacing = 0.8.sp,
				color = color
			)
		)
	}
}

private fun verdict(score: Int): String = when (score) {
	in 0..2 -> "Cooked"
	in 3..4 -> "Crispy"
	in 5..7 -> "Mid"
	in 8..9 -> "Spared"
	else -> "Fine, I guess"
}

private class RoastCardPicture {
	var picture: Picture? = null
}

private fun ContentDrawScope.recordCardPicture(capture: RoastCardPicture) {
	val width = size.width.roundToInt()
	val height = size.height.roundToInt()
	if (width <= 0 || height <= 0) return
	val canvasDrawScope = javaClass.getMethod("getCanvasDrawScope").invoke(this) as CanvasDrawScope
	val picture = Picture()
	val recording = picture.beginRecording(width, height)
	try {
		canvasDrawScope.draw(
			density = this,
			layoutDirection = layoutDirection,
			canvas = ComposeCanvas(recording),
			size = size
		) {
			this@recordCardPicture.drawContent()
		}
	} finally {
		picture.endRecording()
	}
	capture.picture = picture
}

@Composable
private fun ChevronDownGlyph(
	tint: Color,
	modifier: Modifier = Modifier
) {
	Canvas(modifier = modifier) {
		val path = Path().apply {
			moveTo(size.width * 0.18f, size.height * 0.34f)
			lineTo(size.width * 0.50f, size.height * 0.66f)
			lineTo(size.width * 0.82f, size.height * 0.34f)
		}
		drawPath(
			path = path,
			color = tint,
			style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
		)
	}
}

private fun scoreColor(score: Int): Color = when (score) {
	in 0..4 -> ScoreRed
	in 5..7 -> ScoreAmber
	else -> ScoreGreen
}

private fun shareRoastCard(
	context: android.content.Context,
	capture: RoastCardPicture
) {
	val picture = capture.picture ?: error("Could not capture the roast card.")
	if (picture.width <= 0 || picture.height <= 0) {
		error("Could not capture the roast card.")
	}
	val bitmap = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
	picture.draw(android.graphics.Canvas(bitmap))
	val directory = File(context.cacheDir, "roasts").apply { mkdirs() }
	val file = File(directory, "roast-${System.currentTimeMillis()}.png")
	FileOutputStream(file).use { stream ->
		if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
			error("Could not save the roast card.")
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
		clipData = ClipData.newRawUri("Roast", uri)
		addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	}
	val resolved = context.packageManager.queryIntentActivities(
		share,
		PackageManager.MATCH_DEFAULT_ONLY
	)
	for (info in resolved) {
		context.grantUriPermission(
			info.activityInfo.packageName,
			uri,
			Intent.FLAG_GRANT_READ_URI_PERMISSION
		)
	}
	context.startActivity(Intent.createChooser(share, "Share roast"))
}
