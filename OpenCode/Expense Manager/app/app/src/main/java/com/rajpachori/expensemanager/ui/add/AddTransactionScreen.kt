package com.rajpachori.expensemanager.ui.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.formatFullTimestamp
import com.rajpachori.expensemanager.ui.format.parseAmountInput
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val InLocale = Locale("en", "IN")
private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", InLocale)

/**
 * Manual entry. Amount and merchant are required; the transaction is stamped with the
 * chosen date/time, may come from cash or a known account, and lands in the same
 * list/totals/backup as imported rows.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddTransactionViewModel = viewModel { AddTransactionViewModel() }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories = remember { AppGraph.categories.all() }
    var amountText by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.first()) }
    var direction by remember { mutableStateOf(Direction.EXPENSE) }
    var source by remember { mutableStateOf(SourceAccount.Cash) }
    var occurredAt by remember { mutableStateOf(Instant.now()) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var sourceMenuOpen by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var timePickerOpen by remember { mutableStateOf(false) }

    WhiteStatusBarIcons()

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    val amountMinor = parseAmountInput(amountText)
    val canSave = amountMinor != null && amountMinor > 0 && merchant.isNotBlank() && !state.saving

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            HeaderBackground {
                TopAppBar(
                    title = {
                        Text(
                            text = "New transaction",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            BackArrowIcon(tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.lg, bottom = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(Radius.xl),
                border = BorderStroke(1.dp, DividerGrey)
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Amount") },
                        prefix = { Text("₹ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Merchant / person") },
                        singleLine = true
                    )

                    ExposedDropdownMenuBox(
                        expanded = categoryMenuOpen,
                        onExpandedChange = { categoryMenuOpen = it }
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
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryMenuOpen,
                            onDismissRequest = { categoryMenuOpen = false }
                        ) {
                            categories.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.name) },
                                    onClick = {
                                        category = option
                                        categoryMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = sourceMenuOpen,
                        onExpandedChange = { sourceMenuOpen = it }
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
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = sourceMenuOpen,
                            onDismissRequest = { sourceMenuOpen = false }
                        ) {
                            state.sources.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        source = option
                                        sourceMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(
                            text = "Direction",
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (direction == Direction.EXPENSE) "Expense" else "Non Expense",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Ink
                            )
                            Switch(
                                checked = direction == Direction.EXPENSE,
                                onCheckedChange = {
                                    direction = if (it) Direction.EXPENSE else Direction.NON_EXPENSE
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = ControlBlue,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFFB9C3CF)
                                )
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(
                            text = "Date & time",
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            OutlinedButton(
                                onClick = { datePickerOpen = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(dateLabel(occurredAt), color = ControlBlue)
                            }
                            OutlinedButton(
                                onClick = { timePickerOpen = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = timeFormat.format(occurredAt.atZone(AppZone)),
                                    color = ControlBlue
                                )
                            }
                        }
                        Text(
                            text = formatFullTimestamp(occurredAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Notes") },
                        minLines = 3,
                        maxLines = 6
                    )

                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tag") },
                        singleLine = true
                    )

                    state.error?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }

                    Spacer(Modifier.height(Spacing.sm))
                    Button(
                        onClick = {
                            val amount = amountMinor ?: return@Button
                            viewModel.save(
                                amountMinor = amount,
                                merchant = merchant,
                                category = category,
                                direction = direction,
                                notes = notes,
                                tag = tag,
                                occurredAt = occurredAt,
                                source = source
                            )
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ControlBlue)
                    ) {
                        if (state.saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save transaction", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (datePickerOpen) {
        TransactionDatePicker(
            initial = occurredAt.atZone(AppZone).toLocalDate(),
            onDismiss = { datePickerOpen = false },
            onPick = { date ->
                occurredAt = combine(date, occurredAt.atZone(AppZone).toLocalTime())
                datePickerOpen = false
            }
        )
    }

    if (timePickerOpen) {
        TransactionTimePicker(
            initial = occurredAt.atZone(AppZone).toLocalTime(),
            onDismiss = { timePickerOpen = false },
            onPick = { time ->
                occurredAt = combine(occurredAt.atZone(AppZone).toLocalDate(), time)
                timePickerOpen = false
            }
        )
    }
}

private fun combine(date: LocalDate, time: LocalTime): Instant = date.atTime(time).atZone(AppZone).toInstant()

private fun dateLabel(instant: Instant): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    .withLocale(InLocale)
    .format(instant.atZone(AppZone))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionDatePicker(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionTimePicker(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Time",
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(LocalTime.of(state.hour, state.minute))
                }
            ) {
                Text("OK", color = ControlBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = InkMuted) }
        },
        containerColor = Color.White
    )
}
