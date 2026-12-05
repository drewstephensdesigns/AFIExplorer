/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.sheet

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.view.children
import androidx.fragment.app.setFragmentResult
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.databinding.BottomSheetFilterMenuBinding
import com.drewcodesit.afiexplorer.utils.filter.FilterOption
import com.drewcodesit.afiexplorer.utils.filter.FilterCatalog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

// Pick one filter: a department or command chip, or a base from the dropdown.
// Holds no data logic. It reports the chosen filterValue (or null) to its host.
class BottomSheetFilterOptions : BottomSheetDialogFragment() {

    private var _binding: BottomSheetFilterMenuBinding? = null
    private val binding get() = _binding!!

    // filterValue of the single active choice, or null for "no filter"
    private var selectedValue: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedValue = (savedInstanceState ?: arguments)?.getString(KEY_VALUE)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetFilterMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        buildChips(binding.chipsDepartment, FilterCatalog.departments)
        buildChips(binding.chipsMajcom, FilterCatalog.commands)
        bindBaseDropdown()

        binding.btnReset.setOnClickListener { select(null) }
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnApply.setOnClickListener { applyAndDismiss() }

        render()
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            isFitToContents = true
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    // One tappable chip per option. Tapping the active chip clears the filter.
    private fun buildChips(group: ChipGroup, options: List<FilterOption>) {
        group.removeAllViews()
        options.forEach { option ->
            val chip = layoutInflater.inflate(R.layout.item_filter_chip, group, false) as Chip
            chip.text = option.displayName
            chip.tag = option.filterValue
            chip.setOnClickListener {
                select(if (selectedValue == option.filterValue) null else option.filterValue)
            }
            group.addView(chip)
        }
    }

    // Bases live in a dropdown because the list is long
    private fun bindBaseDropdown() {
        val labels = FilterCatalog.bases.map { it.displayName }
        binding.dropBase.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, labels)
        )
        binding.dropBase.setOnItemClickListener { _, _, position, _ ->
            val label = binding.dropBase.adapter.getItem(position) as String
            select(FilterCatalog.bases.firstOrNull { it.displayName == label }?.filterValue)
        }
    }

    private fun select(value: String?) {
        selectedValue = value
        render()
    }

    // Shows exactly one active choice across the chips and the dropdown (or none)
    private fun render() {
        listOf(binding.chipsDepartment, binding.chipsMajcom).forEach { group ->
            group.children.forEach { child ->
                (child as Chip).isChecked = child.tag == selectedValue
            }
        }

        // false = set the text without triggering the dropdown's own filtering
        binding.dropBase.setText(
            FilterCatalog.bases.firstOrNull { it.filterValue == selectedValue }?.displayName.orEmpty(),
            false
        )

        binding.btnReset.isEnabled = selectedValue != null
    }

    private fun applyAndDismiss() {
        setFragmentResult(REQUEST_KEY, bundleOf(KEY_VALUE to selectedValue))
        dismiss()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_VALUE, selectedValue)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "FilterBottomSheet"
        const val REQUEST_KEY = "filter_request"
        const val KEY_VALUE = "filter_value"

        // Pass the currently applied filter so the sheet reopens in that state
        fun newInstance(currentValue: String? = null) = BottomSheetFilterOptions().apply {
            arguments = bundleOf(KEY_VALUE to currentValue)
        }
    }
}