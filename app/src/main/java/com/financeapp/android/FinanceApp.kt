package com.financeapp.android

import android.app.Application
import com.financeapp.android.data.AuthStore
import com.financeapp.android.data.FinanceRepository
import com.financeapp.android.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FinanceApp : Application() {

    lateinit var repository: FinanceRepository
        private set

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var authStore: AuthStore
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repository = FinanceRepository(this)
        settingsStore = SettingsStore(this)
        authStore = AuthStore(this)
        applicationScope.launch { repository.initialize() }
    }
}
