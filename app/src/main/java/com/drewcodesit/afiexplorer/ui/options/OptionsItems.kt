/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.options

import androidx.annotation.DrawableRes

/**
 * Defines the different item types displayed in the Options screen.
 *
 * Section represents a header used to group related options.
 * Row represents an individual selectable option with a title, optional
 * subtitle, drawable icon, and click action.
 */
sealed interface OptionsItems {

    //Represents a section header used to organize related options.
    data class Section(val title: String) : OptionsItems

    // Represents a clickable row within an options section.
    data class Row(
        val title: String,
        val subtitle: String? = null,
        @DrawableRes val iconRes: Int,
        val onClick: ()  -> Unit
        ) : OptionsItems
}
