/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.objects

import androidx.annotation.ColorRes
import com.drewcodesit.afiexplorer.R

// Maps a publication number to its category color.
// Order matters: the first category whose prefix matches wins.
enum class PubCategory(@ColorRes val colorRes: Int, vararg val prefixes: String) {
    DAFMAN(R.color.cat_dafman, "DAFMAN", "AFMAN"),
    AFMD(R.color.cat_afmd, "AFMD"),
    DAFI(R.color.cat_dafi, "DAFI", "AFI"),
    CFETP(R.color.cat_cfetp, "CFETP"),
    AFJQS(R.color.cat_afjqs, "AFJQS"),
    STARCOM(R.color.cat_starcom, "STARCOM"),
    DOD(R.color.cat_dod, "DOD"),
    SPFI(R.color.cat_spfi, "SPFI"),
    AFSOC(R.color.cat_afsoc, "AFSOC"),
    AFGSC(R.color.cat_afgsc, "AFGSC"),
    AFRC(R.color.cat_afrc, "AFRC"),
    AETC(R.color.cat_aetc, "AETC"),
    PACAF(R.color.cat_pacaf, "PACAF"),
    USAFE(R.color.cat_usafe, "USAFE-AFAFRICA"),
    AMC(R.color.cat_amc, "AMC"),
    ACC(R.color.cat_acc, "ACC"),
    ANG(R.color.cat_ang, "ANG"),
    OTHER(R.color.cat_other);

    companion object {
        fun fromPubNumber(pubNumber: String): PubCategory {
            val number = pubNumber.orEmpty()
            return values().firstOrNull { category ->
                category.prefixes.any { number.startsWith(it) }
            } ?: OTHER
        }
    }
}