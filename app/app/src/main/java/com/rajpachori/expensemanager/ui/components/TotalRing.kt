package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.ui.theme.BrandBlueDeep
import com.rajpachori.expensemanager.ui.theme.BrandBlueMid
import com.rajpachori.expensemanager.ui.theme.Ink

/**
 * The circular total from mockup 3 (TXN-03). The arrow points at spending, and the
 * amount uses the same `MoneyText` as everywhere else so the ring cannot disagree
 * with the rows or the tree.
 */
@Composable
fun TotalRing(
    amountMinor: Long,
    modifier: Modifier = Modifier,
    diameter: Dp = 228.dp,
) {
    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(BrandBlueMid, BrandBlueDeep, BrandBlueMid),
                ),
                style = Stroke(width = 12.dp.toPx()),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(BrandBlueDeep),
                contentAlignment = Alignment.Center,
            ) {
                ArrowUpRightIcon(size = 22.dp, tint = Color.White)
            }
            Spacer(Modifier.height(10.dp))
            MoneyText(
                amountMinor = amountMinor,
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
            )
        }
    }
}
