package com.rajpachori.expensemanager.ui.charts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajpachori.expensemanager.model.CategoryTotal
import com.rajpachori.expensemanager.ui.format.formatWholeRupees
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.RingTrack
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard

/**
 * Donut of the selected period's category totals, with a compact legend. The full
 * category list sits directly below, so the card only names the largest slices.
 */
@Composable
fun CategoryDonutCard(
    totals: List<CategoryTotal>,
    periodLabel: String,
    modifier: Modifier = Modifier,
) {
    val positive = totals.filter { it.amountMinor > 0 }
    val total = positive.sumOf { it.amountMinor }
    val netTotal = totals.sumOf { it.amountMinor }
    val description = positive.joinToString(", ") {
        "${it.category.name} ${formatWholeRupees(it.amountMinor)}"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(Radius.xl),
        border = BorderStroke(1.dp, DividerGrey),
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "By category",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
                Text(
                    text = formatWholeRupees(netTotal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                )
            }

            Spacer(Modifier.height(Spacing.lg))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(140.dp)) {
                        val stroke = 22.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        val topLeft = Offset(inset, inset)

                        if (total <= 0L) {
                            drawArc(
                                color = RingTrack,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke),
                            )
                        } else {
                            var start = -90f
                            positive.forEach { item ->
                                val sweep = item.amountMinor.toFloat() / total.toFloat() * 360f
                                val gap = if (sweep > 6f) 2f else 0f
                                drawArc(
                                    color = categoryColor(item.category),
                                    startAngle = start + gap / 2,
                                    sweepAngle = (sweep - gap).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stroke),
                                )
                                start += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val totalText = formatWholeRupees(netTotal)
                        Text(
                            text = totalText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = if (totalText.length > 8) 13.sp else 20.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            maxLines = 1,
                        )
                        Text(
                            text = "net",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    val shown = positive.take(4)
                    shown.forEach { item ->
                        LegendRow(
                            color = categoryColor(item.category),
                            name = item.category.name,
                            amountMinor = item.amountMinor,
                        )
                    }
                    if (positive.size > shown.size) {
                        val others = positive.drop(shown.size).sumOf { it.amountMinor }
                        LegendRow(
                            color = InkMuted,
                            name = "Others",
                            amountMinor = others,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, name: String, amountMinor: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.size(Spacing.sm))
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = Ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Text(
            text = formatWholeRupees(amountMinor),
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
        )
    }
}
