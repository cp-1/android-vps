package com.karuhundeveloper.androidvps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.METRIC_WINDOW_MS
import com.karuhundeveloper.androidvps.core.MetricFrame
import com.karuhundeveloper.androidvps.core.Metrics
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Success
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MetricsPanel(metrics: Metrics) {
    val history = metrics.history
    val current = history.lastOrNull()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader(stringResource(R.string.ui_system))
            if (current != null) {
                Text(
                    stringResource(R.string.ui_1_s_cores_2_s, metrics.cores.toString(),
                        metrics.processCount.toString(), uptime(metrics.uptimeSeconds)),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        MetricsRow(first = { modifier, paired ->
            PercentMetricCard(
                R.string.metrics_cpu, R.string.metrics_cpu_scope,
                current?.cpuPercent, null, history, MetricFrame::cpuPercent, modifier, paired,
            )
        }, second = { modifier, paired ->
            PercentMetricCard(
                R.string.metrics_memory, R.string.metrics_memory_scope, current?.memoryPercent,
                if (current?.memoryPercent != null) "${bytes(metrics.memUsed)} / ${bytes(metrics.memTotal)}" else null,
                history, MetricFrame::memoryPercent, modifier, paired,
            )
        })
        MetricsRow(first = { modifier, paired ->
            PercentMetricCard(
                R.string.ui_storage, R.string.metrics_storage_scope, current?.storagePercent,
                if (current?.storagePercent != null) "${bytes(metrics.diskUsed)} / ${bytes(metrics.diskTotal)}" else null,
                history, MetricFrame::storagePercent, modifier, paired,
            )
        }, second = { modifier, paired -> NetworkMetricCard(history, modifier, paired) })
    }
}

/** Two equal-width, equal-height cards if each has room for its full, scaled labels. */
@Composable
private fun MetricsRow(
    first: @Composable (Modifier, Boolean) -> Unit,
    second: @Composable (Modifier, Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val minimumCardWidth = 148.dp * fontScale
        if (maxWidth >= minimumCardWidth * 2 + gap) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap)) {
                first(Modifier.weight(1f).fillMaxHeight(), true)
                second(Modifier.weight(1f).fillMaxHeight(), true)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                first(Modifier, false)
                second(Modifier, false)
            }
        }
    }
}

@Composable
private fun PercentMetricCard(
    label: Int,
    scope: Int,
    percent: Float?,
    detail: String?,
    history: List<MetricFrame>,
    sample: (MetricFrame) -> Float?,
    modifier: Modifier,
    paired: Boolean,
) {
    val title = stringResource(label)
    Panel(modifier = modifier, verticalSpace = 6.dp) {
        MetricCardHeading(title, stringResource(scope))
        Text(
            percent?.let { stringResource(R.string.metrics_percent, it.roundToInt()) }
                ?: stringResource(R.string.metrics_no_reading),
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        if (paired) Spacer(Modifier.weight(1f))
        MetricChart(title, history, listOf(ChartSeries(history.map(sample), Accent)), 100f, "100%")
    }
}

@Composable
private fun NetworkMetricCard(history: List<MetricFrame>, modifier: Modifier, paired: Boolean) {
    val title = stringResource(R.string.ui_network)
    val current = history.lastOrNull()
    val rx = history.map { it.rxRate?.toFloat() }
    val tx = history.map { it.txRate?.toFloat() }
    // Both directions use the same scale within this card, including genuine idle zeroes.
    val scale = maxOf(1f, rx.filterNotNull().maxOrNull() ?: 0f, tx.filterNotNull().maxOrNull() ?: 0f)
    val missing = stringResource(R.string.metrics_no_reading)
    Panel(modifier = modifier, verticalSpace = 6.dp) {
        MetricCardHeading(title, stringResource(R.string.metrics_network_scope))
        Text(
            stringResource(R.string.metrics_rx, current?.rxRate?.let(::rate) ?: missing),
            style = MaterialTheme.typography.bodyMedium,
            color = Accent,
        )
        Text(
            stringResource(R.string.metrics_tx, current?.txRate?.let(::rate) ?: missing),
            style = MaterialTheme.typography.bodyMedium,
            color = Success,
        )
        if (paired) Spacer(Modifier.weight(1f))
        MetricChart(title, history, listOf(ChartSeries(rx, Accent), ChartSeries(tx, Success, dashed = true)),
            scale, rate(scale.toLong()), network = true)
    }
}

@Composable
private fun MetricCardHeading(title: String, scope: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(scope, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

private data class ChartSeries(val values: List<Float?>, val color: Color, val dashed: Boolean = false)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricChart(
    title: String,
    history: List<MetricFrame>,
    series: List<ChartSeries>,
    scale: Float,
    scaleLabel: String,
    network: Boolean = false,
) {
    // A gap remains a gap, and the latest value is still available as text before the trend is ready.
    val ready = series.any { set ->
        set.values.count { it != null } >= 4 &&
            set.values.indices.drop(1).any { i ->
                set.values[i - 1] != null && set.values[i] != null &&
                    history[i].atMs - history[i - 1].atMs <= 4_000L
            }
    }
    if (!ready) {
        val unavailable = series.all { set -> set.values.all { it == null } } &&
            history.size >= 4
        Text(
            stringResource(if (unavailable) R.string.metrics_unavailable else R.string.metrics_collecting),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        return
    }
    val description = stringResource(
        if (network) R.string.metrics_network_chart_description else R.string.metrics_chart_description,
        title, scaleLabel,
    )
    val baseline = Line
    val last = history.last().atMs
    val start = last - METRIC_WINDOW_MS
    Canvas(
        Modifier.fillMaxWidth().height(60.dp).semantics { contentDescription = description },
    ) {
        val inset = 2.dp.toPx()
        val width = (size.width - 2 * inset).coerceAtLeast(0f)
        val height = (size.height - 2 * inset).coerceAtLeast(0f)
        for (gridY in listOf(inset, inset + height / 2f, inset + height)) {
            drawLine(baseline.copy(alpha = 0.4f), Offset(inset, gridY), Offset(inset + width, gridY), strokeWidth = 1.dp.toPx())
        }
        for (entry in series) {
            val path = Path()
            var connected = false
            entry.values.forEachIndexed { index, value ->
                if (value == null) {
                    connected = false
                    return@forEachIndexed
                }
                val x = inset + width * ((history[index].atMs - start).toFloat() / METRIC_WINDOW_MS.toFloat()).coerceIn(0f, 1f)
                val y = inset + height * (1f - (value / scale).coerceIn(0f, 1f))
                if (connected && history[index].atMs - history[index - 1].atMs <= 4_000L) {
                    path.lineTo(x, y)
                } else path.moveTo(x, y)
                connected = true
            }
            drawPath(path, entry.color, style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (entry.dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())) else null,
            ))
        }
    }
    FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.metrics_window),
            style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(stringResource(R.string.metrics_scale, scaleLabel),
            style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

private fun uptime(seconds: Long): String {
    if (seconds <= 0) return "0m"
    val days = seconds / 86_400
    val hours = (seconds % 86_400) / 3_600
    val minutes = (seconds % 3_600) / 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

fun bytes(value: Long): String {
    if (value <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = value.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024
        i++
    }
    return if (i == 0) "${v.toLong()} ${units[i]}" else String.format(Locale.US, "%.1f %s", v, units[i])
}

fun rate(value: Long): String = "${bytes(value)}/s"
