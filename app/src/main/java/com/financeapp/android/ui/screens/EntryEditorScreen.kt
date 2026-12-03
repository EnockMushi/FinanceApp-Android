package com.financeapp.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.Entry
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.STATUS_COMPLETED
import com.financeapp.android.data.STATUS_EXPECTED
import com.financeapp.android.data.STATUS_PLANNED
import com.financeapp.android.data.STATUS_RECEIVED
import com.financeapp.android.data.TYPE_EXPENSE
import com.financeapp.android.data.TYPE_INCOME
import com.financeapp.android.data.categoryTotals
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.defaultStatus
import com.financeapp.android.data.formatMoney
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.DateField
import com.financeapp.android.ui.components.DropdownField
import com.financeapp.android.ui.components.ReceiptThumbnail
import com.financeapp.android.util.addEventToCalendar
import com.financeapp.android.util.createReceiptUri
import com.financeapp.android.util.deleteReceipt
import com.financeapp.android.util.importReceipt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun EntryEditorScreen(
    data: FinanceData,
    settings: AppSettings,
    initial: Entry? = null,
    defaultIncome: Boolean = false,
    onBack: () -> Unit,
    onSave: (Entry) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var type by remember {
        mutableStateOf(initial?.type ?: if (defaultIncome) TYPE_INCOME else TYPE_EXPENSE)
    }
    val categories = if (type == TYPE_INCOME) data.incomeCategories else data.categories
    var categoryId by remember {
        mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id ?: 0L)
    }
    var amountText by remember {
        mutableStateOf(initial?.amountCents?.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var date by remember { mutableStateOf(LocalDate.ofEpochDay(initial?.dateEpochDay ?: LocalDate.now().toEpochDay())) }
    var status by remember { mutableStateOf(initial?.status ?: defaultStatus(type)) }
    var receiptPath by remember { mutableStateOf(initial?.receiptPath) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingPath by remember { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            receiptPath?.let { deleteReceipt(it) }
            receiptPath = pendingPath
        } else {
            pendingPath?.let { deleteReceipt(it) }
        }
        pendingPath = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { importReceipt(context, uri) }
                if (copied != null) {
                    receiptPath?.let { deleteReceipt(it) }
                    receiptPath = copied
                }
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (initial == null) "New transaction" else "Edit transaction",
                subtitle = if (type == TYPE_INCOME) "Money in" else "Money out",
                onBack = onBack,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
                onValueChange = {
                    amountText = it
                    error = null
                },
                label = { Text("Amount") },
                prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = error != null,
                supportingText = if (error != null) {
                    { Text(error.orEmpty()) }
                } else {
                    null
                },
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
                shape = RoundedCornerShape(16.dp),
                maxLines = 3,
            )

            DateField(
                label = "Date",
                date = date,
                onDateChange = { date = it },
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

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Receipt",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (receiptPath != null) {
                            TextButton(onClick = {
                                deleteReceipt(receiptPath)
                                receiptPath = null
                            }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Remove")
                            }
                        }
                    }
                    val path = receiptPath
                    if (path == null) {
                        Text(
                            "Attach a photo of the receipt. Everything stays on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        ReceiptThumbnail(
                            path = path,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val (uri, filePath) = createReceiptUri(context)
                                pendingPath = filePath
                                val intent = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                    putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
                                    addFlags(
                                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                                    )
                                    clipData = android.content.ClipData.newRawUri("receipt", uri)
                                }
                                runCatching { camera.launch(intent) }
                                    .onFailure {
                                        deleteReceipt(filePath)
                                        pendingPath = null
                                    }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                        OutlinedButton(
                            onClick = { gallery.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val cents = parseAmountToCents(amountText) ?: 0L
                    addEventToCalendar(
                        context = context,
                        title = description.ifBlank { "FinanceApp transaction" },
                        description = "${if (type == TYPE_INCOME) "Income" else "Expense"} of " +
                            formatMoney(cents, settings) + " · " +
                            (data.category(categoryId)?.name ?: "Uncategorised"),
                        date = date,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add reminder to calendar")
            }

            Button(
                onClick = {
                    val cents = parseAmountToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        error = "Enter an amount greater than zero."
                        return@Button
                    }
                    if (categoryId == 0L) {
                        error = null
                        return@Button
                    }
                    onSave(
                        Entry(
                            id = initial?.id ?: 0L,
                            type = type,
                            categoryId = categoryId,
                            amountCents = cents,
                            description = description.trim(),
                            dateEpochDay = date.toEpochDay(),
                            status = status,
                            receiptPath = receiptPath,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 15.dp),
            ) {
                Text(if (initial == null) "Save transaction" else "Save changes")
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
