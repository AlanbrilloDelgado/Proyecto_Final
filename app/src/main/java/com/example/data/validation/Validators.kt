package com.example.data.validation

/**
 * Validaciones reutilizadas en el formulario de citas, el registro de cuentas
 * y el alta de negocios, para que todas las pantallas apliquen las mismas reglas.
 */
object Validators {
    const val PHONE_LENGTH = 10
    const val MIN_PASSWORD_LENGTH = 6

    // usuario @ dominio . extensión(2+ letras)
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$")

    const val EMAIL_ERROR = "Correo no válido. Debe incluir @ y un dominio con punto (ej. nombre@correo.com)"

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    /** Deja solo dígitos y corta en 10. */
    fun cleanPhone(input: String): String = input.filter { it.isDigit() }.take(PHONE_LENGTH)

    fun phoneError(phone: String): String? {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length != PHONE_LENGTH)
            "El teléfono debe tener exactamente 10 números (llevas ${digits.length})"
        else null
    }

    /** Mínimo 6 caracteres, con al menos una letra y un número. */
    fun passwordError(password: String): String? = when {
        password.length < MIN_PASSWORD_LENGTH -> "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres"
        password.none { it.isLetter() } -> "La contraseña debe incluir al menos una letra"
        password.none { it.isDigit() } -> "La contraseña debe incluir al menos un número"
        else -> null
    }
}
