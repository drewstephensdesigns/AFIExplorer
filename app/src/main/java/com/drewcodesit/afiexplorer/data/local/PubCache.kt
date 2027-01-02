/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.data.local

import android.content.Context
import com.drewcodesit.afiexplorer.models.Pubs
import com.google.common.reflect.TypeToken
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Manages locally cached publication data.
 *
 * Handles serialization and deserialization of publication
 * information using JSON.
 */
class PubCache(context : Context) {

    private val gson = Gson()
    private val file = File(context.filesDir, "publications_cache_v2.json")
    private val tempFile = File(context.filesDir, "publications_cache_v2.tmp")

    // Saves publication data to the local JSON cache.
    // The map uses publication paths as keys, with their associated publications as values.
    suspend fun save(byPath: Map<String, List<Pubs>>) = withContext(Dispatchers.IO) {
        try {
            // Write to a temp file first so a crash mid-write can't corrupt the cache
            tempFile.bufferedWriter().use { gson.toJson(byPath, it) }
            if (!tempFile.renameTo(file)) {
                file.delete()
                tempFile.renameTo(file)
            }
        } catch (e: Exception) {
            tempFile.delete()
        }
    }

    // Loads publication data from the local JSON cache.
    // Returns an empty map when no cache exists or the cached data cannot be read.
    suspend fun load(): Map<String, List<Pubs>> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyMap()
        try {
            val type = object : TypeToken<Map<String, List<Pubs>>>() {}.type
            file.bufferedReader().use { gson.fromJson(it, type) }
                ?: emptyMap()
        } catch (e: Exception) {
            emptyMap() // Corrupt or unreadable cache is treated as "no cache"
        }
    }


    // Returns the last modification timestamp of the cache file in milliseconds.
    // Returns 0 when no cache file exists.
    // Can be used to determine cache age and evaluate whether a refresh is needed.
    fun lastUpdatedMillis(): Long = if (file.exists()) file.lastModified() else 0L
}