/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.browse

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.databinding.FragmentBrowseBinding
import com.drewcodesit.afiexplorer.utils.Config.showToast
import com.drewcodesit.afiexplorer.utils.actions.PublicationsActionsHandler
import com.drewcodesit.afiexplorer.utils.sheet.BottomSheetFilterOptions
import com.drewcodesit.afiexplorer.utils.filter.FilterCatalog
import com.drewcodesit.afiexplorer.utils.toast.ToastType
import com.google.android.material.snackbar.Snackbar

class BrowseFragment : Fragment() {

    private var _binding: FragmentBrowseBinding? = null
    private val binding get() = _binding!!

    private val browseViewModel: BrowseViewModel by activityViewModels()

    private lateinit var browseAdapter: BrowseAdapter
    private lateinit var actionsHandler: PublicationsActionsHandler

    // Identifies the filter/query the list was last rendered for, so a background
// refresh doesn't scroll the user back to the top.
    private var lastListKey: Pair<String?, String>? = null
    private var scrollToTopPending = false

    private var backPressedTime: Long = 0

    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            // Clear an applied filter or search first.
            if (browseViewModel.activeFilter.value != null ||
                !browseViewModel.currentQuery.value.isNullOrEmpty()
            ) {
                browseViewModel.clearActiveFilter()
                browseViewModel.setSearchQuery("")
                return
            }

            // Require a second Back press to exit.
            if (backPressedTime + 2000 > System.currentTimeMillis()) {
                isEnabled = false
                requireActivity().onBackPressedDispatcher.onBackPressed()
            } else {
                showToast(
                    requireContext(),
                    "Press back again to exit",
                    ToastType.INFO,
                    null
                )
                backPressedTime = System.currentTimeMillis()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBrowseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Needed so the return transition has a laid-out card to shrink back into.
        postponeEnterTransition()
        (view.parent as? ViewGroup)?.doOnPreDraw { startPostponedEnterTransition() }

        browseViewModel.isOffline.observe(viewLifecycleOwner) { offline ->
            if (offline) {
                Snackbar.make(
                    requireView(),
                    "Offline – showing saved publications",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }

        childFragmentManager.setFragmentResultListener(
            BottomSheetFilterOptions.REQUEST_KEY, viewLifecycleOwner
        ) { _, result ->
            val value = result.getString(BottomSheetFilterOptions.KEY_VALUE)

            val option = value?.let { v ->
                (FilterCatalog.departments + FilterCatalog.commands + FilterCatalog.bases)
                    .firstOrNull { it.filterValue == v }
            }

            browseViewModel.setActiveFilter(option)   // null clears the filter
        }

        actionsHandler = PublicationsActionsHandler(this, browseViewModel)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            onBackPressedCallback
        )

        initUI()
        initViewModel()

        binding.searchCard.setOnClickListener { openSearch() }
        binding.btnFilter.setOnClickListener { openFilterSheet() }

        browseViewModel.saveResult.observe(viewLifecycleOwner) { message ->
            message ?: return@observe
            showToast(requireContext(), message, ToastType.SUCCESS, null)
            browseViewModel.resetSaveResult()
        }

        browseViewModel.errorEvent.observe(viewLifecycleOwner) { errorMessage ->
            if (errorMessage != null) {
                showToast(requireContext(), errorMessage, ToastType.ERROR, null)
                browseViewModel.resetErrorEvent()
            }
        }
    }

    private fun initUI() {
        browseAdapter = BrowseAdapter(
            actionsHandler::openPublication,
            actionsHandler::showActions)

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(context)
            itemAnimator = DefaultItemAnimator()
            setHasFixedSize(true)
            adapter = browseAdapter
        }
    }

    private fun initViewModel() {
        binding.loading.isVisible = true
        binding.noResultsFound.isVisible = false

        browseViewModel.browsePublications.observe(viewLifecycleOwner) { items ->
            if (items.isNotEmpty()) {
                binding.loading.isVisible = false
            }

            binding.noResultsFound.isVisible = items.isNullOrEmpty() && !binding.loading.isVisible

            // Owe a scroll to the top only when the filter or query actually changed
            val key = browseViewModel.activeFilter.value?.filterValue to
                    browseViewModel.currentQuery.value.orEmpty()
            if (key != lastListKey) {
                lastListKey = key
                scrollToTopPending = true
            }

            // If a newer submitList supersedes this one, this callback is dropped,
            // but the flag survives and the newer callback pays the debt.
            browseAdapter.submitList(items) {
                if (scrollToTopPending) {
                    scrollToTopPending = false
                    _binding?.recyclerView?.scrollToPosition(0)
                }
            }
        }
    }

    private fun openSearch() {
        val navController = findNavController()

        // Ignore the tap if we're not actually sitting on the browse destination.
        if (navController.currentDestination?.id != R.id.navigation_browse) return

        val extras = FragmentNavigatorExtras(
            binding.searchCard to "publication_search_container"
        )
        navController.navigate(R.id.action_browse_to_search, null, null, extras)
    }

    private fun openFilterSheet() {
        BottomSheetFilterOptions.newInstance(
            currentValue = browseViewModel.activeFilter.value?.filterValue
        ).show(childFragmentManager, BottomSheetFilterOptions.TAG)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}