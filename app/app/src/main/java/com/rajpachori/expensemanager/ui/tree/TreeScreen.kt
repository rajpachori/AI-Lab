package com.rajpachori.expensemanager.ui.tree

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.MonthTotal
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.YearTotal
import com.rajpachori.expensemanager.ui.components.CalendarIcon
import com.rajpachori.expensemanager.ui.components.FilterIcon
import com.rajpachori.expensemanager.ui.components.FolderIcon
import com.rajpachori.expensemanager.ui.components.MenuIcon
import com.rajpachori.expensemanager.ui.components.SearchIcon
import com.rajpachori.expensemanager.ui.components.TreeRow
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.monthShortName
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ExpenseManagerTheme
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Mockup 2. The tree is one scrollable list: All, then every year newest-first, with
 * the current year open (S6 product decision). Row taps open the period (TREE-06);
 * the chevron is the only expansion control, so opening a year never navigates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeScreen(
    onOpenPeriod: (PeriodSelection) -> Unit,
    viewModel: TreeViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    WhiteStatusBarIcons()

    // Coming back from the list or detail after an edit/delete must show new totals
    // (TREE-08) without flashing the loading spinner.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh(showLoading = false)
    }

    val showUnavailable: () -> Unit = {
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Not available in this version")
        }
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            TreeTopBar(
                onMenu = showUnavailable,
                onSearch = showUnavailable,
                onFilter = showUnavailable,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = BrandBlue,
                )

                state.summary == null -> LoadError(
                    message = state.error ?: "Could not load totals.",
                    onRetry = viewModel::refresh,
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> TreeContent(
                    state = state,
                    onOpen = { period ->
                        viewModel.select(period)
                        onOpenPeriod(period)
                    },
                    onToggleYear = viewModel::toggleYear,
                    onToggleAll = viewModel::toggleAll,
                )
            }
        }
    }
}

@Composable
private fun TreeContent(
    state: TreeUiState,
    onOpen: (PeriodSelection) -> Unit,
    onToggleYear: (Int) -> Unit,
    onToggleAll: () -> Unit,
) {
    val summary = state.summary ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = Spacing.xxl,
        ),
    ) {
        item(key = "all") {
            TreeRow(
                label = "All",
                amountMinor = summary.totalMinor,
                level = 0,
                // The root keeps the strong tint as the tree's anchor; a selected
                // year/month takes the lighter tint. Mockup 2 shows both at once.
                selected = true,
                expandable = summary.years.isNotEmpty(),
                expanded = state.expandedYears.isNotEmpty(),
                leadingIcon = { FolderIcon() },
                onToggleExpand = onToggleAll,
                onClick = { onOpen(PeriodSelection.All) },
            )
        }

        if (summary.years.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "No transactions yet. Imported messages will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xl),
                )
            }
        }

        summary.years.forEachIndexed { index, year ->
            item(key = "year-${year.year}") {
                TreeRow(
                    modifier = Modifier.padding(top = if (index == 0) Spacing.xs else Spacing.sm),
                    label = year.year.toString(),
                    amountMinor = year.amountMinor,
                    level = 1,
                    selected = state.selected.scope == Scope.YEAR &&
                        state.selected.year == year.year,
                    expandable = true,
                    expanded = year.year in state.expandedYears,
                    leadingIcon = { CalendarIcon() },
                    onToggleExpand = { onToggleYear(year.year) },
                    onClick = { onOpen(PeriodSelection.year(year.year)) },
                )
            }

            if (year.year in state.expandedYears) {
                items(
                    items = year.months,
                    key = { month -> "month-${year.year}-${month.month}" },
                ) { month ->
                    TreeRow(
                        label = monthShortName(month.month),
                        amountMinor = month.amountMinor,
                        level = 2,
                        selected = state.selected.scope == Scope.MONTH &&
                            state.selected.year == year.year &&
                            state.selected.month == month.month,
                        leadingIcon = { CalendarIcon() },
                        onClick = { onOpen(PeriodSelection.month(year.year, month.month)) },
                    )
                }
            }
        }

        item(key = "bottom") { Spacer(Modifier.height(Spacing.sm)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TreeTopBar(
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onFilter: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                text = "Expense Manager",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        navigationIcon = {
            IconButton(onClick = onMenu) {
                MenuIcon(tint = Color.White)
            }
        },
        actions = {
            IconButton(onClick = onSearch) {
                SearchIcon(tint = Color.White)
            }
            IconButton(onClick = onFilter) {
                FilterIcon(tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BrandBlue,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

@Composable
private fun LoadError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = InkMuted,
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TreeContentPreview() {
    val preview = ExpenseSummary(
        scope = Scope.ALL,
        totalMinor = 89_214_500L,
        years = listOf(
            YearTotal(
                year = 2026,
                amountMinor = 49_132_000L,
                months = listOf(
                    MonthTotal(6, 13_196_300L),
                    MonthTotal(5, 8_245_000L),
                    MonthTotal(4, 7_632_000L),
                ),
            ),
            YearTotal(year = 2025, amountMinor = 40_082_500L, months = emptyList()),
        ),
    )
    ExpenseManagerTheme {
        Scaffold(
            containerColor = CanvasBg,
            topBar = { TreeTopBar({}, {}, {}) },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                TreeContent(
                    state = TreeUiState(
                        summary = preview,
                        expandedYears = setOf(2026),
                        loading = false,
                    ),
                    onOpen = {},
                    onToggleYear = {},
                    onToggleAll = {},
                )
            }
        }
    }
}
