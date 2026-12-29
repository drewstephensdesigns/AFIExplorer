/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.browse

import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.drewcodesit.afiexplorer.MainActivity
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.databinding.FragmentBrowseBinding
import com.drewcodesit.afiexplorer.models.OrgFilter
import com.drewcodesit.afiexplorer.util.Config.showToast
import com.drewcodesit.afiexplorer.ui.actions.PublicationsActionsHandler
import com.drewcodesit.afiexplorer.search.FilterCatalog
import com.drewcodesit.afiexplorer.ui.search.SearchBottomSheet
import com.drewcodesit.afiexplorer.util.ToastType
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar


private enum class FilterGroup(val title: String) {
    DEPARTMENT("Department"),
    COMMAND("Command"),
    BASE("Base")
}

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

        requireActivity().supportFragmentManager.setFragmentResultListener(
            MainActivity.BROWSE_QUERY_REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val query = bundle.getString(MainActivity.BROWSE_QUERY_RESULT).orEmpty()
            // Call whatever you use to filter the list, e.g.:
            browseViewModel.setSearchQuery(query)
        }

        browseViewModel.isOffline.observe(viewLifecycleOwner) { offline ->
            if (offline) {
                Snackbar.make(
                    requireView(),
                    "Offline – showing saved publications",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }

        actionsHandler = PublicationsActionsHandler(this, browseViewModel)

        initUI()
        setupFilterChips()
        setupBackPress()
        initViewModel()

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
            actionsHandler::showActions
        )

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

            // Owe a scroll to the top only when the filter or query actually changed,
            // so a background refresh doesn't send the user back to the top.
            val key: Pair<String?, String> =
                browseViewModel.currentFilter.value to browseViewModel.currentQuery.value.orEmpty()

            val previousKey = lastListKey
            lastListKey = key

            // previousKey == null is the first emission after the fragment is created,
            // so there is no change to react to and the scroll position is left alone.
            if (previousKey != null && key != previousKey) {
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

    // FILTER CHIPS
    private fun setupFilterChips() {
        FilterGroup.entries.forEach { group ->
            val chip = chipFor(group)

            // Tapping the chip body always opens the picker.
            chip.setOnClickListener { showFilterPicker(group) }

            // The trailing icon is an arrow when idle (opens the picker)
            // and an X when a value is chosen (clears the filter).
            chip.setOnCloseIconClickListener {
                if (isGroupActive(group)) {
                    browseViewModel.setFilter(null)
                } else {
                    showFilterPicker(group)
                }
            }
        }

        // Keeps the chips right when the filter changes from anywhere.
        browseViewModel.currentFilter.observe(viewLifecycleOwner) { filter ->
            renderFilterChips(filter)
        }
    }

    private fun renderFilterChips(filter: String?) {
        FilterGroup.entries.forEach { group ->
            val chip = chipFor(group)
            val active = filtersFor(group).firstOrNull { it.orgCode == filter }

            chip.isChecked = active != null
            chip.text = if (active != null) chipLabel(group, active) else group.title
            chip.setCloseIconResource(
                if (active != null) R.drawable.ic_close_small else R.drawable.ic_circle_down
            )
        }
    }

    private fun showFilterPicker(group: FilterGroup) {
        // The chip toggles itself when tapped, so put it back in step with the real filter.
        renderFilterChips(browseViewModel.currentFilter.value)

        val options = filtersFor(group)
        val labels = options.map { it.displayName }.toTypedArray()
        val selected = options.indexOfFirst {
            it.orgCode == browseViewModel.currentFilter.value
        }

        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.AppTheme_DialogOverlay)
        dialog.setTitle(group.title)
        dialog.setSingleChoiceItems(labels, selected) { dialog, which ->
            browseViewModel.setFilter(options[which].orgCode)
            dialog.dismiss()
        }
        dialog.setNegativeButton(android.R.string.cancel, null)
        dialog.show()
    }

    private fun isGroupActive(group: FilterGroup): Boolean {
        val current = browseViewModel.currentFilter.value ?: return false
        return filtersFor(group).any { it.orgCode == current }
    }

    private fun filtersFor(group: FilterGroup): List<OrgFilter> = when (group) {
        FilterGroup.DEPARTMENT -> FilterCatalog.departments
        FilterGroup.COMMAND -> FilterCatalog.commands
        FilterGroup.BASE -> FilterCatalog.bases
    }

    private fun chipFor(group: FilterGroup): Chip = when (group) {
        FilterGroup.DEPARTMENT -> binding.chipDepartment
        FilterGroup.COMMAND -> binding.chipCommand
        FilterGroup.BASE -> binding.chipBase
    }

    // Departments read best as their short code (DoD, HAF); the rest use their display name.
    private fun chipLabel(group: FilterGroup, filter: OrgFilter): String =
        if (group == FilterGroup.DEPARTMENT) filter.orgCode else filter.displayName

    private fun setupBackPress() {
        val callback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                browseViewModel.setFilter(null)
                browseViewModel.setSearchQuery("")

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

        requireActivity().onBackPressedDispatcher
            .addCallback(viewLifecycleOwner, callback)

        fun updateEnabled() {
            callback.isEnabled =
                browseViewModel.currentFilter.value != null ||
                        !browseViewModel.currentQuery.value.isNullOrBlank()
        }

        browseViewModel.currentFilter.observe(viewLifecycleOwner) { updateEnabled() }
        browseViewModel.currentQuery.observe(viewLifecycleOwner) { updateEnabled() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
