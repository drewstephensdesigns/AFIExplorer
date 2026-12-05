/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.browse

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.database.FavoriteEntity
import com.drewcodesit.afiexplorer.databinding.BrowseItemsViewBinding
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.utils.objects.PubCategory

class BrowseAdapter(
    private val onPubClick: (Pubs) -> Unit,
    private val onMoreClick: (Pubs) -> Unit,
) : ListAdapter<Pubs, BrowseAdapter.BrowseVH>(PubsDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BrowseVH {
        val binding = BrowseItemsViewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BrowseVH(binding)
    }

    override fun onBindViewHolder(holder: BrowseVH, position: Int) {
        holder.bind(getItem(position))
    }

    inner class BrowseVH(private val binding: BrowseItemsViewBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(pubs: Pubs) {
            with(binding) {
                pubNumber.text = pubs.pubNumber.orEmpty()
                pubTitle.text = pubs.pubTitle.orEmpty()
                pubCertDate.text = itemView.context.getString(R.string.certified_date_placeholder, pubs.getCertDate())

                categoryIndicator.setBackgroundColor(
                    ContextCompat.getColor(root.context, PubCategory.fromPubNumber(pubs.pubNumber!!).colorRes)
                )
                optionsContainer.setOnClickListener { onMoreClick(pubs) }
                itemView.setOnClickListener { onPubClick(pubs) }
            }
        }
    }

    class PubsDiffCallback : DiffUtil.ItemCallback<Pubs>() {
        override fun areItemsTheSame(oldItem: Pubs, newItem: Pubs): Boolean {
            return oldItem.pubID == newItem.pubID
        }
        override fun areContentsTheSame(oldItem: Pubs, newItem: Pubs): Boolean {
            return oldItem == newItem
        }
    }
}