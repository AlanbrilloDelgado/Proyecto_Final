package com.example.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.UserRole
import com.example.ui.screens.admin.AdminHomeScreen
import com.example.ui.screens.auth.AuthFlow
import com.example.ui.screens.usuario.UserHomeScreen
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AppointmentViewModel
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.SessionState
import com.example.ui.viewmodel.SessionViewModel

/**
 * Punto de entrada de la interfaz: según la sesión y el rol decide qué ve cada persona.
 * - Sin sesión          -> Iniciar sesión / Crear cuenta
 * - ADMINISTRADOR       -> Panel de negocios y cuentas
 * - CLIENTE (negocio)   -> La app de gestión de citas (solo las de su negocio)
 * - USUARIO             -> Negocios, disponibilidad y "Mis citas"
 */
@Composable
fun AppRoot(
    sessionViewModel: SessionViewModel,
    appointmentViewModel: AppointmentViewModel
) {
    val session by sessionViewModel.session.collectAsStateWithLifecycle()
    val application = LocalContext.current.applicationContext as Application

    val logout: () -> Unit = {
        appointmentViewModel.setActiveBusiness(null)
        sessionViewModel.logout()
    }

    when (val state = session) {
        SessionState.Loading -> Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        SessionState.LoggedOut -> AuthFlow(sessionViewModel)

        is SessionState.LoggedIn -> when (state.user.role) {
            UserRole.ADMINISTRADOR -> {
                val adminVm: AdminViewModel = viewModel(
                    key = "admin_${state.user.id}",
                    factory = AdminViewModel.provideFactory(application)
                )
                AdminHomeScreen(adminVm, adminName = state.user.name, onLogout = logout)
            }

            UserRole.CLIENTE -> {
                val business = state.business
                if (business == null || !business.isActive) {
                    // El negocio no existe o el Administrador lo desactivó
                    BlockedMessage(
                        text = if (business == null) "Tu cuenta no tiene un negocio asignado.\nContacta al administrador."
                               else "El negocio \"${business.name}\" está desactivado.\nContacta al administrador.",
                        onRetry = { sessionViewModel.refreshSession() },
                        onLogout = logout
                    )
                } else {
                    LaunchedEffect(business.id) { appointmentViewModel.setActiveBusiness(business) }
                    AdaptiveAppointmentApp(
                        viewModel = appointmentViewModel,
                        userName = "${state.user.name} · ${business.name}",
                        onLogout = logout
                    )
                }
            }

            UserRole.USUARIO -> {
                val customerVm: CustomerViewModel = viewModel(
                    key = "customer_${state.user.id}",
                    factory = CustomerViewModel.provideFactory(application, state.user)
                )
                UserHomeScreen(customerVm, userName = state.user.name, onLogout = logout)
            }
        }
    }
}

@Composable
private fun BlockedMessage(text: String, onRetry: () -> Unit, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Button(onClick = onRetry) { Text("Volver a revisar") }
        Button(onClick = onLogout) { Text("Cerrar sesión") }
    }
}
