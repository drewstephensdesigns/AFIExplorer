/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pub_updates")
data class PubUpdateEntity(

    // Designates pubId as the unique primary key for the table.
    // This enforces uniqueness and is used by OnConflictStrategy.REPLACE to match and update rows.
    @PrimaryKey val pubID: Int,

    // Stores the latest certification date as a Unix timestamp millisecond value.
    val lastKnownCertDate: Long
)