package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.model.Business
import com.example.data.model.BusinessService
import com.example.data.repository.BusinessServiceRepository
import com.example.data.model.ScheduleRules
import com.example.data.repository.AuthRepository
import com.example.data.repository.BusinessRepository
import com.example.data.validation.Validators
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import com.example.data.model.AddonOption
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.ServiceOption
import com.example.data.model.combineDateAndTime
import com.example.data.remote.CloudSyncService
import com.example.data.remote.NotificationResult
import com.example.data.remote.SyncState
import com.example.data.remote.WebNotificationService
import com.example.data.repository.AppointmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

data class AppointmentStats(
    val todayCount: Int = 0,
    val pendingCount: Int = 0,
    val estimatedIncome: Double = 0.0,
    val completedCount: Int = 0
)

data class AppointmentFormState(
    val editingId: Long? = null,
    val clientName: String = "",
    val clientPhone: String = "",
    val clientEmail: String = "",
    // Servicio elegido (null si el negocio todavía no tiene servicios registrados)
    val selectedService: ServiceOption? = null,
    // Complementos que ofrece ESTE negocio (antes era la lista fija de la barbería)
    val availableAddons: List<AddonOption> = emptyList(),
    val selectedAddonIds: Set<String> = emptySet(),
    val dateMillis: Long = System.currentTimeMillis(),
    val hour: Int = 10,
    val minute: Int = 0,
    val notes: String = "",
    val nameError: String? = null,
    val phoneError: String? = null,
    val emailError: String? = null,
    val scheduleError: String? = null,
    // Fecha/hora original al editar: permite guardar cambios de una cita ya pasada sin moverla
    val originalStartMillis: Long? = null,
    val isSaving: Boolean = false
) {
    val totalAddonsPrice: Double
        get() = availableAddons
            .filter { selectedAddonIds.contains(it.id) }
            .sumOf { it.price }

    val totalDurationMinutes: Int
        get() = (selectedService?.durationMinutes ?: 0) + availableAddons
            .filter { selectedAddonIds.contains(it.id) }
            .sumOf { it.extraMinutes }

    val totalPrice: Double
        get() = (selectedService?.basePrice ?: 0.0) + totalAddonsPrice
}

/**
 * ViewModel del rol CLIENTE (el negocio): administra las citas de SU negocio.
 * Todas las listas, estadísticas y validaciones se limitan al negocio activo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentViewModel(
    application: Application,
    private val repository: AppointmentRepository,
    private val notificationService: WebNotificationService,
    private val businessRepository: BusinessRepository,
    private val serviceRepository: BusinessServiceRepository
) : AndroidViewModel(application) {

    // --- Negocio activo (el del Cliente que inició sesión) ---
    private val _activeBusiness = MutableStateFlow<Business?>(null)
    val activeBusiness: StateFlow<Business?> = _activeBusiness.asStateFlow()

    private val _businessName = MutableStateFlow("")
    val businessName: StateFlow<String> = _businessName.asStateFlow()

    private val _businessPhone = MutableStateFlow("")
    val businessPhone: StateFlow<String> = _businessPhone.asStateFlow()

    /** Se llama al iniciar sesión como Cliente (y con null al cerrar sesión). */
    fun setActiveBusiness(business: Business?) {
        _activeBusiness.value = business
        _businessName.value = business?.name.orEmpty()
        _businessPhone.value = business?.phone.orEmpty()
        _selectedAppointmentId.value = null
        _searchQuery.value = ""
        _statusFilter.value = null
    }

    // El nombre y teléfono ahora se guardan en la tabla `businesses` (antes en SharedPreferences),
    // así los Usuarios ven el mismo nombre que configura el Cliente.
    fun updateBusinessName(name: String) {
        _businessName.value = name
        persistBusiness { it.copy(name = name.trim().ifBlank { it.name }) }
    }

    fun updateBusinessPhone(phone: String) {
        val digits = Validators.cleanPhone(phone)
        _businessPhone.value = digits
        persistBusiness { it.copy(phone = digits) }
    }

    private fun persistBusiness(change: (Business) -> Business) {
        val current = _activeBusiness.value ?: return
        val updated = change(current)
        _activeBusiness.value = updated
        viewModelScope.launch { businessRepository.update(updated) }
    }

    /** Nombre a usar en mensajes: si el campo está vacío se usa el nombre guardado del negocio. */
    private fun currentBusinessName(): String =
        _businessName.value.trim()
            .ifBlank { _activeBusiness.value?.name.orEmpty() }
            .ifBlank { "CitaFácil" } // antes caía siempre en el nombre de la barbería

    // --- Servicios y complementos del negocio activo ---

    /** Catálogo completo del negocio (para la pantalla "Servicios" del Cliente). */
    val businessCatalog: StateFlow<List<BusinessService>> = _activeBusiness
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else serviceRepository.getByBusiness(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Servicios principales del negocio, en el formato que usa el formulario. */
    val serviceOptions: StateFlow<List<ServiceOption>> = businessCatalog
        .map { list -> list.filter { !it.isAddon }.map { it.toServiceOption() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Complementos del negocio. */
    val addonOptions: StateFlow<List<AddonOption>> = businessCatalog
        .map { list -> list.filter { it.isAddon }.map { it.toAddonOption() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addCatalogItem(name: String, description: String, price: Double, minutes: Int, isAddon: Boolean) {
        val businessId = _activeBusiness.value?.id ?: return
        viewModelScope.launch {
            serviceRepository.add(
                BusinessService(
                    businessId = businessId, name = name.trim(), description = description.trim(),
                    price = price, durationMinutes = minutes, isAddon = isAddon
                )
            )
            _toastMessage.value = if (isAddon) "Complemento agregado" else "Servicio agregado"
        }
    }

    fun updateCatalogItem(item: BusinessService) {
        // Solo puede editar servicios de su propio negocio
        if (item.businessId != _activeBusiness.value?.id) return
        viewModelScope.launch {
            serviceRepository.update(item)
            _toastMessage.value = "Cambios guardados"
        }
    }

    fun deleteCatalogItem(item: BusinessService) {
        if (item.businessId != _activeBusiness.value?.id) return
        viewModelScope.launch {
            serviceRepository.delete(item)
            _toastMessage.value = "\"${item.name}\" eliminado del catálogo"
        }
    }

    // Copia siempre actualizada de las citas para validar choques de horario
    private var cachedAppointments: List<Appointment> = emptyList()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow<AppointmentStatus?>(null)
    val statusFilter: StateFlow<AppointmentStatus?> = _statusFilter.asStateFlow()

    private val _selectedAppointmentId = MutableStateFlow<Long?>(null)
    val selectedAppointmentId: StateFlow<Long?> = _selectedAppointmentId.asStateFlow()

    private val _formState = MutableStateFlow(AppointmentFormState())
    val formState: StateFlow<AppointmentFormState> = _formState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val syncState: StateFlow<SyncState> = repository.syncState

    // All raw appointments from Room
    // Solo las citas del negocio activo (antes eran todas las de la base de datos)
    private val businessAppointmentsFlow = _activeBusiness.flatMapLatest { business ->
        if (business == null) flowOf(emptyList()) else repository.getAppointmentsByBusiness(business.id)
    }

    val allAppointments: StateFlow<List<Appointment>> = businessAppointmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered appointments reactive to search query and status filter
    val filteredAppointments: StateFlow<List<Appointment>> = combine(
        allAppointments,
        _searchQuery,
        _statusFilter
    ) { list, query, filter ->
        list.filter { appt ->
            val matchesFilter = (filter == null || appt.status == filter)
            val matchesQuery = if (query.isBlank()) true else {
                appt.clientName.contains(query, ignoreCase = true) ||
                appt.clientPhone.contains(query, ignoreCase = true) ||
                appt.serviceName.contains(query, ignoreCase = true) ||
                appt.notes.contains(query, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Reactive stats computed from Room data
    val stats: StateFlow<AppointmentStats> = allAppointments.combine(_searchQuery) { list, _ ->
        val today = list.count { it.isToday() }
        val pending = list.count { it.status == AppointmentStatus.PENDING }
        val income = list.filter { it.status != AppointmentStatus.CANCELLED }.sumOf { it.totalPrice }
        val completed = list.count { it.status == AppointmentStatus.COMPLETED }
        AppointmentStats(
            todayCount = today,
            pendingCount = pending,
            estimatedIncome = income,
            completedCount = completed
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppointmentStats())

    init {
        // Se mantiene una copia de las citas para validar horarios aunque la lista no esté en pantalla
        viewModelScope.launch {
            businessAppointmentsFlow.collect { cachedAppointments = it }
        }
        // Si el catálogo cambia (o termina de cargar), el formulario usa los servicios actuales
        viewModelScope.launch {
            combine(serviceOptions, addonOptions) { services, addons -> services to addons }
                .collect { (services, addons) ->
                    val form = _formState.value
                    _formState.value = form.copy(
                        availableAddons = addons,
                        selectedService = form.selectedService ?: services.firstOrNull()
                    )
                }
        }
    }

    fun clearAllAppointments() {
        viewModelScope.launch {
            // Solo borra las citas de este negocio, no las de los demás
            val businessId = _activeBusiness.value?.id ?: return@launch
            repository.clearAppointmentsOfBusiness(businessId)
            _toastMessage.value = "Todas las citas han sido eliminadas"
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onStatusFilterChange(filter: AppointmentStatus?) {
        _statusFilter.value = filter
    }

    fun selectAppointment(id: Long?) {
        _selectedAppointmentId.value = id
    }

    fun updateStatus(id: Long, newStatus: AppointmentStatus) {
        viewModelScope.launch {
            repository.updateStatus(id, newStatus)
            _toastMessage.value = "Estado actualizado a ${newStatus.displayNameEs}"
        }
    }

    fun deleteAppointment(appointment: Appointment) {
        viewModelScope.launch {
            repository.delete(appointment)
            if (_selectedAppointmentId.value == appointment.id) {
                _selectedAppointmentId.value = null
            }
            _toastMessage.value = "Cita eliminada"
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val result = repository.syncNow()
            result.onSuccess { count ->
                _toastMessage.value = "Sincronización exitosa: $count citas actualizadas"
            }.onFailure { err ->
                _toastMessage.value = "Error al sincronizar: ${err.message}"
            }
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            val businessId = _activeBusiness.value?.id ?: return@launch
            // Las citas de ejemplo usan servicios de barbería; en otro negocio no tendrían sentido
            if (businessId != Business.DEFAULT_BUSINESS_ID) {
                _toastMessage.value = "Las citas de ejemplo solo están disponibles para la barbería"
                return@launch
            }
            repository.seedSampleAppointments(businessId)
            _toastMessage.value = "Citas de prueba añadidas"
        }
    }

    fun clearToastMessage() {
        _toastMessage.value = null
    }

    // --- Form Management ---

    fun initNewForm() {
        val cal = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 0)
        }
        val newState = AppointmentFormState(
            editingId = null,
            clientName = "",
            clientPhone = "",
            clientEmail = "",
            selectedService = serviceOptions.value.firstOrNull(),
            availableAddons = addonOptions.value,
            selectedAddonIds = emptySet(),
            dateMillis = startOfDay(cal.timeInMillis),
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = 0,
            notes = ""
        )
        _formState.value = newState.withScheduleCheck()
    }

    fun initEditForm(appointment: Appointment) {
        val addons = addonOptions.value
        val addonIds = appointment.getAddonIdsList().toSet().filter { id -> addons.any { it.id == id } }.toSet()
        // Si el servicio ya no existe en el catálogo, se conserva el que tenía guardado la cita
        val service = serviceOptions.value.find { it.id == appointment.serviceId }
            ?: ServiceOption(
                id = appointment.serviceId,
                nameEs = appointment.serviceName,
                nameEn = appointment.serviceName,
                basePrice = appointment.servicePrice,
                durationMinutes = (appointment.durationMinutes -
                    addons.filter { it.id in addonIds }.sumOf { it.extraMinutes }).coerceAtLeast(5),
                descriptionEs = "",
                descriptionEn = ""
            )

        _formState.value = AppointmentFormState(
            editingId = appointment.id,
            clientName = appointment.clientName,
            clientPhone = appointment.clientPhone,
            clientEmail = appointment.clientEmail,
            selectedService = service,
            availableAddons = addons,
            selectedAddonIds = addonIds,
            dateMillis = appointment.appointmentDateMillis,
            hour = appointment.appointmentHour,
            minute = appointment.appointmentMinute,
            notes = appointment.notes,
            originalStartMillis = appointment.getStartMillis()
        )
    }

    fun updateFormClientName(name: String) {
        _formState.value = _formState.value.copy(clientName = name, nameError = null)
    }

    fun updateFormClientPhone(phone: String) {
        // Solo dígitos y máximo 10 (no deja escribir letras, guiones ni un dígito extra)
        val digits = phone.filter { it.isDigit() }.take(PHONE_LENGTH)
        _formState.value = _formState.value.copy(clientPhone = digits, phoneError = null)
    }

    fun updateFormClientEmail(email: String) {
        // Se quitan espacios porque un correo nunca lleva espacios
        val clean = email.replace(" ", "")
        _formState.value = _formState.value.copy(
            clientEmail = clean,
            // Se muestra el error en vivo solo si ya hay texto y aún no es válido
            emailError = if (clean.isNotEmpty() && !isValidEmail(clean)) EMAIL_ERROR else null
        )
    }

    fun updateFormService(service: ServiceOption) {
        // La duración cambia, así que se revisa de nuevo si choca con otra cita
        _formState.value = _formState.value.copy(selectedService = service).withScheduleCheck()
    }

    fun toggleFormAddon(addonId: String) {
        val current = _formState.value.selectedAddonIds.toMutableSet()
        if (current.contains(addonId)) {
            current.remove(addonId)
        } else {
            current.add(addonId)
        }
        _formState.value = _formState.value.copy(selectedAddonIds = current).withScheduleCheck()
    }

    /**
     * Recibe la fecha tal como la entrega el DatePicker de Material3 (medianoche en UTC)
     * y la convierte a la medianoche local. Sin esto, en México (UTC-6) se guardaba el día anterior.
     */
    fun updateFormDate(utcDateMillis: Long) {
        val localMidnight = utcDateToLocalMidnight(utcDateMillis)
        _formState.value = _formState.value.copy(dateMillis = localMidnight).withScheduleCheck()
    }

    fun updateFormTime(hour: Int, minute: Int) {
        _formState.value = _formState.value.copy(hour = hour, minute = minute).withScheduleCheck()
    }

    // --- Validación de horarios ---

    /**
     * Devuelve un mensaje de error si el horario no es válido, o null si está libre.
     * Reglas: no puede ser una hora ya pasada y no puede empalmarse con otra cita activa.
     */
    fun validateSchedule(
        dateMillis: Long,
        hour: Int,
        minute: Int,
        durationMinutes: Int = _formState.value.totalDurationMinutes,
        editingId: Long? = _formState.value.editingId,
        originalStartMillis: Long? = _formState.value.originalStartMillis
    ): String? {
        val start = combineDateAndTime(dateMillis, hour, minute)
        val end = start + durationMinutes * 60_000L

        // 1) No permitir la hora actual ni horas anteriores
        //    (al editar, se permite conservar la misma fecha/hora que ya tenía la cita)
        val keepsOriginalTime = originalStartMillis != null && originalStartMillis == start
        if (!keepsOriginalTime && start <= System.currentTimeMillis()) {
            return "No puedes elegir la hora actual ni una hora que ya pasó"
        }

        // 2) Debe caber dentro del horario de atención del negocio
        val business = _activeBusiness.value
        if (business != null && !keepsOriginalTime &&
            !ScheduleRules.isWithinBusinessHours(business, hour, minute, durationMinutes)
        ) {
            return "Fuera del horario de atención (${business.getScheduleText()})"
        }

        // 3) No permitir que dos citas ocupen el mismo horario (regla compartida con el Usuario)
        val conflict = ScheduleRules.findConflict(cachedAppointments, start, end, editingId)
        if (conflict != null) {
            return "Ese horario ya está ocupado por ${conflict.clientName} " +
                "(${conflict.getFormattedTime()} – ${formatTime(conflict.getEndMillis())})"
        }
        return null
    }

    /** Citas activas del día seleccionado, para mostrar los horarios ocupados en el formulario. */
    fun occupiedSlotsFor(dateMillis: Long, appointments: List<Appointment> = cachedAppointments): List<Appointment> {
        val editingId = _formState.value.editingId
        val dayStart = startOfDay(dateMillis)
        return appointments
            .filter {
                it.id != editingId &&
                    it.status != AppointmentStatus.CANCELLED &&
                    startOfDay(it.appointmentDateMillis) == dayStart
            }
            .sortedBy { it.getStartMillis() }
    }

    private fun AppointmentFormState.withScheduleCheck(): AppointmentFormState =
        copy(
            scheduleError = validateSchedule(
                dateMillis, hour, minute, totalDurationMinutes, editingId, originalStartMillis
            )
        )

    fun updateFormNotes(notes: String) {
        _formState.value = _formState.value.copy(notes = notes)
    }

    fun saveAppointment(onSuccess: (Long) -> Unit) {
        val state = _formState.value
        val service = state.selectedService
        if (service == null) {
            _toastMessage.value = "Primero agrega tus servicios en Ajustes > Servicios del negocio"
            return
        }

        var hasError = false
        var nameErr: String? = null
        var phoneErr: String? = null
        var emailErr: String? = null

        if (state.clientName.trim().isEmpty()) {
            nameErr = "El nombre es obligatorio"
            hasError = true
        }

        // Teléfono: exactamente 10 dígitos
        val phoneDigits = state.clientPhone.filter { it.isDigit() }
        if (phoneDigits.length != PHONE_LENGTH) {
            phoneErr = "El teléfono debe tener exactamente 10 números (llevas ${phoneDigits.length})"
            hasError = true
        }

        // Correo: es opcional, pero si se escribe debe tener @ y un dominio con punto
        val email = state.clientEmail.trim()
        if (email.isNotEmpty() && !isValidEmail(email)) {
            emailErr = EMAIL_ERROR
            hasError = true
        }

        // Horario: no pasado y sin choques con otras citas
        val scheduleErr = validateSchedule(
            state.dateMillis, state.hour, state.minute,
            state.totalDurationMinutes, state.editingId, state.originalStartMillis
        )
        if (scheduleErr != null) hasError = true

        if (hasError) {
            _formState.value = state.copy(
                nameError = nameErr,
                phoneError = phoneErr,
                emailError = emailErr,
                scheduleError = scheduleErr
            )
            _toastMessage.value = "Revisa los campos marcados en rojo"
            return
        }

        val selectedAddons = state.availableAddons.filter { state.selectedAddonIds.contains(it.id) }
        val addonIdsString = selectedAddons.joinToString(",") { it.id }
        val addonNamesString = selectedAddons.joinToString(", ") { it.nameEs }

        val businessId = _activeBusiness.value?.id
        if (businessId == null) {
            _toastMessage.value = "No hay un negocio activo para guardar la cita"
            return
        }

        viewModelScope.launch {
            _formState.value = state.copy(isSaving = true)

            val isEditing = state.editingId != null
            val existing = state.editingId?.let { repository.getAppointmentByIdDirect(it) }
            val appointment = Appointment(
                id = state.editingId ?: 0L,
                clientName = state.clientName.trim(),
                clientPhone = phoneDigits,
                clientEmail = email,
                serviceId = service.id,
                serviceName = service.nameEs,
                servicePrice = service.basePrice,
                durationMinutes = state.totalDurationMinutes,
                selectedAddonIds = addonIdsString,
                selectedAddonNames = addonNamesString,
                addonsPrice = state.totalAddonsPrice,
                totalPrice = state.totalPrice,
                appointmentDateMillis = state.dateMillis,
                appointmentHour = state.hour,
                appointmentMinute = state.minute,
                notes = state.notes.trim(),
                status = existing?.status ?: AppointmentStatus.PENDING,
                isSynced = false,
                businessId = businessId,
                // Si la cita la pidió un Usuario, se conserva para que la siga viendo en "Mis citas"
                requestedByUserId = existing?.requestedByUserId,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )

            val finalId: Long = if (isEditing) {
                repository.update(appointment)
                state.editingId!!
            } else {
                repository.insert(appointment)
            }

            _formState.value = state.copy(isSaving = false)
            _toastMessage.value = if (isEditing) "Cita actualizada correctamente" else "Cita agendada con éxito"
            onSuccess(finalId)
        }
    }

    // --- Web Notifications ---

    // Los mensajes usan el nombre del negocio configurado en Ajustes (antes estaba fijo "CitaFácil")
    fun sendWhatsApp(appointment: Appointment, businessName: String = currentBusinessName()) {
        notificationService.sendWhatsApp(appointment, businessName)
    }

    fun sendSms(appointment: Appointment, businessName: String = currentBusinessName()) {
        notificationService.sendSms(appointment, businessName)
    }

    fun sendEmail(appointment: Appointment, businessName: String = currentBusinessName()) {
        notificationService.sendEmail(appointment, businessName)
    }

    fun testApiWebhook(appointment: Appointment, serviceType: String, onResult: (NotificationResult) -> Unit) {
        viewModelScope.launch {
            val result = notificationService.dispatchThirdPartyWebhook(appointment, serviceType)
            _toastMessage.value = "${result.channel}: ${result.message}"
            onResult(result)
        }
    }

    companion object {
        // Las reglas se movieron a Validators para reutilizarlas en registro y alta de negocios
        const val PHONE_LENGTH = Validators.PHONE_LENGTH
        private const val EMAIL_ERROR = Validators.EMAIL_ERROR

        fun isValidEmail(email: String): Boolean = Validators.isValidEmail(email)

        fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        /** Medianoche UTC (formato del DatePicker) -> medianoche local del mismo día. */
        fun utcDateToLocalMidnight(utcMillis: Long): Long {
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
            return Calendar.getInstance().apply {
                clear()
                set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }

        /** Medianoche local -> medianoche UTC del mismo día (lo que espera el DatePicker). */
        fun localDateToUtcMidnight(localMillis: Long): Long {
            val local = Calendar.getInstance().apply { timeInMillis = localMillis }
            return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }

        fun formatTime(millis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            val h24 = cal.get(Calendar.HOUR_OF_DAY)
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
            return "$h12:$m ${if (h24 < 12) "AM" else "PM"}"
        }

        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = AppDatabase.getDatabase(application)
                    val syncService = CloudSyncService(application, db.appointmentDao())
                    val repository = AppointmentRepository(db.appointmentDao(), syncService)
                    val notificationService = WebNotificationService(application)
                    val auth = AuthRepository(db.userDao(), db.businessDao(), AppPreferences(application), db.businessServiceDao())
                    val businessRepository = BusinessRepository(db.businessDao(), auth)
                    val serviceRepository = BusinessServiceRepository(db.businessServiceDao())
                    return AppointmentViewModel(
                        application, repository, notificationService, businessRepository, serviceRepository
                    ) as T
                }
            }
    }
}
