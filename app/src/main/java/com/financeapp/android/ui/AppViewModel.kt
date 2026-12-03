package com.financeapp.android.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.financeapp.android.FinanceApp
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.Category
import com.financeapp.android.data.CurrencyPreset
import com.financeapp.android.data.Debt
import com.financeapp.android.data.Entry
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.RecoveryInfo
import com.financeapp.android.data.RecurringEntry
import com.financeapp.android.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FinanceApp
    private val repository = app.repository
    private val settingsStore: SettingsStore = app.settingsStore
    private val authStore = app.authStore

    val data = repository.data
    val ready = repository.ready

    val settings = settingsStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    /** False until the stored credentials have been read once. */
    val authReady = authStore.credentials
        .map { true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val accountConfigured = authStore.credentials
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val recovery = authStore.recovery
        .stateIn(viewModelScope, SharingStarted.Eagerly, RecoveryInfo(emptyList(), false))

    private val _unlocked = MutableStateFlow(false)
    val unlocked = _unlocked.asStateFlow()

    /** Non-null only while the signup recovery code is being shown once. */
    private val _newRecoveryCode = MutableStateFlow<String?>(null)
    val newRecoveryCode = _newRecoveryCode.asStateFlow()

    private var backgroundedAt = 0L
    private var recoveryFailures = 0
    private var recoveryCooldownUntil = 0L

    private val _month = MutableStateFlow(YearMonth.now())
    val month = _month.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    // ------------------------------------------------------------------
    // Navigation / preferences
    // ------------------------------------------------------------------

    fun shiftMonth(offset: Long) {
        _month.value = _month.value.plusMonths(offset)
    }

    fun setMonth(value: YearMonth) {
        _month.value = value
    }

    fun message(text: String) {
        _messages.tryEmit(text)
    }

    // ------------------------------------------------------------------
    // Local account / app lock
    // ------------------------------------------------------------------

    fun createAccount(
        displayName: String,
        password: String,
        confirm: String,
        questions: List<String>,
        answers: List<String>,
        onResult: (String?) -> Unit,
    ) {
        when {
            password.length < 4 -> {
                onResult("Use at least 4 characters.")
                return
            }
            password != confirm -> {
                onResult("The passwords do not match.")
                return
            }
            questions.size != 2 -> {
                onResult("Choose two security questions.")
                return
            }
            questions[0] == questions[1] -> {
                onResult("Choose two different questions.")
                return
            }
            answers.any { it.trim().length < 2 } -> {
                onResult("Answer both security questions.")
                return
            }
        }
        viewModelScope.launch {
            runCatching {
                val code = withContext(Dispatchers.Default) {
                    authStore.createAccount(password, questions, answers)
                }
                if (displayName.isNotBlank()) {
                    settingsStore.update { it.copy(displayName = displayName.trim()) }
                }
                code
            }.onSuccess { code ->
                _newRecoveryCode.value = code
                _unlocked.value = true
                recoveryFailures = 0
                recoveryCooldownUntil = 0L
                message("Account created. Save your recovery code.")
                onResult(null)
            }.onFailure {
                onResult(it.message?.takeIf { text -> text.isNotBlank() } ?: "Could not create the account.")
            }
        }
    }

    /** Called after the user confirms they saved the signup recovery code. */
    fun acknowledgeRecoveryCode() {
        _newRecoveryCode.value = null
    }

    fun setRecovery(
        questions: List<String>,
        answers: List<String>,
        onResult: (error: String?, code: String?) -> Unit,
    ) {
        when {
            questions.size != 2 -> {
                onResult("Choose two security questions.", null)
                return
            }
            questions[0] == questions[1] -> {
                onResult("Choose two different questions.", null)
                return
            }
            answers.any { it.trim().length < 2 } -> {
                onResult("Answer both security questions.", null)
                return
            }
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.Default) { authStore.setRecovery(questions, answers) }
            }.onSuccess { code ->
                message("Recovery set up")
                onResult(null, code)
            }.onFailure {
                onResult(
                    it.message?.takeIf { text -> text.isNotBlank() } ?: "Could not save the recovery details.",
                    null,
                )
            }
        }
    }

    fun resetPasswordWithAnswers(
        answers: List<String>,
        newPassword: String,
        confirm: String,
        onResult: (String?) -> Unit,
    ) {
        validateNewPassword(newPassword, confirm)?.let {
            onResult(it)
            return
        }
        cooldownMessage()?.let {
            onResult(it)
            return
        }
        viewModelScope.launch {
            val valid = runCatching {
                withContext(Dispatchers.Default) {
                    authStore.resetPasswordWithAnswers(answers, newPassword)
                }
            }.getOrDefault(false)
            if (valid) {
                recoverySucceeded()
                onResult(null)
            } else {
                noteRecoveryFailure()
                onResult("One or more answers are incorrect.")
            }
        }
    }

    fun resetPasswordWithRecoveryCode(
        code: String,
        newPassword: String,
        confirm: String,
        onResult: (String?) -> Unit,
    ) {
        validateNewPassword(newPassword, confirm)?.let {
            onResult(it)
            return
        }
        if (code.isBlank()) {
            onResult("Enter your recovery code.")
            return
        }
        cooldownMessage()?.let {
            onResult(it)
            return
        }
        viewModelScope.launch {
            val valid = runCatching {
                withContext(Dispatchers.Default) {
                    authStore.resetPasswordWithRecoveryCode(code, newPassword)
                }
            }.getOrDefault(false)
            if (valid) {
                recoverySucceeded()
                onResult(null)
            } else {
                noteRecoveryFailure()
                onResult("That recovery code is not correct.")
            }
        }
    }

    /** Erases the local database and account, then shows account setup again. */
    fun eraseEverything(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.resetAll().getOrThrow()
                authStore.clearCredentials()
                settingsStore.update { it.copy(displayName = "") }
            }.onSuccess {
                _unlocked.value = false
                _newRecoveryCode.value = null
                recoveryFailures = 0
                recoveryCooldownUntil = 0L
                message("All local data erased")
                onDone()
            }.onFailure {
                message("Could not erase data: ${friendly(it)}")
            }
        }
    }

    fun unlock(password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = runCatching {
                withContext(Dispatchers.Default) { authStore.verify(password) }
            }.getOrDefault(false)
            if (valid) {
                _unlocked.value = true
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun lock() {
        _unlocked.value = false
        backgroundedAt = 0L
    }

    fun changePassword(
        current: String,
        newPassword: String,
        confirm: String,
        onResult: (String?) -> Unit,
    ) {
        when {
            newPassword.length < 4 -> {
                onResult("Use at least 4 characters.")
                return
            }
            newPassword != confirm -> {
                onResult("The new passwords do not match.")
                return
            }
        }
        viewModelScope.launch {
            val valid = runCatching {
                withContext(Dispatchers.Default) { authStore.verify(current) }
            }.getOrDefault(false)
            if (!valid) {
                onResult("Current password is incorrect.")
                return@launch
            }
            runCatching {
                withContext(Dispatchers.Default) { authStore.setPassword(newPassword) }
            }.onSuccess {
                message("Password changed")
                onResult(null)
            }.onFailure {
                onResult(it.message?.takeIf { text -> text.isNotBlank() } ?: "Could not change the password.")
            }
        }
    }

    fun onAppBackgrounded() {
        if (_unlocked.value) backgroundedAt = System.currentTimeMillis()
    }

    /** Locks the app when it has been in the background for more than a minute. */
    fun onAppForegrounded() {
        val since = backgroundedAt
        backgroundedAt = 0L
        if (since > 0L && _unlocked.value && System.currentTimeMillis() - since >= LOCK_AFTER_MS) {
            _unlocked.value = false
        }
    }

    private fun validateNewPassword(newPassword: String, confirm: String): String? = when {
        newPassword.length < 4 -> "Use at least 4 characters."
        newPassword != confirm -> "The new passwords do not match."
        else -> null
    }

    private fun cooldownMessage(): String? {
        val remaining = recoveryCooldownUntil - System.currentTimeMillis()
        return if (remaining > 0L) {
            "Too many attempts. Try again in ${(remaining + 999L) / 1000L} seconds."
        } else {
            null
        }
    }

    private fun noteRecoveryFailure() {
        recoveryFailures += 1
        if (recoveryFailures >= MAX_RECOVERY_ATTEMPTS) {
            recoveryFailures = 0
            recoveryCooldownUntil = System.currentTimeMillis() + RECOVERY_COOLDOWN_MS
        }
    }

    private fun recoverySucceeded() {
        recoveryFailures = 0
        recoveryCooldownUntil = 0L
        _unlocked.value = true
        message("Password reset. App unlocked.")
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            runCatching { settingsStore.update(transform) }
                .onFailure { message("Could not save settings.") }
        }
    }

    fun applyCurrency(preset: CurrencyPreset) = updateSettings {
        it.copy(
            currencyCode = preset.code,
            currencySymbol = preset.symbol,
            decimalPlaces = preset.decimals,
        )
    }

    fun applyCustomCurrency(code: String, symbol: String, decimals: Int) = updateSettings {
        it.copy(
            currencyCode = code.trim().uppercase().ifBlank { "TZS" },
            currencySymbol = symbol.trim().ifBlank { "TSh" },
            decimalPlaces = decimals.coerceIn(0, 2),
        )
    }

    fun setTheme(mode: String) = updateSettings { it.copy(themeMode = mode) }

    fun togglePrivacy() = updateSettings { it.copy(privacyMode = !it.privacyMode) }

    fun toggleTheme() = updateSettings {
        it.copy(themeMode = if (it.themeMode == "dark") "light" else "dark")
    }

    fun setMonthlyGoal(cents: Long) = updateSettings {
        it.copy(monthlyGoalCents = cents.coerceAtLeast(0L))
    }

    // ------------------------------------------------------------------
    // Transactions and categories
    // ------------------------------------------------------------------

    fun saveEntry(entry: Entry, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveEntry(entry).fold(
                onSuccess = {
                    message(if (entry.id == 0L) "Transaction added" else "Transaction updated")
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun deleteEntry(entry: Entry) {
        viewModelScope.launch {
            repository.deleteEntry(entry.id).fold(
                onSuccess = {
                    com.financeapp.android.util.deleteReceipt(entry.receiptPath)
                    message("Transaction deleted")
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun saveCategory(name: String, income: Boolean, editing: Category?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = if (editing == null) {
                repository.addCategory(name, income)
            } else {
                repository.renameCategory(editing.id, name, income)
            }
            result.fold(
                onSuccess = {
                    message(if (editing == null) "Category added" else "Category renamed")
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun deleteCategory(category: Category, income: Boolean) {
        viewModelScope.launch {
            repository.deleteCategory(category.id, income).fold(
                onSuccess = { message("Category deleted") },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    // ------------------------------------------------------------------
    // Budgets
    // ------------------------------------------------------------------

    fun setBudget(category: Category, month: YearMonth, amountCents: Long) {
        viewModelScope.launch {
            repository.setBudget(category.id, month, amountCents).fold(
                onSuccess = {
                    message(if (amountCents == 0L) "Budget removed" else "Budget saved")
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun copyBudgets(from: YearMonth, to: YearMonth) {
        viewModelScope.launch {
            repository.copyBudgets(from, to).fold(
                onSuccess = { count ->
                    message(if (count == 0) "No budgets found in ${from.month.name.lowercase()}" else "Copied $count budget${if (count == 1) "" else "s"}")
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    // ------------------------------------------------------------------
    // Debts
    // ------------------------------------------------------------------

    fun saveDebt(debt: Debt, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = if (debt.id == 0L) repository.addDebt(debt) else repository.updateDebt(debt)
            result.fold(
                onSuccess = {
                    message(if (debt.id == 0L) "Debt added" else "Debt updated")
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun deleteDebt(debt: Debt) {
        viewModelScope.launch {
            repository.deleteDebt(debt.id).fold(
                onSuccess = { message("Debt deleted") },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun recordDebtPayment(debt: Debt, amountCents: Long, date: LocalDate, note: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.recordDebtPayment(debt.id, amountCents, date, note).fold(
                onSuccess = { applied ->
                    message("Payment of ${applied / 100} recorded")
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    // ------------------------------------------------------------------
    // Recurring entries
    // ------------------------------------------------------------------

    fun saveRecurring(entry: RecurringEntry, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = if (entry.id == 0L) repository.addRecurring(entry) else repository.updateRecurring(entry)
            result.fold(
                onSuccess = {
                    message(if (entry.id == 0L) "Recurring entry added" else "Recurring entry updated")
                    processRecurring(silent = true)
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun toggleRecurring(entry: RecurringEntry, active: Boolean) {
        viewModelScope.launch {
            repository.toggleRecurring(entry.id, active).fold(
                onSuccess = { message(if (active) "Schedule resumed" else "Schedule paused") },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun deleteRecurring(entry: RecurringEntry, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRecurring(entry.id).fold(
                onSuccess = {
                    message("Recurring entry deleted")
                    onDone()
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun processRecurring(silent: Boolean = false) {
        viewModelScope.launch {
            repository.processRecurring().fold(
                onSuccess = { count ->
                    if (!silent && count > 0) message("Posted $count recurring entr${if (count == 1) "y" else "ies"}")
                    else if (!silent) message("Nothing due right now")
                },
                onFailure = { if (!silent) message(friendly(it)) },
            )
        }
    }

    // ------------------------------------------------------------------
    // Data tools
    // ------------------------------------------------------------------

    fun loadDemoData() {
        viewModelScope.launch {
            repository.loadDemoData().fold(
                onSuccess = { message("Demo data loaded") },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAll().fold(
                onSuccess = {
                    message("All data reset")
                    setMonth(YearMonth.now())
                },
                onFailure = { message(friendly(it)) },
            )
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repository.exportJson(settings.value).getOrThrow()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open the selected file.")
                }
                message("Backup saved")
            } catch (error: Throwable) {
                message("Backup failed: ${friendly(error)}")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read the selected file.")
                }
                repository.importJson(text).fold(
                    onSuccess = { restoredSettings ->
                        restoredSettings?.let { settingsStore.replace(it) }
                        message("Backup restored")
                    },
                    onFailure = { message("Restore failed: ${friendly(it)}") },
                )
            } catch (error: Throwable) {
                message("Restore failed: ${friendly(error)}")
            }
        }
    }

    private fun friendly(error: Throwable): String = when (error) {
        is SQLiteConstraintException -> "That name is already in use."
        is IllegalArgumentException, is IllegalStateException ->
            error.message ?: "Please check the values and try again."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong."
    }

    companion object {
        private const val LOCK_AFTER_MS = 60_000L
        private const val MAX_RECOVERY_ATTEMPTS = 5
        private const val RECOVERY_COOLDOWN_MS = 30_000L
    }
}
