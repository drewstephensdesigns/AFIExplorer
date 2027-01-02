/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.library

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.drewcodesit.afiexplorer.data.local.FavoriteEntity
import com.drewcodesit.afiexplorer.databinding.ItemLibraryBinding
import com.drewcodesit.afiexplorer.models.PubCategory

class LibraryAdapter(
    private val savedFavorites: MutableList<FavoriteEntity>,
    private val onSelectItemClick: (FavoriteEntity) -> Unit,
    private val onLibraryActionsClick: (FavoriteEntity) -> Unit
) : RecyclerView.Adapter<LibraryAdapter.LibraryVH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LibraryVH {
        val binding = ItemLibraryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LibraryVH(binding)
    }

    override fun onBindViewHolder(holder: LibraryVH, position: Int) {
        holder.bind(savedFavorites[position])
    }

    override fun getItemCount(): Int = savedFavorites.size

    fun sortFavorites() {
        savedFavorites.sortBy { it.pubTitle }
        notifyDataSetChanged()
    }

    fun sortFavoritesByNumber() {
        savedFavorites.sortBy { it.pubNumber }
        notifyDataSetChanged()
    }

    inner class LibraryVH(private val binding: ItemLibraryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(entity: FavoriteEntity) {
            with(binding) {
                pubNumber.text = entity.pubNumber
                pubTitle.text = entity.pubTitle
                categoryIndicator.setBackgroundColor(
                    ContextCompat.getColor(root.context, PubCategory.fromPubNumber(entity.pubNumber).colorRes)
                )

                // Handle item click
                root.setOnClickListener { onSelectItemClick(entity) }

                // Handle popup menu
                libraryOptionsContainer.setOnClickListener {
                    onLibraryActionsClick(entity)
                }
            }
        }
    }
}