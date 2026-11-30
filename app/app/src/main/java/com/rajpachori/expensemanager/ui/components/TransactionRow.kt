package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.IncomeGreen
import com.rajpachori.expensemanager.ui.theme.Sizes
import com.rajpachori.expensemanager.ui.theme.Spacing

/**
 * One transaction in the All Transactions list (PRD TXN-05..TXN-09).
 *
 * Direction is communicated by both the arrow glyph and the content description,
 * never by colour alone (PRD §6 accessibility).
 */
@Composable
fun TransactionRow(
    merchant: String,
    subtitle: String,
    amountMinor: Long,
    dateLabel: String,
    direction: Direction,
    modifier: Modifier = Modifier,
    subtitleColor: Color = Color.Unspecified,
    leading: @Composable () -> Unit = { MerchantAvatar(merchant) },
    onClick: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.listRowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()

        Spacer(Modifier.width(Spacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = merchant,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(Spacing.sm))

        Column(horizontalAlignment = Alignment.End) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                MoneyText(
                    amountMinor = amountMinor,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (direction == Direction.NON_EXPENSE) IncomeGreen else MaterialTheme.colorScheme.onSurface,
                )
                DirectionBadge(direction)
            }
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DirectionBadge(direction: Direction) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = direction.accessibleLabel },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = direction.marker,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Placeholder avatar until real merchant/category icons land in S7.
 * Deterministic colour from the name so the list does not look random.
 */
@Composable
fun MerchantAvatar(merchant: String, tint: Color = ChipBlue) {
    val initial = merchant.trim().firstOrNull()?.uppercaseChar() ?: '?'
    Box(
        modifier = Modifier
            .size(Sizes.iconBadge)
            .clip(CircleShape)
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
