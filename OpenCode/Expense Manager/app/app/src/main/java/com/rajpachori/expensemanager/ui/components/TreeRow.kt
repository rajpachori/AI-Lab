package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.ui.format.formatWholeRupees
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.HeaderControl
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Sizes
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard

/**
 * One row of the All -> Year -> Month hierarchy (mockup 2, PRD TREE-01..TREE-05).
 *
 * Tapping the row selects the period; tapping the chevron expands/collapses.
 * Those are separate targets on purpose — expanding must not navigate.
 */
@Composable
fun TreeRow(
    label: String,
    amountMinor: Long,
    modifier: Modifier = Modifier,
    level: Int = 0,
    selected: Boolean = false,
    expandable: Boolean = false,
    expanded: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onToggleExpand: () -> Unit = {},
    onClick: () -> Unit = {}
) {
    val background = if (selected) HeaderControl else SurfaceCard
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Sizes.treeRowHeight)
            .clip(shape)
            .background(background)
            .then(
                if (selected) Modifier else Modifier.border(1.dp, DividerGrey, shape)
            )
            .clickable(onClick = onClick)
            .padding(
                start = Spacing.sm + (level * 20).dp,
                end = if (trailingContent != null) Spacing.xs else Spacing.lg
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChevronSlot(
            expandable = expandable,
            expanded = expanded,
            selected = selected,
            onToggle = onToggleExpand
        )
        if (leadingIcon != null) {
            Spacer(Modifier.width(Spacing.xs))
            leadingIcon()
        }
        Spacer(Modifier.width(Spacing.md))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = if (level == 0) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyLarge
            },
            color = contentColor,
            maxLines = 1
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text = formatWholeRupees(amountMinor),
            style = MaterialTheme.typography.titleMedium,
            color = contentColor,
            maxLines = 1
        )
        if (trailingContent != null) {
            Spacer(Modifier.width(Spacing.xxs))
            trailingContent()
        }
    }
}

@Composable
private fun ChevronSlot(
    expandable: Boolean,
    expanded: Boolean,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val slotModifier = if (expandable) {
        Modifier.size(Sizes.touchTarget).clickable(onClick = onToggle)
    } else {
        Modifier.size(Sizes.touchTarget)
    }
    androidx.compose.foundation.layout.Box(
        modifier = slotModifier,
        contentAlignment = Alignment.Center
    ) {
        if (expandable) {
            Chevron(
                expanded = expanded,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Drawn rather than loaded from an icon font: no extra dependency, exact size. */
@Composable
private fun Chevron(expanded: Boolean, color: Color) {
    Canvas(Modifier.size(Sizes.chevron)) {
        val path = Path().apply {
            moveTo(size.width * 0.15f, size.height * 0.36f)
            lineTo(size.width * 0.5f, size.height * 0.66f)
            lineTo(size.width * 0.85f, size.height * 0.36f)
        }
        rotate(degrees = if (expanded) 0f else -90f, pivot = Offset(size.width / 2, size.height / 2)) {
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
