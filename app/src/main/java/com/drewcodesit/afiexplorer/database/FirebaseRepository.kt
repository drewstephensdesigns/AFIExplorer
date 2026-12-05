/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.database

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Date

class FirebaseRepository {
    private val db = Firebase.firestore

    private val _trending = MutableStateFlow<List<String>>(emptyList())
    val trending: StateFlow<List<String>> = _trending

    private companion object {
        const val COLLECTION = "trending_terms"

        // How long each counting window lasts. Raise or lower to change how fast the list turns over.
        const val BUCKET_DAYS = 3L

        // Counts from the previous window still count, but at half weight, so the list
        // doesn't reset to empty when a new window starts.
        const val PREVIOUS_BUCKET_WEIGHT = 0.5

        // A term needs at least this weighted score to appear. Keeps one person's
        // one-off search out of the list. Set to 1.0 while testing with few users.
        const val MIN_SCORE = 1.0 // 1 for testing

        // Old bucket docs are auto-deleted by a Firestore TTL policy on "expireAt".
        const val DOC_LIFETIME_MS = 14L * 24 * 60 * 60 * 1000

        const val MAX_TRENDING = 10
        const val FETCH_LIMIT = 40L
    }

    // Number of the current counting window (UTC-based, so every device agrees).
    private fun currentBucket(): Long =
        System.currentTimeMillis() / (BUCKET_DAYS * 24 * 60 * 60 * 1000)

    private fun normalize(query: String): String =
        query
            .lowercase()
            .replace("/", " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    // Adds one to this term's count for the current window.
    fun trackSearch(query: String) {
        val term = normalize(query)

        if (term.length !in 2..100) return
        if (term == ".." || (term.startsWith("__") && term.endsWith("__"))) return

        val bucket = currentBucket()
        val now = System.currentTimeMillis()
        val docRef = db.collection(COLLECTION).document("${bucket}_$term")

        val data = mapOf(
            "term" to term,
            "bucket" to bucket,
            "count" to FieldValue.increment(1),
            "lastSearched" to now,
            "expireAt" to Timestamp(Date(now + DOC_LIFETIME_MS))
        )

        docRef.set(data, SetOptions.merge())
            .addOnSuccessListener {
                Log.d("FirebaseRepository", "Tracked '$term' in bucket $bucket")
            }
            .addOnFailureListener { e ->
                Log.e("FirebaseRepository", "Failed to track search", e)
            }
    }

    // Loads the top trending terms from the current and previous windows.
    fun loadTrending() {
        val bucket = currentBucket()
        Log.d("FirebaseRepository", "loadTrending: bucket=$bucket")

        db.collection(COLLECTION)
            .whereIn("bucket", listOf(bucket, bucket - 1))
            .orderBy("count", Query.Direction.DESCENDING)
            .limit(FETCH_LIMIT)
            .get()
            .addOnSuccessListener { result ->
                Log.d("FirebaseRepository", "loadTrending: ${result.size()} docs returned")

                val scores = HashMap<String, Double>()

                result.documents.forEach { doc ->
                    val term = doc.getString("term") ?: return@forEach
                    val count = doc.getLong("count") ?: 0L
                    val docBucket = doc.getLong("bucket") ?: return@forEach
                    val weight = if (docBucket == bucket) 1.0 else PREVIOUS_BUCKET_WEIGHT

                    scores[term] = (scores[term] ?: 0.0) + count * weight
                    Log.d("FirebaseRepository", "  '$term' bucket=$docBucket count=$count")
                }

                _trending.value = scores.entries
                    .filter { it.value >= MIN_SCORE }
                    .sortedByDescending { it.value }
                    .take(MAX_TRENDING)
                    .map { it.key }

                Log.d("FirebaseRepository", "loadTrending: showing ${_trending.value.size} terms")
            }
            .addOnFailureListener { e ->
                Log.e("FirebaseRepository", "Failed to load trending terms", e)
            }
    }
}
