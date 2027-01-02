/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.library

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.content.res.AppCompatResources
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.data.local.FavoriteDatabase
import com.drewcodesit.afiexplorer.data.local.FavoriteEntity
import com.drewcodesit.afiexplorer.databinding.FragmentLibraryBinding
import com.drewcodesit.afiexplorer.util.Config
import com.drewcodesit.afiexplorer.util.Config.deleteFavorite
import com.drewcodesit.afiexplorer.util.Config.downloadPublication
import com.drewcodesit.afiexplorer.util.Config.save
import com.drewcodesit.afiexplorer.util.Config.sharePublication
import com.drewcodesit.afiexplorer.data.local.PDFStore
import com.drewcodesit.afiexplorer.data.local.isOnline
import com.drewcodesit.afiexplorer.ui.sheet.BottomSheetUserActions
import com.drewcodesit.afiexplorer.ui.sheet.SheetAction
import com.drewcodesit.afiexplorer.ui.sheet.SheetMenu
import com.drewcodesit.afiexplorer.util.ToastType
import kotlinx.coroutines.launch

class LibraryFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private var favesAdapter: LibraryAdapter? = null
    private var currentSortMode: LibrarySortMode? = null

    // This property is only valid between onCreateView and
    // onDestroyView.
    private val binding get() = _binding!!

    private val pdfStore by lazy { PDFStore(requireContext().applicationContext) }

    // Inflates the Options layout,and configures
    // the RecyclerView with the available options.
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        initUI()
        fetchFaves()

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        childFragmentManager.setFragmentResultListener(
            BottomSheetUserActions.REQUEST_KEY,
            viewLifecycleOwner
        ) {_,bundle ->
            BottomSheetUserActions.parseResult(bundle)?.let { onSheetResult(it) }
        }

        binding.btnAddToLibrary.setOnClickListener { navigateToBrowse() }
        setupListControls()

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                LibraryPrefs.sortModeFlow(requireContext()).collect { mode ->
                    currentSortMode = mode
                    updateSortChip(mode)
                    applySort(mode)
                }
            }
        }
    }

    // Controls sorting method
    private fun applySort(mode: LibrarySortMode){
        when (mode){
            LibrarySortMode.TITLE ->
                favesAdapter?.sortFavorites()

            LibrarySortMode.NUMBER ->
                favesAdapter?.sortFavoritesByNumber()
        }
        binding.rvFavorites.scrollToPosition(0)
    }

    private fun initUI() {
        binding.rvFavorites.apply {
            layoutManager = LinearLayoutManager(context)
            itemAnimator = DefaultItemAnimator()
            setHasFixedSize(true)
        }
    }

    // Loads favorites from local database
    // Initializes the adapter with item clock and action handlers
    // and toggles empty-state ui to the user
    private fun fetchFaves() {
        val dao = FavoriteDatabase.getDatabase(requireContext()).favoriteDAO()
        val favorites = dao?.getFavoriteData()?.toMutableList() ?: mutableListOf()

        when (currentSortMode) {
            LibrarySortMode.TITLE -> favorites.sortBy { it.pubTitle }
            LibrarySortMode.NUMBER -> favorites.sortBy { it.pubNumber }
            null -> Unit
        }

        favesAdapter = LibraryAdapter(
            favorites,
            onSelectItemClick = { entity -> openFavorite(entity) },
            onLibraryActionsClick = { entity -> showFavoriteActions(entity) }
        )
        binding.rvFavorites.adapter = favesAdapter

        // Sort/overflow controls only make sense when there is something to manage
        binding.libraryHeader.isVisible = favorites.isNotEmpty()

        // Show/hide empty state
        if (favorites.isEmpty()) {
            binding.emptyFavesInfoImg.visibility = View.VISIBLE
            binding.emptyFavesInfoText.visibility = View.VISIBLE
            binding.emptyFavesHintText.visibility = View.VISIBLE
            binding.btnAddToLibrary.visibility  = View.VISIBLE
            binding.emptyFavesInfoText.text =
                HtmlCompat.fromHtml(getString(R.string.no_results_found_db), HtmlCompat.FROM_HTML_MODE_LEGACY)
        } else {
            binding.emptyFavesInfoImg.visibility = View.GONE
            binding.emptyFavesInfoText.visibility = View.GONE
            binding.emptyFavesHintText.visibility = View.GONE
            binding.btnAddToLibrary.visibility = View.GONE
        }
    }

    // Opens document from the Favorites Screen
    // Online: opens the live URL (and refreshes the offline copy in the background)
    // Offline: opens the saved copy, or tells the user it isn't saved yet
    private fun openFavorite(favorite: FavoriteEntity) {
        if (!isOnline(requireContext())) {
            openOffline(favorite)
            return
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(favorite.pubDocumentUrl.toUri(), "application/pdf")
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val builder = CustomTabsIntent.Builder()
            val customTabsIntent = builder.build()
            customTabsIntent.launchUrl(requireContext(), favorite.pubDocumentUrl.toUri())
        }

        // Keep the offline copy current (also backfills favorites saved before offline support)
        viewLifecycleOwner.lifecycleScope.launch {
            pdfStore.download(favorite.id, favorite.pubDocumentUrl)
        }
    }

    // Pubs are cached after first view, allows user
    // to open pubs from the app instead of on device
    private fun openOffline(favorite: FavoriteEntity) {
        if (!pdfStore.exists(favorite.id)) {
            Config.showToast(
                requireContext(),
                getString(R.string.pub_favorite_not_downloaded),
                ToastType.ERROR,
                null
            )
            return
        }

        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(pdfStore.uriFor(favorite.id), "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (e: ActivityNotFoundException) {
            Config.showToast(
                requireContext(),
                getString(R.string.pub_no_pdf_viewer),
                ToastType.ERROR,
                null
            )
        }
    }

    // Displays an actions bottom sheet for a selected favorite publication.
    private fun showFavoriteActions(entity: FavoriteEntity) {
        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.SAVED_PUBLICATION,
            title = entity.pubNumber,
            subtitle = entity.pubTitle,
            itemId = entity.id
        )
    }

    // Configures click listeners for the publication list controls.
    // Sets up the sorting chip and library management button.
    private fun setupListControls() {
        // The chip body and its arrow both open the sort picker.
        binding.chipSort.setOnClickListener { showSortSheet() }
        binding.chipSort.setOnCloseIconClickListener { showSortSheet() }

        binding.btnLibraryMenu.setOnClickListener { showManageSheet() }
    }

    private fun updateSortChip(mode: LibrarySortMode) {
        val action = when (mode) {
            LibrarySortMode.TITLE -> SheetAction.SORT_TITLE
            LibrarySortMode.NUMBER -> SheetAction.SORT_NUMBER
        }
        binding.chipSort.text = getString(action.label)
    }

    // The active sort is greyed out so the sheet shows what's selected now.
    private fun showSortSheet() {
        val current = when (currentSortMode) {
            LibrarySortMode.NUMBER -> SheetAction.SORT_NUMBER
            else -> SheetAction.SORT_TITLE
        }

        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.SAVED_SORT,
            disabled = setOf(current)
        )
    }

    private fun showManageSheet() {
        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.SAVED_MANAGE
        )
    }

    // Cleans up the bottom sheet for items that are relevant to the library screen
    private fun onSheetResult(result: BottomSheetUserActions.Result) {
        when (result.action) {
            SheetAction.SORT_TITLE -> setSortMode(LibrarySortMode.TITLE)
            SheetAction.SORT_NUMBER -> setSortMode(LibrarySortMode.NUMBER)
            SheetAction.DELETE_ALL -> deleteAllFavorites()
            SheetAction.COPY_URL,
            SheetAction.SHARE,
            SheetAction.DOWNLOAD,
            SheetAction.DELETE -> {
                val entity = FavoriteDatabase.getDatabase(requireContext())
                    .favoriteDAO()
                    ?.getFavoriteData()
                    ?.firstOrNull { it.id == result.itemId }
                    ?: return
                handleFavoriteAction(result.action, entity)
            }

            // Not offered on the Library screen
            SheetAction.SAVE -> Unit
            else -> Unit
        }
    }

    // Allow user to control sorting
    private fun setSortMode(mode: LibrarySortMode) {
        viewLifecycleOwner.lifecycleScope.launch {
            LibraryPrefs.setSortMode(requireContext(), mode)
        }
    }

    // Cleans up the bottom sheet for items that are relevant to the library screen
    private fun handleFavoriteAction(action: SheetAction, entity: FavoriteEntity) {
        val context = requireContext()
        when (action) {
            SheetAction.COPY_URL -> save(context, entity.pubDocumentUrl)
            SheetAction.SHARE -> sharePublication(context, entity.pubDocumentUrl)
            SheetAction.DOWNLOAD -> downloadPublication(
                context,
                entity.pubDocumentUrl,
                entity.pubNumber,
                entity.pubTitle
            )
            SheetAction.DELETE -> {
                deleteFavorite(context, entity)
                pdfStore.delete(entity.id)
                fetchFaves()
            }
            else -> Unit
        }
    }

    // Nukes the database, no turning back
    private fun deleteAllFavorites() {
        FavoriteDatabase
            .getDatabase(requireContext())
            .favoriteDAO()
            ?.deleteAll()

        pdfStore.deleteAll()
        fetchFaves()

        Config.showToast(
            requireContext(),
            "All favorites deleted",
            ToastType.INFO,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error)
        )
    }

    // Allows user to navigate back to home screen
    // future item: allow user to upload their own pubs, ebooks, etc?
    private fun navigateToBrowse(){
        findNavController().navigate(R.id.action_libraryFragment_to_browseFragment)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}