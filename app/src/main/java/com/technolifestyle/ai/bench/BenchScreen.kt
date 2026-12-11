package com.technolifestyle.ai.bench

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.Bench
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BenchScreen(
	state: BenchUiState,
	onChecked: (String, Boolean) -> Unit,
	onRun: () -> Unit,
	modifier: Modifier = Modifier
) {
	val context = LocalContext.current
	val comparison = comparisonLine(state.results)
	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		state.models.forEach { model ->
			ModelRow(model = model, enabled = !state.running, onChecked = onChecked)
		}
		state.pushCommand?.let { command ->
			Surface(
				modifier = Modifier.fillMaxWidth(),
				shape = RoundedCornerShape(18.dp),
				color = LocalAiColors.current.cardSurface,
				border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
			) {
				Column(
					modifier = Modifier.padding(16.dp),
					verticalArrangement = Arrangement.spacedBy(8.dp)
				) {
					Text(
						text = "Add at least two .litertlm files to compare them.",
						style = MaterialTheme.typography.bodyMedium
					)
					SelectionContainer {
						Text(
							text = command,
							style = MaterialTheme.typography.bodySmall,
							fontFamily = FontFamily.Monospace
						)
					}
				}
			}
		}
		Button(
			onClick = onRun,
			enabled = !state.running && state.models.any { it.checked },
			modifier = Modifier.fillMaxWidth()
		) {
			Text(text = if (state.running) "Running" else "Run bench")
		}
		if (state.running) {
			RunningCard(state)
		}
		if (state.results.isNotEmpty()) {
			ResultsTable(results = state.results)
			comparison?.let { line ->
				Text(text = line, style = MaterialTheme.typography.bodyMedium)
			}
			Button(
				onClick = { copy(context, plainTable(state.results, comparison)) },
				modifier = Modifier.fillMaxWidth()
			) {
				Text(text = "Copy results")
			}
		}
	}
}

@Composable
private fun ModelRow(
	model: ListedModel,
	enabled: Boolean,
	onChecked: (String, Boolean) -> Unit
) {
	val aiColors = LocalAiColors.current
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(16.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.cardBorder)
	) {
		Row(
			modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
			verticalAlignment = Alignment.CenterVertically
		) {
			Checkbox(
				checked = model.checked,
				onCheckedChange = { onChecked(model.path, it) },
				enabled = enabled
			)
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = model.name,
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = String.format(Locale.US, "%.1f MB", model.sizeMb),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
	}
}

@Composable
private fun RunningCard(state: BenchUiState) {
	val aiColors = LocalAiColors.current
	val probing =
		state.probeDone in 1..state.probeTotal && state.status?.startsWith("Probe") == true
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = aiColors.cardSurface,
		border = BorderStroke(1.dp, aiColors.accent.copy(alpha = 0.6f))
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(12.dp)
			) {
				CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
				Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
					Text(
						text = state.status.orEmpty(),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
					Text(
						text = "One model at a time. The next one waits.",
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
			if (probing) {
				LinearProgressIndicator(
					progress = { state.probeDone / state.probeTotal.toFloat() },
					modifier = Modifier.fillMaxWidth()
				)
			} else {
				LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
			}
		}
	}
}

@Composable
private fun ResultsTable(results: List<BenchColumn>) {
	val rows = tableRows(results)
	val scroll = rememberScrollState()
	Surface(
		shape = RoundedCornerShape(18.dp),
		color = LocalAiColors.current.cardSurface,
		border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
	) {
		Column(
			modifier = Modifier
				.horizontalScroll(scroll)
				.padding(horizontal = 12.dp, vertical = 4.dp)
		) {
			Row(verticalAlignment = Alignment.CenterVertically) {
				Text(
					text = "",
					modifier = Modifier
						.width(108.dp)
						.padding(vertical = 10.dp)
				)
				results.forEach { column ->
					Text(
						text = column.name.removeSuffix(".litertlm"),
						modifier = Modifier
							.width(132.dp)
							.padding(top = 10.dp, bottom = 10.dp, end = 8.dp),
						style = MaterialTheme.typography.labelLarge,
						fontWeight = FontWeight.SemiBold,
						maxLines = 2
					)
				}
			}
			rows.forEach { row ->
				HorizontalDivider(color = LocalAiColors.current.cardBorder)
				Row(verticalAlignment = Alignment.CenterVertically) {
					Text(
						text = row.label,
						modifier = Modifier
							.width(108.dp)
							.padding(top = 12.dp, bottom = 12.dp, end = 8.dp),
						style = MaterialTheme.typography.labelMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
					results.forEach { column ->
						val cell = row.cells.getValue(column.name)
						Text(
							text = cell.text,
							modifier = Modifier
								.width(132.dp)
								.padding(top = 12.dp, bottom = 12.dp, end = 8.dp),
							style = MaterialTheme.typography.bodyMedium,
							fontWeight = if (cell.best) FontWeight.SemiBold else FontWeight.Normal,
							color = if (cell.best) {
								LocalAiColors.current.accent
							} else {
								MaterialTheme.colorScheme.onSurface
							},
							maxLines = 1
						)
					}
				}
			}
		}
	}
}

private data class Cell(val text: String, val best: Boolean)

private data class TableRow(val label: String, val cells: Map<String, Cell>)

private fun tableRows(results: List<BenchColumn>): List<TableRow> {
	val loaded = results.mapNotNull { it.bench }
	fun marks(bestNames: Set<String>, text: (BenchColumn) -> String) = results.associate { column ->
		column.name to Cell(text(column), column.name in bestNames)
	}
	return listOf(
		TableRow("File size", marks(smallest(loaded) { it.fileMb }) { column ->
			column.bench?.let { "${it.fileMb} MB" } ?: (column.failure ?: column.name)
		}),
		TableRow("Backend", marks(bestBackend(loaded)) { column ->
			column.bench?.backend ?: "—"
		}),
		TableRow("Load time", marks(smallest(loaded) { it.loadMs }) { column ->
			column.bench?.let { String.format(Locale.US, "%,d ms", it.loadMs) } ?: "—"
		}),
		TableRow("Memory", marks(smallest(loaded) { it.ramMb }) { column ->
			column.bench?.let { "${it.ramMb} MB" } ?: "—"
		}),
		TableRow("Probes passed", marks(largest(loaded) { it.passed }) { column ->
			column.bench?.let { "${it.passed}/${it.total}" } ?: "—"
		}),
		TableRow("Speed", marks(largest(loaded) { it.tokensPerSecond }) { column ->
			column.bench?.let { "${it.tokensPerSecond.roundToInt()} tokens/s" } ?: "—"
		}),
	)
}

private fun <T : Comparable<T>> smallest(loaded: List<Bench>, value: (Bench) -> T): Set<String> {
	val best = loaded.minOfOrNull(value) ?: return emptySet()
	return loaded.filter { value(it) == best }.map { it.name }.toSet()
}

private fun <T : Comparable<T>> largest(loaded: List<Bench>, value: (Bench) -> T): Set<String> {
	val best = loaded.maxOfOrNull(value) ?: return emptySet()
	return loaded.filter { value(it) == best }.map { it.name }.toSet()
}

private fun bestBackend(loaded: List<Bench>): Set<String> {
	val rank = loaded.maxOfOrNull { if (it.backend.equals("GPU", ignoreCase = true)) 1 else 0 }
		?: return emptySet()
	return loaded.filter { (if (it.backend.equals("GPU", ignoreCase = true)) 1 else 0) == rank }
		.map { it.name }
		.toSet()
}

fun comparisonLine(results: List<BenchColumn>): String? {
	val loaded = results.mapNotNull { it.bench }
	if (loaded.size < 2) return null
	val smaller = loaded.minBy { it.fileMb }
	val larger = loaded.maxBy { it.fileMb }
	val share =
		if (larger.fileMb == 0L) 100 else (smaller.fileMb * 100.0 / larger.fileMb).roundToInt()
	return "Smaller model passes ${smaller.passed} of ${smaller.total} probes at $share% of the size."
}

private fun plainTable(results: List<BenchColumn>, comparison: String?): String {
	val rows = tableRows(results)
	val names = results.map { it.name }
	val width = (listOf("File") + names + rows.flatMap { row ->
		row.cells.values.map {
			it.text.replace(
				'\n',
				' '
			)
		}
	})
		.maxOf { it.length } + 2
	
	fun pad(text: String) = text.replace('\n', ' ').padEnd(width)
	return buildString {
		append(pad(""))
		names.forEach { append(pad(it)) }
		append('\n')
		rows.forEach { row ->
			append(pad(row.label))
			names.forEach { name -> append(pad(row.cells.getValue(name).text)) }
			append('\n')
		}
		comparison?.let { append(it) }
	}
}

private fun copy(context: Context, text: String) {
	val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
	clipboard.setPrimaryClip(ClipData.newPlainText("Model bench", text))
}
