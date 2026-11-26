package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Roles de la aplicación.
 * - USUARIO: persona que busca un negocio, revisa días/horas disponibles y solicita citas.
 * - CLIENTE: el negocio (dueño/encargado). Recibe las citas y administra su agenda.
 * - ADMINISTRADOR: da de alta negocios nuevos y las cuentas de sus dueños.
 */
enum class UserRole(val displayNameEs: String) {
    USUARIO("Usuario"),
    CLIENTE("Cliente (Negocio)"),
    ADMINISTRADOR("Administrador")
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class User(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val email: String,          // se guarda siempre en minúsculas
    val phone: String = "",
    val passwordHash: String,   // nunca se guarda la contraseña en texto plano
    val passwordSalt: String,
    val role: UserRole,
    val businessId: Long? = null, // solo para CLIENTE: negocio que administra
    val createdAt: Long = System.currentTimeMillis()
)
