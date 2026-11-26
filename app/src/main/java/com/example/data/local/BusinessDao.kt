package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Business
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(business: Business): Long

    @Update
    suspend fun update(business: Business)

    @Query("SELECT * FROM businesses ORDER BY name ASC")
    fun getAllBusinesses(): Flow<List<Business>>

    /** Lo que ve el Usuario: solo negocios activos. */
    @Query("SELECT * FROM businesses WHERE isActive = 1 ORDER BY name ASC")
    fun getActiveBusinesses(): Flow<List<Business>>

    @Query("SELECT * FROM businesses WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Business?

    @Query("SELECT COUNT(*) FROM businesses")
    suspend fun count(): Int
}
