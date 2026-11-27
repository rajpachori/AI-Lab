package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.ui.theme.BrandBlueDeep
import com.rajpachori.expensemanager.ui.theme.BrandBlueMid
import com.rajpachori.expensemanager.ui.theme.Radius

/**
 * Pill button in the header palette: deep blue with white text. The selected state
 * adds a light outline instead of switching to a pale background, so every control
 * still reads as part of the app bar.
 */
@Composable
fun HeaderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(Radius.pill)
    Surface(
        modifier = modifier
            .semantics {
                this.selected = selected
                role = Role.Button
            }
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) BrandBlueMid else BrandBlueDeep,
        border = if (selected) {
            BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f))
        } else {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}
