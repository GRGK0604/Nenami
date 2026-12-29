package com.sekusarisu.nenami.ui.screen.nodedetail

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.LoadRecord
import com.sekusarisu.nenami.domain.model.PingTask
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun PingTaskChart(
        task: PingTask,
        chartAnimationEnabled: Boolean
) {
    Column {
        Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                    text = task.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                    text = "%.0fms".format(task.points.last().value),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        val modelProducer = remember { CartesianChartModelProducer() }
        LaunchedEffect(task.points) {
            modelProducer.runTransaction { lineSeries { series(task.points.map { it.value }) } }
        }

        val yAxisFormatter = remember {
            CartesianValueFormatter { _, value, _ -> "%.0fms".format(value) }
        }
        val pingLine = rememberThemedLine(MaterialTheme.colorScheme.tertiary)
        NodeLineChart(
                modelProducer = modelProducer,
                lineProvider = LineCartesianLayer.LineProvider.series(pingLine),
                timestamps = remember(task.points) { task.points.map { it.timeMillis } },
                yAxisFormatter = yAxisFormatter,
                height = 140.dp,
                chartAnimationEnabled = chartAnimationEnabled
        )
    }
}

@Composable
private fun NodeLineChart(
        modelProducer: CartesianChartModelProducer,
        lineProvider: LineCartesianLayer.LineProvider,
        timestamps: List<Long>,
        yAxisFormatter: CartesianValueFormatter,
        height: Dp,
        chartAnimationEnabled: Boolean
) {
    val xAxisFormatter = rememberTimeAxisFormatter(timestamps)
    CartesianChartHost(
            chart = rememberCartesianChart(
                    rememberLineCartesianLayer(lineProvider),
                    startAxis = VerticalAxis.rememberStart(valueFormatter = yAxisFormatter),
                    bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = xAxisFormatter)
            ),
            modelProducer = modelProducer,
            modifier = Modifier.fillMaxWidth().height(height),
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            animationSpec = if (chartAnimationEnabled) tween(durationMillis = 300, easing = LinearEasing) else null,
            animateIn = chartAnimationEnabled
    )
}

@Composable
private fun rememberTimeAxisFormatter(timestamps: List<Long>): CartesianValueFormatter =
        remember(timestamps) {
            CartesianValueFormatter { _, value, _ ->
                if (timestamps.isEmpty()) return@CartesianValueFormatter ""
                val index = value.toInt().coerceIn(timestamps.indices)
                val localTime = Instant.ofEpochMilli(timestamps[index]).atZone(ZoneId.systemDefault())
                "%02d:%02d".format(localTime.hour, localTime.minute)
            }
        }

private fun formatChartSpeed(bytesPerSec: Double): String {
    return when {
        bytesPerSec >= 1_073_741_824 -> "%.1f GB/s".format(bytesPerSec / 1_073_741_824)
        bytesPerSec >= 1_048_576 -> "%.1f MB/s".format(bytesPerSec / 1_048_576)
        bytesPerSec >= 1024 -> "%.0f KB/s".format(bytesPerSec / 1024)
        else -> "%.0f B/s".format(bytesPerSec)
    }
}

private data class LoadLine(val indices: List<Int>, val values: List<Double>)

private fun List<LoadRecord>.line(value: (LoadRecord) -> Double?): LoadLine {
    val indices = mutableListOf<Int>()
    val values = mutableListOf<Double>()
    forEachIndexed { index, record ->
        val point = value(record) ?: return@forEachIndexed
        indices.add(index)
        values.add(point)
    }
    return LoadLine(indices, values)
}

@Composable
internal fun LoadChart(
    title: String,
    records: List<LoadRecord>,
    animated: Boolean,
    primary: (LoadRecord) -> Double?,
    secondary: ((LoadRecord) -> Double?)? = null,
    primaryLabel: String = "",
    secondaryLabel: String = "",
    suffix: String = "",
    speed: Boolean = false
) {
    val first = remember(records, primary) { records.line(primary) }
    val second = remember(records, secondary) { secondary?.let { records.line(it) } }
    val colors = MaterialTheme.colorScheme
    fun format(value: Double) = if (speed) formatChartSpeed(value) else "%.0f".format(value) + suffix
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(
                buildAnnotatedString {
                    first.values.lastOrNull()?.let {
                        withStyle(SpanStyle(color = colors.primary)) { append(primaryLabel + format(it)) }
                    }
                    second?.values?.lastOrNull()?.let {
                        if (first.values.isNotEmpty()) append(" / ")
                        withStyle(SpanStyle(color = colors.tertiary)) { append(secondaryLabel + format(it)) }
                    }
                },
                style = MaterialTheme.typography.labelMedium
            )
        }
        Spacer(Modifier.height(4.dp))
        val lines = listOfNotNull(first, second).filter { it.values.size >= 2 }
        if (lines.isEmpty()) {
            val empty = first.values.isEmpty() && second?.values.isNullOrEmpty()
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(if (empty) R.string.node_detail_no_records else R.string.node_detail_chart_loading))
            }
            return@Column
        }
        val producer = remember { CartesianChartModelProducer() }
        LaunchedEffect(lines) {
            producer.runTransaction {
                lineSeries { lines.forEach { series(it.indices, it.values) } }
            }
        }
        val styles = lines.map { rememberThemedLine(if (it === first) colors.primary else colors.tertiary) }
        NodeLineChart(
            modelProducer = producer,
            lineProvider = LineCartesianLayer.LineProvider.series(*styles.toTypedArray()),
            timestamps = remember(records) { records.map { it.timeMillis } },
            yAxisFormatter = remember(speed, suffix) { CartesianValueFormatter { _, value, _ -> format(value) } },
            height = 160.dp,
            chartAnimationEnabled = animated
        )
    }
}

@Composable
private fun rememberThemedLine(color: Color): LineCartesianLayer.Line =
        LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(Fill(color)),
                areaFill =
                        LineCartesianLayer.AreaFill.single(
                                Fill(
                                        Brush.verticalGradient(
                                                listOf(color.copy(alpha = 0.32f), Color.Transparent)
                                        )
                                )
                        )
        )
