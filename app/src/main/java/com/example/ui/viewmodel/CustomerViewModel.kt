package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Business
import com.example.data.model.ScheduleRules
import com.example.data.model.ServiceOption
import com.example.data.model.SlotStatus
import com.example.data.model.TimeSlot
import com.example.data.model.User
import com.example.data.model.combineDateAndTime
import com.example.data.remote.CloudSyncService
import com.example.data.repository.AppointmentRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.BusinessRepository
import com.example.data.repository.BusinessServiceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BookingState(
    val business: Business? = null,
    val dateMillis: Long = AppointmentViewModel.startOfDay(System.currentTimeMillis()),
    // null = todavía no elige; se usa el primer servicio del negocio
    val service: ServiceOption? = null,
    val selectedSlot: TimeSlot? = null,
    val notes: String = "",
    val isSending: Boolean = false
)

/**
 * ViewModel del rol USUARIO.
 * - Ve la lista de negocios activos.
 * - Revisa qué horarios están disponibles/ocupados en un día (sin ver datos de otras personas).
 * - Solicita una cita (queda "Pendiente" para que el negocio la atienda).
 * - Consulta y cancela sus propias solicitudes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerViewModel(
    application: Application,
    private val user: User,
    private val appointmentRepository: AppointmentRepository,
    businessRepository: BusinessRepository,
    serviceRepository: BusinessServiceRepository
) : AndroidViewModel(application) {

    val businesses: StateFlow<List<Business>> = businessRepository.activeBusinesses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myAppointments: StateFlow<List<Appointment>> = appointmentRepository.getAppointmentsByUser(user.id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _booking = MutableStateFlow(BookingState())
    val booking: StateFlow<BookingState> = _booking.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    // Id del negocio abierto (distinctUntilChanged: no se vuelve a consultar al escribir notas, etc.)
    private val openBusinessId = _booking.map { it.business?.id }.distinctUntilChanged()

    // Citas del negocio seleccionado (solo se usan para calcular disponibilidad)
    private val businessAppointments = openBusinessId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else appointmentRepository.getAppointmentsByBusiness(id)
    }

    /** Servicios del negocio seleccionado (cada negocio tiene los suyos). */
    val services: StateFlow<List<ServiceOption>> = openBusinessId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else serviceRepository.getByBusiness(id).map { list -> list.filter { !it.isAddon }.map { it.toServiceOption() } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Servicio en uso: el que eligió el Usuario o, si no ha elegido, el primero del negocio. */
    private fun effectiveService(state: BookingState, list: List<ServiceOption>): ServiceOption? =
        state.service?.takeIf { s -> list.any { it.id == s.id } } ?: list.firstOrNull()

    /** Horarios del día elegido con su estado (disponible / ocupado / ya pasó). */
    val daySlots: StateFlow<List<TimeSlot>> = combine(_booking, businessAppointments, services) { state, appts, list ->
        val business = state.business ?: return@combine emptyList<TimeSlot>()
        val service = effectiveService(state, list) ?: return@combine emptyList<TimeSlot>()
        ScheduleRules.buildDaySlots(business, state.dateMillis, service.durationMinutes, appts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Servicio seleccionado para mostrar en pantalla. */
    val selectedService: StateFlow<ServiceOption?> = combine(_booking, services) { state, list ->
        effectiveService(state, list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun openBusiness(business: Business) {
        _booking.value = BookingState(business = business)
    }

    fun closeBusiness() {
        _booking.value = BookingState()
    }

    /** Recibe la fecha del DatePicker (UTC) y la convierte a fecha local. */
    fun selectDate(utcDateMillis: Long) {
        _booking.value = _booking.value.copy(
            dateMillis = AppointmentViewModel.utcDateToLocalMidnight(utcDateMillis),
            selectedSlot = null
        )
    }

    fun selectService(service: ServiceOption) {
        // Cambia la duración, así que el horario elegido puede dejar de estar libre
        _booking.value = _booking.value.copy(service = service, selectedSlot = null)
    }

    fun selectSlot(slot: TimeSlot) {
        if (slot.status == SlotStatus.DISPONIBLE) {
            _booking.value = _booking.value.copy(selectedSlot = slot)
        }
    }

    fun updateNotes(notes: String) {
        _booking.value = _booking.value.copy(notes = notes)
    }

    fun clearMessage() {
        _message.value = null
    }

    /** Envía la solicitud. Antes de guardar se vuelve a revisar contra la base de datos. */
    fun requestAppointment(onSuccess: () -> Unit) {
        val state = _booking.value
        val business = state.business ?: return
        val slot = state.selectedSlot ?: run {
            _message.value = "Elige un horario disponible"
            return
        }
        val service = effectiveService(state, services.value) ?: run {
            _message.value = "Este negocio todavía no tiene servicios disponibles"
            return
        }

        viewModelScope.launch {
            _booking.value = state.copy(isSending = true)
            val start = combineDateAndTime(state.dateMillis, slot.hour, slot.minute)
            val end = start + service.durationMinutes * 60_000L
            val latest = appointmentRepository.getAppointmentsByBusinessDirect(business.id)

            val error = when {
                start <= System.currentTimeMillis() -> "Ese horario ya pasó, elige otro"
                ScheduleRules.findConflict(latest, start, end) != null -> "Alguien acaba de ocupar ese horario, elige otro"
                else -> null
            }
            if (error != null) {
                _booking.value = _booking.value.copy(isSending = false, selectedSlot = null)
                _message.value = error
                return@launch
            }

            appointmentRepository.insert(
                Appointment(
                    clientName = user.name,
                    clientPhone = user.phone,
                    clientEmail = user.email,
                    serviceId = service.id,
                    serviceName = service.nameEs,
                    servicePrice = service.basePrice,
                    durationMinutes = service.durationMinutes,
                    totalPrice = service.basePrice,
                    appointmentDateMillis = state.dateMillis,
                    appointmentHour = slot.hour,
                    appointmentMinute = slot.minute,
                    status = AppointmentStatus.PENDING,
                    notes = state.notes.trim(),
                    businessId = business.id,
                    requestedByUserId = user.id
                )
            )
            _booking.value = BookingState(business = business, dateMillis = state.dateMillis, service = service)
            _message.value = "Solicitud enviada a ${business.name}. Queda pendiente de confirmación."
            onSuccess()
        }
    }

    /** El Usuario solo puede cancelar sus citas que siguen pendientes. */
    fun cancelMyAppointment(appointment: Appointment) {
        if (appointment.requestedByUserId != user.id || appointment.status != AppointmentStatus.PENDING) return
        viewModelScope.launch {
            appointmentRepository.updateStatus(appointment.id, AppointmentStatus.CANCELLED)
            _message.value = "Solicitud cancelada"
        }
    }

    companion object {
        fun provideFactory(application: Application, user: User): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = AppDatabase.getDatabase(application)
                    val sync = CloudSyncService(application, db.appointmentDao())
                    val appointments = AppointmentRepository(db.appointmentDao(), sync)
                    val auth = AuthRepository(db.userDao(), db.businessDao(), AppPreferences(application), db.businessServiceDao())
                    val businesses = BusinessRepository(db.businessDao(), auth)
                    val services = BusinessServiceRepository(db.businessServiceDao())
                    return CustomerViewModel(application, user, appointments, businesses, services) as T
                }
            }
    }
}
