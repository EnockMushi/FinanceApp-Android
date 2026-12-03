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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.Debt
import com.financeapp.android.data.DebtPayment
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.formatMoney
import com.financeapp.android.data.longDate
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.data.statusLabel
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.DateField
import com.financeapp.android.ui.components.EmptyState
import com.financeapp.android.ui.components.SimpleProgress
import com.financeapp.android.ui.components.StatusPill
import com.financeapp.android.ui.components.money
import com.financeapp.android.ui.theme.Emerald
import com.financeapp.android.ui.theme.Rose
import com.financeapp.android.util.addEventToCalendar
import java.time.LocalDate

@Composable
fun DebtsScreen(
    data: FinanceData,
    settings: AppSettings,
    onBack: () -> Unit,
    onSaveDebt: (Debt, () -> Unit) -> Unit,
    onDeleteDebt: (Debt) -> Unit,
    onRecordPayment: (Debt, Long, LocalDate, String, () -> Unit) -> Unit,
) {
    var editor by remember { mutableStateOf<Debt?>(null) }
    var adding by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Debt?>(null) }
    var deleting by remember { mutableStateOf<Debt?>(null) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

    val open = data.debts.filter { it.status != "paid" }
    val totalOwed = open.sumOf { it.remainingCents }
    val totalOriginal = data.debts.sumOf { it.amountCents }
    val totalPaid = data.debts.sumOf { it.paidCents }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Debts",
                subtitle = "${open.size} active",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { adding = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add debt")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            "Still owed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            money(totalOwed, settings),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Rose,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text("Borrowed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(money(totalOriginal, settings), style = MaterialTheme.typography.titleMedium)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Repaid", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(money(totalPaid, settings), style = MaterialTheme.typography.titleMedium, color = Emerald)
                            }
                        }
                    }
                }
            }

            if (data.debts.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Payments,
                        title = "No debts tracked",
                        message = "Add money you owe to keep repayments and due dates in one place.",
                        actionLabel = "Add debt",
                        onAction = { adding = true },
                    )
                }
            } else {
                items(data.debts.size) { index ->
                    val debt = data.debts[index]
                    val payments = data.debtPayments.filter { it.debtId == debt.id }
                    val isExpanded = expanded == debt.id
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(Modifier.padding(15.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expanded = if (isExpanded) null else debt.id },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Rose.copy(alpha = 0.12f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Payments,
                                        contentDescription = null,
                                        tint = Rose,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(
                                        debt.creditor,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (debt.description.isNotBlank()) {
                                        Text(
                                            debt.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                StatusPill(
                                    statusLabel("debt", debt.status),
                                    if (debt.status == "paid") Emerald else Rose,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            SimpleProgress(progress = debt.progress, color = if (debt.status == "paid") Emerald else Rose)
                            Spacer(Modifier.height(6.dp))
                            Row {
                                Text(
                                    "${money(debt.remainingCents, settings)} left of ${money(debt.amountCents, settings)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                debt.dueEpochDay?.let { due ->
                                    Text(
                                        "Due ${longDate(due)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (LocalDate.ofEpochDay(due).isBefore(LocalDate.now()) && debt.status != "paid") Rose else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (debt.status != "paid") {
                                    OutlinedButton(
                                        onClick = { paying = debt },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Pay")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editor = debt },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(15.dp))
                                }
                                if (debt.dueEpochDay != null) {
                                    OutlinedButton(
                                        onClick = {
                                            addEventToCalendar(
                                                context = context,
                                                title = "Pay ${debt.creditor}",
                                                description = "${formatMoney(debt.remainingCents, settings)} remaining · ${debt.description}",
                                                date = LocalDate.ofEpochDay(debt.dueEpochDay),
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Filled.DateRange, contentDescription = "Add reminder", modifier = Modifier.size(15.dp))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { deleting = debt },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(15.dp), tint = Rose)
                                }
                            }
                            if (isExpanded && payments.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider()
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Payment history",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                payments.forEach { payment ->
                                    PaymentRow(payment, settings)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editor != null) {
        DebtEditorDialog(
            initial = editor,
            settings = settings,
            onDismiss = {
                adding = false
                editor = null
            },
            onSave = { debt ->
                onSaveDebt(debt) {
                    adding = false
                    editor = null
                }
            },
        )
    }

    paying?.let { debt ->
        PaymentDialog(
            debt = debt,
            settings = settings,
            onDismiss = { paying = null },
            onSave = { cents, date, note ->
                onRecordPayment(debt, cents, date, note) { paying = null }
            },
        )
    }

    deleting?.let { debt ->
        ConfirmDialog(
            title = "Delete debt?",
            message = "All payment history for ${debt.creditor} will also be removed.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteDebt(debt)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun PaymentRow(payment: DebtPayment, settings: AppSettings) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(longDate(payment.dateEpochDay), style = MaterialTheme.typography.bodyMedium)
            if (payment.note.isNotBlank()) {
                Text(
                    payment.note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(money(payment.amountCents, settings), style = MaterialTheme.typography.bodyLarge, color = Emerald)
    }
}

@Composable
private fun DebtEditorDialog(
    initial: Debt?,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (Debt) -> Unit,
) {
    var creditor by remember(initial) { mutableStateOf(initial?.creditor.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var amountText by remember(initial) {
        mutableStateOf(initial?.amountCents?.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var remainingText by remember(initial) {
        mutableStateOf(initial?.remainingCents?.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var hasDue by remember(initial) { mutableStateOf(initial?.dueEpochDay != null) }
    var due by remember(initial) {
        mutableStateOf(initial?.dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusDays(30))
    }
    var error by remember { mutableStateOf<String?>(null) }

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
                Text(
                    if (initial == null) "Add debt" else "Edit debt",
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedTextField(
                    value = creditor,
                    onValueChange = { creditor = it },
                    label = { Text("Creditor") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Original amount") },
                    prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                )
                if (initial != null) {
                    OutlinedTextField(
                        value = remainingText,
                        onValueChange = { remainingText = it },
                        label = { Text("Remaining balance") },
                        prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Has due date", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = hasDue, onCheckedChange = { hasDue = it })
                }
                if (hasDue) {
                    DateField(label = "Due date", date = due, onDateChange = { due = it })
                }
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amount = parseAmountToCents(amountText) ?: 0L
                            if (creditor.isBlank()) {
                                error = "Enter who you owe."
                                return@Button
                            }
                            if (amount <= 0L) {
                                error = "Enter an original amount."
                                return@Button
                            }
                            val remaining = if (initial == null) {
                                amount
                            } else {
                                parseAmountToCents(remainingText) ?: 0L
                            }.coerceIn(0L, amount)
                            onSave(
                                Debt(
                                    id = initial?.id ?: 0L,
                                    creditor = creditor.trim(),
                                    amountCents = amount,
                                    remainingCents = remaining,
                                    dueEpochDay = if (hasDue) due.toEpochDay() else null,
                                    description = description.trim(),
                                    status = initial?.status ?: "pending",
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

@Composable
private fun PaymentDialog(
    debt: Debt,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (Long, LocalDate, String) -> Unit,
) {
    var amountText by remember(debt.id) {
        mutableStateOf(debt.remainingCents.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var date by remember(debt.id) { mutableStateOf(LocalDate.now()) }
    var note by remember(debt.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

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
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Record payment", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${money(debt.remainingCents, settings)} remaining for ${debt.creditor}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Payment amount") },
                    prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                )
                DateField(label = "Date", date = date, onDateChange = { date = it })
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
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
                            onSave(cents, date, note)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Record") }
                }
            }
        }
    }
}
