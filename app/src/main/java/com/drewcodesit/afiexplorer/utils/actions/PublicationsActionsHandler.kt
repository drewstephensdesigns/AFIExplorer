/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.actions

/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.database.FavoriteEntity
import com.drewcodesit.afiexplorer.models.Pubs
import com.drewcodesit.afiexplorer.ui.browse.BrowseViewModel
import com.drewcodesit.afiexplorer.utils.Config.deleteFavorite
import com.drewcodesit.afiexplorer.utils.Config.downloadPublication
import com.drewcodesit.afiexplorer.utils.Config.save
import com.drewcodesit.afiexplorer.utils.Config.sharePublication
import com.drewcodesit.afiexplorer.utils.Config.showToast
import com.drewcodesit.afiexplorer.utils.objects.PDFStore
import com.drewcodesit.afiexplorer.utils.objects.isOnline
import com.drewcodesit.afiexplorer.utils.objects.lastActionLabelRes
import com.drewcodesit.afiexplorer.utils.sheet.BottomSheetUserActions
import com.drewcodesit.afiexplorer.utils.sheet.SheetAction
import com.drewcodesit.afiexplorer.utils.sheet.SheetMenu
import com.drewcodesit.afiexplorer.utils.toast.ToastType
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import kotlinx.coroutines.launch

class PublicationsActionsHandler(
    private val fragment: Fragment,
    private val viewModel: BrowseViewModel
) {

    private val pdfStore by lazy { PDFStore(fragment.requireContext().applicationContext) }

    init {
        // Construct this from onViewCreated so the view lifecycle exists
        fragment.childFragmentManager.setFragmentResultListener(
            BottomSheetUserActions.REQUEST_KEY,
            fragment.viewLifecycleOwner
        ) { _, bundle ->
            BottomSheetUserActions.parseResult(bundle)?.let { onSheetAction(it) }
        }
    }

    // Options button tapped: open the menu for this publication
    fun showActions(pubs: Pubs) {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val context = fragment.requireContext()
            val isInFavorites = viewModel.isFavorite(pubs.pubID)
            val lastAction = context.getString(lastActionLabelRes(pubs.pubLastAction))

            BottomSheetUserActions.show(
                fragmentManager = fragment.childFragmentManager,
                menu = if (isInFavorites) SheetMenu.SAVED_PUBLICATION else SheetMenu.PUBLICATION,
                title = pubs.pubNumber,
                subtitle = pubs.pubTitle,
                detail = context.getString(
                    R.string.pub_last_action_format,
                    lastAction,
                    pubs.getCertDate()
                ),
                itemId = pubs.pubID
            )
        }
    }

    // A menu choice came back from the sheet: run it
    private fun onSheetAction(result: BottomSheetUserActions.Result) {
        val pubs = viewModel.publicationById(result.itemId) ?: return
        val context = fragment.requireContext()
        val url = pubs.pubDocumentUrl.orEmpty()

        when (result.action) {
            SheetAction.SAVE -> {
                viewModel.saveFavorite(pubs.toFavorite())
                // Save an offline copy in the background (skipped for restricted docs)
                if (!isRestrictedDocument(pubs.pubDocumentUrl)) {
                    viewModel.cachePdf(pubs.pubID, pubs.pubDocumentUrl)
                }
            }

            SheetAction.COPY_URL -> save(context, url)

            SheetAction.SHARE -> sharePublication(context, url)

            SheetAction.DOWNLOAD -> downloadPublication(
                context,
                url,
                pubs.pubNumber.orEmpty(),
                pubs.pubTitle.orEmpty()
            )

            SheetAction.DELETE -> {
                deleteFavorite(context, pubs.toFavorite())
                viewModel.removeCachedPdf(pubs.pubID)
            }

            // Library-only actions never come from this menu
            else -> Unit
        }
    }

    // Row tapped: open the publication
    fun openPublication(pubs: Pubs) {
        val context = fragment.requireContext()

        if (isRestrictedDocument(pubs.pubDocumentUrl)) {
            showToast(context, context.getString(R.string.pub_restricted), ToastType.ERROR, null)
            return
        }

        // Offline: open the saved copy if there is one
        if (!isOnline(context)) {
            openOffline(context, pubs)
            return
        }

        // Online: open the live URL
        try {
            openPdfDocument(pubs.pubDocumentUrl)
            logPubClicked(context, pubs)
        } catch (_: ActivityNotFoundException) {
            openPdfWithFallback(pubs.pubDocumentUrl)
        }

        // Keep favorites' offline copies current (also backfills older favorites)
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            if (viewModel.isFavorite(pubs.pubID)) {
                viewModel.cachePdf(pubs.pubID, pubs.pubDocumentUrl)
            }
        }
    }

    private fun openOffline(context: Context, pubs: Pubs) {
        if (!pdfStore.exists(pubs.pubID)) {
            showToast(
                context,
                context.getString(R.string.pub_not_saved_offline),
                ToastType.ERROR,
                null
            )
            return
        }

        try {
            fragment.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(pdfStore.uriFor(pubs.pubID), "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
            logPubClicked(context, pubs)
        } catch (_: ActivityNotFoundException) {
            showToast(
                context,
                context.getString(R.string.pub_no_pdf_viewer),
                ToastType.ERROR,
                null
            )
        }
    }

    private fun logPubClicked(context: Context, pubs: Pubs) {
        FirebaseAnalytics.getInstance(context).logEvent("pub_clicked") {
            param("pub_number", pubs.pubNumber.orEmpty())
            param("pub_title", pubs.pubTitle.orEmpty())
        }
    }

    private fun isRestrictedDocument(url: String?): Boolean {
        return url?.let { u -> RESTRICTED_DOCS.any { it in u } } == true
    }

    private fun openPdfDocument(url: String?) {
        fragment.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(url!!.toUri(), "application/pdf")
        })
    }

    private fun openPdfWithFallback(url: String?) {
        CustomTabsIntent.Builder()
            .build()
            .launchUrl(fragment.requireContext(), url!!.toUri())
    }

    private fun Pubs.toFavorite() = FavoriteEntity(
        pubID,
        pubNumber.orEmpty(),
        pubTitle.orEmpty(),
        pubDocumentUrl.orEmpty()
    )

    companion object {
        private val RESTRICTED_DOCS = listOf(
            "generic_restricted.pdf", "restricted_access.pdf", "for_official_use_only.pdf",
            "generic_fouo.pdf", "stocked_and_issued", "generic_opr1.pdf", "generic_opr.pdf"
        )
    }
}