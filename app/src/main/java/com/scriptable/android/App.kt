package com.scriptable.android

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val mode = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE)
            .getInt(SettingsActivity.KEY_THEME_MODE, 0)
        applyTheme(mode)
    }

    companion object {
        fun applyTheme(mode: Int) {
            val nightMode = when (mode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
