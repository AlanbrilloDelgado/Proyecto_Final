package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.components.PermissionsGate
import com.example.ui.screens.AppRoot
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppointmentViewModel
import com.example.ui.viewmodel.SessionViewModel

class MainActivity : ComponentActivity() {

    private val appointmentViewModel: AppointmentViewModel by viewModels {
        AppointmentViewModel.provideFactory(application)
    }

    // Sesión y rol de la persona que usa la app
    private val sessionViewModel: SessionViewModel by viewModels {
        SessionViewModel.provideFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Antes: AdaptiveAppointmentApp directo. Ahora primero se inicia sesión
                    // y AppRoot muestra las pantallas que corresponden a cada rol.
                    AppRoot(
                        sessionViewModel = sessionViewModel,
                        appointmentViewModel = appointmentViewModel
                    )
                    // Pide los permisos al ingresar a la app (en todo momento / solo una vez / nunca)
                    PermissionsGate()
                }
            }
        }
    }
}
