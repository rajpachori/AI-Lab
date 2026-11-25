package com.rajpachori.expensemanager.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.MoneyText
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.periodLabel
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing

private data class PeriodSnapshot(
    val totalMinor: Long,
    val count: Int,
)

/**
 * S6 scaffold. The tree must land somewhere that actually honours the chosen period,
 * so this screen queries the repository and prints the matching total and row count.
 * The real header, circular total and transaction rows are S7; this file is replaced
 * then, which is why it deliberately contains no list rendering.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    period: PeriodSelection,
    onBack: () -> Unit,
) {
    val repository = remember { FakeTransactionRepository() }
    var snapshot by remember(period) { mutableStateOf<PeriodSnapshot?>(null) }

    LaunchedEffect(period) {
        val summary = repository.summary(period.scope, period.year, period.month)
        val rows = repository.transactions(period.scope, period.year, period.month)
        snapshot = PeriodSnapshot(totalMinor = summary.totalMinor, count = rows.size)
    }

    WhiteStatusBarIcons()

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "All Transactions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = periodLabel(period),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        BackArrowIcon(tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrandBlue,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Spacing.xxl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val data = snapshot
            if (data == null) {
                CircularProgressIndicator(color = BrandBlue)
            } else {
                MoneyText(
                    amountMinor = data.totalMinor,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = if (data.count == 1) "1 transaction" else "${data.count} transactions",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkMuted,
                )
                Spacer(Modifier.height(Spacing.xxl))
                Text(
                    text = "List design arrives in S7.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
            }
        }
    }
}
