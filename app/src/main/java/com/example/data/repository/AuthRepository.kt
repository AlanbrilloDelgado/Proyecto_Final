package com.example.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.AppPreferences
import com.example.data.local.BusinessDao
import com.example.data.local.BusinessServiceDao
import com.example.data.local.UserDao
import com.example.data.model.Business
import com.example.data.model.BusinessService
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Cuentas y sesión.
 * - Registro de cuentas nuevas (desde la pantalla de registro siempre son de rol USUARIO).
 * - Inicio de sesión con correo y contraseña.
 * - La sesión se recuerda en AppPreferences para no pedir login cada vez que se abre la app.
 */
class AuthRepository(
    private val userDao: UserDao,
    private val businessDao: BusinessDao,
    private val preferences: AppPreferences,
    private val serviceDao: BusinessServiceDao
) {
    val allUsers: Flow<List<User>> = userDao.getAllUsers()

    suspend fun register(
        name: String,
        email: String,
        phone: String,
        password: String,
        role: UserRole = UserRole.USUARIO,
        businessId: Long? = null
    ): Result<User> = withContext(Dispatchers.IO) {
        val normalizedEmail = email.trim().lowercase()
        if (userDao.findByEmail(normalizedEmail) != null) {
            return@withContext Result.failure(IllegalStateException("Ya existe una cuenta con ese correo"))
        }
        val salt = PasswordHasher.newSalt()
        val user = User(
            name = name.trim(),
            email = normalizedEmail,
            phone = phone,
            passwordHash = PasswordHasher.hash(password, salt),
            passwordSalt = salt,
            role = role,
            businessId = businessId
        )
        try {
            val id = userDao.insert(user)
            Result.success(user.copy(id = id))
        } catch (e: SQLiteConstraintException) {
            Result.failure(IllegalStateException("Ya existe una cuenta con ese correo"))
        }
    }

    suspend fun login(email: String, password: String): Result<User> = withContext(Dispatchers.IO) {
        val user = userDao.findByEmail(email.trim().lowercase())
        if (user == null || !PasswordHasher.verify(password, user.passwordSalt, user.passwordHash)) {
            // Mismo mensaje en ambos casos para no revelar qué correos existen
            Result.failure(IllegalArgumentException("Correo o contraseña incorrectos"))
        } else {
            preferences.loggedUserId = user.id
            Result.success(user)
        }
    }

    suspend fun emailExists(email: String): Boolean = withContext(Dispatchers.IO) {
        userDao.findByEmail(email.trim().lowercase()) != null
    }

    fun saveSession(userId: Long) {
        preferences.loggedUserId = userId
    }

    fun logout() {
        preferences.loggedUserId = null
    }

    /** Usuario con sesión guardada (o null si no hay sesión o la cuenta ya no existe). */
    suspend fun restoreSession(): User? = withContext(Dispatchers.IO) {
        val id = preferences.loggedUserId ?: return@withContext null
        userDao.findById(id).also { if (it == null) preferences.loggedUserId = null }
    }

    suspend fun findBusiness(id: Long?): Business? = withContext(Dispatchers.IO) {
        id?.let { businessDao.findById(it) }
    }

    /**
     * Datos iniciales (solo se crean si no existen):
     * - La barbería como negocio #1 (conserva el nombre/teléfono que se hubiera configurado antes).
     * - Cuenta de Administrador, cuenta de Cliente de la barbería y un Usuario de prueba.
     */
    suspend fun ensureSeedData() = withContext(Dispatchers.IO) {
        if (businessDao.findById(Business.DEFAULT_BUSINESS_ID) == null) {
            businessDao.insert(
                Business(
                    id = Business.DEFAULT_BUSINESS_ID,
                    name = preferences.legacyBusinessName,
                    description = "Cortes, barba, tinte, faciales y tatuaje express",
                    address = Business.DEFAULT_ADDRESS,
                    phone = preferences.legacyBusinessPhone,
                    openHour = 9,
                    closeHour = 20,
                    latitude = Business.DEFAULT_LATITUDE,
                    longitude = Business.DEFAULT_LONGITUDE
                )
            )
        }
        // Servicios de la barbería (antes estaban fijos en el código para todos los negocios)
        if (serviceDao.countByBusiness(Business.DEFAULT_BUSINESS_ID) == 0) {
            serviceDao.insertAll(BusinessService.barberiaDefaults(Business.DEFAULT_BUSINESS_ID))
        }
        if (userDao.countByRole(UserRole.ADMINISTRADOR) == 0) {
            register("Administrador", SEED_ADMIN_EMAIL, "5500000000", SEED_ADMIN_PASSWORD, UserRole.ADMINISTRADOR)
        }
        if (userDao.findOwnerOfBusiness(Business.DEFAULT_BUSINESS_ID) == null) {
            register(
                "Encargado Barbería", SEED_CLIENTE_EMAIL, preferences.legacyBusinessPhone,
                SEED_CLIENTE_PASSWORD, UserRole.CLIENTE, Business.DEFAULT_BUSINESS_ID
            )
        }
        if (userDao.findByEmail(SEED_USUARIO_EMAIL) == null) {
            register("Usuario de Prueba", SEED_USUARIO_EMAIL, "5511112222", SEED_USUARIO_PASSWORD, UserRole.USUARIO)
        }
    }

    companion object {
        // Cuentas de demostración (cámbialas antes de publicar la app)
        const val SEED_ADMIN_EMAIL = "admin@citafacil.com"
        const val SEED_ADMIN_PASSWORD = "Admin123"
        const val SEED_CLIENTE_EMAIL = "barberia@citafacil.com"
        const val SEED_CLIENTE_PASSWORD = "Barberia123"
        const val SEED_USUARIO_EMAIL = "usuario@citafacil.com"
        const val SEED_USUARIO_PASSWORD = "Usuario123"
    }
}
