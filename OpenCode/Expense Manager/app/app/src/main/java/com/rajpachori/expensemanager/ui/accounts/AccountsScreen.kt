package com.rajpachori.expensemanager.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.theme.ControlGreen
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    onBack: () -> Unit,
) {
    var accounts by remember { mutableStateOf(AppGraph.accounts.all()) }
    var addOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Account?>(null) }
    var removeTarget by remember { mutableStateOf<Account?>(null) }

    val context = LocalContext.current
    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }

    fun refresh() {
        accounts = AppGraph.accounts.all()
    }

    WhiteStatusBarIcons()

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            HeaderBackground {
                TopAppBar(
                    title = {
                        Text(
                            text = "Accounts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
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
                        navigationIconContentColor = Color.White,
                    ),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                text = "Confirmed bank and card accounts",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Accounts are normally added when you reconcile a statement. " +
                    "You can add one manually if you know all 4 digits - a shortened SMS " +
                    "mask cannot identify an account.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )

            Button(
                onClick = { addOpen = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
            ) {
                Text("Add account", fontWeight = FontWeight.SemiBold)
            }

            if (accounts.isEmpty()) {
                Text(
                    text = "No accounts yet. Add one or reconcile a statement.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            }

            accounts.sortedWith(compareBy({ it.bank }, { it.kind.name }, { it.last4 }))
                .forEach { account ->
                    Surface(
                        color = SurfaceCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Ink,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${account.bank} · " +
                                    if (account.kind == AccountKind.CREDIT_CARD) {
                                        "Credit card"
                                    } else {
                                        "Savings/current"
                                    } + " · ${account.last4}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                            )
                            if (account.last4.length < 4) {
                                // It only exists because a shortened mask was once accepted
                                // (D90). It is never removed while it holds rows, so say why
                                // it is here and what would clear it.
                                Text(
                                    text = "Needs its last four digits. A statement's four " +
                                        "digits identify this account; a shorter mask does " +
                                        "not. Remove it once its transactions are assigned " +
                                        "to the full account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                OutlinedButton(onClick = { renameTarget = account }) {
                                    Text("Rename", color = ControlGreen)
                                }
                                OutlinedButton(onClick = { removeTarget = account }) {
                                    Text("Remove", color = ErrorRed)
                                }
                            }
                        }
                    }
                }

            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Renaming changes only the display name. Removing an account makes " +
                    "its transactions unconfirmed until they are assigned again.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )

            // Nothing in the app used to say which build it was, so "is the statement
            // unsupported, or am I on last week's APK?" could not be answered from the phone
            // and cost a round trip to find out (D92).
            Text(
                text = "Expense Manager $version",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )
        }
    }

    if (addOpen) {
        AddAccountDialog(
            onDismiss = { addOpen = false },
            onAdd = { bank, kind, last4, label, error ->
                val account = AppGraph.accounts.confirm(bank, kind, last4, label)
                if (account == null) {
                    error("Enter a bank name and exactly 4 digits for the account or card.")
                    false
                } else {
                    refresh()
                    addOpen = false
                    true
                }
            },
        )
    }

    renameTarget?.let { account ->
        RenameAccountDialog(
            account = account,
            onDismiss = { renameTarget = null },
            onSave = { label ->
                AppGraph.accounts.rename(account.id, label)
                refresh()
                renameTarget = null
            },
        )
    }

    removeTarget?.let { account ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove ${account.displayName}?") },
            text = {
                Text(
                    "Transactions using this account will become unconfirmed and will " +
                        "need to be assigned again.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppGraph.accounts.remove(account.id)
                        refresh()
                        removeTarget = null
                    },
                ) {
                    Text("Remove", color = ErrorRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text("Cancel", color = InkMuted)
                }
            },
            containerColor = Color.White,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAccountDialog(
    onDismiss: () -> Unit,
    onAdd: (String, AccountKind, String, String?, (String) -> Unit) -> Boolean,
) {
    var bank by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(AccountKind.SAVINGS) }
    var kindOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add account", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = bank,
                    onValueChange = { bank = it },
                    label = { Text("Bank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = kindOpen,
                    onExpandedChange = { kindOpen = it },
                ) {
                    OutlinedTextField(
                        value = if (kind == AccountKind.CREDIT_CARD) {
                            "Credit card"
                        } else {
                            "Savings/current"
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = kindOpen)
                        },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = kindOpen,
                        onDismissRequest = { kindOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Savings/current") },
                            onClick = {
                                kind = AccountKind.SAVINGS
                                kindOpen = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Credit card") },
                            onClick = {
                                kind = AccountKind.CREDIT_CARD
                                kindOpen = false
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = last4,
                    onValueChange = { value ->
                        last4 = value.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("Last 4 digits") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Display name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = ErrorRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(bank, kind, last4, label.ifBlank { null }) { message ->
                        error = message
                    }
                },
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

@Composable
private fun RenameAccountDialog(
    account: Account,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var label by remember { mutableStateOf(account.label.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename ${account.displayName}", color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Leave blank to use the default name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(label.ifBlank { null }) }) {
                Text("Save", color = ControlGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = InkMuted) }
        },
        containerColor = Color.White,
    )
}
