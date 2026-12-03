package com.financeapp.android.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.CategoryTotal
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.RangePreset
import com.financeapp.android.data.categoryTotals
import com.financeapp.android.data.monthLabel
import com.financeapp.android.data.monthlyBarsForRange
import com.financeapp.android.data.rangeFor
import com.financeapp.android.data.rangeSummary
import com.financeapp.android.ui.components.CategoryAvatar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.MonthlyBars
import com.financeapp.android.ui.components.SimpleProgress
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Indigo
import com.financeapp.android.ui.theme.Rose
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReportsScreen(
    data: FinanceData,
    settings: AppSettings,
    onShareCsv: () -> Unit,
) {
    var preset by remember { mutableStateOf(RangePreset.THIS_MONTH) }
    val range = rangeFor(preset, data.entries)
    val summary = rangeSummary(data.entries, range)
    val expenseTotals = categoryTotals(data.entries, data.categories, com.financeapp.android.data.TYPE_EXPENSE, range)
    val incomeTotals = categoryTotals(data.entries, data.incomeCategories, com.financeapp.android.data.TYPE_INCOME, range)
    val bars = monthlyBarsForRange(data.entries, range)
    val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Reports", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${range.start.format(dayFormat)} – ${range.end.format(dayFormat)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onShareCsv) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.height(0.dp))
                    Text("CSV", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }

        item {
            ChoiceChips(
                options = RangePreset.entries.map { it.name to it.label },
                selected = preset.name,
                onSelect = { name -> preset = RangePreset.entries.first { it.name == name } },
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryTile(
                    label = "Income",
                    value = money(summary.incomeCents, settings),
                    tint = Emerald,
                    modifier = Modifier.weight(1f),
                )
                SummaryTile(
                    label = "Expenses",
                    value = money(summary.expenseCents, settings),
                    tint = Rose,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Net result",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            money(summary.netCents, settings),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.netCents >= 0) Emerald else Rose,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Savings rate",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${(summary.savingsRate * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = Indigo,
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    SimpleProgress(
                        progress = summary.savingsRate.coerceAtLeast(0f),
                        color = Indigo,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${summary.count} transaction${if (summary.count == 1) "" else "s"} in this period" +
                            if (summary.expectedIncomeCents > 0L || summary.plannedExpenseCents > 0L) {
                                " · includes planned amounts"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    Text("Monthly trend", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    MonthlyBars(bars, settings)
                }
            }
        }

        item {
            SectionCard(
                title = "Where the money went",
                subtitle = "Expenses by category",
                totals = expenseTotals,
                settings = settings,
            )
        }

        item {
            SectionCard(
                title = "Where the money came from",
                subtitle = "Income by category",
                totals = incomeTotals,
                settings = settings,
            )
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    totals: List<CategoryTotal>,
    settings: AppSettings,
) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            if (totals.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.PieChart,
                    title = "Nothing here yet",
                    message = "No matching transactions in this period.",
                )
            } else {
                totals.take(8).forEach { total ->
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryAvatar(total.name, total.colorIndex, size = 34)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Row {
                                Text(
                                    total.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    money(total.amountCents, settings),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            SimpleProgress(
                                progress = total.share,
                                color = com.financeapp.android.ui.components.categoryColor(total.colorIndex),
                            )
                        }
                    }
                }
                if (totals.size > 8) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "+ ${totals.size - 8} more categories",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
