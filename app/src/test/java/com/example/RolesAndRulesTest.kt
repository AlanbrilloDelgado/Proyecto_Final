package com.example

import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Business
import com.example.data.model.BusinessCatalog
import com.example.data.model.BusinessService
import com.example.data.model.ScheduleRules
import com.example.data.model.SlotStatus
import com.example.data.security.PasswordHasher
import com.example.data.validation.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Pruebas de las reglas agregadas para los roles (horarios, validaciones y contraseñas). */
class RolesAndRulesTest {

    private val business = Business(id = 1, name = "Barbería", openHour = 9, closeHour = 20)

    private fun tomorrowMidnight(): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun appointmentAt(date: Long, hour: Int, minute: Int, duration: Int, status: AppointmentStatus = AppointmentStatus.PENDING) =
        Appointment(
            id = 99, clientName = "Otro", clientPhone = "5512345678", serviceId = "corte_clasico",
            serviceName = "Corte", servicePrice = 180.0, durationMinutes = duration, totalPrice = 180.0,
            appointmentDateMillis = date, appointmentHour = hour, appointmentMinute = minute, status = status
        )

    @Test
    fun `un horario ocupado aparece como OCUPADO`() {
        val date = tomorrowMidnight()
        val existing = listOf(appointmentAt(date, 10, 0, 30))
        val slots = ScheduleRules.buildDaySlots(business, date, 30, existing)
        assertEquals(SlotStatus.OCUPADO, slots.first { it.hour == 10 && it.minute == 0 }.status)
        assertEquals(SlotStatus.DISPONIBLE, slots.first { it.hour == 11 && it.minute == 0 }.status)
        assertTrue("Los horarios deben ser por hora", slots.all { it.minute == 0 })
    }

    @Test
    fun `una cita cancelada no ocupa el horario`() {
        val date = tomorrowMidnight()
        val existing = listOf(appointmentAt(date, 10, 0, 30, AppointmentStatus.CANCELLED))
        val start = existing[0].getStartMillis()
        assertNull(ScheduleRules.findConflict(existing, start, start + 30 * 60_000L))
    }

    @Test
    fun `un servicio largo que se empalma detecta el choque`() {
        val date = tomorrowMidnight()
        val existing = listOf(appointmentAt(date, 11, 0, 30))
        val newStart = appointmentAt(date, 10, 30, 60).getStartMillis()
        assertNotNull(ScheduleRules.findConflict(existing, newStart, newStart + 60 * 60_000L))
    }

    @Test
    fun `los horarios terminan antes del cierre`() {
        val slots = ScheduleRules.buildDaySlots(business, tomorrowMidnight(), 60, emptyList())
        val last = slots.last()
        assertEquals(19, last.hour)
        assertEquals(0, last.minute)
        assertFalse(ScheduleRules.isWithinBusinessHours(business, 19, 30, 60))
    }

    @Test
    fun `validaciones de correo telefono y contrasena`() {
        assertTrue(Validators.isValidEmail("juan@gmail.com"))
        assertFalse(Validators.isValidEmail("juan@gmail"))
        assertEquals("5512345678", Validators.cleanPhone("55-1234-5678-99"))
        assertNull(Validators.phoneError("5512345678"))
        assertNotNull(Validators.phoneError("55123"))
        assertNotNull(Validators.passwordError("abc"))
        assertNotNull(Validators.passwordError("abcdefg"))
        assertNull(Validators.passwordError("abc123"))
    }

    @Test
    fun `la contrasena se guarda como hash y se verifica`() {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("Secreta123", salt)
        assertFalse(hash.contains("Secreta123"))
        assertTrue(PasswordHasher.verify("Secreta123", salt, hash))
        assertFalse(PasswordHasher.verify("otra", salt, hash))
    }

    @Test
    fun `los servicios de la barberia conservan sus codigos y quedan en su negocio`() {
        val defaults = BusinessService.barberiaDefaults(1)
        assertEquals(BusinessCatalog.defaultServices.size, defaults.count { !it.isAddon })
        assertEquals(BusinessCatalog.defaultAddons.size, defaults.count { it.isAddon })
        assertTrue(defaults.all { it.businessId == 1L })
        assertTrue(defaults.any { it.code == "corte_clasico" && it.toServiceOption().id == "corte_clasico" })
    }

    @Test
    fun `un servicio nuevo pertenece solo a su negocio`() {
        val manicure = BusinessService(businessId = 2, name = "Manicure", price = 150.0, durationMinutes = 45)
        assertEquals(2L, manicure.businessId)
        assertTrue(manicure.code.startsWith("svc_"))
        assertEquals(45, manicure.toServiceOption().durationMinutes)
    }
}
