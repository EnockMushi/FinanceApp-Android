package com.financeapp.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.CURRENCY_PRESETS
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.ui.AppViewModel
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.DropdownField
import com.financeapp.android.util.shareCsv

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    settings: AppSettings,
    data: FinanceData,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember(settings.displayName) { mutableStateOf(settings.displayName) }
    var goalText by remember(settings.monthlyGoalCents) {
        mutableStateOf(settings.monthlyGoalCents.takeIf { it > 0 }?.let { centsToInput(it) } ?: "")
    }
    var customCode by remember(settings.currencyCode) { mutableStateOf(settings.currencyCode) }
    var customSymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }
    var confirmDemo by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { vm.exportBackup(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingRestore = uri
            confirmRestore = true
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "Settings", subtitle = "Currency, theme and data", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SettingsCard("Your profile", Icons.Filled.Person) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.updateSettings { it.copy(displayName = name.trim()) } },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Save name") }
                }
            }

            item {
                SettingsCard("Currency", Icons.Filled.Info) {
                    DropdownField(
                        label = "Preset",
                        value = CURRENCY_PRESETS.firstOrNull { it.code == settings.currencyCode }?.let {
                            "${it.code} · ${it.symbol}"
                        } ?: "${settings.currencyCode} · ${settings.currencySymbol}",
                        options = CURRENCY_PRESETS,
                        optionLabel = { "${it.code} · ${it.symbol}" },
                        onSelect = { vm.applyCurrency(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customCode,
                            onValueChange = { customCode = it.uppercase().take(4) },
                            label = { Text("Code") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = customSymbol,
                            onValueChange = { customSymbol = it.take(4) },
                            label = { Text("Symbol") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Decimal places", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    ChoiceChips(
                        options = listOf("0" to "0", "1" to "1", "2" to "2"),
                        selected = settings.decimalPlaces.toString(),
                        onSelect = { value ->
                            vm.applyCustomCurrency(customCode, customSymbol, value.toInt())
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.applyCustomCurrency(customCode, customSymbol, settings.decimalPlaces) },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Apply custom currency") }
                }
            }

            item {
                SettingsCard("Appearance", Icons.Filled.Person) {
                    Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    ChoiceChips(
                        options = listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                        selected = settings.themeMode,
                        onSelect = { vm.setTheme(it) },
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Privacy mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Hide all money figures until you switch it off.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = settings.privacyMode, onCheckedChange = { vm.togglePrivacy() })
                    }
                }
            }

            item {
                SettingsCard("Monthly savings goal", Icons.Filled.Lock) {
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("Goal amount") },
                        prefix = { Text(settings.currencySymbol.ifBlank { settings.currencyCode }) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.setMonthlyGoal(parseAmountToCents(goalText) ?: 0L) },
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Save goal") }
                }
            }

            item {
                SettingsCard("Backup and export", Icons.Filled.Download) {
                    Text(
                        "Your data lives only on this phone. Export a backup before changing devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("financeapp-backup.json") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Backup")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Restore")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { shareCsv(context, data, settings) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share ledger as CSV")
                    }
                }
            }

            item {
                SettingsCard("Sample and reset", Icons.Filled.Delete) {
                    Text(
                        "Load demo transactions to explore the app, or wipe everything and start fresh.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmDemo = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("Load demo") }
                        OutlinedButton(
                            onClick = { confirmReset = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Reset all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item {
                Text(
                    "FinanceApp Android 1.0 · Offline by design.\nNo internet permission, no analytics, no account.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }

    if (confirmDemo) {
        ConfirmDialog(
            title = "Load demo data?",
            message = "Demo data can only be added when the ledger is empty.",
            confirmLabel = "Load",
            destructive = false,
            onConfirm = {
                vm.loadDemoData()
                confirmDemo = false
            },
            onDismiss = { confirmDemo = false },
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Erase all data?",
            message = "Every transaction, budget, debt and schedule will be deleted. This cannot be undone.",
            confirmLabel = "Erase",
            onConfirm = {
                vm.resetAllData()
                confirmReset = false
            },
            onDismiss = { confirmReset = false },
        )
    }

    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore backup?",
            message = "This replaces all current data with the contents of the selected backup.",
            confirmLabel = "Restore",
            onConfirm = {
                pendingRestore?.let { vm.importBackup(it) }
                pendingRestore = null
                confirmRestore = false
            },
            onDismiss = {
                pendingRestore = null
                confirmRestore = false
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
