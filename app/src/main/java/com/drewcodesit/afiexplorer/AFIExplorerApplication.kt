/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager

/**
 * Custom Application class for AFI Explorer.
 *
 * Serves as the application's entry point for initializing
 * app-wide configurations and settings before activities are created.
 */
class AFIExplorerApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        applyTheme()
    }

    // Applies the App's Theme from sharedPrefs
    private fun applyTheme() {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this)
        val modeNight = sharedPreferences.getInt(getString(R.string.pref_key_mode_night), AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(modeNight)
    }
}