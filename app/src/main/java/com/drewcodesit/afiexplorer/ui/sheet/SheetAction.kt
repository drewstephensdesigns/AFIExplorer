/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.sheet

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.drewcodesit.afiexplorer.R

/**
 * Defines all available actions that can be displayed in AFI Explorer's
 * reusable bottom sheet menus.
 *
 * Each action contains the information needed to display and handle it,
 * including its localized label, drawable icon, destructive status,
 * and optional confirmation message.
 *
 * Adding a new action here makes it available to any SheetMenu
 * that includes it.
 *
 * @property label String resource ID for the action's displayed text.
 * @property icon Drawable resource ID for the action's leading icon.
 * @property destructive Indicates whether the action performs a potentially
 * irreversible operation and should receive destructive styling.
 * @property confirmMessage Optional string resource ID for a confirmation
 * dialog displayed before executing the action.
 */
enum class SheetAction(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val destructive: Boolean = false,
    @StringRes val confirmMessage: Int? = null
) {
    SAVE(R.string.action_save, R.drawable.ic_bookmark_heart),
    COPY_URL(R.string.action_copy_url, R.drawable.ic_copy_pub),
    SHARE(R.string.action_share, R.drawable.ic_share_pub),
    DOWNLOAD(R.string.action_download, R.drawable.ic_download_pub),
    DELETE(R.string.action_delete, R.drawable.ic_delete_pub),
    SORT_TITLE(R.string.sort_title, R.drawable.ic_sort_alpha),
    SORT_NUMBER(R.string.sort_number, R.drawable.ic_filter_list),
    DELETE_ALL(
        R.string.delete_everything,
        R.drawable.ic_delete_pub,
        true,
        R.string.action_clear_database
    ),
    // Options screen: social links
    OPEN_LINKEDIN(R.string.social_linkedin, R.drawable.ic_linkedin),
    OPEN_GITHUB(R.string.social_github, R.drawable.ic_github),
    OPEN_INSTAGRAM(R.string.social_instagram, R.drawable.ic_camera),
    OPEN_REDDIT(R.string.social_reddit, R.drawable.ic_snoo),
    OPEN_CHANGE_LOG(R.string.social_change_log, R.drawable.ic_change_log),

    // Theme Options
    THEME_LIGHT(R.string.theme_light, R.drawable.theme_switch),
    THEME_DARK(R.string.theme_dark, R.drawable.outline_nightlight),
    THEME_SYSTEM(R.string.theme_system, R.drawable.follow_system),

    COPY_DEVICE_INFO(R.string.action_copy_device_info, R.drawable.ic_copy_pub)
}

// Which actions each screen shows.  Add a menu here instead of adding a sheet class.
enum class SheetMenu(val actions: List<SheetAction>){
    // Browse / Search results (previously showSave = true, showDownload = true)
    PUBLICATION(
        listOf(SheetAction.SAVE, SheetAction.COPY_URL, SheetAction.SHARE, SheetAction.DOWNLOAD)
    ),

    // Saved screen (previously showSave = false, showDelete = true)
    SAVED_PUBLICATION(
        listOf(SheetAction.COPY_URL, SheetAction.SHARE, SheetAction.DOWNLOAD, SheetAction.DELETE)
    ),

    // Saved screen toolbar
    SAVED_SORT(
        listOf(SheetAction.SORT_TITLE, SheetAction.SORT_NUMBER)
    ),

    // Library: overflow menu
    SAVED_MANAGE(
        listOf(SheetAction.DELETE_ALL)
    ),

    // Options screen: Let's connect
    SOCIAL(
        listOf(
            SheetAction.OPEN_LINKEDIN,
            SheetAction.OPEN_GITHUB,
            SheetAction.OPEN_INSTAGRAM,
            SheetAction.OPEN_REDDIT,
            SheetAction.OPEN_CHANGE_LOG
        )
    ),

    // Options screen: Theme selections
    THEME(
        listOf(
            SheetAction.THEME_LIGHT,
            SheetAction.THEME_DARK,
            SheetAction.THEME_SYSTEM
        )
    ),

    // Device INFO
    DEVICE_INFO(
        listOf(
            SheetAction.COPY_DEVICE_INFO
        )
    )
}