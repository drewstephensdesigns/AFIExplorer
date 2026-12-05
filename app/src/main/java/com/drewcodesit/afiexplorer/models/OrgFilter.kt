/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.models

 // An organization a publication can be filtered by: a department, major command or base.
 // [PublicationSearch] matches [orgCode] against the publication's rescind org, and
 // [rescindLevel] against its rescind level.
data class OrgFilter(
    val displayName: String, // what the user sees
    val orgCode: String, // matched against rescind org
    val rescindLevel: String? = null // null = match any level
)
