package com.rajpachori.expensemanager.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.rajpachori.expensemanager.ui.format.formatInr

/**
 * Every amount on screen goes through here, so switching between
 * "₹499" and "₹499.00" is a one-line change, and no screen can
 * accidentally print a raw Long.
 */
@Composable
fun MoneyText(
    amountMinor: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
) {
    Text(
        text = formatInr(amountMinor),
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1,
    )
}
