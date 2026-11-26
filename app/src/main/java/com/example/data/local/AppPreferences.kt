package com.example.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencias persistentes de la app (SharedPreferences).
 *
 * - Sesión: id del usuario que inició sesión (para no pedir login cada vez).
 * - Elección del usuario en el diálogo de permisos.
 * - Nombre/teléfono del negocio guardados por la versión anterior: ahora el negocio vive en la
 *   tabla `businesses`; estos valores solo se leen una vez para crear la barbería sin perderlos.
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val legacyBusinessName: String
        get() = prefs.getString(KEY_BUSINESS_NAME, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_BUSINESS_NAME

    val legacyBusinessPhone: String
        get() = prefs.getString(KEY_BUSINESS_PHONE, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_BUSINESS_PHONE

    /** Id del usuario con sesión iniciada, o null si no hay sesión. */
    var loggedUserId: Long?
        get() = prefs.getLong(KEY_LOGGED_USER_ID, -1L).takeIf { it > 0 }
        set(value) {
            if (value == null) prefs.edit().remove(KEY_LOGGED_USER_ID).apply()
            else prefs.edit().putLong(KEY_LOGGED_USER_ID, value).apply()
        }

    /** Elección guardada en el diálogo de permisos ("solo una vez" no se guarda a propósito). */
    var permissionChoice: PermissionChoice
        get() = PermissionChoice.fromValue(prefs.getString(KEY_PERMISSION_CHOICE, null))
        set(value) = prefs.edit().putString(KEY_PERMISSION_CHOICE, value.name).apply()

    companion object {
        private const val PREFS_NAME = "citafacil_prefs"
        private const val KEY_BUSINESS_NAME = "business_name"
        private const val KEY_BUSINESS_PHONE = "business_phone"
        private const val KEY_PERMISSION_CHOICE = "permission_choice"
        private const val KEY_LOGGED_USER_ID = "logged_user_id"

        const val DEFAULT_BUSINESS_NAME = "Barbería & Spa CitaFácil"
        const val DEFAULT_BUSINESS_PHONE = "5512345678"
    }
}

enum class PermissionChoice {
    /** Nunca se ha preguntado. */
    NOT_ASKED,
    /** "Permitir en todo momento": no se vuelve a preguntar mientras el permiso siga concedido. */
    ALWAYS,
    /** "Nunca": se ofrece ir a Ajustes para activarlos. */
    NEVER;

    companion object {
        fun fromValue(value: String?): PermissionChoice =
            entries.firstOrNull { it.name == value } ?: NOT_ASKED
    }
}
