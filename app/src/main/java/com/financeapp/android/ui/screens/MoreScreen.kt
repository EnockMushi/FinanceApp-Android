package com.financeapp.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.FinanceData
import com.financeapp.android.ui.AppViewModel
import com.financeapp.android.ui.components.DeveloperSignature
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Indigo
import com.financeapp.android.ui.theme.Sky
import com.financeapp.android.util.addEventToCalendar
import com.financeapp.android.util.shareCsv
import java.time.LocalDate

@Composable
fun MoreScreen(
    vm: AppViewModel,
    data: FinanceData,
    settings: AppSettings,
    onOpenDebts: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenReports: () -> Unit,
    onAddEntry: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val initials = settings.displayName.trim().take(1).uppercase().ifBlank { "F" }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("More", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(Indigo, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            initials,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            settings.displayName.ifBlank { "Your finances" },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "${data.entries.size} transactions · ${data.debts.count { it.status != "paid" }} active debts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.togglePrivacy() }) {
                        Icon(
                            if (settings.privacyMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle privacy",
                        )
                    }
                    IconButton(onClick = { vm.toggleTheme() }) {
                        Icon(Icons.Filled.DarkMode, contentDescription = "Toggle theme")
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Row(modifier = Modifier.padding(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Total tracked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(data.entries.sumOf { if (it.isIncome) it.amountCents else -it.amountCents }, settings), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Debt remaining", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(data.debts.sumOf { it.remainingCents }, settings), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item {
            Text("Manage", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Filled.Payments, "Debts", "Loans and repayments", Indigo, Modifier.weight(1f), onOpenDebts)
                ActionTile(Icons.Filled.Repeat, "Recurring", "Automatic entries", Sky, Modifier.weight(1f), onOpenRecurring)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Filled.Category, "Categories", "Organise spending", Indigo, Modifier.weight(1f), onOpenCategories)
                ActionTile(Icons.Filled.Settings, "Settings", "Currency and data", Sky, Modifier.weight(1f), onOpenSettings)
            }
        }

        item {
            Text("Shortcuts", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Filled.Add, "Add expense", "Record money out", Indigo, Modifier.weight(1f)) { onAddEntry(false) }
                ActionTile(Icons.Filled.AccountBalanceWallet, "Add income", "Record money in", Sky, Modifier.weight(1f)) { onAddEntry(true) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(Icons.Filled.PieChart, "Budgets", "Monthly limits", Indigo, Modifier.weight(1f), onOpenBudgets)
                ActionTile(Icons.Filled.DateRange, "Reports", "Trends and totals", Sky, Modifier.weight(1f), onOpenReports)
            }
        }

        item {
            Text("Phone tools", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { shareCsv(context, data, settings) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = Indigo)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Share ledger as CSV", style = MaterialTheme.typography.titleMedium)
                            Text("Send to email, Drive or any app", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                addEventToCalendar(
                                    context = context,
                                    title = "Review my monthly budget",
                                    description = "Open FinanceApp and check budgets, debts and savings.",
                                    date = LocalDate.now().plusDays(1),
                                )
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, tint = Sky)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Calendar reminder", style = MaterialTheme.typography.titleMedium)
                            Text("Add a budget review to your calendar", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            DeveloperSignature()
        }

        item {
            Text(
                "Everything is stored on this device. No cloud account and no internet connection required.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tint.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(9.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
