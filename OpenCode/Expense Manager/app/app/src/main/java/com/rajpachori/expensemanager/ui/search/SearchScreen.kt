package com.rajpachori.expensemanager.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.CategoryBadge
import com.rajpachori.expensemanager.ui.components.SearchIcon
import com.rajpachori.expensemanager.ui.components.TransactionRow
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.formatRowDate
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.theme.WarningOrange

/**
 * Global search across every live transaction (all periods). Matching is in memory
 * over the loaded rows, so results update with each keystroke without touching storage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    viewModel: SearchViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val results = remember(state.query, state.rows) {
        if (state.query.isBlank()) {
            emptyList()
        } else {
            state.rows.filter { it.matchesSearch(state.query) }
        }
    }

    WhiteStatusBarIcons()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        BackArrowIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "Back" }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ControlBlue,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    .focusRequester(focusRequester),
                placeholder = { Text("Merchant, category, notes or amount") },
                leadingIcon = {
                    SearchIcon(tint = InkMuted, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )

            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.xxxl),
                    color = ControlBlue
                )

                state.error != null -> Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkMuted,
                    modifier = Modifier.padding(Spacing.xxl)
                )

                state.query.isBlank() -> SearchHint(
                    text = "Type to search every transaction on this phone."
                )

                results.isEmpty() -> SearchHint(
                    text = "No matches for “${state.query.trim()}”."
                )

                else -> {
                    Text(
                        text = if (results.size == 1) "1 match" else "${results.size} matches",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = Spacing.lg)
                    )
                    SearchResults(
                        results = results,
                        onOpenTransaction = onOpenTransaction
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResults(
    results: List<com.rajpachori.expensemanager.model.Transaction>,
    onOpenTransaction: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = Spacing.sm,
            bottom = Spacing.xxl
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        itemsIndexed(
            items = results,
            key = { _, transaction -> transaction.id }
        ) { index, transaction ->
            val isFirst = index == 0
            val isLast = index == results.lastIndex
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceCard,
                shape = RoundedCornerShape(
                    topStart = if (isFirst) Radius.lg else 0.dp,
                    topEnd = if (isFirst) Radius.lg else 0.dp,
                    bottomStart = if (isLast) Radius.lg else 0.dp,
                    bottomEnd = if (isLast) Radius.lg else 0.dp
                )
            ) {
                Column {
                    TransactionRow(
                        merchant = transaction.merchant,
                        subtitle = transaction.description?.takeIf { it.isNotBlank() }
                            ?: transaction.category.name,
                        subtitleColor = if (transaction.category.id == Categories.Uncategorized.id) {
                            WarningOrange
                        } else {
                            Color.Unspecified
                        },
                        amountMinor = transaction.amountMinor,
                        dateLabel = formatRowDate(transaction.occurredAt, includeYear = true),
                        direction = transaction.direction,
                        leading = { CategoryBadge(transaction.category) },
                        onClick = { onOpenTransaction(transaction.id) }
                    )
                    if (!isLast) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp, end = Spacing.lg),
                            thickness = 1.dp,
                            color = DividerGrey
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xxl, vertical = Spacing.xxxl),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted
        )
    }
}
