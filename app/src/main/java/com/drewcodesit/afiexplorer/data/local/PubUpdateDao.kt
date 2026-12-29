/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PubUpdateDao {

    // Defines a SQL query to fetch all records from the 'pub_updates' table.
    // 'suspend' ensures this query runs asynchronously off the main thread to prevent UI freezing.
    @Query("SELECT * FROM pub_updates")
    suspend fun getAll(): List<PubUpdateEntity>

    // Defines an insert operation.
    // OnConflictStrategy.REPLACE ensures that if an entity with an existing primary key is inserted, it overwrites the old data.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(updates: List<PubUpdateEntity>)
}