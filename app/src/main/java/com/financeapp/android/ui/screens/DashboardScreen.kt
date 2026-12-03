package com.financeapp.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.budgetRows
import com.financeapp.android.data.monthSnapshot
import com.financeapp.android.data.monthlyBars
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.EntryRow
import com.financeapp.android.ui.components.MonthSwitcher
import com.financeapp.android.ui.components.MonthlyBars
import com.financeapp.android.ui.components.SectionHeader
import com.financeapp.android.ui.components.StatTile
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Indigo
import com.financeapp.android.ui.theme.Rose
import com.financeapp.android.ui.theme.Sky
import java.time.YearMonth

@Composable
fun DashboardScreen(
    data: FinanceData,
    settings: AppSettings,
    month: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddEntry: (Boolean) -> Unit,
    onEditEntry: (com.financeapp.android.data.Entry) -> Unit,
    onOpenLedger: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenReports: () -> Unit,
) {
    val snapshot = monthSnapshot(data.entries, month)
    val budgets = budgetRows(data.entries, data.categories, data.budgets, month)
    val overBudget = budgets.filter { it.overBudget }
    val recent = data.entries.filter {
        java.time.YearMonth.from(java.time.LocalDate.ofEpochDay(it.dateEpochDay)) == month
    }.take(5)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = com.financeapp.android.data.greeting() +
                    if (settings.displayName.isBlank()) "" else ", ${settings.displayName}",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Here is where your money stands this month.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item { MonthSwitcher(month, onPreviousMonth, onNextMonth) }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Indigo, Color(0xFF7C3AED), Sky)))
                    .padding(20.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.White.copy(alpha = 0.20f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Net this month",
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        money(snapshot.netCents, settings),
                        color = Color.White,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (snapshot.netCents >= 0) "You are in the green" else "Spending is ahead of income",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    val goal = settings.monthlyGoalCents
                    if (goal > 0L) {
                        val progress = (snapshot.netCents.toFloat() / goal).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "Monthly goal ${money(goal, settings)} · ${(progress * 100).toInt()}%",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    } else {
                        Text(
                            "Set a monthly goal in Settings to track progress.",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Income",
                    value = money(snapshot.incomeCents, settings),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    tint = Emerald,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "Expenses",
                    value = money(snapshot.expenseCents, settings),
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    tint = Rose,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "Daily avg",
                    value = money(snapshot.dailyAverageCents, settings),
                    icon = Icons.Filled.PieChart,
                    tint = Sky,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onAddEntry(false) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Expense")
                }
                OutlinedButton(
                    onClick = { onAddEntry(true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Income")
                }
            }
        }

        if (overBudget.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "${overBudget.size} budget${if (overBudget.size == 1) "" else "s"} exceeded",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                overBudget.take(3).joinToString(", ") { it.name },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Income vs expenses",
                        actionLabel = "Reports",
                        onAction = onOpenReports,
                    )
                    Spacer(Modifier.height(6.dp))
                    MonthlyBars(monthlyBars(data.entries, month, 6), settings)
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent transactions",
                actionLabel = "See all",
                onAction = onOpenLedger,
            )
        }

        if (recent.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "No transactions yet",
                    message = "Add your first income or expense to see your month take shape.",
                    actionLabel = "Add transaction",
                    onAction = { onAddEntry(false) },
                )
            }
        } else {
            items(recent.size) { index ->
                val entry = recent[index]
                EntryRow(
                    entry = entry,
                    category = data.category(entry.categoryId),
                    settings = settings,
                    onClick = { onEditEntry(entry) },
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenBudgets,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Review budgets")
            }
        }
    }
}
