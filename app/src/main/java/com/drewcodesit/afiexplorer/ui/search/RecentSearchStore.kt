/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.search

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import androidx.core.content.edit

class RecentSearchStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAll(): List<String> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { array.getString(it) }
        } catch (e: JSONException) {
            emptyList()
        }
    }

    fun add(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        val updated = getAll()
            .filterNot { it.equals(trimmed, ignoreCase = true) }
            .toMutableList()
            .apply { add(0, trimmed) }
            .take(MAX_RECENTS)

        save(updated)
    }

    fun remove(query: String) {
        save(getAll().filterNot { it.equals(query, ignoreCase = true) })
    }

    fun clear() {
        prefs.edit { remove(KEY_RECENTS) }
    }

    private fun save(items: List<String>) {
        prefs.edit { putString(KEY_RECENTS, JSONArray(items).toString()) }
    }

    private companion object {
        const val PREFS_NAME = "search_prefs"
        const val KEY_RECENTS = "recent_searches"
        const val MAX_RECENTS = 8
    }
}