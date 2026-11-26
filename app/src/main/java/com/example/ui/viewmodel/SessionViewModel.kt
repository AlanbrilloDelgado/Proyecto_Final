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
import com.example.data.model.UserRole
import com.example.data.repository.AuthRepository
import com.example.data.validation.Validators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Estado global de la sesión: decide qué pantallas ve cada rol. */
sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    /** [business] solo aplica al rol CLIENTE (el negocio que administra). */
    data class LoggedIn(val user: User, val business: Business? = null) : SessionState
}

data class LoginFormState(
    val email: String = "",
    val password: String = "",
    val error: String? = null,
    val isLoading: Boolean = false
)

data class RegisterFormState(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val passwordError: String? = null,
    val confirmError: String? = null,
    val generalError: String? = null,
    val isLoading: Boolean = false
)

class SessionViewModel(
    application: Application,
    private val authRepository: AuthRepository
) : AndroidViewModel(application) {

    private val _session = MutableStateFlow<SessionState>(SessionState.Loading)
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _login = MutableStateFlow(LoginFormState())
    val login: StateFlow<LoginFormState> = _login.asStateFlow()

    private val _register = MutableStateFlow(RegisterFormState())
    val register: StateFlow<RegisterFormState> = _register.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.ensureSeedData()
            val user = authRepository.restoreSession()
            _session.value = if (user != null) loggedInState(user) else SessionState.LoggedOut
        }
    }

    private suspend fun loggedInState(user: User): SessionState.LoggedIn =
        SessionState.LoggedIn(
            user = user,
            business = if (user.role == UserRole.CLIENTE) authRepository.findBusiness(user.businessId) else null
        )

    // --- Inicio de sesión ---

    fun onLoginEmailChange(value: String) {
        _login.value = _login.value.copy(email = value.replace(" ", ""), error = null)
    }

    fun onLoginPasswordChange(value: String) {
        _login.value = _login.value.copy(password = value, error = null)
    }

    fun submitLogin() {
        val form = _login.value
        if (form.email.isBlank() || form.password.isBlank()) {
            _login.value = form.copy(error = "Escribe tu correo y contraseña")
            return
        }
        viewModelScope.launch {
            _login.value = form.copy(isLoading = true, error = null)
            authRepository.login(form.email, form.password)
                .onSuccess { user ->
                    _login.value = LoginFormState()
                    _session.value = loggedInState(user)
                }
                .onFailure { err ->
                    _login.value = form.copy(isLoading = false, error = err.message)
                }
        }
    }

    // --- Registro (crea cuentas de rol USUARIO) ---

    fun onRegisterNameChange(v: String) {
        _register.value = _register.value.copy(name = v, nameError = null, generalError = null)
    }

    fun onRegisterEmailChange(v: String) {
        val clean = v.replace(" ", "")
        _register.value = _register.value.copy(
            email = clean,
            emailError = if (clean.isNotEmpty() && !Validators.isValidEmail(clean)) Validators.EMAIL_ERROR else null,
            generalError = null
        )
    }

    fun onRegisterPhoneChange(v: String) {
        _register.value = _register.value.copy(phone = Validators.cleanPhone(v), phoneError = null, generalError = null)
    }

    fun onRegisterPasswordChange(v: String) {
        _register.value = _register.value.copy(password = v, passwordError = null, generalError = null)
    }

    fun onRegisterConfirmChange(v: String) {
        _register.value = _register.value.copy(confirmPassword = v, confirmError = null, generalError = null)
    }

    fun resetRegisterForm() {
        _register.value = RegisterFormState()
    }

    fun submitRegister() {
        val f = _register.value
        val nameErr = if (f.name.trim().length < 3) "Escribe tu nombre completo" else null
        val emailErr = if (!Validators.isValidEmail(f.email)) Validators.EMAIL_ERROR else null
        val phoneErr = Validators.phoneError(f.phone)
        val passErr = Validators.passwordError(f.password)
        val confirmErr = if (f.password != f.confirmPassword) "Las contraseñas no coinciden" else null

        if (listOf(nameErr, emailErr, phoneErr, passErr, confirmErr).any { it != null }) {
            _register.value = f.copy(
                nameError = nameErr, emailError = emailErr, phoneError = phoneErr,
                passwordError = passErr, confirmError = confirmErr
            )
            return
        }

        viewModelScope.launch {
            _register.value = f.copy(isLoading = true, generalError = null)
            authRepository.register(f.name, f.email, f.phone, f.password, UserRole.USUARIO)
                .onSuccess { user ->
                    // Al crear la cuenta se inicia sesión automáticamente
                    authRepository.saveSession(user.id)
                    _register.value = RegisterFormState()
                    _session.value = loggedInState(user)
                }
                .onFailure { err ->
                    _register.value = f.copy(isLoading = false, generalError = err.message)
                }
        }
    }

    /** Vuelve a leer el negocio del Cliente (por si el Administrador lo editó o desactivó). */
    fun refreshSession() {
        val current = _session.value as? SessionState.LoggedIn ?: return
        viewModelScope.launch { _session.value = loggedInState(current.user) }
    }

    fun logout() {
        authRepository.logout()
        _login.value = LoginFormState()
        _session.value = SessionState.LoggedOut
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = AppDatabase.getDatabase(application)
                    val auth = AuthRepository(db.userDao(), db.businessDao(), AppPreferences(application), db.businessServiceDao())
                    return SessionViewModel(application, auth) as T
                }
            }
    }
}
