/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.objects

import androidx.annotation.StringRes
import com.drewcodesit.afiexplorer.R

// Maps a publication's last-action code from the e-publishing data (e.g. "GM", "IC")
// to the string resource for its display label. Unrecognized or null codes fall back
// to the "unknown action" label.
@StringRes
fun lastActionLabelRes(code: String?): Int = when (code){
    "GM" -> R.string.guidance_memorandum
    "AC" -> R.string.ac
    "IC" -> R.string.interim_change
    "UpdateContact" -> R.string.update_contact
    "Rewrite" -> R.string.rewrite
    "Transfer" -> R.string.transfer
    "Correction" -> R.string.correction
    "CertifiedCurrent" -> R.string.certified_current
    else -> R.string.unknown_action
}