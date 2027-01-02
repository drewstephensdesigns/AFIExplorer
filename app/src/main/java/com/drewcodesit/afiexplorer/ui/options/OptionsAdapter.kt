/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.options

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.drewcodesit.afiexplorer.databinding.ItemOptionBinding
import com.drewcodesit.afiexplorer.databinding.OptionSectionHeaderBinding
import com.google.android.material.card.MaterialCardView

/**
 * RecyclerView adapter responsible for displaying the Options screen.
 *
 * Supports two item types:
 * - [OptionsItems.Section]: Section headers used to organize related settings.
 * - [OptionsItems.Row]: Interactive option cards containing a title,
 *   optional subtitle, icon, and click action.
 *
 * Automatically adjusts card corner shapes based on adjacent rows
 * to create visually grouped option lists.
 */
class OptionsAdapter(
    private val items: List<OptionsItems>
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    override fun getItemCount() = items.size

    // Determines the ViewHolder type required for a given position.
    override fun getItemViewType(position: Int) = when (items[position]) {
        is OptionsItems.Section -> TYPE_SECTION
        is OptionsItems.Row -> TYPE_ROW
    }

    // Creates and initializes the appropriate ViewHolder based on item type.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_SECTION) {
            SectionViewHolder(OptionSectionHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowViewHolder(ItemOptionBinding.inflate(inflater, parent, false))
        }
    }

    // Binds the data at the specified position to its corresponding ViewHolder.
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is OptionsItems.Section -> (holder as SectionViewHolder).bind(item)
            is OptionsItems.Row -> {
                val previousIsRow = items.getOrNull(position - 1) is OptionsItems.Row
                val nextIsRow = items.getOrNull(position + 1) is OptionsItems.Row
                (holder as RowViewHolder).bind(item, previousIsRow, nextIsRow)
            }
        }
    }

    // ViewHolder responsible for displaying individual section headers.
    class SectionViewHolder(
        private val binding: OptionSectionHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: OptionsItems.Section) {
            binding.sectionTitle.text = item.title
            ViewCompat.setAccessibilityHeading(binding.sectionTitle, true)
        }
    }

    // ViewHolder responsible for displaying individual selectable option cards.
    class RowViewHolder(
        private val binding: ItemOptionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: OptionsItems.Row, previousIsRow: Boolean, nextIsRow: Boolean) {
            binding.optionTitle.text = item.title
            binding.optionSubtitle.text = item.subtitle
            binding.optionSubtitle.isVisible = !item.subtitle.isNullOrBlank()
            binding.optionIcon.setImageResource(item.iconRes)
            binding.optionCard.setOnClickListener { item.onClick() }
            applyGroupedShape(binding.optionCard, previousIsRow, nextIsRow)
        }

        // Dynamically adjusts card corner sizes to create visually grouped rows.
        private fun applyGroupedShape(
            card: MaterialCardView,
            previousIsRow: Boolean,
            nextIsRow: Boolean
        ) {
            val density = card.resources.displayMetrics.density
            val large = LARGE_CORNER_DP * density
            val small = SMALL_CORNER_DP * density

            val top = if (previousIsRow) small else large
            val bottom = if (nextIsRow) small else large

            card.shapeAppearanceModel = card.shapeAppearanceModel.toBuilder()
                .setTopLeftCornerSize(top)
                .setTopRightCornerSize(top)
                .setBottomLeftCornerSize(bottom)
                .setBottomRightCornerSize(bottom)
                .build()
        }
    }

    // Internal constants defining RecyclerView item types and card corner dimensions.
    private companion object {
        const val TYPE_SECTION = 0
        const val TYPE_ROW = 1
        const val LARGE_CORNER_DP = 20f
        const val SMALL_CORNER_DP = 4f
    }
}