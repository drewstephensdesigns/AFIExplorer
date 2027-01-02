/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.sheet

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.setFragmentResult
import com.drewcodesit.afiexplorer.databinding.BottomsheetOptionsBinding
import com.drewcodesit.afiexplorer.databinding.ItemSheetActionBinding
import com.google.android.material.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Bottom sheet dialog that displays context-sensitive actions for AFI Explorer.
 *
 * Supports multiple predefined menus, optional header information, disabled actions,
 * and confirmation dialogs for destructive operations.
 *
 * Results are returned to the calling Fragment through the Fragment Result API,
 * including the selected action and associated publication ID.
 */
class BottomSheetUserActions : BottomSheetDialogFragment() {

    private var _binding: BottomsheetOptionsBinding? = null
    private val binding get() = _binding!!

    data class Result(val action: SheetAction, val itemId: Int)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomsheetOptionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = requireArguments()
        val menu = SheetMenu.valueOf(args.getString(KEY_MENU).orEmpty())
        val disabled = args.getStringArrayList(KEY_DISABLED).orEmpty().toSet()

        bindHeader(
            title = args.getString(KEY_TITLE),
            subtitle = args.getString(KEY_SUBTITLE),
            detail = args.getString(KEY_DETAIL)
        )

        menu.actions.forEach { action ->
            addRow(action, enabled = action.name !in disabled)
        }
    }

    private fun bindHeader(title: String?, subtitle: String?, detail: String?) {
        binding.header.isVisible = title != null
        binding.sheetTitle.text = title
        binding.sheetSubtitle.text = subtitle
        binding.sheetSubtitle.isVisible = !subtitle.isNullOrBlank()
        binding.sheetDetail.text = detail
        binding.sheetDetail.isVisible = !detail.isNullOrBlank()
    }

    private fun addRow(action: SheetAction, enabled: Boolean) {
        val row = ItemSheetActionBinding.inflate(layoutInflater, binding.actionList, false)
        val button = row.root

        button.setText(action.label)
        button.setIconResource(action.icon)
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else 0.4f

        if (action.destructive) {
            button.setTextColor(resources.getColor(com.drewcodesit.afiexplorer.R.color.color_error))
            button.iconTint = ColorStateList.valueOf(resources.getColor(com.drewcodesit.afiexplorer.R.color.color_error))
        }

        button.setOnClickListener { onActionClicked(action) }
        binding.actionList.addView(button)
    }

    private fun onActionClicked(action: SheetAction) {
        val message = action.confirmMessage
        if (message == null) {
            deliver(action)
            return
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(action.label)
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(action.label) { _, _ -> deliver(action) }
            .show()
    }

    private fun deliver(action: SheetAction) {
        setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                KEY_ACTION to action.name,
                KEY_ITEM_ID to requireArguments().getInt(KEY_ITEM_ID, NO_ITEM)
            )
        )
        dismiss()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "ActionsSheet"
        const val REQUEST_KEY = "actions_sheet_request"
        const val NO_ITEM = -1

        private const val KEY_MENU = "menu"
        private const val KEY_TITLE = "title"
        private const val KEY_SUBTITLE = "subtitle"
        private const val KEY_DETAIL = "detail"
        private const val KEY_DISABLED = "disabled"
        private const val KEY_ITEM_ID = "item_id"
        private const val KEY_ACTION = "action"

        // Show with the host fragment's childFragmentManager and listen there.
        fun show(
            fragmentManager: FragmentManager,
            menu: SheetMenu,
            title: String? = null,
            subtitle: String? = null,
            detail: String? = null,
            itemId: Int = NO_ITEM,
            disabled: Set<SheetAction> = emptySet()
        ) {
            if (fragmentManager.findFragmentByTag(TAG) != null) return
            BottomSheetUserActions().apply {
                arguments = bundleOf(
                    KEY_MENU to menu.name,
                    KEY_TITLE to title,
                    KEY_SUBTITLE to subtitle,
                    KEY_DETAIL to detail,
                    KEY_ITEM_ID to itemId,
                    KEY_DISABLED to ArrayList(disabled.map { it.name })
                )
            }.show(fragmentManager, TAG)
        }

        // Turns the result bundle back into a typed value
        fun parseResult(bundle: Bundle): Result? {
            val name = bundle.getString(KEY_ACTION) ?: return null
            val action = SheetAction.entries.firstOrNull { it.name == name } ?: return null
            return Result(action, bundle.getInt(KEY_ITEM_ID, NO_ITEM))
        }
    }
}
