package com.rafyvitto.rsmaterialplus

import android.app.Application
import com.rafyvitto.rsmaterialplus.data.SettingsRepository

class RSApplication : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(applicationContext) }
}
