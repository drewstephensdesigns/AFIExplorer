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
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.drewcodesit.afiexplorer.database.FavoriteDatabase
import com.drewcodesit.afiexplorer.database.FavoriteEntity
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.repository.PubCache
import com.drewcodesit.afiexplorer.repository.PublicationRepository
import com.drewcodesit.afiexplorer.utils.filter.FilterOption
import com.drewcodesit.afiexplorer.utils.filter.PublicationSearch
import com.drewcodesit.afiexplorer.ui.search.SearchHistoryPrefs
import com.drewcodesit.afiexplorer.utils.objects.PDFStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ViewModel for the Browse screen, responsible for fetching publications
// from multiple endpoints and managing favorites.
class BrowseViewModel(private val app: Application) : AndroidViewModel(app) {

    // Network & DB Dependencies isolated
    private val database: FavoriteDatabase by lazy { FavoriteDatabase.getDatabase(app) }

    private val repository = PublicationRepository()

    private val historyPrefs = SearchHistoryPrefs(app)
    val recentSearches: LiveData<List<String>> = historyPrefs.recentSearchesFlow.asLiveData()

    // Source of truth for raw data
    private val _allPublications = MutableLiveData<List<Pubs>>(emptyList())

    // Search query backing field
    private val _activeFilter = MutableLiveData<FilterOption?>(null)
    val activeFilter: LiveData<FilterOption?> get() = _activeFilter

    private val _searchQuery = MutableLiveData("")
    val currentQuery: LiveData<String> get() = _searchQuery

    // Combines the raw list with the search query and structured filter.
    val browsePublications = MediatorLiveData<List<Pubs>>().apply {
        fun update() {
            value = PublicationSearch.find(
                list = _allPublications.value.orEmpty(),
                query = _searchQuery.value,
                filter = _activeFilter.value
            )
        }
        addSource(_allPublications) { update() }
        addSource(_searchQuery) { update() }
        addSource(_activeFilter) { update() }
    }

    private val _saveResult = MutableLiveData<String?>()
    val saveResult: LiveData<String?> = _saveResult

    private val _errorEvent = MutableLiveData<String?>()
    val errorEvent: LiveData<String?> = _errorEvent

    private val cache = PubCache(app)

    private val _isOffline = MutableLiveData(false)
    val isOffline: LiveData<Boolean> = _isOffline

    private val _lastUpdated = MutableLiveData(0L)
    val lastUpdated: LiveData<Long> = _lastUpdated

    private var isRefreshing = false

    private val connectivityManager =
        app.getSystemService(ConnectivityManager::class.java)

    private val pdfStore = PDFStore(app)

    // Re-fetches automatically once a validated connection returns
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
            viewModelScope.launch(Dispatchers.Main) {
                if (_isOffline.value == true || _allPublications.value.isNullOrEmpty()) {
                    fetchPublications()
                }
            }
        }
    }

    init {
        fetchPublications()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
    }

    fun clearActiveFilter() {
        _activeFilter.value = null
    }

    fun setActiveFilter(filter: FilterOption?){
        _activeFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Save search history
    fun saveRecentSearch(query: String){
        viewModelScope.launch {
            historyPrefs.saveSearch(query)
        }
    }

    // Delete search history
    fun deleteRecentSearch(query: String){
        viewModelScope.launch {
            historyPrefs.deleteSearch(query)
        }
    }

    fun fetchPublications() {
        if (isRefreshing) return
        isRefreshing = true

        viewModelScope.launch {
            try {
                val cachedByPath = cache.load()

                // 1. Show saved data right away so the app is usable instantly and offline
                if (_allPublications.value.isNullOrEmpty() && cachedByPath.isNotEmpty()) {
                    _allPublications.value = cachedByPath.values.flatten()
                        .sortedByDescending { it.certDateMillis() }
                    _lastUpdated.value = cache.lastUpdatedMillis()
                }

                // 2. Try to refresh every endpoint
                val fetched: Map<String, List<Pubs>?> = try {
                    repository.fetchPublicationsByPath()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyMap()
                }

                val succeeded = fetched.values.count { it != null }

                if (succeeded == 0) {
                    // Every endpoint failed: we're offline (or the service is down)
                    if (_allPublications.value.isNullOrEmpty()) {
                        _errorEvent.value =
                            "No saved publications yet. Connect to the internet to download them."
                    } else {
                        _isOffline.value = true
                    }
                    return@launch
                }

                // 3. Merge: fresh data where a path succeeded, last good copy where it failed
                val merged: Map<String, List<Pubs>> = fetched.mapValues { (key, pubs) ->
                    pubs ?: cachedByPath[key].orEmpty()
                }

                _allPublications.value = merged.values.flatten()
                    .sortedByDescending { it.certDateMillis() }
                _isOffline.value = false
                cache.save(merged)
                _lastUpdated.value = cache.lastUpdatedMillis()
            } finally {
                isRefreshing = false
            }
        }
    }

    fun saveFavorite(favorite: FavoriteEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.favoriteDAO() ?: return@launch
            val exists = dao.titleExists(favorite.pubNumber)

            if (exists == 0) {
                dao.addData(favorite)
                _saveResult.postValue("${favorite.pubNumber} saved!")
            } else {
                dao.update(favorite)
                _saveResult.postValue("${favorite.pubNumber} updated!")
            }
        }
    }

    // Fixed: Now wraps database execution in a non-blocking coroutine safety net if called safely,
    // or optimized via LiveData/Flow if observed from UI.
    suspend fun isFavorite(pubId: Int): Boolean = withContext(Dispatchers.IO) {
        return@withContext database.favoriteDAO()?.exists(pubId) == 1
    }

    fun resetSaveResult() { _saveResult.value = null }
    fun resetErrorEvent() { _errorEvent.value = null }

    override fun onCleared() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
        super.onCleared()
    }

    // Downloads (or refreshes) the offline copy of a publication's PDF
    fun cachePdf(pubID: Int, url: String?) {
        if (url.isNullOrBlank()) return
        viewModelScope.launch { pdfStore.download(pubID, url) }
    }

    fun removeCachedPdf(pubID: Int) {
        viewModelScope.launch(Dispatchers.IO) { pdfStore.delete(pubID) }
    }

    fun publicationById(pubId: Int): Pubs? =
        _allPublications.value?.firstOrNull { it.pubID == pubId }
}