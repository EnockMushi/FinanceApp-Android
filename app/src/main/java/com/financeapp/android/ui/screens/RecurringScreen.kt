package com.financeapp.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.FREQ_DAILY
import com.financeapp.android.data.FREQ_MONTHLY
import com.financeapp.android.data.FREQ_QUARTERLY
import com.financeapp.android.data.FREQ_WEEKLY
import com.financeapp.android.data.FREQ_YEARLY
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.RecurringEntry
import com.financeapp.android.data.STATUS_COMPLETED
import com.financeapp.android.data.STATUS_EXPECTED
import com.financeapp.android.data.STATUS_PLANNED
import com.financeapp.android.data.STATUS_RECEIVED
import com.financeapp.android.data.TYPE_EXPENSE
import com.financeapp.android.data.TYPE_INCOME
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.defaultStatus
import com.financeapp.android.data.formatMoney
import com.financeapp.android.data.frequencyLabel
import com.financeapp.android.data.longDate
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.data.statusLabel
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.CategoryAvatar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.DateField
import com.financeapp.android.ui.components.DropdownField
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.StatusPill
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Rose
import java.time.LocalDate

@Composable
fun RecurringScreen(
    data: FinanceData,
    settings: AppSettings,
    onBack: () -> Unit,
    onSave: (RecurringEntry, () -> Unit) -> Unit,
    onToggle: (RecurringEntry, Boolean) -> Unit,
    onDelete: (RecurringEntry) -> Unit,
    onProcessNow: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RecurringEntry?>(null) }
    var deleting by remember { mutableStateOf<RecurringEntry?>(null) }
    val activeCount = data.recurring.count { it.active }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Recurring",
                subtitle = "$activeCount active schedule${if (activeCount == 1) "" else "s"}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { adding = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add recurring entry")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }, shape = RoundedCornerShape(18.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "Add recurring entry")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedButton(
                    onClick = onProcessNow,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Post anything due now")
                }
            }

            if (data.recurring.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Repeat,
                        title = "No schedules yet",
                        message = "Automate rent, salary, subscriptions and other repeating money movements.",
                        actionLabel = "Add schedule",
                        onAction = { adding = true },
                    )
                }
            } else {
                items(data.recurring.size) { index ->
                    val item = data.recurring[index]
                    val category = data.category(item.categoryId)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CategoryAvatar(category?.name ?: "?", category?.colorIndex ?: 0)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(
                                        item.description.ifBlank { category?.name ?: "Recurring entry" },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${frequencyLabel(item.frequency)} · ${category?.name ?: "Uncategorised"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        (if (item.type == TYPE_INCOME) "+" else "-") + formatMoney(item.amountCents, settings),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (item.type == TYPE_INCOME) Emerald else Rose,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    StatusPill(
                                        statusLabel(item.type, item.status),
                                        if (item.type == TYPE_INCOME) Emerald else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (item.active) "Next on ${longDate(item.nextEpochDay)}" else "Paused",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (item.active) MaterialTheme.colorScheme.onSurfaceVariant else Rose,
                                    )
                                    Text(
                                        "Started ${longDate(item.startEpochDay)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = item.active,
                                    onCheckedChange = { onToggle(item, it) },
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { editing = item },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(
                                    onClick = { deleting = item },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete",
                                        modifier = Modifier.size(15.dp),
                                        tint = Rose,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        RecurringDialog(
            data = data,
            settings = settings,
            initial = editing,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { entry ->
                onSave(entry) {
                    adding = false
                    editing = null
                }
            },
        )
    }

    deleting?.let { item ->
        ConfirmDialog(
            title = "Delete schedule?",
            message = "Transactions already posted by this schedule will stay in the ledger.",
            confirmLabel = "Delete",
            onConfirm = {
                onDelete(item)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun RecurringDialog(
    data: FinanceData,
    settings: AppSettings,
    initial: RecurringEntry?,
    onDismiss: () -> Unit,
    onSave: (RecurringEntry) -> Unit,
) {
    var type by remember(initial) { mutableStateOf(initial?.type ?: TYPE_EXPENSE) }
    val categories = if (type == TYPE_INCOME) data.incomeCategories else data.categories
    var categoryId by remember(initial) { mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id ?: 0L) }
    var amountText by remember(initial) {
        mutableStateOf(initial?.amountCents?.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var frequency by remember(initial) { mutableStateOf(initial?.frequency ?: FREQ_MONTHLY) }
    var start by remember(initial) {
        mutableStateOf(initial?.startEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now())
    }
    var status by remember(initial) { mutableStateOf(initial?.status ?: defaultStatus(type)) }
    var error by remember { mutableStateOf<String?>(null) }

    val frequencies = listOf(
        FREQ_DAILY to "Daily",
        FREQ_WEEKLY to "Weekly",
        FREQ_MONTHLY to "Monthly",
        FREQ_QUARTERLY to "Quarterly",
        FREQ_YEARLY to "Yearly",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (initial == null) "New schedule" else "Edit schedule", style = MaterialTheme.typography.titleLarge)
                ChoiceChips(
                    options = listOf(TYPE_EXPENSE to "Expense", TYPE_INCOME to "Income"),
                    selected = type,
                    onSelect = { value ->
                        if (value != type) {
                            type = value
                            val list = if (value == TYPE_INCOME) data.incomeCategories else data.categories
                            categoryId = list.firstOrNull()?.id ?: 0L
                            status = defaultStatus(value)
                        }
                    },
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                )
                DropdownField(
                    label = "Category",
                    value = categories.firstOrNull { it.id == categoryId }?.name ?: "Choose a category",
                    options = categories,
                    optionLabel = { it.name },
                    onSelect = { categoryId = it.id },
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                DropdownField(
                    label = "Repeats",
                    value = frequencyLabel(frequency),
                    options = frequencies,
                    optionLabel = { it.second },
                    onSelect = { frequency = it.first },
                )
                DateField(
                    label = if (initial == null) "First occurrence" else "Start date",
                    date = start,
                    onDateChange = { start = it },
                )
                ChoiceChips(
                    options = if (type == TYPE_INCOME) {
                        listOf(STATUS_RECEIVED to "Received", STATUS_EXPECTED to "Expected")
                    } else {
                        listOf(STATUS_COMPLETED to "Completed", STATUS_PLANNED to "Planned")
                    },
                    selected = status,
                    onSelect = { status = it },
                )
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val cents = parseAmountToCents(amountText) ?: 0L
                            if (cents <= 0L) {
                                error = "Enter an amount greater than zero."
                                return@Button
                            }
                            if (categoryId == 0L) {
                                error = "Choose a category."
                                return@Button
                            }
                            onSave(
                                RecurringEntry(
                                    id = initial?.id ?: 0L,
                                    type = type,
                                    categoryId = categoryId,
                                    amountCents = cents,
                                    description = description.trim(),
                                    frequency = frequency,
                                    startEpochDay = start.toEpochDay(),
                                    nextEpochDay = if (initial == null) start.toEpochDay() else initial.nextEpochDay,
                                    status = status,
                                    active = initial?.active ?: true,
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Save") }
                }
            }
        }
    }
}
