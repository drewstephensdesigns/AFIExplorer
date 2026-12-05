/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.repository

import android.util.Log
import com.drewcodesit.afiexplorer.interfaces.ApiService
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.utils.Config
import com.drewcodesit.afiexplorer.utils.objects.PublicationEndpoints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory


class PublicationRepository {

    // Singleton-like initialization of Retrofit so it's built only once
    private val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(Config.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    private val basesApiService : ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(Config.AFB_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    suspend fun fetchPublicationsByPath(): Map<String, List<Pubs>?> =
        withContext(Dispatchers.IO) {
            val hqJobs: List<Pair<String, Deferred<List<Pubs>?>>> =
                PublicationEndpoints.HQ_PATHS.map { path ->
                    val job: Deferred<List<Pubs>?> = async {
                        safeFetch(path) { apiService.getPubs(path).publications }
                    }
                    "hq:$path" to job
                }

            val baseJobs: List<Pair<String, Deferred<List<Pubs>?>>> =
                PublicationEndpoints.BASES_PATHS.map { path ->
                    val job: Deferred<List<Pubs>?> = async {
                        safeFetch(path) { basesApiService.getPubs(path).publications }
                    }
                    "base:$path" to job
                }

            val results = LinkedHashMap<String, List<Pubs>?>()
            for ((key, job) in hqJobs + baseJobs) {
                results[key] = job.await()
            }
            results
        }

    private suspend fun safeFetch(
        path: String,
        call: suspend () -> List<Pubs>
    ): List<Pubs>? {
        return try {
            call()
        } catch (e: CancellationException) {
            throw e // never swallow coroutine cancellation
        } catch (e: Exception) {
            Log.e("PublicationRepository", "Failed to fetch path: $path", e)
            null
        }
    }



    // Fetches publications from all network paths concurrently.
    // Returns a flattened, unified list of Pubs.
    suspend fun fetchAllPublications(): List<Pubs> = withContext(Dispatchers.IO) {
        try {
            val hqResults = PublicationEndpoints.HQ_PATHS.map { path ->
                async {
                    try {
                        apiService.getPubs(path).publications
                    } catch (e: Exception) {
                        Log.e("PublicationRepository", "Failed to fetch path: $path", e)
                        emptyList() // Fallback for a single failing endpoint
                    }
                }
            }
            val baseResults = PublicationEndpoints.BASES_PATHS.map{ path ->
                async {
                    try {
                        basesApiService.getPubs(path).publications
                    } catch (e: Exception) {
                        Log.e("PublicationRepository", "Failed to fetch base path: $path", e)
                        emptyList()
                    }
                }
            }
            (hqResults + baseResults).awaitAll().flatten()
        } catch (e: Exception) {
            Log.e("PublicationRepository", "Critical error fetching publications", e)
            emptyList()
        }
    }
}
