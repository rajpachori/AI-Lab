package com.rajpachori.expensemanager.ui.terms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing

/**
 * Placeholder destination for LOG-09. The product owner has not supplied legal copy
 * or a hosted URL (O01), so this screen says so plainly instead of pretending to be
 * a real policy. Replace the body and link target when the copy arrives.
 */
@Composable
fun TermsScreen(onBack: () -> Unit) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    BackArrowIcon()
                }
                Spacer(Modifier.size(Spacing.sm))
                Text(
                    text = "Terms & Privacy Policy",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(Spacing.lg))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ChipBlue,
            ) {
                Text(
                    text = "Placeholder — the legal text and policy URL have not been supplied yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(Spacing.md),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(Spacing.xl))
            Text(
                text = "What the app does with your data",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Expense Manager reads bank messages on this device to create " +
                    "transactions. Messages and transactions stay on this phone; nothing " +
                    "is uploaded, and no data is shared with a third party (D10).",
                style = MaterialTheme.typography.bodyLarge,
                color = InkMuted,
            )

            Spacer(Modifier.height(Spacing.lg))
            Text(
                text = "Deleting a transaction removes it from totals and from the lists. " +
                    "Uninstalling the app removes all of its data, because there is no " +
                    "server copy in this version.",
                style = MaterialTheme.typography.bodyLarge,
                color = InkMuted,
            )

            Spacer(Modifier.height(Spacing.xxxl))
        }
    }
}
