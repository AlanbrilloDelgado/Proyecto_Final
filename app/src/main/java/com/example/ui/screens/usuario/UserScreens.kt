package com.example.ui.screens.usuario

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Business
import com.example.data.model.SlotStatus
import com.example.data.model.TimeSlot
import com.example.ui.components.AppDatePickerDialog
import com.example.ui.components.BusinessMapCard
import com.example.ui.components.openLocation
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.CustomerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Inicio del rol USUARIO: pestañas "Negocios" y "Mis citas". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserHomeScreen(
    viewModel: CustomerViewModel,
    userName: String,
    onLogout: () -> Unit
) {
    val booking by viewModel.booking.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }

    // Si eligió un negocio se muestra la pantalla de disponibilidad
    val openBusiness = booking.business
    if (openBusiness != null) {
        BusinessBookingScreen(
            viewModel = viewModel,
            business = openBusiness,
            onBack = { viewModel.closeBusiness() },
            onRequested = {
                viewModel.closeBusiness()
                tab = 1
            }
        )
        return
    }

    Scaffold(
        modifier = Modifier.testTag("user_home_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (tab == 0) "Negocios" else "Mis citas", fontWeight = FontWeight.Bold)
                        Text("Hola, $userName", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = onLogout, modifier = Modifier.testTag("user_logout")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Store, contentDescription = null) },
                    label = { Text("Negocios") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.EventNote, contentDescription = null) },
                    label = { Text("Mis citas") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (tab == 0) BusinessListTab(viewModel) else MyAppointmentsTab(viewModel)
        }
    }
}

@Composable
private fun BusinessListTab(viewModel: CustomerViewModel) {
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    if (businesses.isEmpty()) {
        EmptyMessage("Por ahora no hay negocios disponibles")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(businesses, key = { it.id }) { b ->
            // Cada negocio dentro de un cuadro con borde y sombra para que se distinga del fondo
            Card(
                onClick = { viewModel.openBusiness(b) },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("user_business_${b.id}")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(b.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (b.description.isNotBlank()) Text(b.description, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Horario: ${b.getScheduleText()}", style = MaterialTheme.typography.bodySmall)
                    if (b.address.isNotBlank()) Text(b.address, style = MaterialTheme.typography.bodySmall)
                    Text("Ver horarios disponibles →", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun MyAppointmentsTab(viewModel: CustomerViewModel) {
    val mine by viewModel.myAppointments.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    var toCancel by remember { mutableStateOf<Appointment?>(null) }
    val context = LocalContext.current

    if (mine.isEmpty()) {
        EmptyMessage("Aún no has solicitado citas.\nEntra a un negocio para ver sus horarios disponibles.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(mine, key = { it.id }) { appt ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            businesses.firstOrNull { it.id == appt.businessId }?.name ?: "Negocio",
                            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                        )
                        StatusBadge(status = appt.status)
                    }
                    Text(appt.serviceName, style = MaterialTheme.typography.bodyMedium)
                    Text("${appt.getFormattedDate()} · ${appt.getFormattedTime()} · ${appt.durationMinutes} min",
                        style = MaterialTheme.typography.bodySmall)
                    Text("$${appt.totalPrice.toInt()}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    // Botón para llegar al negocio de esta cita
                    val apptBusiness = businesses.firstOrNull { it.id == appt.businessId }
                    if (apptBusiness != null && apptBusiness.hasLocation()) {
                        TextButton(onClick = {
                            openLocation(context, apptBusiness.latitude!!, apptBusiness.longitude!!, apptBusiness.name)
                        }) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cómo llegar")
                        }
                    }
                    if (appt.status == AppointmentStatus.PENDING) {
                        TextButton(onClick = { toCancel = appt }) {
                            Text("Cancelar solicitud", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    toCancel?.let { appt ->
        AlertDialog(
            onDismissRequest = { toCancel = null },
            title = { Text("¿Cancelar solicitud?") },
            text = { Text("Se cancelará tu cita del ${appt.getFormattedDate()} a las ${appt.getFormattedTime()}.") },
            confirmButton = {
                TextButton(onClick = { viewModel.cancelMyAppointment(appt); toCancel = null }) {
                    Text("Sí, cancelar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { toCancel = null }) { Text("No") } }
        )
    }
}

/**
 * Disponibilidad de un negocio: el Usuario elige día y servicio, revisa qué horarios
 * están libres u ocupados y solicita la cita.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusinessBookingScreen(
    viewModel: CustomerViewModel,
    business: Business,
    onBack: () -> Unit,
    onRequested: () -> Unit
) {
    BackHandler { onBack() }
    val booking by viewModel.booking.collectAsStateWithLifecycle()
    val slots by viewModel.daySlots.collectAsStateWithLifecycle()
    val services by viewModel.services.collectAsStateWithLifecycle()
    val selectedService by viewModel.selectedService.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }

    val dateText = remember(booking.dateMillis) {
        SimpleDateFormat("EEEE dd 'de' MMMM yyyy", Locale("es", "MX")).format(Date(booking.dateMillis))
            .replaceFirstChar { it.uppercase() }
    }
    val freeCount = slots.count { it.status == SlotStatus.DISPONIBLE }

    Scaffold(
        modifier = Modifier.testTag("business_booking_screen"),
        topBar = {
            TopAppBar(
                title = { Text(business.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 8.dp, shadowElevation = 8.dp) {
                Button(
                    onClick = { showConfirm = true },
                    enabled = booking.selectedSlot != null && !booking.isSending,
                    shape = RoundedCornerShape(12.dp),
                    // navigationBarsPadding: deja libre la barra de navegación del teléfono (≡ ▢ ◁)
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(50.dp).testTag("user_request_btn")
                ) {
                    if (booking.isSending) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(
                            booking.selectedSlot?.let { "Solicitar cita a las ${it.startLabel}" } ?: "Elige un horario disponible",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BusinessInfoBox(business)

            // 1) Día
            SectionTitle("1. Elige el día")
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(dateText)
            }

            // 2) Servicio (define la duración y por lo tanto qué horarios caben)
            SectionTitle("2. Elige el servicio")
            // Servicios de ESTE negocio (cada negocio tiene los suyos)
            if (services.isEmpty()) {
                Text("Este negocio todavía no tiene servicios disponibles.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            services.forEach { service ->
                val selected = selectedService?.id == service.id
                Surface(
                    onClick = { viewModel.selectService(service) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = { viewModel.selectService(service) })
                        Column(Modifier.weight(1f)) {
                            Text(service.nameEs, fontWeight = FontWeight.SemiBold)
                            Text("${service.durationMinutes} min", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("$${service.basePrice.toInt()}", fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // 3) Horarios del día
            // Título con botón "!" que abre la explicación de los colores
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "3. Horarios ($freeCount disponibles)",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showLegend = true },
                    modifier = Modifier.testTag("slots_legend_btn")
                ) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = "¿Qué significan los colores?",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (slots.isEmpty()) {
                Text(
                    if (services.isEmpty()) "No hay horarios porque el negocio aún no registra servicios."
                    else "Este servicio no cabe en el horario de atención de este día.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slots.forEach { slot -> SlotChip(slot, booking.selectedSlot == slot) { viewModel.selectSlot(slot) } }
                }
                if (freeCount == 0) {
                    Text("No quedan horarios libres este día. Prueba con otro día.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedTextField(
                value = booking.notes,
                onValueChange = viewModel::updateNotes,
                label = { Text("Notas para el negocio (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Hasta abajo: cuadro con el mapa (OpenStreetMap). Al tocarlo abre la ubicación
            if (business.hasLocation()) {
                SectionTitle("¿Dónde está?")
                BusinessMapCard(business)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDateMillis = booking.dateMillis,
            onDateSelected = { viewModel.selectDate(it) },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showLegend) {
        SlotLegendDialog(onDismiss = { showLegend = false })
    }

    if (showConfirm) {
        val slot = booking.selectedSlot
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Confirmar solicitud") },
            text = {
                Text("${selectedService?.nameEs.orEmpty()}\n$dateText a las ${slot?.startLabel}\n" +
                    "Total: $${selectedService?.basePrice?.toInt() ?: 0}\n\nEl negocio confirmará tu cita.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    viewModel.requestAppointment(onSuccess = onRequested)
                }, modifier = Modifier.testTag("user_confirm_request")) { Text("Enviar solicitud") }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancelar") } }
        )
    }
}

/** Cuadro con los datos del negocio en la pantalla de horarios. */
@Composable
private fun BusinessInfoBox(business: Business) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("booking_business_box")
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(business.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (business.description.isNotBlank()) Text(business.description,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Horario de atención: ${business.getScheduleText()}", style = MaterialTheme.typography.bodyMedium)
            if (business.address.isNotBlank()) Text("Dirección: ${business.address}", style = MaterialTheme.typography.bodySmall)
            if (business.phone.isNotBlank()) Text("Teléfono: ${business.phone}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Explicación de los colores de los horarios (se abre con el botón "!"). */
@Composable
private fun SlotLegendDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null) },
        title = { Text("¿Qué significan los horarios?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendRow(TimeSlot(10, 0, SlotStatus.DISPONIBLE), false,
                    "Verde: desocupado, puedes elegirlo")
                LegendRow(TimeSlot(10, 0, SlotStatus.DISPONIBLE), true,
                    "Con palomita: el horario que elegiste")
                LegendRow(TimeSlot(10, 0, SlotStatus.OCUPADO), false,
                    "Gris: ocupado por otra cita")
                LegendRow(TimeSlot(10, 0, SlotStatus.PASADO), false,
                    "Gris y tachado: esa hora ya pasó")
                Text(
                    "Los horarios dependen del servicio elegido: los servicios largos necesitan más tiempo libre.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Entendido") } }
    )
}

@Composable
private fun LegendRow(example: TimeSlot, selected: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(110.dp)) { SlotChip(example, selected, onClick = {}) }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SlotChip(slot: TimeSlot, selected: Boolean, onClick: () -> Unit) {
    val available = slot.status == SlotStatus.DISPONIBLE
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = available,
        label = {
            Text(
                slot.startLabel,
                textDecoration = if (slot.status == SlotStatus.PASADO)
                    androidx.compose.ui.text.style.TextDecoration.LineThrough else null
            )
        },
        // Palomita en el horario elegido
        leadingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = androidx.compose.ui.graphics.Color(0xFFD1FAE5),          // verde: desocupado
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,          // gris: ocupado / pasado
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
        )
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun EmptyMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
