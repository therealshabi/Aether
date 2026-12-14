package com.technolifestyle.ai.harness

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.technolifestyle.ai.EngineReport
import com.technolifestyle.ai.Row as ReportRow
import com.technolifestyle.ai.rows
import com.technolifestyle.ai.toCsv
import com.technolifestyle.ai.ui.theme.LocalAiColors
import java.util.Locale

@Composable
fun HarnessScreen(
	state: HarnessUiState,
	onChecked: (String, Boolean) -> Unit,
	onRuns: (Int) -> Unit,
	onRun: () -> Unit,
	onStop: () -> Unit,
	modifier: Modifier = Modifier
) {
	val context = LocalContext.current
	val view = LocalView.current
	DisposableEffect(state.running) {
		val window = view.context.findActivity()?.window
		if (state.running) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
		onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
	}
	val csv = state.reports.toCsv()
	Column(
		modifier = modifier
			.fillMaxSize()
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		SectionLabel("Engines")
		state.engines.forEach { engine ->
			EngineRow(engine = engine, enabled = !state.running, onChecked = onChecked)
		}
		RunCard(
			runs = state.runs,
			running = state.running,
			canRun = state.engines.any { it.checked },
			onRuns = onRuns,
			onRun = onRun
		)
		if (state.running) {
			RunningCard(status = state.status, onStop = onStop)
		} else if (state.status != null) {
			Text(text = state.status, style = MaterialTheme.typography.bodyMedium)
		}
		if (state.reports.isNotEmpty()) {
			SectionLabel("Results")
			ColdStartCard(reports = state.reports)
			groupedRows(state.reports).forEach { (task, rows) ->
				TaskCard(task = task, rows = rows)
			}
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.spacedBy(12.dp)
			) {
				OutlinedButton(onClick = { copy(context, csv) }, modifier = Modifier.weight(1f)) {
					Text("Copy CSV")
				}
				OutlinedButton(onClick = { share(context, csv) }, modifier = Modifier.weight(1f)) {
					Text("Share CSV")
				}
			}
		}
	}
}

@Composable
private fun SectionLabel(text: String) {
	Text(
		text = text,
		style = MaterialTheme.typography.labelLarge,
		color = MaterialTheme.colorScheme.onSurfaceVariant
	)
}

@Composable
private fun RunCard(
	runs: Int,
	running: Boolean,
	canRun: Boolean,
	onRuns: (Int) -> Unit,
	onRun: () -> Unit
) {
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = LocalAiColors.current.cardSurface,
		border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.SpaceBetween
			) {
				Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
					Text(
						text = "Runs per task",
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold
					)
					Text(
						text = "Each task is timed this many times",
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
				Row(verticalAlignment = Alignment.CenterVertically) {
					TextButton(onClick = { onRuns(runs - 1) }, enabled = !running && runs > 3) {
						Text("−")
					}
					Text(
						text = runs.toString(),
						style = MaterialTheme.typography.titleMedium,
						modifier = Modifier.width(24.dp),
						textAlign = TextAlign.Center
					)
					TextButton(onClick = { onRuns(runs + 1) }, enabled = !running && runs < 10) {
						Text("+")
					}
				}
			}
			Button(
				onClick = onRun,
				enabled = !running && canRun,
				modifier = Modifier.fillMaxWidth()
			) {
				Text(if (running) "Running" else "Run harness")
			}
		}
	}
}

@Composable
private fun RunningCard(status: String?, onStop: () -> Unit) {
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = LocalAiColors.current.cardSurface,
		border = BorderStroke(1.dp, LocalAiColors.current.accent.copy(alpha = 0.6f))
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			Text(
				text = status ?: "Starting…",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold
			)
			LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
			Button(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
				Text("Stop")
			}
		}
	}
}

@Composable
private fun ColdStartCard(reports: List<EngineReport>) {
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = LocalAiColors.current.cardSurface,
		border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp)
		) {
			Text(
				text = "Cold start",
				style = MaterialTheme.typography.titleMedium,
				fontWeight = FontWeight.SemiBold
			)
			reports.forEach { report ->
				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(12.dp),
					verticalAlignment = Alignment.CenterVertically
				) {
					Text(
						text = report.engine,
						modifier = Modifier.weight(1f),
						style = MaterialTheme.typography.bodyMedium
					)
					Text(
						text = formatMs(report.prepareMs),
						style = MaterialTheme.typography.bodyMedium,
						fontWeight = FontWeight.SemiBold
					)
				}
			}
		}
	}
}

@Composable
private fun EngineRow(
	engine: ListedEngine,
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
				checked = engine.checked,
				onCheckedChange = { onChecked(engine.id, it) },
				enabled = enabled
			)
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = engine.label,
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				Text(
					text = engine.detail,
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
	}
}

@Composable
private fun TaskCard(task: String, rows: List<ShownRow>) {
	Surface(
		modifier = Modifier.fillMaxWidth(),
		shape = RoundedCornerShape(18.dp),
		color = LocalAiColors.current.cardSurface,
		border = BorderStroke(1.dp, LocalAiColors.current.cardBorder)
	) {
		Column(
			modifier = Modifier.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
				Text(
					text = taskTitle(task),
					style = MaterialTheme.typography.titleMedium,
					fontWeight = FontWeight.SemiBold
				)
				val detail = taskDetail(task)
				if (detail.isNotEmpty()) {
					Text(
						text = detail,
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}
			HeaderRow()
			rows.forEachIndexed { index, shown ->
				if (index > 0) {
					HorizontalDivider(color = LocalAiColors.current.cardBorder)
				}
				MetricRow(shown)
			}
		}
	}
}

@Composable
private fun HeaderRow() {
	Row(verticalAlignment = Alignment.CenterVertically) {
		HeaderCell("First token\nmedian / p90", 1.5f)
		HeaderCell("Speed", 1.1f)
		HeaderCell("Total", 1f)
		HeaderCell("Errors", 0.8f, align = TextAlign.End)
	}
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float, align: TextAlign = TextAlign.Start) {
	Text(
		text = text,
		modifier = Modifier
			.weight(weight)
			.padding(bottom = 2.dp, end = 8.dp),
		style = MaterialTheme.typography.labelMedium,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		textAlign = align,
		maxLines = 2
	)
}

@Composable
private fun MetricRow(shown: ShownRow) {
	val row = shown.row
	Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
		Text(
			text = row.engine,
			style = MaterialTheme.typography.bodyMedium,
			fontWeight = FontWeight.SemiBold
		)
		Row(verticalAlignment = Alignment.CenterVertically) {
			BodyCell(firstToken(row), 1.5f, best = shown.bestTtft)
			BodyCell(speed(row), 1.1f, best = shown.bestTps)
			BodyCell(total(row), 1f, best = shown.bestTotal)
			BodyCell("${row.errors}/${row.runs}", 0.8f, best = false, align = TextAlign.End)
		}
	}
}

@Composable
private fun RowScope.BodyCell(
	text: String,
	weight: Float,
	best: Boolean,
	align: TextAlign = TextAlign.Start
) {
	Text(
		text = text,
		modifier = Modifier
			.weight(weight)
			.padding(end = 8.dp),
		style = MaterialTheme.typography.bodyMedium,
		fontWeight = if (best) FontWeight.SemiBold else FontWeight.Normal,
		color = if (best) LocalAiColors.current.accent else MaterialTheme.colorScheme.onSurface,
		textAlign = align,
		maxLines = 2
	)
}

private fun taskTitle(task: String) = when (task) {
	"short" -> "Short reply"
	"summary" -> "Summary"
	"json" -> "JSON"
	else -> task
}

private fun taskDetail(task: String) = when (task) {
	"short" -> "A short answer."
	"summary" -> "A long article, summarised."
	"json" -> "A structured reply."
	else -> ""
}

private data class ShownRow(
	val row: ReportRow,
	val bestTtft: Boolean,
	val bestTps: Boolean,
	val bestTotal: Boolean
)

private fun groupedRows(reports: List<EngineReport>): List<Pair<String, List<ShownRow>>> {
	val rows = reports.flatMap { it.rows() }
	return rows.groupBy { it.task }.map { (task, group) ->
		val bestTtft = group.mapNotNull { it.ttftMedian }.minOrNull()
		val bestTps = group.mapNotNull { it.tpsMedian }.maxOrNull()
		val bestTotal = group.mapNotNull { it.totalMedian }.minOrNull()
		task to group.map { row ->
			ShownRow(
				row = row,
				bestTtft = bestTtft != null && row.ttftMedian == bestTtft,
				bestTps = bestTps != null && row.tpsMedian == bestTps,
				bestTotal = bestTotal != null && row.totalMedian == bestTotal
			)
		}
	}
}

private fun firstToken(row: ReportRow): String {
	val median = row.ttftMedian?.let { formatMs(it) } ?: "—"
	val p90 = row.ttftP90?.let { formatMs(it) } ?: "—"
	return "$median / $p90"
}

private fun speed(row: ReportRow): String =
	row.tpsMedian?.let { String.format(Locale.US, "%.0f tokens/s", it) } ?: "—"

private fun total(row: ReportRow): String = row.totalMedian?.let { formatMs(it) } ?: "—"

private fun formatMs(ms: Long): String = String.format(Locale.US, "%,d ms", ms)

private fun copy(context: Context, text: String) {
	val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
	clipboard.setPrimaryClip(ClipData.newPlainText("Harness", text))
}

private fun share(context: Context, text: String) {
	val send = Intent(Intent.ACTION_SEND).apply {
		type = "text/csv"
		putExtra(Intent.EXTRA_TEXT, text)
		putExtra(Intent.EXTRA_SUBJECT, "Harness")
	}
	context.startActivity(Intent.createChooser(send, "Share CSV"))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
	is Activity -> this
	is ContextWrapper -> baseContext.findActivity()
	else -> null
}
