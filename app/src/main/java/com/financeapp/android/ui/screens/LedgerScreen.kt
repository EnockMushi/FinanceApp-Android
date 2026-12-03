package com.financeapp.android.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.Entry
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.TYPE_EXPENSE
import com.financeapp.android.data.TYPE_INCOME
import com.financeapp.android.data.monthKey
import com.financeapp.android.data.monthSnapshot
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.EntryRow
import com.financeapp.android.ui.components.MonthSwitcher
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Rose
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun LedgerScreen(
    data: FinanceData,
    settings: AppSettings,
    month: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddEntry: () -> Unit,
    onEditEntry: (Entry) -> Unit,
    onDeleteEntry: (Entry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("all") }
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    val monthEntries = data.entries.filter {
        YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == month
    }
    val filtered = monthEntries.filter { entry ->
        val typeMatch = typeFilter == "all" || entry.type == typeFilter
        val textMatch = query.isBlank() ||
            entry.description.contains(query, ignoreCase = true) ||
            data.categoryName(entry.categoryId).contains(query, ignoreCase = true)
        typeMatch && textMatch
    }
    val snapshot = monthSnapshot(data.entries, month)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Transactions", style = MaterialTheme.typography.headlineMedium)
                Text(
                    monthKey(month),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { MonthSwitcher(month, onPreviousMonth, onNextMonth) }

                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "This month",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    money(snapshot.netCents, settings),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "${snapshot.transactionCount} transaction${if (snapshot.transactionCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = Emerald,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(money(snapshot.incomeCents, settings), color = Emerald)
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingDown,
                                        contentDescription = null,
                                        tint = Rose,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(money(snapshot.expenseCents, settings), color = Rose)
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search description or category") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                }

                item {
                    ChoiceChips(
                        options = listOf(
                            "all" to "All",
                            TYPE_INCOME to "Income",
                            TYPE_EXPENSE to "Expenses",
                        ),
                        selected = typeFilter,
                        onSelect = { typeFilter = it },
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Search,
                            title = if (monthEntries.isEmpty()) "Nothing this month" else "No matches",
                            message = if (monthEntries.isEmpty()) {
                                "Tap the plus button to record your first transaction for ${month.month.name.lowercase()}."
                            } else {
                                "Try a different search or filter."
                            },
                        )
                    }
                } else {
                    items(filtered.size) { index ->
                        val entry = filtered[index]
                        EntryRow(
                            entry = entry,
                            category = data.category(entry.categoryId),
                            settings = settings,
                            onClick = { onEditEntry(entry) },
                            onLongClick = { pendingDelete = entry.id },
                        )
                    }
                }
            }

            FloatingActionButton(
                onClick = onAddEntry,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add transaction")
            }
        }
    }

    val target = data.entries.firstOrNull { it.id == pendingDelete }
    if (target != null) {
        ConfirmDialog(
            title = "Delete transaction?",
            message = "This will permanently remove \"${target.description.ifBlank { data.categoryName(target.categoryId) }}\".",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteEntry(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
