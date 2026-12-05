/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.search

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "search_history_prefs")

class SearchHistoryPrefs(context: Context) {
    private val dataStore = context.dataStore

    companion object {
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_list")
        private const val MAX_HISTORY_SIZE = 5
    }

    // Expose history list as a clean Flow of Strings
    val recentSearchesFlow: Flow<List<String>> = dataStore.data.map { preferences ->
        val serializedList = preferences[KEY_RECENT_SEARCHES].orEmpty()
        if (serializedList.isEmpty()) emptyList() else serializedList.split("||")
    }

    suspend fun saveSearch(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return

        dataStore.edit { preferences ->
            val rawString = preferences[KEY_RECENT_SEARCHES].orEmpty()
            val currentList = if (rawString.isEmpty()) emptyList() else rawString.split("||")

            // Deduplicate: Remove if it already exists, then prepend to top
            val newList = currentList.toMutableList().apply {
                remove(cleanQuery)
                add(0, cleanQuery)
                if (size > MAX_HISTORY_SIZE) removeAt(lastIndex) // Constrain size limit
            }

            preferences[KEY_RECENT_SEARCHES] = newList.joinToString("||")
        }
    }

    suspend fun deleteSearch(query: String) {
        dataStore.edit { preferences ->
            val rawString = preferences[KEY_RECENT_SEARCHES].orEmpty()
            if (rawString.isNotEmpty()) {
                val newList = rawString.split("||").toMutableList().apply {
                    remove(query)
                }
                preferences[KEY_RECENT_SEARCHES] = newList.joinToString("||")
            }
        }
    }
}