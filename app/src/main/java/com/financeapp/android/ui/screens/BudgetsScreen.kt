package com.financeapp.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.BudgetRow
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.budgetRows
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.ui.components.CategoryAvatar
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.MonthSwitcher
import com.financeapp.android.ui.components.SimpleProgress
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Rose
import java.time.YearMonth

@Composable
fun BudgetsScreen(
    data: FinanceData,
    settings: AppSettings,
    month: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSetBudget: (categoryId: Long, month: YearMonth, cents: Long) -> Unit,
    onCopyBudgets: (from: YearMonth, to: YearMonth) -> Unit,
) {
    val rows = budgetRows(data.entries, data.categories, data.budgets, month)
    val totalBudget = rows.sumOf { it.budgetCents }
    val totalSpent = rows.filter { it.budgetCents > 0L }.sumOf { it.spentCents }
    var editing by remember { mutableStateOf<BudgetRow?>(null) }
    var amountText by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MonthSwitcher(month, onPreviousMonth, onNextMonth) }

        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primary) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.height(20.dp),
                        )
                        Spacer(Modifier.height(0.dp))
                        Text(
                            "Monthly budget",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        money(totalSpent, settings) + " of " + money(totalBudget, settings),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    val remaining = totalBudget - totalSpent
                    Text(
                        when {
                            totalBudget <= 0L -> "No budgets set for this month yet."
                            remaining >= 0 -> money(remaining, settings) + " left to spend"
                            else -> money(-remaining, settings) + " over budget"
                        },
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (totalBudget > 0L) {
                        Spacer(Modifier.height(12.dp))
                        SimpleProgress(
                            progress = (totalSpent.toFloat() / totalBudget).coerceIn(0f, 1f),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(
                    onClick = { onCopyBudgets(month.minusMonths(1), month) },
                    modifier = Modifier.weight(1f),
                ) { Text("Copy last month") }
                TextButton(
                    onClick = { onCopyBudgets(month, month.plusMonths(1)) },
                    modifier = Modifier.weight(1f),
                ) { Text("Copy to next") }
            }
        }

        if (rows.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "No categories yet",
                    message = "Add expense categories first, then assign a monthly limit.",
                )
            }
        } else {
            items(rows.size) { index ->
                val row = rows[index]
                val color = if (row.overBudget) Rose else if (row.spentCents > 0) Emerald else MaterialTheme.colorScheme.outline
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editing = row
                            amountText = if (row.budgetCents > 0L) centsToInput(row.budgetCents) else ""
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryAvatar(row.name, row.colorIndex)
                        Spacer(Modifier.height(0.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    row.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (row.budgetCents > 0L) money(row.budgetCents, settings) else "Set budget",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (row.budgetCents > 0L) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            SimpleProgress(progress = row.progress, color = color)
                            Spacer(Modifier.height(5.dp))
                            Text(
                                if (row.budgetCents <= 0L) {
                                    "Spent ${money(row.spentCents, settings)} this month"
                                } else if (row.overBudget) {
                                    "Over by ${money(-row.remainingCents, settings)}"
                                } else {
                                    "${money(row.spentCents, settings)} spent · ${money(row.remainingCents, settings)} left"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (row.overBudget) Rose else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    val target = editing
    if (target != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(target.name) },
            text = {
                Column {
                    Text(
                        "Set a monthly spending limit. Leave empty or 0 to remove it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Budget amount") },
                        prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cents = parseAmountToCents(amountText) ?: 0L
                    onSetBudget(target.categoryId, month, cents)
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancel") }
            },
        )
    }
}
