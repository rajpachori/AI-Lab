package com.rajpachori.expensemanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.rajpachori.expensemanager.ui.theme.BrandBlueDeep
import com.rajpachori.expensemanager.ui.theme.BrandBlueMid
import com.rajpachori.expensemanager.ui.theme.Radius

/**
 * The app's rounded gradient header. One definition used by Home, All Transactions,
 * New transaction and Transaction Info so their colours never drift apart.
 */
@Composable
fun HeaderBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = Radius.xl,
                    bottomEnd = Radius.xl,
                ),
            )
            .background(
                Brush.verticalGradient(listOf(BrandBlueMid, BrandBlueDeep)),
            ),
        content = content,
    )
}
