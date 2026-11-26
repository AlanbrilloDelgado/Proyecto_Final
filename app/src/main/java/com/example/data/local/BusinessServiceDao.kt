package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.BusinessService
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessServiceDao {
    /** Servicios y complementos de un negocio (primero los servicios, luego los complementos). */
    @Query("SELECT * FROM business_services WHERE businessId = :businessId ORDER BY isAddon ASC, sortOrder ASC, name ASC")
    fun getByBusiness(businessId: Long): Flow<List<BusinessService>>

    @Query("SELECT COUNT(*) FROM business_services WHERE businessId = :businessId")
    suspend fun countByBusiness(businessId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM business_services WHERE businessId = :businessId AND isAddon = :isAddon")
    suspend fun maxSortOrder(businessId: Long, isAddon: Boolean): Int

    @Insert
    suspend fun insert(service: BusinessService): Long

    @Insert
    suspend fun insertAll(services: List<BusinessService>)

    @Update
    suspend fun update(service: BusinessService)

    @Delete
    suspend fun delete(service: BusinessService)
}
