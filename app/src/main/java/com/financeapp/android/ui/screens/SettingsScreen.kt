package com.financeapp.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.financeapp.android.BuildConfig
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.CURRENCY_PRESETS
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.SECURITY_QUESTIONS
import com.financeapp.android.data.centsToInput
import com.financeapp.android.data.parseAmountToCents
import com.financeapp.android.ui.AppViewModel
import com.financeapp.android.ui.RecoveryCodeCard
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.DeveloperSignature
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
    var showChangePassword by remember { mutableStateOf(false) }
    var showRecoverySetup by remember { mutableStateOf(false) }
    val recovery by vm.recovery.collectAsStateWithLifecycle()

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
                SettingsCard("App lock", Icons.Filled.Lock) {
                    Text(
                        "FinanceApp asks for your password on every start and after a minute in the background.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.lock() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Lock now")
                        }
                        OutlinedButton(
                            onClick = { showChangePassword = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Change password")
                        }
                    }
                }
            }

            item {
                SettingsCard("Recovery", Icons.Filled.Key) {
                    val questionsReady = recovery.questions.size == 2
                    Text(
                        if (questionsReady) {
                            "Two security questions are set up. They can reset a forgotten password without erasing data."
                        } else {
                            "No security questions are set up yet. Without them, a forgotten password can only be solved by erasing local data."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (recovery.hasRecoveryCode) {
                            "A recovery code is active. Codes are shown only once, so keep yours somewhere safe."
                        } else {
                            "No recovery code is active. Set up recovery to generate one."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showRecoverySetup = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (questionsReady) "Update questions and code" else "Set up recovery")
                    }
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
                DeveloperSignature(version = BuildConfig.VERSION_NAME)
            }

            item {
                Text(
                    "Offline by design. No internet permission, no analytics, no cloud account.",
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

    if (showChangePassword) {
        ChangePasswordDialog(
            onChangePassword = { current, newPassword, confirm, onResult ->
                vm.changePassword(current, newPassword, confirm, onResult)
            },
            onDismiss = { showChangePassword = false },
        )
    }

    if (showRecoverySetup) {
        RecoverySetupDialog(
            initialQuestions = recovery.questions,
            onSave = { questions, answers, onResult ->
                vm.setRecovery(questions, answers, onResult)
            },
            onDismiss = { showRecoverySetup = false },
        )
    }
}

@Composable
private fun RecoverySetupDialog(
    initialQuestions: List<String>,
    onSave: (questions: List<String>, answers: List<String>, onResult: (String?, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var question1 by remember {
        mutableStateOf(initialQuestions.getOrNull(0) ?: SECURITY_QUESTIONS.first())
    }
    var question2 by remember {
        mutableStateOf(initialQuestions.getOrNull(1) ?: SECURITY_QUESTIONS.getOrElse(1) { SECURITY_QUESTIONS.first() })
    }
    var answer1 by remember { mutableStateOf("") }
    var answer2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var generatedCode by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    if (generatedCode != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Your new recovery code") },
            text = {
                Column {
                    Text(
                        "This code is shown only once. Write it down or copy it somewhere safe. The previous code, if any, no longer works.",
                    )
                    Spacer(Modifier.height(12.dp))
                    RecoveryCodeCard(generatedCode.orEmpty())
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("FinanceApp recovery code", generatedCode.orEmpty()),
                        )
                    },
                ) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Done") }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Recovery questions") },
        text = {
            Column {
                Text(
                    "Choose two questions. If you forget your password, correct answers let you set a new one. Answers ignore case and extra spaces.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                DropdownField(
                    label = "Question 1",
                    value = question1,
                    options = SECURITY_QUESTIONS,
                    optionLabel = { it },
                    onSelect = {
                        question1 = it
                        error = null
                    },
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = answer1,
                    onValueChange = {
                        answer1 = it
                        error = null
                    },
                    label = { Text("Answer 1") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(10.dp))
                DropdownField(
                    label = "Question 2",
                    value = question2,
                    options = SECURITY_QUESTIONS,
                    optionLabel = { it },
                    onSelect = {
                        question2 = it
                        error = null
                    },
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = answer2,
                    onValueChange = {
                        answer2 = it
                        error = null
                    },
                    label = { Text("Answer 2") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        question1 == question2 -> error = "Choose two different questions."
                        answer1.trim().length < 2 || answer2.trim().length < 2 ->
                            error = "Answer both security questions."
                        else -> {
                            busy = true
                            onSave(
                                listOf(question1, question2),
                                listOf(answer1, answer2),
                            ) { problem, code ->
                                busy = false
                                if (problem == null && code != null) {
                                    generatedCode = code
                                } else {
                                    error = problem ?: "Could not save the recovery details."
                                }
                            }
                        }
                    }
                },
                enabled = !busy,
            ) { Text(if (busy) "Saving…" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

@Composable
private fun ChangePasswordDialog(
    onChangePassword: (current: String, newPassword: String, confirm: String, onResult: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        when {
            current.isEmpty() -> error = "Enter your current password."
            newPassword.length < 4 -> error = "Use at least 4 characters."
            newPassword != confirm -> error = "The new passwords do not match."
            else -> {
                busy = true
                onChangePassword(current, newPassword, confirm) { problem ->
                    busy = false
                    if (problem == null) onDismiss() else error = problem
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change password") },
        text = {
            Column {
                OutlinedTextField(
                    value = current,
                    onValueChange = {
                        current = it
                        error = null
                    },
                    label = { Text("Current password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                            )
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        error = null
                    },
                    label = { Text("New password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    label = { Text("Confirm new password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = !busy) {
                Text(if (busy) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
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
