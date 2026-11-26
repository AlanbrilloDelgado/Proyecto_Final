package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.AppointmentStatus
import com.example.data.model.UserRole

class Converters {
    @TypeConverter
    fun fromStatus(status: AppointmentStatus?): String {
        return status?.name ?: AppointmentStatus.PENDING.name
    }

    @TypeConverter
    fun toStatus(value: String?): AppointmentStatus {
        return try {
            if (value != null) AppointmentStatus.valueOf(value) else AppointmentStatus.PENDING
        } catch (e: Exception) {
            AppointmentStatus.PENDING
        }
    }

    // Rol del usuario <-> texto en la base de datos
    @TypeConverter
    fun fromRole(role: UserRole?): String = role?.name ?: UserRole.USUARIO.name

    @TypeConverter
    fun toRole(value: String?): UserRole =
        UserRole.entries.firstOrNull { it.name == value } ?: UserRole.USUARIO
}
