package com.rajpachori.expensemanager.ui.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajpachori.expensemanager.ui.format.formatWholeRupees
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.tree.TrendPoint

/**
 * Yearly spending strip shown above the Trends tree. Each bar opens that year so the
 * chart is a navigation shortcut, not just decoration, and ten years of history fit.
 */
@Composable
fun SpendingTrendCard(
    points: List<TrendPoint>,
    modifier: Modifier = Modifier,
    onSelectYear: (TrendPoint) -> Unit = {},
) {
    val total = points.sumOf { it.amountMinor }
    val subtitle = when {
        points.isEmpty() -> "No transactions yet"
        points.size >= 12 -> "Last 12 years"
        else -> "All recorded years"
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(Radius.xl),
        border = androidx.compose.foundation.BorderStroke(1.dp, DividerGrey),
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spending trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatWholeRupees(total),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                    )
                    Text(
                        text = "total",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                    )
                }
            }

            Spacer(Modifier.height(Spacing.lg))

            val max = points.maxOfOrNull { it.amountMinor }?.coerceAtLeast(1L) ?: 1L
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                points.forEach { point ->
                    val ratio = point.amountMinor.toFloat() / max.toFloat()
                    val barHeight = (92f * ratio).coerceIn(3f, 92f).dp
                    val description = "${point.year}, ${formatWholeRupees(point.amountMinor)}"
                    // One colour per year (D99), taken from the shared chart palette so
                    // twelve years of history never read as a single blue block.
                    val barColor = trendBarColor(point.year)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(Radius.sm))
                            .clickable { onSelectYear(point) }
                            .semantics { contentDescription = description },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (point.amountMinor == 0L) {
                                        Brush.verticalGradient(listOf(DividerGrey, DividerGrey))
                                    } else {
                                        // A light-to-base gradient keeps the depth the
                                        // single-blue bars had without tying the strip to
                                        // one hue.
                                        Brush.verticalGradient(
                                            listOf(
                                                lerp(barColor, Color.White, 0.32f),
                                                barColor,
                                            ),
                                        )
                                    },
                                ),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "’" + (point.year % 100).toString().padStart(2, '0'),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = InkMuted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Tap a bar to open that year",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted.copy(alpha = 0.8f),
            )
        }
    }
}
