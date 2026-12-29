/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.options

import androidx.annotation.DrawableRes

sealed interface OptionsItems {
    data class Section(val title: String) : OptionsItems

    data class Row(
        val title: String,
        val subtitle: String? = null,
        @DrawableRes val iconRes: Int,
        val onClick: ()  -> Unit
        ) : OptionsItems
}
