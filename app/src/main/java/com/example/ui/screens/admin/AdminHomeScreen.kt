package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Business
import com.example.data.model.User
import com.example.data.validation.Validators
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.BusinessFormState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHomeScreen(
    viewModel: AdminViewModel,
    adminName: String,
    onLogout: () -> Unit
) {
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = Modifier.testTag("admin_home_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Panel de Administrador", fontWeight = FontWeight.Bold)
                        Text(adminName, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = onLogout, modifier = Modifier.testTag("admin_logout")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                    }
                }
            )
        },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.openCreateForm() },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nuevo negocio", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("admin_new_business")
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Negocios (${businesses.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Cuentas (${users.size})") })
            }
            if (tab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(businesses, key = { it.id }) { b ->
                        BusinessAdminCard(
                            business = b,
                            owner = users.firstOrNull { it.businessId == b.id },
                            onEdit = { viewModel.openEditForm(b) },
                            onToggleActive = { viewModel.setActive(b, it) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(users, key = { it.id }) { u ->
                        UserRow(u, businesses.firstOrNull { it.id == u.businessId }?.name)
                    }
                }
            }
        }
    }

    form?.let { BusinessFormDialog(it, viewModel) }
}

@Composable
private fun BusinessAdminCard(
    business: Business,
    owner: User?,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit
) {
    // Cada negocio dentro de un cuadro con borde y sombra (mismo estilo que la vista del Usuario)
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("admin_business_${business.id}")
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(business.name, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Switch(checked = business.isActive, onCheckedChange = onToggleActive)
            }
            if (business.description.isNotBlank()) {
                Text(business.description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Horario: ${business.getScheduleText()}", style = MaterialTheme.typography.bodySmall)
            if (business.address.isNotBlank()) Text("Dirección: ${business.address}", style = MaterialTheme.typography.bodySmall)
            if (business.phone.isNotBlank()) Text("Teléfono: ${business.phone}", style = MaterialTheme.typography.bodySmall)
            Text(
                if (business.hasLocation()) "Ubicación: ${business.latitude}, ${business.longitude}"
                else "Ubicación: sin registrar (no se mostrará el mapa)",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Dueño (Cliente): ${owner?.let { "${it.name} · ${it.email}" } ?: "sin asignar"}",
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(
                if (business.isActive) "Visible para los usuarios" else "Oculto para los usuarios",
                style = MaterialTheme.typography.labelSmall,
                color = if (business.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            OutlinedButton(onClick = onEdit, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Editar")
            }
        }
    }
}

@Composable
private fun UserRow(user: User, businessName: String?) {
    // Cada cuenta también en un cuadro con borde
    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(user.name, fontWeight = FontWeight.Bold)
            Text(user.email, style = MaterialTheme.typography.bodySmall)
            Text(
                user.role.displayNameEs + (businessName?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun BusinessFormDialog(form: BusinessFormState, viewModel: AdminViewModel) {
    AlertDialog(
        onDismissRequest = { if (!form.isSaving) viewModel.closeForm() },
        title = { Text(if (form.isEditing) "Editar negocio" else "Nuevo negocio", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FormField("Nombre del negocio", form.name, form.errors["name"]) { v ->
                    viewModel.updateForm("name") { it.copy(name = v) }
                }
                FormField("Descripción", form.description, null) { v ->
                    viewModel.updateForm("description") { it.copy(description = v) }
                }
                FormField("Dirección", form.address, null) { v ->
                    viewModel.updateForm("address") { it.copy(address = v) }
                }
                FormField(
                    "Teléfono (10 dígitos)", form.phone, form.errors["phone"],
                    keyboardType = KeyboardType.Number
                ) { v -> viewModel.updateForm("phone") { it.copy(phone = Validators.cleanPhone(v)) } }

                Text("Horario de atención", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                HourStepper("Abre", form.openHour) { h -> viewModel.updateForm("hours") { it.copy(openHour = h) } }
                HourStepper("Cierra", form.closeHour) { h -> viewModel.updateForm("hours") { it.copy(closeHour = h) } }
                form.errors["hours"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                Text("Ubicación para el mapa (opcional)", style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Text("Tip: en el mapa, deja presionado el lugar y copia los números (ej. 20.1178, -101.2126).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FormField("Latitud", form.latitude, form.errors["latitude"], keyboardType = KeyboardType.Decimal) { v ->
                    viewModel.updateForm("latitude") { it.copy(latitude = v.trim()) }
                }
                FormField("Longitud", form.longitude, form.errors["longitude"], keyboardType = KeyboardType.Decimal) { v ->
                    viewModel.updateForm("longitude") { it.copy(longitude = v.trim()) }
                }

                if (!form.isEditing) {
                    Text("Cuenta del dueño (rol Cliente)", style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    FormField("Nombre del dueño", form.ownerName, form.errors["ownerName"]) { v ->
                        viewModel.updateForm("ownerName") { it.copy(ownerName = v) }
                    }
                    FormField("Correo del dueño", form.ownerEmail, form.errors["ownerEmail"],
                        keyboardType = KeyboardType.Email) { v ->
                        viewModel.updateForm("ownerEmail") { it.copy(ownerEmail = v.replace(" ", "")) }
                    }
                    FormField("Contraseña inicial", form.ownerPassword, form.errors["ownerPassword"],
                        keyboardType = KeyboardType.Password, isPassword = true) { v ->
                        viewModel.updateForm("ownerPassword") { it.copy(ownerPassword = v) }
                    }
                }
                form.generalError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.saveForm() }, enabled = !form.isSaving,
                modifier = Modifier.testTag("admin_save_business")) {
                Text(if (form.isEditing) "Guardar" else "Crear negocio")
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.closeForm() }, enabled = !form.isSaving) { Text("Cancelar") }
        }
    )
}

@Composable
private fun FormField(
    label: String,
    value: String,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation()
                               else androidx.compose.ui.text.input.VisualTransformation.None,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Selector simple de hora en punto (0–24) con botones - / +. */
@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(56.dp))
        IconButton(onClick = { onChange((hour - 1).coerceAtLeast(0)) }) {
            Icon(Icons.Default.Remove, contentDescription = "Restar una hora")
        }
        Text(Business.formatHour(hour), fontWeight = FontWeight.Bold, modifier = Modifier.width(80.dp))
        IconButton(onClick = { onChange((hour + 1).coerceAtMost(24)) }) {
            Icon(Icons.Default.Add, contentDescription = "Sumar una hora")
        }
    }
}
