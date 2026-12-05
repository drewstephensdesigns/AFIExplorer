/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.search

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.database.FirebaseRepository
import com.drewcodesit.afiexplorer.databinding.FragmentSearchBinding
import com.drewcodesit.afiexplorer.databinding.ItemTrendingSearchBinding
import com.drewcodesit.afiexplorer.databinding.RecentSearchItemsViewBinding
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.ui.browse.BrowseAdapter
import com.drewcodesit.afiexplorer.ui.browse.BrowseViewModel
import com.drewcodesit.afiexplorer.utils.Config.showToast
import com.drewcodesit.afiexplorer.utils.actions.PublicationsActionsHandler
import com.drewcodesit.afiexplorer.utils.toast.ToastType
import com.google.android.material.color.MaterialColors
import com.google.android.material.transition.MaterialContainerTransform
import com.google.android.material.transition.MaterialFade
import kotlinx.coroutines.launch

class SearchFragment : Fragment(R.layout.fragment_search) {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private val browseViewModel: BrowseViewModel by activityViewModels()

    private lateinit var resultsAdapter: BrowseAdapter
    private lateinit var actionsHandler: PublicationsActionsHandler
    private lateinit var searchHistoryPrefs: SearchHistoryPrefs

    private var recentSearches: List<String> = emptyList()
    private var latestItems: List<Pubs> = emptyList()

    private val firebaseRepository = FirebaseRepository()
    private var trendingSearches: List<String> = emptyList()

    private companion object {
        const val MAX_RECENT_SEARCHES = 5
        const val MAX_TRENDING_SEARCHES = 10
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val surfaceColor = MaterialColors.getColor(
            requireContext(),
            com.google.android.material.R.attr.colorSurfaceVariant,
            Color.GRAY
        )

        fun buildTransform() = MaterialContainerTransform().apply {
            drawingViewId = R.id.nav_host_fragment_activity_main
            duration = 300L
            scrimColor = Color.TRANSPARENT
            fadeMode = MaterialContainerTransform.FADE_MODE_THROUGH
            setAllContainerColors(surfaceColor)
        }

        // Browse pill -> expanded card
        sharedElementEnterTransition = buildTransform()
        // Expanded card -> Browse pill
        sharedElementReturnTransition = buildTransform()

        // Everything that isn't the card fades in/out
        enterTransition = MaterialFade().apply { duration = 150L }
        returnTransition = MaterialFade().apply { duration = 100L }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSearchBinding.bind(view)

        searchHistoryPrefs = SearchHistoryPrefs(requireContext())
        actionsHandler = PublicationsActionsHandler(this, browseViewModel)

        initUI()
        initListeners()
        initObservers()

        // Fetch the global trending list; results arrive through the trending StateFlow.
        firebaseRepository.loadTrending()

        if (savedInstanceState == null) {
            binding.searchEditText.requestFocus()
            binding.searchEditText.post { showKeyboard() }
        }
    }

    private fun initUI() {
        resultsAdapter = BrowseAdapter(
            actionsHandler::openPublication,
            actionsHandler::showActions)

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(context)
            itemAnimator = DefaultItemAnimator()
            setHasFixedSize(true)
            adapter = resultsAdapter
        }
    }

    private fun initListeners() {
        binding.btnBack.setOnClickListener {
            hideKeyboard()
            findNavController().navigateUp()
        }

        binding.btnClear.setOnClickListener {
            binding.searchEditText.text?.clear()
            binding.searchEditText.requestFocus()
            showKeyboard()
        }

        binding.btnSend.setOnClickListener { submitSearch() }

        binding.searchEditText.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty()

            // Update the shared ViewModel to filter publications.
            browseViewModel.setSearchQuery(query)

            binding.noResultsFoundText.text =
                getString(R.string.no_results_found, query)

            binding.btnClear.isVisible = query.isNotEmpty()
            binding.btnSend.isEnabled = query.isNotBlank()

            updateVisibility()
        }

        // Save the search when the user submits from the keyboard.
        binding.searchEditText.setOnEditorActionListener { _, actionId, event ->
            val submitted =
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                        (event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                                event.action == KeyEvent.ACTION_DOWN)

            if (submitted) {
                submitSearch()
                true
            } else {
                false
            }
        }
    }

    private fun initObservers() {
        browseViewModel.browsePublications.observe(viewLifecycleOwner) { items ->
            val isSearching = !browseViewModel.currentQuery.value.isNullOrEmpty()

            // Only show results while a query is active; the empty state of
            // this screen is the recent/trending suggestions.
            latestItems = if (isSearching) items.orEmpty() else emptyList()

            resultsAdapter.submitList(latestItems) {
                if (isSearching) binding.recyclerView.scrollToPosition(0)
            }

            updateVisibility()
        }

        browseViewModel.errorEvent.observe(viewLifecycleOwner) { errorMessage ->
            if (errorMessage != null) {
                showToast(requireContext(), errorMessage, ToastType.ERROR, null)
                browseViewModel.resetErrorEvent()
            }
        }

        browseViewModel.saveResult.observe(viewLifecycleOwner) { message ->
            message ?: return@observe
            showToast(requireContext(), message, ToastType.SUCCESS, null)
            browseViewModel.resetSaveResult()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    searchHistoryPrefs.recentSearchesFlow.collect { searches ->
                        renderRecentSearches(searches)
                    }
                }
                launch {
                    firebaseRepository.trending.collect { terms ->
                        renderTrending(terms)
                    }
                }
            }
        }
    }

    private fun submitSearch() {
        val query = binding.searchEditText.text?.toString()?.trim().orEmpty()

        if (query.isNotEmpty()) {
            viewLifecycleOwner.lifecycleScope.launch {
                searchHistoryPrefs.saveSearch(query)
            }

            // Only feed the global trending list with searches that actually found something.
            if (latestItems.isNotEmpty()) {
                firebaseRepository.trackSearch(query)
            }
        }

        hideKeyboard()
        binding.searchEditText.clearFocus()
    }

    private fun updateVisibility() {
        if (_binding == null) return

        val isSearching = binding.searchEditText.text?.isNotEmpty() == true
        val hasResults = latestItems.isNotEmpty()
        val hasSuggestions = recentSearches.isNotEmpty() || trendingSearches.isNotEmpty()

        binding.recentSearchContainer.isVisible = !isSearching && hasSuggestions
        binding.recyclerView.isVisible = isSearching && hasResults

        val showEmpty = isSearching && !hasResults
        binding.noResultsFound.isVisible = showEmpty
        binding.noResultsFoundText.isVisible = showEmpty
    }

    private fun renderRecentSearches(searches: List<String>) {
        if (_binding == null) return

        recentSearches = searches

        val list = binding.recentSearchList
        list.removeAllViews()
        binding.recentSection.isVisible = searches.isNotEmpty()

        val inflater = LayoutInflater.from(requireContext())

        searches.take(MAX_RECENT_SEARCHES).forEach { query ->
            val row = RecentSearchItemsViewBinding.inflate(inflater, list, false)
            row.recentQueryText.text = query

            // Tapping a recent search runs it immediately.
            row.root.setOnClickListener {
                binding.searchEditText.setText(query)
                binding.searchEditText.setSelection(query.length)
                hideKeyboard()
                binding.searchEditText.clearFocus()
            }

            row.btnRemoveRecent.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    searchHistoryPrefs.deleteSearch(query)
                }
            }

            list.addView(row.root)
        }

        updateVisibility()
    }

    private fun renderTrending(terms: List<String>) {
        if (_binding == null) return

        trendingSearches = terms

        val list = binding.trendingList
        list.removeAllViews()
        binding.trendingSection.isVisible = terms.isNotEmpty()

        val inflater = LayoutInflater.from(requireContext())

        terms.take(MAX_TRENDING_SEARCHES).forEach { term ->
            val row = ItemTrendingSearchBinding.inflate(inflater, list, false)
            row.trendingQueryText.text = term

            // Tapping a trending term runs it and records it like a typed search.
            row.root.setOnClickListener {
                binding.searchEditText.setText(term)
                binding.searchEditText.setSelection(term.length)
                submitSearch()
            }

            list.addView(row.root)
        }

        updateVisibility()
    }

    private fun showKeyboard() {
        val imm =
            requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(binding.searchEditText, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        val imm =
            requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.searchEditText.windowToken, 0)
    }

    override fun onDestroyView() {
        // Reset the shared query so the browse list isn't left filtered,
        // but keep it across rotation.
        if (!requireActivity().isChangingConfigurations) {
            browseViewModel.setSearchQuery("")
        }
        super.onDestroyView()
        _binding = null
    }
}