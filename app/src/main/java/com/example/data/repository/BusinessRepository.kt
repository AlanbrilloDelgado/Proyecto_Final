package com.example.data.repository

import com.example.data.local.BusinessDao
import com.example.data.model.Business
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Negocios: el Administrador los crea/edita, el Usuario los consulta y el Cliente edita el suyo. */
class BusinessRepository(
    private val businessDao: BusinessDao,
    private val authRepository: AuthRepository
) {
    val allBusinesses: Flow<List<Business>> = businessDao.getAllBusinesses()
    val activeBusinesses: Flow<List<Business>> = businessDao.getActiveBusinesses()

    suspend fun findById(id: Long): Business? = withContext(Dispatchers.IO) { businessDao.findById(id) }

    suspend fun update(business: Business) = withContext(Dispatchers.IO) { businessDao.update(business) }

    /**
     * Crea un negocio nuevo junto con la cuenta de su dueño (rol CLIENTE).
     * Si la cuenta no se puede crear (correo repetido), el negocio se deja desactivado
     * para que no aparezca a los usuarios sin alguien que atienda sus citas.
     */
    suspend fun createBusinessWithOwner(
        business: Business,
        ownerName: String,
        ownerEmail: String,
        ownerPhone: String,
        ownerPassword: String
    ): Result<Pair<Business, User>> = withContext(Dispatchers.IO) {
        // Se revisa antes de crear el negocio para no dejar negocios sin dueño
        if (authRepository.emailExists(ownerEmail)) {
            return@withContext Result.failure(IllegalStateException("Ya existe una cuenta con el correo del dueño"))
        }
        val businessId = businessDao.insert(business.copy(id = 0))
        val created = business.copy(id = businessId)
        authRepository.register(
            name = ownerName,
            email = ownerEmail,
            phone = ownerPhone,
            password = ownerPassword,
            role = UserRole.CLIENTE,
            businessId = businessId
        ).fold(
            onSuccess = { owner -> Result.success(created to owner) },
            onFailure = { err ->
                businessDao.update(created.copy(isActive = false))
                Result.failure(err)
            }
        )
    }
}
