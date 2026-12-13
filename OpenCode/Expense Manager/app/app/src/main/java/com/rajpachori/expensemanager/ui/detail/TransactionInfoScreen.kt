package com.rajpachori.expensemanager.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.CategoryBadge
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.InfoCard
import com.rajpachori.expensemanager.ui.components.InstitutionCardIcon
import com.rajpachori.expensemanager.ui.components.MailIcon
import com.rajpachori.expensemanager.ui.components.MoneyText
import com.rajpachori.expensemanager.ui.components.MoreVertIcon
import com.rajpachori.expensemanager.ui.components.NoteIcon
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.theme.HeaderControl
import com.rajpachori.expensemanager.ui.format.formatFullTimestamp
import com.rajpachori.expensemanager.ui.format.formatTransactionTimestamp
import com.rajpachori.expensemanager.ui.theme.ControlGreen
import com.rajpachori.expensemanager.ui.theme.BrandBlueDeep
import com.rajpachori.expensemanager.ui.theme.BrandBlueMid
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.theme.SurfaceMuted

/**
 * Mockup 4 (INFO-01..INFO-10). Read-only by default: the four editable fields and
 * Delete live behind the overflow menu, and the SMS panel never accepts input.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionInfoScreen(
    transactionId: String,
    onBack: () -> Unit,
    viewModel: TransactionInfoViewModel = viewModel { TransactionInfoViewModel(transactionId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }

    WhiteStatusBarIcons()

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            DetailTopBar(
                onBack = onBack,
                onEdit = { editing = true },
                onDelete = viewModel::delete,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = ControlGreen,
                )

                state.transaction == null -> Text(
                    text = "This transaction is no longer available.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkMuted,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(Spacing.xxl),
                )

                else -> TransactionContent(
                    transaction = state.transaction!!,
                    onEditMerchant = { editing = true },
                    onEdit = { editing = true },
                    onToggleDirection = { checked ->
                        viewModel.setDirection(
                            if (checked) Direction.EXPENSE else Direction.NON_EXPENSE,
                        )
                    },
                )
            }
        }
    }

    val transaction = state.transaction
    if (editing && transaction != null) {
        EditTransactionSheet(
            transaction = transaction,
            categoryOptions = AppGraph.categories.all(),
            sources = state.sources,
            onAddCategory = AppGraph.categories::add,
            onDismiss = { editing = false },
            onSave = { category, direction, merchant, notes, tag, source ->
                viewModel.update(
                    category = category,
                    direction = direction,
                    merchant = merchant,
                    notes = notes,
                    tag = tag,
                    source = source,
                )
                editing = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    HeaderBackground {
        TopAppBar(
            title = {
                Text(
                    text = "Transaction Info",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    BackArrowIcon(
                        tint = Color.White,
                        modifier = Modifier.semantics { contentDescription = "Back" },
                    )
                }
            },
            actions = {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        MoreVertIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "More options" },
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = ErrorRed) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
        )
    }
}

@Composable
private fun TransactionContent(
    transaction: Transaction,
    onEditMerchant: () -> Unit,
    onEdit: () -> Unit,
    onToggleDirection: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl)
            .padding(top = Spacing.lg, bottom = Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        HeroCard(transaction = transaction, onEditMerchant = onEditMerchant)

        InstitutionRow(
            transaction = transaction,
            onToggleDirection = onToggleDirection,
        )

        Button(
            onClick = onEdit,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(Radius.md),
            colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
        ) {
            Text(
                text = "Edit transaction",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
        }

        InfoCard(title = "Notes", icon = { NoteIcon() }) {
            Text(
                text = transaction.notes.ifBlank { "No notes added." },
                style = MaterialTheme.typography.bodyLarge,
                color = if (transaction.notes.isBlank()) InkMuted else Ink,
            )
        }

        InfoCard(title = "Tag", icon = { NoteIcon() }) {
            Text(
                text = transaction.tag.ifBlank { "No tag added." },
                style = MaterialTheme.typography.bodyLarge,
                color = if (transaction.tag.isBlank()) InkMuted else Ink,
            )
        }

        InfoCard(title = "SMS", icon = { MailIcon() }) {
            val sms = transaction.sourceSms
            if (sms == null) {
                Text(
                    text = "No source message for this transaction.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkMuted,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // The message's arrival time is what the row falls back to when the
                    // body carries no clock, so it has to be visible to be checkable (D79).
                    // Only shown when the receipt time was actually stored: an older
                    // snapshot fills it from the row itself, and claiming that as the
                    // arrival would be a guess dressed as a fact (D83).
                    if (sms.receivedAtKnown) {
                        Text(
                            text = "Received ${formatFullTimestamp(sms.receivedAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(Radius.sm),
                        color = SurfaceMuted,
                    ) {
                        Text(
                            text = sms.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                            modifier = Modifier.padding(Spacing.md),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard(
    transaction: Transaction,
    onEditMerchant: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.xl))
            .background(
                Brush.linearGradient(
                    colors = listOf(BrandBlueMid, BrandBlueDeep, Color(0xFF062E5C)),
                ),
            ),
    ) {
        BuildingSketch(Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = transaction.merchant,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .align(Alignment.Start)
                    .clickable(onClick = onEditMerchant),
            )

            Spacer(Modifier.height(Spacing.xxl))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = transaction.direction.marker,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    color = Color.White,
                )
                MoneyText(
                    amountMinor = transaction.amountMinor,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(Color.White.copy(alpha = 0.18f))
                    .padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                CategoryBadge(
                    category = transaction.category,
                    size = 32.dp,
                    background = Color.White,
                    contentDescription = null,
                )
                Text(
                    text = transaction.category.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }

            Spacer(Modifier.height(Spacing.lg))
            Text(
                text = formatTransactionTimestamp(
                    occurredAt = transaction.occurredAt,
                    timeMissing = transaction.timeMissing,
                    arrivalAt = transaction.sourceSms
                        ?.takeIf { it.receivedAtKnown }
                        ?.receivedAt,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

/** Faint tower behind the hero, echoing mockup 4's photograph without bundling one. */
@Composable
private fun BuildingSketch(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        val silhouette = Color.White.copy(alpha = 0.07f)
        val windows = Color.White.copy(alpha = 0.06f)

        drawRect(
            color = silhouette,
            topLeft = Offset(w * 0.52f, h * 0.20f),
            size = Size(w * 0.48f, h * 0.80f),
        )
        drawRect(
            color = silhouette,
            topLeft = Offset(w * 0.34f, h * 0.44f),
            size = Size(w * 0.30f, h * 0.56f),
        )

        for (column in 1 until 7) {
            val x = w * (0.52f + column * 0.065f)
            drawLine(
                color = windows,
                start = Offset(x, h * 0.26f),
                end = Offset(x, h * 0.92f),
                strokeWidth = 1.dp.toPx(),
            )
        }
        for (row in 1 until 9) {
            val y = h * (0.20f + row * 0.08f)
            drawLine(
                color = windows,
                start = Offset(w * 0.52f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}

@Composable
private fun InstitutionRow(
    transaction: Transaction,
    onToggleDirection: (Boolean) -> Unit,
) {
    val source = SourceAccount.of(
        transaction,
        AppGraph.accounts.accountFor(transaction)?.displayName,
    )
    val institutionLabel = source.label

    InfoCard(containerColor = ChipBlue) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                InstitutionCardIcon()
            }
            Spacer(Modifier.width(Spacing.md))
            Text(
                text = institutionLabel,
                style = MaterialTheme.typography.titleMedium,
                color = if (source.instrument ==
                    com.rajpachori.expensemanager.model.Instrument.UNKNOWN
                ) {
                    InkMuted
                } else {
                    Ink
                },
                modifier = Modifier.weight(1f),
            )
            Text(
                text = transaction.direction.accessibleLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )
            Spacer(Modifier.width(Spacing.sm))
            Switch(
                checked = transaction.direction == Direction.EXPENSE,
                onCheckedChange = onToggleDirection,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ControlGreen,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFB9C3CF),
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTransactionSheet(
    transaction: Transaction,
    categoryOptions: List<Category>,
    sources: List<SourceAccount>,
    onAddCategory: (String) -> Category?,
    onDismiss: () -> Unit,
    onSave: (Category, Direction, String, String, String, SourceAccount) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var merchant by remember(transaction.id) { mutableStateOf(transaction.merchant) }
    var notes by remember(transaction.id) { mutableStateOf(transaction.notes) }
    var tag by remember(transaction.id) { mutableStateOf(transaction.tag) }
    var source by remember(transaction.id) {
        mutableStateOf(
            SourceAccount.of(
                transaction,
                AppGraph.accounts.accountFor(transaction)?.displayName,
            ),
        )
    }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var category by remember(transaction.id) { mutableStateOf(transaction.category) }
    var direction by remember(transaction.id) { mutableStateOf(transaction.direction) }
    var options by remember(transaction.id) { mutableStateOf(categoryOptions) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var addCategoryOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard,
    ) {
        WhiteStatusBarIcons()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.xxl)
                .padding(bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                text = "Edit transaction",
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Merchant") },
                singleLine = true,
            )

            ExposedDropdownMenuBox(
                expanded = categoryMenuOpen,
                onExpandedChange = { categoryMenuOpen = it },
            ) {
                OutlinedTextField(
                    value = category.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuOpen)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false },
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            onClick = {
                                category = option
                                categoryMenuOpen = false
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Add category…", color = ControlGreen) },
                        onClick = {
                            categoryMenuOpen = false
                            addCategoryOpen = true
                        },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Source",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                ExposedDropdownMenuBox(
                    expanded = sourceMenuOpen,
                    onExpandedChange = { sourceMenuOpen = it },
                ) {
                    OutlinedTextField(
                        value = source.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Source") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceMenuOpen)
                        },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = sourceMenuOpen,
                        onDismissRequest = { sourceMenuOpen = false },
                    ) {
                        sources.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    source = option
                                    sourceMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Direction",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (direction == Direction.EXPENSE) "Expense" else "Non Expense",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink,
                    )
                    Switch(
                        checked = direction == Direction.EXPENSE,
                        onCheckedChange = {
                            direction = if (it) Direction.EXPENSE else Direction.NON_EXPENSE
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ControlGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFB9C3CF),
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes") },
                minLines = 3,
                maxLines = 6,
            )

            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tag") },
                singleLine = true,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(Spacing.sm))
                Button(
                    onClick = {
                        onSave(
                            category,
                            direction,
                            merchant.trim(),
                            notes.trim(),
                            tag.trim(),
                            source,
                        )
                    },
                    enabled = merchant.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
                ) {
                    Text("Save")
                }
            }
        }
    }

    if (addCategoryOpen) {
        AddCategoryDialog(
            onDismiss = { addCategoryOpen = false },
            onCreate = onAddCategory,
            onCreated = { created ->
                options = options + created
                category = created
                addCategoryOpen = false
            },
        )
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Category?,
    onCreated: (Category) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "New category",
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Category name") },
                    singleLine = true,
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val created = onCreate(name)
                    if (created == null) {
                        error = "That category already exists."
                    } else {
                        onCreated(created)
                    }
                },
                enabled = name.isNotBlank(),
            ) {
                Text("Add", color = ControlGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = InkMuted) }
        },
        containerColor = Color.White,
    )
}
