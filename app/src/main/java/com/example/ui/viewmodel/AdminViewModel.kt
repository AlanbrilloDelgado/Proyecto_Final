package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.model.Business
import com.example.data.model.User
import com.example.data.repository.AuthRepository
import com.example.data.repository.BusinessRepository
import com.example.data.validation.Validators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Formulario de alta/edición de negocio.
 * Al crear (editingId == null) también se captura la cuenta del dueño (rol CLIENTE).
 */
data class BusinessFormState(
    val editingId: Long? = null,
    val name: String = "",
    val description: String = "",
    val address: String = "",
    val phone: String = "",
    val openHour: Int = 9,
    val closeHour: Int = 20,
    // Ubicación para el mapa (texto para poder escribirla; se valida al guardar)
    val latitude: String = "",
    val longitude: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val ownerPassword: String = "",
    val errors: Map<String, String> = emptyMap(),
    val generalError: String? = null,
    val isSaving: Boolean = false
) {
    val isEditing: Boolean get() = editingId != null
}

class AdminViewModel(
    application: Application,
    private val businessRepository: BusinessRepository,
    authRepository: AuthRepository
) : AndroidViewModel(application) {

    val businesses: StateFlow<List<Business>> = businessRepository.allBusinesses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val users: StateFlow<List<User>> = authRepository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _form = MutableStateFlow<BusinessFormState?>(null) // null = diálogo cerrado
    val form: StateFlow<BusinessFormState?> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    fun openCreateForm() { _form.value = BusinessFormState() }

    fun openEditForm(b: Business) {
        _form.value = BusinessFormState(
            editingId = b.id, name = b.name, description = b.description, address = b.address,
            phone = b.phone, openHour = b.openHour, closeHour = b.closeHour,
            latitude = b.latitude?.toString().orEmpty(),
            longitude = b.longitude?.toString().orEmpty()
        )
    }

    fun closeForm() { _form.value = null }

    /** Actualiza el formulario y borra el error del campo que se está editando. */
    fun updateForm(field: String, change: (BusinessFormState) -> BusinessFormState) {
        val current = _form.value ?: return
        _form.value = change(current).copy(errors = current.errors - field, generalError = null)
    }

    fun setActive(business: Business, active: Boolean) {
        viewModelScope.launch {
            businessRepository.update(business.copy(isActive = active))
            _message.value = if (active) "${business.name} está visible para los usuarios"
                             else "${business.name} se ocultó a los usuarios"
        }
    }

    fun saveForm() {
        val f = _form.value ?: return
        val errors = mutableMapOf<String, String>()
        if (f.name.trim().length < 3) errors["name"] = "Escribe el nombre del negocio"
        Validators.phoneError(f.phone)?.let { errors["phone"] = it }
        if (f.closeHour <= f.openHour) errors["hours"] = "La hora de cierre debe ser después de la de apertura"

        // Ubicación opcional: si se escribe, deben venir latitud y longitud válidas
        val lat = f.latitude.trim().replace(",", ".").toDoubleOrNull()
        val lng = f.longitude.trim().replace(",", ".").toDoubleOrNull()
        val anyLocation = f.latitude.isNotBlank() || f.longitude.isNotBlank()
        if (anyLocation && (lat == null || lat !in -90.0..90.0)) errors["latitude"] = "Latitud no válida (entre -90 y 90)"
        if (anyLocation && (lng == null || lng !in -180.0..180.0)) errors["longitude"] = "Longitud no válida (entre -180 y 180)"
        if (!f.isEditing) {
            if (f.ownerName.trim().length < 3) errors["ownerName"] = "Escribe el nombre del dueño"
            if (!Validators.isValidEmail(f.ownerEmail)) errors["ownerEmail"] = Validators.EMAIL_ERROR
            Validators.passwordError(f.ownerPassword)?.let { errors["ownerPassword"] = it }
        }
        if (errors.isNotEmpty()) {
            _form.value = f.copy(errors = errors)
            return
        }

        viewModelScope.launch {
            _form.value = f.copy(isSaving = true)
            if (f.isEditing) {
                val existing = businessRepository.findById(f.editingId!!)
                if (existing != null) {
                    businessRepository.update(
                        existing.copy(
                            name = f.name.trim(), description = f.description.trim(),
                            address = f.address.trim(), phone = f.phone,
                            openHour = f.openHour, closeHour = f.closeHour,
                            latitude = lat, longitude = lng
                        )
                    )
                }
                _form.value = null
                _message.value = "Negocio actualizado"
            } else {
                businessRepository.createBusinessWithOwner(
                    business = Business(
                        name = f.name.trim(), description = f.description.trim(),
                        address = f.address.trim(), phone = f.phone,
                        openHour = f.openHour, closeHour = f.closeHour,
                        latitude = lat, longitude = lng
                    ),
                    ownerName = f.ownerName,
                    ownerEmail = f.ownerEmail,
                    ownerPhone = f.phone,
                    ownerPassword = f.ownerPassword
                ).onSuccess { (business, owner) ->
                    _form.value = null
                    _message.value = "Negocio \"${business.name}\" creado. Acceso del dueño: ${owner.email}. " +
                        "Al entrar, el dueño debe registrar sus servicios en Ajustes."
                }.onFailure { err ->
                    _form.value = f.copy(isSaving = false, generalError = err.message)
                }
            }
        }
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = AppDatabase.getDatabase(application)
                    val auth = AuthRepository(db.userDao(), db.businessDao(), AppPreferences(application), db.businessServiceDao())
                    return AdminViewModel(application, BusinessRepository(db.businessDao(), auth), auth) as T
                }
            }
    }
}
