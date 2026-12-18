package com.sfary.namaa.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sfary.namaa.ui.theme.Spacing

/** One labelled horizontal bar per item, scaled to the largest value. */
@Composable
fun HorizontalBars(items: List<Triple<String, Long, String>>, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    val max = items.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items.forEach { (label, value, valueText) ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Row(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(valueText, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(2.dp))
                ProgressRow(((value.toDouble() / max) * 100).toInt(), color = color)
            }
        }
    }
}

/**
 * Paired vertical bars (e.g. income vs expense per month), drawn start → end so the
 * chronology reads naturally in both LTR and RTL.
 */
@Composable
fun PairedBarChart(
    labels: List<String>,
    first: List<Long>,
    second: List<Long>,
    firstColor: Color,
    secondColor: Color,
    description: String,
    modifier: Modifier = Modifier,
) {
    val max = (first + second).maxOrNull()?.coerceAtLeast(1) ?: 1
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val axis = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = labels.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.32f).coerceAtMost(18.dp.toPx())
            drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            for (i in 0 until n) {
                val index = if (rtl) n - 1 - i else i
                val cx = slot * i + slot / 2
                fun bar(v: Long, x: Float, c: Color) {
                    val h = (v.toFloat() / max) * (size.height - 4.dp.toPx())
                    drawRoundRect(c, Offset(x, size.height - h), Size(barW, h), CornerRadius(3.dp.toPx()))
                }
                bar(first.getOrElse(index) { 0 }, cx - barW - 1.dp.toPx(), firstColor)
                bar(second.getOrElse(index) { 0 }, cx + 1.dp.toPx(), secondColor)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { l ->
                Text(l, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(Spacing.xs))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
