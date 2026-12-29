/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.drewcodesit.afiexplorer.util.Config

@Dao
interface FavoriteDAO {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun addData(favoriteEntity: FavoriteEntity)

    @Query("SELECT * FROM ${Config.TABLE_NAME}")
    fun getFavoriteData(): MutableList<FavoriteEntity>

    @Update(onConflict = OnConflictStrategy.REPLACE)
    fun update(favoriteEntity: FavoriteEntity)

    @Delete
    fun delete(favoriteEntity: FavoriteEntity)

    @Query("DELETE FROM ${Config.TABLE_NAME}")
    fun deleteAll()

    @Query("SELECT EXISTS (SELECT * FROM ${Config.TABLE_NAME} WHERE number=:number)")
    fun titleExists(number: String?): Int?

    @Query("SELECT EXISTS(SELECT 1 FROM ${Config.TABLE_NAME} WHERE id = :pubId)")
    fun exists(pubId: Int): Int
}
