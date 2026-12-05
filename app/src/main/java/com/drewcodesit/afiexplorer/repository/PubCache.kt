/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.repository

import android.content.Context
import com.drewcodesit.afiexplorer.models.Pubs
import com.google.common.reflect.TypeToken
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PubCache(context : Context) {

    private val gson = Gson()
    private val file = File(context.filesDir, "publications_cache_v2.json")
    private val tempFile = File(context.filesDir, "publications_cache_v2.tmp")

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

    fun lastUpdatedMillis(): Long = if (file.exists()) file.lastModified() else 0L
}