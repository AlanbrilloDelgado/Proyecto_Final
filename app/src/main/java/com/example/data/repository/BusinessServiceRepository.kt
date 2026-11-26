package com.example.data.repository

import com.example.data.local.BusinessServiceDao
import com.example.data.model.BusinessService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Catálogo de servicios y complementos de cada negocio. */
class BusinessServiceRepository(private val dao: BusinessServiceDao) {

    fun getByBusiness(businessId: Long): Flow<List<BusinessService>> = dao.getByBusiness(businessId)

    /** Agrega al final de su lista (servicios o complementos). */
    suspend fun add(service: BusinessService) = withContext(Dispatchers.IO) {
        val next = dao.maxSortOrder(service.businessId, service.isAddon) + 1
        dao.insert(service.copy(id = 0, sortOrder = next))
    }

    suspend fun update(service: BusinessService) = withContext(Dispatchers.IO) { dao.update(service) }

    /**
     * Borra el servicio del catálogo. Las citas que ya lo tenían no se modifican,
     * porque cada cita guarda su propia copia del nombre, precio y duración.
     */
    suspend fun delete(service: BusinessService) = withContext(Dispatchers.IO) { dao.delete(service) }

    /** La barbería empieza con su catálogo original si todavía no tiene servicios. */
    suspend fun ensureDefaultsFor(businessId: Long) = withContext(Dispatchers.IO) {
        if (dao.countByBusiness(businessId) == 0) {
            dao.insertAll(BusinessService.barberiaDefaults(businessId))
        }
    }
}
