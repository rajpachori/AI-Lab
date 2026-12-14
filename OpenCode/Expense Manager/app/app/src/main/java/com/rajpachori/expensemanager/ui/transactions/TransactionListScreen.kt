package com.rajpachori.expensemanager.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.model.YearTotal
import com.rajpachori.expensemanager.ui.components.AddListIcon
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.CategoryBadge
import com.rajpachori.expensemanager.ui.components.ChevronDownIcon
import com.rajpachori.expensemanager.ui.components.FilterIcon
import com.rajpachori.expensemanager.ui.components.StatementIcon
import com.rajpachori.expensemanager.ui.components.TotalRing
import com.rajpachori.expensemanager.ui.components.TransactionRow
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.formatRowDate
import com.rajpachori.expensemanager.ui.format.monthShortName
import com.rajpachori.expensemanager.ui.format.periodLabel
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.HeaderControl
import com.rajpachori.expensemanager.ui.theme.HeaderEnd
import com.rajpachori.expensemanager.ui.theme.HeaderStart
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.theme.WarningOrange
import kotlinx.coroutines.launch

/**
 * Mockup 3 (TXN-01..TXN-12). The period arrives from the tree; the dropdown can then
 * change it without leaving the screen: All Time, any year, or any month of the year
 * currently being looked at. Changing years is one tap — pick the year row, the menu
 * reopens on that year's months.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    period: PeriodSelection,
    onBack: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onBulkImport: () -> Unit,
    categoryId: String? = null,
    categoryName: String? = null,
    initialFilterOpen: Boolean = false,
    viewModel: TransactionListViewModel = viewModel {
        TransactionListViewModel(period, categoryId = categoryId)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var filterSheetOpen by rememberSaveable { mutableStateOf(initialFilterOpen) }
    val filterActive = state.filter.isActive

    val subtitle = categoryName ?: periodLabel(state.period)
    val exportActions = rememberTransactionExportActions(
        rowsProvider = { state.rows },
        subtitleProvider = { subtitle },
        onMessage = { message ->
            coroutineScope.launch { snackbarHostState.showSnackbar(message) }
        }
    )

    WhiteStatusBarIcons()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh(showLoading = false)
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            ListTopBar(
                period = state.period,
                categoryName = categoryName,
                years = state.summary?.years.orEmpty(),
                menuExpanded = menuExpanded,
                onMenuExpandedChange = { menuExpanded = it },
                onBack = onBack,
                onSelectPeriod = { selected ->
                    menuExpanded = false
                    viewModel.selectPeriod(selected)
                },
                onFilter = { filterSheetOpen = true },
                onAdd = onAddTransaction,
                onBulkImport = onBulkImport,
                actions = exportActions
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = ControlBlue
                )

                state.error != null -> LoadError(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::retry,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> TransactionListContent(
                    totalMinor = state.summary?.totalMinor ?: 0L,
                    rows = state.rows,
                    filterActive = filterActive,
                    showYear = state.period.scope == Scope.ALL,
                    onClearFilter = viewModel::clearFilter,
                    onOpenTransaction = onOpenTransaction
                )
            }
        }
    }

    if (filterSheetOpen) {
        FilterSheet(
            initial = state.filter,
            categories = com.rajpachori.expensemanager.data.AppGraph.categories.all(),
            onDismiss = { filterSheetOpen = false },
            onApply = { filter ->
                filterSheetOpen = false
                viewModel.applyFilter(filter)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListTopBar(
    period: PeriodSelection,
    categoryName: String?,
    years: List<YearTotal>,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSelectPeriod: (PeriodSelection) -> Unit,
    onFilter: () -> Unit,
    onAdd: () -> Unit,
    onBulkImport: () -> Unit,
    actions: TransactionExportActions
) {
    var exportMenuOpen by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = Radius.xl,
                    bottomEnd = Radius.xl
                )
            )
            .background(Brush.verticalGradient(listOf(HeaderStart, HeaderEnd)))
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "All Transactions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (categoryName != null) {
                        Text(
                            text = categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    } else {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clickable { onMenuExpandedChange(true) }
                                    .padding(top = 2.dp, bottom = 2.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = periodLabel(period),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                ChevronDownIcon(tint = Color.White, size = 12.dp)
                            }
                            PeriodMenu(
                                expanded = menuExpanded,
                                period = period,
                                years = years,
                                onDismiss = { onMenuExpandedChange(false) },
                                onSelectPeriod = onSelectPeriod
                            )
                        }
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    BackArrowIcon(
                        tint = Color.White,
                        modifier = Modifier.semantics { contentDescription = "Back" }
                    )
                }
            },
            actions = {
                Box {
                    IconButton(onClick = { exportMenuOpen = true }) {
                        StatementIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "Copy or export" }
                        )
                    }
                    DropdownMenu(
                        expanded = exportMenuOpen,
                        onDismissRequest = { exportMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy list") },
                            onClick = {
                                exportMenuOpen = false
                                actions.copy()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export as Excel") },
                            onClick = {
                                exportMenuOpen = false
                                actions.exportExcel()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export as PDF") },
                            onClick = {
                                exportMenuOpen = false
                                actions.exportPdf()
                            }
                        )
                    }
                }
                IconButton(onClick = onFilter) {
                    FilterIcon(
                        tint = Color.White,
                        modifier = Modifier.semantics { contentDescription = "Filter" }
                    )
                }
                Box {
                    IconButton(onClick = { addMenuOpen = true }) {
                        AddListIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "Add transaction" }
                        )
                    }
                    DropdownMenu(
                        expanded = addMenuOpen,
                        onDismissRequest = { addMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Single transaction", color = Ink) },
                            onClick = {
                                addMenuOpen = false
                                onAdd()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Bulk transactions", color = Ink) },
                            onClick = {
                                addMenuOpen = false
                                onBulkImport()
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White
            )
        )
    }
}

/**
 * The menu lists All Time, every year, and the months of one year. Which year's months
 * are shown is the year being viewed (or the newest year when viewing All Time). Tapping
 * another year switches the screen to that year, and reopening the menu lists its months.
 */
@Composable
private fun PeriodMenu(
    expanded: Boolean,
    period: PeriodSelection,
    years: List<YearTotal>,
    onDismiss: () -> Unit,
    onSelectPeriod: (PeriodSelection) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(210.dp)
    ) {
        MenuEntry(
            label = "All Time",
            selected = period.scope == Scope.ALL,
            onClick = {
                onSelectPeriod(PeriodSelection.All)
                onDismiss()
            }
        )

        val visibleYear = period.year ?: years.firstOrNull()?.year
        years.forEach { year ->
            MenuEntry(
                label = year.year.toString(),
                selected = period.scope == Scope.YEAR && period.year == year.year,
                bold = true,
                onClick = {
                    onSelectPeriod(PeriodSelection.year(year.year))
                    onDismiss()
                }
            )
            if (year.year == visibleYear) {
                year.months.forEach { month ->
                    MenuEntry(
                        label = monthShortName(month.month),
                        selected = period.scope == Scope.MONTH &&
                            period.year == year.year &&
                            period.month == month.month,
                        indented = true,
                        onClick = {
                            onSelectPeriod(PeriodSelection.month(year.year, month.month))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuEntry(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    bold: Boolean = false,
    indented: Boolean = false
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = when {
                    selected -> FontWeight.SemiBold
                    bold -> FontWeight.SemiBold
                    else -> FontWeight.Normal
                },
                color = if (selected) HeaderControl else Ink,
                modifier = Modifier.padding(start = if (indented) 20.dp else 0.dp)
            )
        },
        onClick = onClick
    )
}

@Composable
private fun TransactionListContent(
    totalMinor: Long,
    rows: List<Transaction>,
    filterActive: Boolean,
    showYear: Boolean,
    onClearFilter: () -> Unit,
    onOpenTransaction: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (filterActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (rows.size == 1) {
                        "Filtered · 1 transaction"
                    } else {
                        "Filtered · ${rows.size} transactions"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ControlBlue
                )
                TextButton(onClick = onClearFilter) {
                    Text("Clear", color = ControlBlue)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = Spacing.lg,
                end = Spacing.lg,
                top = Spacing.sm,
                bottom = Spacing.xxxl
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            item(key = "total") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    TotalRing(amountMinor = totalMinor)
                }
            }

            if (rows.isEmpty()) {
                item(key = "empty") {
                    EmptyCard(filterActive = filterActive)
                }
                return@LazyColumn
            }

            itemsIndexed(
                items = rows,
                key = { _, transaction -> transaction.id }
            ) { _, transaction ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = SurfaceCard,
                    shape = RoundedCornerShape(Radius.lg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DividerGrey)
                ) {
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
                        dateLabel = formatRowDate(transaction.occurredAt, includeYear = showYear),
                        direction = transaction.direction,
                        leading = { CategoryBadge(transaction.category) },
                        onClick = { onOpenTransaction(transaction.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(filterActive: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(Radius.lg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xxl, vertical = Spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (filterActive) {
                    "No transactions match this filter"
                } else {
                    "No transactions in this period"
                },
                style = MaterialTheme.typography.titleMedium,
                color = Ink
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = if (filterActive) {
                    "Change the filter or clear it to see this period's rows."
                } else {
                    "Pick another month or year from the period menu above."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )
        }
    }
}

@Composable
private fun LoadError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = InkMuted
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}
