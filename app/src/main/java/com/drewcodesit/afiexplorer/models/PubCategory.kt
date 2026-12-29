/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.models

import androidx.annotation.ColorRes
import com.drewcodesit.afiexplorer.R

/**
 * Defines publication categories and their associated color resources.
 *
 * Each category identifies a publication type or issuing organization
 * using recognized publication prefixes. The associated color resource
 * provides consistent visual categorization throughout the app and
 * automatically adapts to light and dark themes.
 *
 * Prefixes are used to determine the appropriate category when
 * identifying and displaying publications.
 */
enum class PubCategory(
    @ColorRes val colorRes: Int,
    vararg val prefixes: String
) {
    DAFMAN(R.color.cat_dafman, "DAFMAN", "AFMAN"),
    AFMD(R.color.cat_afmd, "AFMD"),
    DAFI(R.color.cat_dafi, "DAFI", "AFI"),
    CFETP(R.color.cat_cfetp, "CFETP"),
    AFJQS(R.color.cat_afjqs, "AFJQS"),
    MAJCOM(R.color.cat_majcom,
        "AMC", "ACC", "AFGSC", "AFRC",
        "AETC", "PACAF", "USAFE", "AFSOC", "ANG"
    ),

    SPACE(R.color.cat_space,
        "USSF", "STARCOM", "SPFI", "SPACECOM"
    ),

    BASE(R.color.cat_base),
    OTHER(R.color.cat_other);

    companion object {
        fun fromPubNumber(pubNumber: String): PubCategory {
            return entries.firstOrNull { category ->
                category.prefixes.any { pubNumber.startsWith(it) }
            } ?: OTHER
        }
    }
}