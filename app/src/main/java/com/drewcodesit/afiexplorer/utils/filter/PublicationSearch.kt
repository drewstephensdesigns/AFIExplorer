/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.filter

import com.drewcodesit.afiexplorer.models.Pubs
import kotlin.collections.filter


 // Pure filtering and sorting rules for the publication list, with no Android
 // dependencies so it can be unit tested. Applies an optional structured filter
 // (department, command or base) and a free-text query, then sorts the result.
object PublicationSearch  {

     /**
      * Returns the publications in [list] that match [filter] and [query], sorted for display.
      * A null filter or blank query skips that step. While a query is active, the parent
      * DAFI publication is sorted to the top, then newest certification date first.
      */
    fun find(list: List<Pubs>, query: String?, filter: FilterOption?): List<Pubs> {
        val cleanQuery = query?.trim().orEmpty()

        return list
            .filter { filter == null || matchesFilter(it, filter) }
            .filter { cleanQuery.isEmpty() || matchesQuery(it, cleanQuery) }
            .sortedWith(sortOrder(cleanQuery))
    }

    private fun matchesFilter(pub: Pubs, filter: FilterOption): Boolean {
        val selected = filter.filterValue.trim()
        val org = pub.pubRescindOrg

        return when {
            // Department of Defense
            selected.equals("DoD", ignoreCase = true) ->
                org?.contains("DoD", ignoreCase = true) == true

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
            else -> {
                val orgMatch = org?.contains(selected, ignoreCase = true) == true
                val levelMatch = filter.rescindLevel == null ||
                        pub.pubRescindLevel?.equals(filter.rescindLevel, ignoreCase = true) == true
                orgMatch && levelMatch
            }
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