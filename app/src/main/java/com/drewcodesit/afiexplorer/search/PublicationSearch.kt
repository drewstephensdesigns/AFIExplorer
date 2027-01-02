/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.search

import com.drewcodesit.afiexplorer.models.Pubs
import kotlin.collections.filter


// Pure filtering and sorting rules for the publication list, with no Android
// dependencies so it can be unit tested. Applies an optional structured filter
// (department, command or base) and a free-text query, then sorts the result.
object PublicationSearch {

    /**
     * Returns the publications in [list] that match [filter] and [query], sorted for display.
     * A null/blank filter or blank query skips that step. While a query is active, the parent
     * DAFI publication is sorted to the top, then newest certification date first.
     */
    fun find(list: List<Pubs>, filter: String?, query: String?): List<Pubs> {
        val cleanFilter = filter?.trim().orEmpty()
        val cleanQuery = query?.trim().orEmpty()

        return list
            .filter { cleanFilter.isEmpty() || matchesFilter(it, cleanFilter) }
            .filter { cleanQuery.isEmpty() || matchesQuery(it, cleanQuery) }
            .sortedWith(sortOrder(cleanQuery))
    }

    private fun matchesFilter(pub: Pubs, selected: String): Boolean {
        val org = pub.pubRescindOrg

        return when {
            // Department of Defense / Department of War
            // Adding DOW as much as I hate it due to the fact that
            // some publications have been renamed
            selected.equals("DoD", ignoreCase = true) ->
                org?.let {
                    it.contains("DoD", ignoreCase = true) ||
                            it.contains("Department of Defense", ignoreCase = true) ||
                            it.contains("DoW", ignoreCase = true) ||
                            it.contains("Department of War", ignoreCase = true)
                } == true

            // LeMay Center (comment used to say AFDP, code checks AFTTP: confirm which is right)
            selected.contains("LeMay", ignoreCase = true) ->
                pub.pubNumber.orEmpty().startsWith("AFTTP", ignoreCase = true) ||
                        org?.contains("LeMay", ignoreCase = true) == true

            // Headquarters Air Force: AF/A1, SAF/CN, ...
            selected.equals("HAF", ignoreCase = true) ->
                org.orEmpty().startsWith("AF/", ignoreCase = true) ||
                        org.orEmpty().startsWith("SAF/", ignoreCase = true)

            // Space Force
            selected.contains("Space Force", ignoreCase = true) ||
                    selected.equals("USSF", ignoreCase = true) ->
                pub.pubRescindLevel?.contains("Space Force", ignoreCase = true) == true ||
                        org?.startsWith("SF/", ignoreCase = true) == true ||
                        org?.startsWith("USSF", ignoreCase = true) == true

            // Everything else (e.g. 'EdwardsAFB', 'ACC')
            else -> org?.contains(selected, ignoreCase = true) == true
        }
    }

    private fun matchesQuery(pub: Pubs, query: String): Boolean =
        pub.pubTitle?.contains(query, ignoreCase = true) == true ||
                pub.pubNumber?.contains(query, ignoreCase = true) == true ||
                pub.pubRescindOrg?.contains(query, ignoreCase = true) == true

    // While searching, the parent DAFI (no underscore) floats to the top.
    // Then newest cert date first, then pub number.
    private fun sortOrder(cleanQuery: String): Comparator<Pubs> =
        compareBy<Pubs> { pub ->
            val number = pub.pubNumber.orEmpty()
            val parentFirst = cleanQuery.isNotEmpty() &&
                    number.startsWith("DAFI", ignoreCase = true) &&
                    !number.contains("_")
            if (parentFirst) 0 else 1
        }
            .thenByDescending { it.certDateMillis() }
            .thenBy { it.pubNumber }
}