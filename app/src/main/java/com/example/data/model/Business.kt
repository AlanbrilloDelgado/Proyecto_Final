package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Negocio que recibe citas (por ahora solo la barbería; el Administrador puede agregar más).
 * [openHour] y [closeHour] definen el horario de atención (formato 24 h).
 */
@Entity(tableName = "businesses")
data class Business(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val address: String = "",
    val phone: String = "",
    val openHour: Int = 9,
    val closeHour: Int = 20,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    // Ubicación para el mapa (OpenStreetMap). null = el negocio no tiene ubicación registrada
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    fun getScheduleText(): String = "${formatHour(openHour)} – ${formatHour(closeHour)}"

    fun hasLocation(): Boolean = latitude != null && longitude != null

    companion object {
        /** Id fijo de la barbería original: las citas que ya existían quedan ligadas a ella. */
        const val DEFAULT_BUSINESS_ID = 1L

        // Ubicación de la barbería: C. Cobre 330, La Esperanza, 38864 Moroleón, Gto.
        const val DEFAULT_ADDRESS = "C. Cobre 330, La Esperanza, 38864 Moroleón, Gto."
        const val DEFAULT_LATITUDE = 20.11785633313083
        const val DEFAULT_LONGITUDE = -101.21267292095007

        /** Dirección inventada que usaba la versión anterior (se reemplaza en la migración). */
        const val OLD_PLACEHOLDER_ADDRESS = "Av. Principal #123, Col. Centro"

        fun formatHour(hour24: Int): String {
            val h12 = when {
                hour24 == 0 || hour24 == 24 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val amPm = if (hour24 < 12 || hour24 == 24) "AM" else "PM"
            return "$h12:00 $amPm"
        }
    }
}
