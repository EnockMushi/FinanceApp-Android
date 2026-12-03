package com.financeapp.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.financeapp.android.R
import com.financeapp.android.data.Entry
import com.financeapp.android.ui.components.LocalPrivacy
import com.financeapp.android.ui.screens.BudgetsScreen
import com.financeapp.android.ui.screens.CategoriesScreen
import com.financeapp.android.ui.screens.DashboardScreen
import com.financeapp.android.ui.screens.DebtsScreen
import com.financeapp.android.ui.screens.EntryEditorScreen
import com.financeapp.android.ui.screens.LedgerScreen
import com.financeapp.android.ui.screens.MoreScreen
import com.financeapp.android.ui.screens.RecurringScreen
import com.financeapp.android.ui.screens.ReportsScreen
import com.financeapp.android.ui.screens.SettingsScreen
import com.financeapp.android.ui.theme.FinanceAppTheme
import com.financeapp.android.ui.theme.Indigo
import com.financeapp.android.ui.theme.Sky
import com.financeapp.android.util.shareCsv
import kotlinx.coroutines.delay

private enum class RootTab(
    val label: String,
    val icon: ImageVector,
) {
    HOME("Home", Icons.Filled.Home),
    LEDGER("Ledger", Icons.AutoMirrored.Filled.ReceiptLong),
    BUDGETS("Budgets", Icons.Filled.AccountBalanceWallet),
    REPORTS("Reports", Icons.Filled.PieChart),
    MORE("More", Icons.Filled.MoreHoriz),
}

private sealed interface Overlay {
    data class Editor(val entry: Entry?, val income: Boolean) : Overlay
    data object Debts : Overlay
    data object Categories : Overlay
    data object Recurring : Overlay
    data object Settings : Overlay
}

@Composable
fun RootScreen(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    FinanceAppTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(LocalPrivacy provides settings.privacyMode) {
            val authReady by vm.authReady.collectAsStateWithLifecycle()
            val accountConfigured by vm.accountConfigured.collectAsStateWithLifecycle()
            val unlocked by vm.unlocked.collectAsStateWithLifecycle()
            val newRecoveryCode by vm.newRecoveryCode.collectAsStateWithLifecycle()
            val recovery by vm.recovery.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var recovering by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(unlocked, accountConfigured) {
                if (unlocked || !accountConfigured) recovering = false
            }

            // Auto-lock bookkeeping: remember when the app left the foreground and
            // let the view model decide whether the lock delay has elapsed.
            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                        Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            when {
                !authReady -> SplashScreen()

                newRecoveryCode != null -> RecoveryCodeScreen(
                    code = newRecoveryCode.orEmpty(),
                    onDone = { vm.acknowledgeRecoveryCode() },
                )

                !accountConfigured -> AccountSetupScreen(
                    initialName = settings.displayName,
                    onCreate = { name, password, confirm, questions, answers, onResult ->
                        vm.createAccount(name, password, confirm, questions, answers, onResult)
                    },
                )

                recovering -> ForgotPasswordScreen(
                    questions = recovery.questions,
                    hasRecoveryCode = recovery.hasRecoveryCode,
                    onResetWithAnswers = { answers, newPassword, confirm, onResult ->
                        vm.resetPasswordWithAnswers(answers, newPassword, confirm, onResult)
                    },
                    onResetWithCode = { code, newPassword, confirm, onResult ->
                        vm.resetPasswordWithRecoveryCode(code, newPassword, confirm, onResult)
                    },
                    onEraseEverything = { onDone -> vm.eraseEverything(onDone) },
                    onBack = { recovering = false },
                )

                !unlocked -> UnlockScreen(
                    displayName = settings.displayName,
                    onUnlock = { password, onResult -> vm.unlock(password, onResult) },
                    onForgotPassword = { recovering = true },
                )

                else -> RootContent(vm, settings)
            }
        }
    }
}

@Composable
private fun RootContent(vm: AppViewModel, settings: com.financeapp.android.data.AppSettings) {
    val data by vm.data.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var minSplashElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(900)
        minSplashElapsed = true
    }
    LaunchedEffect(vm) {
        vm.messages.collect { message -> snackbar.showSnackbar(message) }
    }
    BackHandler(enabled = overlay != null) { overlay = null }

    if (!ready || !minSplashElapsed) {
        SplashScreen()
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (overlay == null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    RootTab.entries.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, fontSize = 11.sp) },
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(if (overlay == null) padding else androidx.compose.foundation.layout.PaddingValues(0.dp))) {
            when (val current = overlay) {
                is Overlay.Editor -> EntryEditorScreen(
                    data = data,
                    settings = settings,
                    initial = current.entry,
                    defaultIncome = current.income,
                    onBack = { overlay = null },
                    onSave = { entry -> vm.saveEntry(entry) { overlay = null } },
                )

                Overlay.Debts -> DebtsScreen(
                    data = data,
                    settings = settings,
                    onBack = { overlay = null },
                    onSaveDebt = { debt, done -> vm.saveDebt(debt, done) },
                    onDeleteDebt = vm::deleteDebt,
                    onRecordPayment = { debt, cents, date, note, done ->
                        vm.recordDebtPayment(debt, cents, date, note, done)
                    },
                )

                Overlay.Categories -> CategoriesScreen(
                    data = data,
                    onBack = { overlay = null },
                    onSaveCategory = { name, income, editing, done ->
                        vm.saveCategory(name, income, editing, done)
                    },
                    onDeleteCategory = vm::deleteCategory,
                )

                Overlay.Recurring -> RecurringScreen(
                    data = data,
                    settings = settings,
                    onBack = { overlay = null },
                    onSave = { entry, done -> vm.saveRecurring(entry, done) },
                    onToggle = vm::toggleRecurring,
                    onDelete = vm::deleteRecurring,
                    onProcessNow = { vm.processRecurring() },
                )

                Overlay.Settings -> SettingsScreen(
                    vm = vm,
                    settings = settings,
                    data = data,
                    onBack = { overlay = null },
                )

                null -> when (RootTab.entries[tab]) {
                    RootTab.HOME -> DashboardScreen(
                        data = data,
                        settings = settings,
                        month = month,
                        onPreviousMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) },
                        onAddEntry = { income -> overlay = Overlay.Editor(null, income) },
                        onEditEntry = { entry -> overlay = Overlay.Editor(entry, false) },
                        onOpenLedger = { tab = RootTab.LEDGER.ordinal },
                        onOpenBudgets = { tab = RootTab.BUDGETS.ordinal },
                        onOpenReports = { tab = RootTab.REPORTS.ordinal },
                    )

                    RootTab.LEDGER -> LedgerScreen(
                        data = data,
                        settings = settings,
                        month = month,
                        onPreviousMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) },
                        onAddEntry = { overlay = Overlay.Editor(null, false) },
                        onEditEntry = { entry -> overlay = Overlay.Editor(entry, false) },
                        onDeleteEntry = vm::deleteEntry,
                    )

                    RootTab.BUDGETS -> BudgetsScreen(
                        data = data,
                        settings = settings,
                        month = month,
                        onPreviousMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) },
                        onSetBudget = { categoryId, targetMonth, cents ->
                            data.categories.firstOrNull { it.id == categoryId }?.let { category ->
                                vm.setBudget(category, targetMonth, cents)
                            }
                        },
                        onCopyBudgets = vm::copyBudgets,
                    )

                    RootTab.REPORTS -> ReportsScreen(
                        data = data,
                        settings = settings,
                        onShareCsv = { shareCsv(context, data, settings) },
                    )

                    RootTab.MORE -> MoreScreen(
                        vm = vm,
                        data = data,
                        settings = settings,
                        onOpenDebts = { overlay = Overlay.Debts },
                        onOpenRecurring = { overlay = Overlay.Recurring },
                        onOpenCategories = { overlay = Overlay.Categories },
                        onOpenSettings = { overlay = Overlay.Settings },
                        onOpenBudgets = { tab = RootTab.BUDGETS.ordinal },
                        onOpenReports = { tab = RootTab.REPORTS.ordinal },
                        onAddEntry = { income -> overlay = Overlay.Editor(null, income) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Indigo, Color(0xFF312E81), Sky))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.financeapp_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(132.dp)
                    .clip(RoundedCornerShape(32.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "FinanceApp",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Your money, offline and on your phone",
                color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "by Enock Mushi",
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = FontFamily.Cursive,
                fontSize = 22.sp,
            )
        }
    }
}
