package com.example.data.model

/** Un espacio de horario que se muestra al Usuario. */
data class TimeSlot(
    val hour: Int,
    val minute: Int,
    val status: SlotStatus
) {
    val startLabel: String
        get() {
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            return "$h12:${minute.toString().padStart(2, '0')} ${if (hour < 12) "AM" else "PM"}"
        }
}

enum class SlotStatus { DISPONIBLE, OCUPADO, PASADO }

/**
 * Reglas de horario compartidas por el Cliente (formulario de citas) y el Usuario (solicitud).
 * Así ambos roles validan exactamente igual.
 */
object ScheduleRules {

    /** Cada cuántos minutos se ofrece un horario al Usuario (60 = por hora: 9:00, 10:00, 11:00...). */
    const val SLOT_MINUTES = 60

    /** Cita activa (no cancelada) que se empalma con el rango [start, end), o null si está libre. */
    fun findConflict(
        appointments: List<Appointment>,
        start: Long,
        end: Long,
        ignoreAppointmentId: Long? = null
    ): Appointment? = appointments.firstOrNull { other ->
        other.id != ignoreAppointmentId &&
            other.status != AppointmentStatus.CANCELLED &&
            start < other.getEndMillis() &&
            other.getStartMillis() < end
    }

    /** true si la cita (inicio + duración) cabe dentro del horario de atención del negocio. */
    fun isWithinBusinessHours(business: Business, hour: Int, minute: Int, durationMinutes: Int): Boolean {
        val startMin = hour * 60 + minute
        val endMin = startMin + durationMinutes
        return startMin >= business.openHour * 60 && endMin <= business.closeHour * 60
    }

    /**
     * Genera los horarios del día para el Usuario, marcando cada uno como
     * DISPONIBLE, OCUPADO (choca con otra cita) o PASADO (ya pasó la hora).
     * Solo se generan horarios en los que el servicio completo termina antes del cierre.
     */
    fun buildDaySlots(
        business: Business,
        dateMillis: Long,
        durationMinutes: Int,
        appointments: List<Appointment>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TimeSlot> {
        val slots = mutableListOf<TimeSlot>()
        var minuteOfDay = business.openHour * 60
        val lastStart = business.closeHour * 60 - durationMinutes
        while (minuteOfDay <= lastStart) {
            val hour = minuteOfDay / 60
            val minute = minuteOfDay % 60
            val start = combineDateAndTime(dateMillis, hour, minute)
            val end = start + durationMinutes * 60_000L
            val status = when {
                start <= nowMillis -> SlotStatus.PASADO
                findConflict(appointments, start, end) != null -> SlotStatus.OCUPADO
                else -> SlotStatus.DISPONIBLE
            }
            slots += TimeSlot(hour, minute, status)
            minuteOfDay += SLOT_MINUTES
        }
        return slots
    }
}
