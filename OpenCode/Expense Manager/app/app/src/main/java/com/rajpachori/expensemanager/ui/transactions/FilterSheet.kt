package com.rajpachori.expensemanager.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.components.HeaderChip
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import com.rajpachori.expensemanager.ui.format.parseAmountInput
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class DateTarget { FROM, TO }

/**
 * Filter builder for the transaction list. Everything is optional; Apply narrows the
 * list (and its total), after which the copy/export menu saves exactly that subset.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    initial: TransactionFilter,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onApply: (TransactionFilter) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var direction by remember { mutableStateOf(initial.direction) }
    var categoryId by remember { mutableStateOf(initial.categoryId) }
    var from by remember { mutableStateOf(initial.from) }
    var to by remember { mutableStateOf(initial.to) }
    var minText by remember {
        mutableStateOf(initial.minMinor?.let { formatAmountPlain(it) }.orEmpty())
    }
    var maxText by remember {
        mutableStateOf(initial.maxMinor?.let { formatAmountPlain(it) }.orEmpty())
    }
    var needsReviewOnly by remember { mutableStateOf(initial.needsReviewOnly) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var dateTarget by remember { mutableStateOf<DateTarget?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard
    ) {
        WhiteStatusBarIcons()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Spacing.xxl)
                .padding(bottom = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Text(
                text = "Filter transactions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Ink
            )

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Direction", style = MaterialTheme.typography.titleMedium, color = Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    HeaderChip(
                        label = "Any",
                        selected = direction == null,
                        onClick = { direction = null }
                    )
                    Direction.entries.forEach { option ->
                        HeaderChip(
                            label = option.accessibleLabel,
                            selected = direction == option,
                            onClick = { direction = option }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = categoryMenuOpen,
                onExpandedChange = { categoryMenuOpen = it }
            ) {
                val selectedName = categories.firstOrNull { it.id == categoryId }?.name
                    ?: "All categories"
                OutlinedTextField(
                    value = selectedName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuOpen)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All categories") },
                        onClick = {
                            categoryId = null
                            categoryMenuOpen = false
                        }
                    )
                    categories.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            onClick = {
                                categoryId = option.id
                                categoryMenuOpen = false
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Date range", style = MaterialTheme.typography.titleMedium, color = Ink)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    DateField(
                        label = "From",
                        date = from,
                        modifier = Modifier.weight(1f),
                        onClick = { dateTarget = DateTarget.FROM }
                    )
                    DateField(
                        label = "To",
                        date = to,
                        modifier = Modifier.weight(1f),
                        onClick = { dateTarget = DateTarget.TO }
                    )
                }
                if (from != null || to != null) {
                    TextButton(onClick = {
                        from = null
                        to = null
                    }) {
                        Text("Clear dates", color = ControlBlue)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Amount (₹)", style = MaterialTheme.typography.titleMedium, color = Ink)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        modifier = Modifier.weight(1f),
                        label = { Text("Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        modifier = Modifier.weight(1f),
                        label = { Text("Max") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Needs review only", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(
                        "Rows imported without a confident category",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                Switch(
                    checked = needsReviewOnly,
                    onCheckedChange = { needsReviewOnly = it }
                )
            }

            Spacer(Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                TextButton(onClick = { onApply(TransactionFilter()) }) {
                    Text("Clear all", color = InkMuted)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        var min = parseAmountInput(minText)
                        var max = parseAmountInput(maxText)
                        if (min != null && max != null && min > max) {
                            val swap = min
                            min = max
                            max = swap
                        }
                        onApply(
                            TransactionFilter(
                                direction = direction,
                                categoryId = categoryId,
                                from = from,
                                to = to,
                                minMinor = min,
                                maxMinor = max,
                                needsReviewOnly = needsReviewOnly
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ControlBlue)
                ) {
                    Text("Apply", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    dateTarget?.let { target ->
        DatePickerSheet(
            initial = if (target == DateTarget.FROM) from else to,
            onDismiss = { dateTarget = null },
            onPick = { picked ->
                if (target == DateTarget.FROM) from = picked else to = picked
                dateTarget = null
            }
        )
    }
}

@Composable
private fun DateField(
    label: String,
    date: LocalDate?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier = modifier) {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (date == null) "$label: any" else "$label: ${date.format(dateFormatter)}",
                color = if (date == null) InkMuted else ControlBlue
            )
        }
    }
}

private val dateFormatter = java.time.format.DateTimeFormatter.ofPattern("dd MMM yy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    } ?: onDismiss()
                }
            ) {
                Text("OK", color = ControlBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = InkMuted) }
        }
    ) {
        DatePicker(state = state)
    }
}
