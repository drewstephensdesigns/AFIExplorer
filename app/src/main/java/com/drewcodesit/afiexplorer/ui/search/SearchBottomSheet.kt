/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.search

import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.databinding.BottomSheetSearchBinding
import com.drewcodesit.afiexplorer.databinding.RecentSearchItemsViewBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import androidx.core.view.isNotEmpty
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions

/**
 * Bottom sheet that provides the publication search interface.
 *
 * Displays a search field along with recent searches stored locally
 * and trending search terms retrieved from Firestore.
 *
 * When a search is submitted, the query is:
 * - Saved to the local recent-search history.
 * - Tracked globally in Firestore for trending-term aggregation.
 * - Returned to the calling Fragment using the Fragment Result API.
 *
 * The bottom sheet automatically expands and requests keyboard focus
 * when displayed.
 */
class SearchBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var recentStore: RecentSearchStore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recentStore = RecentSearchStore(requireContext())

        setupSearchCard()
        setupRecent()
        loadTrending()

        // Prefill when reopening with an existing query.
        arguments?.getString(ARG_INITIAL_QUERY)?.let { initial ->
            binding.searchEditText.setText(initial)
            binding.searchEditText.setSelection(initial.length)
        }
    }

    // Expands the sheet fully, prevents it from entering the collapsed state,
    // adjusts the window for the keyboard, and requests focus on the search field.
    override fun onStart() {
        super.onStart()

        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }

        dialog?.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )

        binding.searchEditText.requestFocus()
    }

    // Configures search field interactions and search-related buttons.
    // Handles navigation, clearing the search field, keyboard search actions,
    // and updates to the visibility of recent and trending suggestions.
    private fun setupSearchCard() {

        binding.btnBack.setOnClickListener {
            hideKeyboard()
            dismiss()
        }

        binding.btnClear.setOnClickListener {
            binding.searchEditText.text?.clear()
        }

        //binding.btnSend.setOnClickListener {
        //    submitSearch(binding.searchEditText.text?.toString().orEmpty())
        //}


        //binding.btnAsk.isEnabled = false
        //binding.btnAsk.setOnCheckedChangeListener { _, isChecked ->
        //    binding.searchEditText.hint =
        //        if (isChecked) "Ask a question about a publication"
        //        else getString(R.string.search_hint)
        //}

        // Submit the search when the keyboard's search action is selected.
        binding.searchEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                submitSearch(binding.searchEditText.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }

        // Monitor changes to the search field.
        binding.searchEditText.doAfterTextChanged { text ->
            val hasText = !text.isNullOrBlank()

            binding.btnClear.isVisible = !text.isNullOrEmpty()
           // binding.btnSend.isEnabled = hasText

            // Hide recent/trending while the user is typing a query.
            updateSuggestionVisibility()
        }
    }

    // Updates the visibility of recent and trending search sections.
    // Suggestions are hidden while the user is typing and are only displayed
    // when their respective lists contain items.
    private fun updateSuggestionVisibility() {
        val typing = !binding.searchEditText.text.isNullOrBlank()

        binding.recentSection.isVisible = !typing && binding.recentSearchList.isNotEmpty()
        binding.trendingSection.isVisible = !typing && binding.trendingList.isNotEmpty()
    }

    // Processes and submits a search query
    // Trims whitespace, ignores empty queries, saves the search locally,
    private fun submitSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        recentStore.add(query)

        // Track globally in Firestore
        trackSearch(query)

        setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                RESULT_QUERY to query,
               // RESULT_ASK to binding.btnAsk.isChecked
            )
        )

        hideKeyboard()
        dismiss()
    }

    // Initializes the recent-search section.
    private fun setupRecent() {
        binding.clearRecentButton.setOnClickListener {
            recentStore.clear()
            renderRecent()
        }
        renderRecent()
    }

    // Tracks a search query in Firestore for global trending-term aggregation.
    private fun trackSearch(query: String) {

        val db = FirebaseFirestore.getInstance()

        // Normalize search term to avoid duplicate entries.
        val normalizedQuery = query.trim()
            .lowercase()
            .replace(Regex("\\s+"), " ")

        // Create a consistent document ID.
        val documentId = Base64.encodeToString(
            normalizedQuery.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        // Prepare the Firestore document fields.
        val data = hashMapOf(
            "term" to normalizedQuery,
            "bucket" to 0,
            "count" to FieldValue.increment(1),
            "lastSearched" to FieldValue.serverTimestamp()
        )

        // Merge the search data into the existing document.
        db.collection("trending_terms")
            .document(documentId)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                Log.d("SearchBottomSheet", "Search tracked: $normalizedQuery")
            }
            .addOnFailureListener { exception ->
                Log.e(
                    "SearchBottomSheet",
                    "Failed to track search: $normalizedQuery",
                    exception
                )
            }
    }

    // Rebuilds the recent-search list using locally stored queries
    // Each search entry includes a history icon, a clickable search action,
    // and a remove button that deletes the individual query from local history.
    private fun renderRecent() {
        val container = binding.recentSearchList
        container.removeAllViews()

        recentStore.getAll().forEach { query ->
            container.addView(
                createRow(
                    parent = container,
                    text = query,
                    iconRes = R.drawable.ic_history,
                    showRemove = true,
                    onClick = { submitSearch(query) },
                    onRemove = {
                        recentStore.remove(query)
                        renderRecent()
                    }
                )
            )
        }
        updateSuggestionVisibility()
    }

    // Retrieves trending search terms from Firestore.
    private fun loadTrending() {
        // Adjust collection and field names to match your Firebase data.
        FirebaseFirestore.getInstance()
            .collection("trending_terms")
            .whereGreaterThanOrEqualTo("count", 5)
            .orderBy("count", Query.Direction.DESCENDING)
            .limit(8)
            .get()
            .addOnSuccessListener { snapshot ->
                if (_binding == null) return@addOnSuccessListener
                val terms = snapshot.documents.mapNotNull { it.getString("term") }
                renderTrending(terms)
            }
        // On failure the section just stays hidden.
    }

    // Displays the retrieved trending search terms.
    private fun renderTrending(terms: List<String>) {
        val container = binding.trendingList
        container.removeAllViews()

        terms.forEach { term ->
            container.addView(
                createRow(
                    parent = container,
                    text = term,
                    iconRes = R.drawable.ic_timeline,
                    showRemove = false,
                    onClick = { submitSearch(term) },
                    onRemove = null
                )
            )
        }

        updateSuggestionVisibility()
    }

    // Creates a reusable search suggestion row.
    private fun createRow(
        parent: LinearLayout,
        text: String,
        @DrawableRes iconRes: Int,
        showRemove: Boolean,
        onClick: () -> Unit,
        onRemove: (() -> Unit)?
    ): View {
        val row = RecentSearchItemsViewBinding.inflate(layoutInflater, parent, false)

        row.icon.setImageResource(iconRes)
        row.label.text = text
        row.root.setOnClickListener { onClick() }

        row.removeButton.isVisible = showRemove
        if (showRemove && onRemove != null) {
            row.removeButton.setOnClickListener { onRemove() }
        }

        return row.root
    }

    // Hides the software keyboard associated with the search field.
    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(binding.searchEditText.windowToken, 0)
    }

    // Releases the Fragment's view binding when its view is destroyed.
    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    // Constants and factory methods for creating SearchBottomSheet instances.
    companion object {
        const val TAG = "SearchBottomSheet"
        const val REQUEST_KEY = "search_sheet_request"
        const val RESULT_QUERY = "query"
        const val RESULT_ASK = "ask"
        private const val ARG_INITIAL_QUERY = "initial_query"

        // Creates a new SearchBottomSheet instance.
        fun newInstance(initialQuery: String? = null) = SearchBottomSheet().apply {
            arguments = bundleOf(ARG_INITIAL_QUERY to initialQuery)
        }
    }
}