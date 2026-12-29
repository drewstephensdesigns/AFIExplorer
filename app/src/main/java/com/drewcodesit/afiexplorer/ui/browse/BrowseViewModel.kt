/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.browse

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.drewcodesit.afiexplorer.data.local.FavoriteDatabase
import com.drewcodesit.afiexplorer.data.local.FavoriteEntity
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.data.local.PubCache
import com.drewcodesit.afiexplorer.data.PublicationRepository
import com.drewcodesit.afiexplorer.search.PublicationSearch
import com.drewcodesit.afiexplorer.data.local.PDFStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ViewModel for the Browse screen, responsible for fetching publications
// from multiple endpoints and managing favorites.
class BrowseViewModel(private val app: Application) : AndroidViewModel(app) {

    // DEPENDENCIES
    private val database: FavoriteDatabase by lazy { FavoriteDatabase.getDatabase(app) }
    private val repository = PublicationRepository()
    private val cache = PubCache(app)
    private val pdfStore = PDFStore(app)
    private val connectivityManager = app.getSystemService(ConnectivityManager::class.java)

    // LIST STATE
    // Source of truth for the raw, unfiltered list
    private val allPublications = MutableLiveData<List<Pubs>>(emptyList())

    val currentQuery: LiveData<String>
        field = MutableLiveData("")

    // Structured filter code (DoD, HAF, ACC...). Null means no filter.
    val currentFilter: LiveData<String?>
        field = MutableLiveData<String?>(null)

    // The raw list combined with the search query and filter
    val browsePublications = MediatorLiveData<List<Pubs>>().apply {
        fun update() {
            value = PublicationSearch.find(
                list = allPublications.value.orEmpty(),
                filter = currentFilter.value,
                query = currentQuery.value
            )
        }
        addSource(allPublications) { update() }
        addSource(currentQuery) { update() }
        addSource(currentFilter) { update() }
    }

    // STATUS
    val isOffline: LiveData<Boolean>
        field = MutableLiveData(false)

    val lastUpdated: LiveData<Long>
        field = MutableLiveData(0L)

    // One-shot messages for the UI; call the matching reset after showing one.
    val saveResult: LiveData<String?>
        field = MutableLiveData<String?>()

    val errorEvent: LiveData<String?>
        field = MutableLiveData<String?>()

    private var isRefreshing = false

    // Re-fetches automatically once a validated connection returns
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
            viewModelScope.launch {
                if (isOffline.value == true || allPublications.value.isNullOrEmpty()) {
                    fetchPublications()
                }
            }
        }
    }

    init {
        fetchPublications()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
    }

    // SEARCH & FILTER
    fun setSearchQuery(query: String) { currentQuery.value = query }
    fun setFilter(filter: String?) { currentFilter.value = filter }

    // LOADING
    fun fetchPublications() {
        if (isRefreshing) return
        isRefreshing = true

        viewModelScope.launch {
            try {
                refreshPublications()
            } finally {
                isRefreshing = false
            }
        }
    }

    private suspend fun refreshPublications() {
        val cachedByPath = cache.load()

        // 1. Show saved data right away so the app is usable instantly and offline
        if (allPublications.value.isNullOrEmpty() && cachedByPath.isNotEmpty()) {
            publish(cachedByPath)
            lastUpdated.value = cache.lastUpdatedMillis()
        }

        // 2. Try to refresh every endpoint
        val fetched = fetchFromNetwork()

        if (fetched.values.none { it != null }) {
            // Every endpoint failed: we're offline (or the service is down)
            if (allPublications.value.isNullOrEmpty()) {
                errorEvent.value =
                    "No saved publications yet. Connect to the internet to download them."
            } else {
                isOffline.value = true
            }
            return
        }

        // 3. Merge: fresh data where a path succeeded, last good copy where it failed
        val merged = fetched.mapValues { (path, pubs) ->
            pubs ?: cachedByPath[path].orEmpty()
        }

        publish(merged)
        isOffline.value = false
        cache.save(merged)
        lastUpdated.value = cache.lastUpdatedMillis()
    }

    private suspend fun fetchFromNetwork(): Map<String, List<Pubs>?> =
        try {
            repository.fetchPublicationsByPath()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyMap()
        }

    // Flattens the per-endpoint lists into one list, newest certification first
    private fun publish(byPath: Map<String, List<Pubs>>) {
        allPublications.value = byPath.values.flatten()
            .sortedByDescending { it.certDateMillis() }
    }

    fun publicationById(pubId: Int): Pubs? =
        allPublications.value?.firstOrNull { it.pubID == pubId }

    // FAVORITES
    fun saveFavorite(favorite: FavoriteEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.favoriteDAO() ?: return@launch

            if (dao.titleExists(favorite.pubNumber) == 0) {
                dao.addData(favorite)
                saveResult.postValue("${favorite.pubNumber} saved!")
            } else {
                dao.update(favorite)
                saveResult.postValue("${favorite.pubNumber} updated!")
            }
        }
    }

    suspend fun isFavorite(pubId: Int): Boolean = withContext(Dispatchers.IO) {
        database.favoriteDAO()?.exists(pubId) == 1
    }

    fun resetSaveResult() { saveResult.value = null }
    fun resetErrorEvent() { errorEvent.value = null }

    // OFFLINE PDFS
    // Downloads (or refreshes) the offline copy of a publication's PDF
    fun cachePdf(pubID: Int, url: String?) {
        if (url.isNullOrBlank()) return
        viewModelScope.launch { pdfStore.download(pubID, url) }
    }

    fun removeCachedPdf(pubID: Int) { viewModelScope.launch(Dispatchers.IO) { pdfStore.delete(pubID) } }

    override fun onCleared() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }
}