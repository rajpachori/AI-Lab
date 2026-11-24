package com.rajpachori.expensemanager.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.components.CalendarIcon
import com.rajpachori.expensemanager.ui.components.FolderIcon
import com.rajpachori.expensemanager.ui.components.InfoCard
import com.rajpachori.expensemanager.ui.components.MailIcon
import com.rajpachori.expensemanager.ui.components.MoneyText
import com.rajpachori.expensemanager.ui.components.NoteIcon
import com.rajpachori.expensemanager.ui.components.TransactionRow
import com.rajpachori.expensemanager.ui.components.TreeRow
import com.rajpachori.expensemanager.ui.theme.AccentGold
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.BrandBlueDark
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.OutlineGrey
import com.rajpachori.expensemanager.ui.theme.RowSelected
import com.rajpachori.expensemanager.ui.theme.RowSelectedAlt
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.theme.SurfaceMuted

/**
 * S3 acceptance artefact: every token and component in one screen so the
 * visual match against mockups/ can be checked without navigating the app.
 * Removed once S6/S7 render the real screens.
 */
@Composable
fun ComponentGallery() {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = Spacing.screenGutter,
            end = Spacing.screenGutter,
            top = Spacing.xxl,
            bottom = Spacing.xxxl,
        ),
    ) {
        item {
            Text(
                text = "Expense Manager",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "S3 — design system",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xxl))
        }

        item { SectionTitle("Palette") }
        item { Palette() }

        item { SectionTitle("Type scale") }
        item { TypeScale() }

        item { SectionTitle("Tree row (mockup 2)") }
        item {
            TreeSample()
            Spacer(Modifier.height(Spacing.sm))
        }

        item { SectionTitle("Transaction row (mockup 3)") }
        item { TransactionSample() }

        item { SectionTitle("Info cards (mockup 4)") }
        item { InfoCards() }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column {
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
    }
}

@Composable
private fun Palette() {
    val swatches = listOf(
        "primary" to BrandBlue,
        "primaryContainer" to RowSelected,
        "selectedAlt" to RowSelectedAlt,
        "secondaryContainer" to ChipBlue,
        "surface" to CanvasBg,
        "card" to SurfaceCard,
        "muted" to SurfaceMuted,
        "outline" to OutlineGrey,
        "onSurface" to Ink,
        "onSurfaceVariant" to InkMuted,
        "toolbar" to BrandBlueDark,
        "accent" to AccentGold,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        swatches.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { (name, color) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(color)
                                .border(1.dp, OutlineGrey.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeScale() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("Welcome back", style = MaterialTheme.typography.headlineLarge, color = Ink)
        Column {
            Text(
                "Period total",
                style = MaterialTheme.typography.labelMedium,
                color = InkMuted,
            )
            MoneyText(
                amountMinor = 13196300,
                style = MaterialTheme.typography.displaySmall,
                color = Ink,
            )
        }
        Text("Kims Hospital B", style = MaterialTheme.typography.titleMedium, color = Ink)
        Text("Medicine", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        Text("30 Jun", style = MaterialTheme.typography.bodySmall, color = InkMuted)
    }
}

@Composable
private fun TreeSample() {
    Column {
        TreeRow(
            label = "All",
            amountMinor = 89214500,
            level = 0,
            selected = true,
            expandable = true,
            expanded = true,
            leadingIcon = { FolderIcon() },
        )
        TreeRow(
            label = "2026",
            amountMinor = 49132000,
            level = 1,
            expandable = true,
            expanded = true,
            leadingIcon = { CalendarIcon() },
        )
        TreeRow(
            label = "Jun",
            amountMinor = 13196300,
            level = 2,
            selected = true,
            leadingIcon = { CalendarIcon() },
        )
        listOf(
            "May" to 8245000L,
            "Apr" to 7632000L,
            "Mar" to 6891000L,
        ).forEach { (month, amount) ->
            TreeRow(
                label = month,
                amountMinor = amount,
                level = 2,
                leadingIcon = { CalendarIcon() },
            )
        }
        TreeRow(
            label = "2025",
            amountMinor = 40082500,
            level = 1,
            expandable = true,
            expanded = false,
            leadingIcon = { CalendarIcon() },
        )
    }
}

@Composable
private fun TransactionSample() {
    Column {
        TransactionRow(
            merchant = "Kims Hospital B",
            subtitle = "Medicine",
            amountMinor = 49900,
            dateLabel = "30 Jun",
            direction = Direction.EXPENSE,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        TransactionRow(
            merchant = "Anshita Pachori",
            subtitle = "Transfer to Anshita for expenses",
            amountMinor = 2000000,
            dateLabel = "29 Jun",
            direction = Direction.TRANSFER,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        TransactionRow(
            merchant = "Salary — Oct",
            subtitle = "Income",
            amountMinor = 6000000,
            dateLabel = "01 Oct",
            direction = Direction.INCOME,
        )
    }
}

@Composable
private fun InfoCards() {
    var expense by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        InfoCard(
            containerColor = ChipBlue,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ChipBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("i", style = MaterialTheme.typography.titleMedium, color = BrandBlue)
                }
                Spacer(Modifier.width(Spacing.md))
                Text("ICICI 870", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("Expense", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                Spacer(Modifier.width(Spacing.sm))
                Switch(checked = expense, onCheckedChange = { expense = it })
            }
        }

        InfoCard(title = "Notes", icon = { NoteIcon() }) {
            Text("Medicine", style = MaterialTheme.typography.bodyMedium, color = Ink)
        }

        InfoCard(title = "SMS", icon = { MailIcon() }) {
            // PRD INFO-06: the raw SMS is shown but never editable; the muted
            // box keeps it visually distinct from user-authored notes.
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SurfaceMuted,
            ) {
                Text(
                    "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B on 30-Jun 11:02 AM.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(Spacing.md),
                )
            }
        }
    }
}
