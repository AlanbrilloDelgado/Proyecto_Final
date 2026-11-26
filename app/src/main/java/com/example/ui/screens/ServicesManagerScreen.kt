package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BusinessService
import com.example.ui.viewmodel.AppointmentViewModel

/** Qué se está editando en el diálogo: nuevo (item == null) o existente. */
private data class CatalogEditTarget(val item: BusinessService?, val isAddon: Boolean)

/**
 * Pantalla completa donde el Cliente administra los servicios y complementos de SU negocio.
 * Se abre desde Ajustes > "Servicios del negocio".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesManagerScreen(viewModel: AppointmentViewModel, onClose: () -> Unit) {
    val catalog by viewModel.businessCatalog.collectAsStateWithLifecycle()
    val services = catalog.filter { !it.isAddon }
    val addons = catalog.filter { it.isAddon }
    var editTarget by remember { mutableStateOf<CatalogEditTarget?>(null) }
    var toDelete by remember { mutableStateOf<BusinessService?>(null) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().testTag("services_manager_screen"),
            topBar = {
                TopAppBar(
                    title = { Text("Servicios del negocio", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "Estos son los servicios que verán tus clientes al pedir una cita. " +
                            "Cada negocio tiene los suyos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // --- Servicios principales ---
                item {
                    SectionHeader("Servicios (${services.size})") {
                        editTarget = CatalogEditTarget(null, isAddon = false)
                    }
                }
                if (services.isEmpty()) item { EmptyHint("Aún no tienes servicios. Agrega al menos uno para recibir citas.") }
                items(services, key = { it.id }) { s ->
                    CatalogRow(s, onEdit = { editTarget = CatalogEditTarget(s, false) }, onDelete = { toDelete = s })
                }

                // --- Complementos ---
                item {
                    SectionHeader("Complementos (${addons.size})") {
                        editTarget = CatalogEditTarget(null, isAddon = true)
                    }
                }
                if (addons.isEmpty()) item { EmptyHint("Opcional: extras que se suman a un servicio (ej. lavado, bebida).") }
                items(addons, key = { it.id }) { a ->
                    CatalogRow(a, onEdit = { editTarget = CatalogEditTarget(a, true) }, onDelete = { toDelete = a })
                }
            }
        }
    }

    editTarget?.let { target ->
        CatalogItemDialog(
            target = target,
            onDismiss = { editTarget = null },
            onSave = { name, description, price, minutes ->
                val existing = target.item
                if (existing == null) {
                    viewModel.addCatalogItem(name, description, price, minutes, target.isAddon)
                } else {
                    viewModel.updateCatalogItem(
                        existing.copy(name = name, description = description, price = price, durationMinutes = minutes)
                    )
                }
                editTarget = null
            }
        )
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Eliminar \"${item.name}\"?") },
            text = { Text("Ya no aparecerá para nuevas citas. Las citas que ya lo tienen no cambian.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteCatalogItem(item); toDelete = null }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun SectionHeader(title: String, onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Agregar")
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CatalogRow(item: BusinessService, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.Bold)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "$${formatPrice(item.price)} · " +
                        if (item.isAddon) "+${item.durationMinutes} min" else "${item.durationMinutes} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Editar") }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Formulario para agregar o editar un servicio/complemento, con validaciones. */
@Composable
private fun CatalogItemDialog(
    target: CatalogEditTarget,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, price: Double, minutes: Int) -> Unit
) {
    val item = target.item
    var name by remember { mutableStateOf(item?.name.orEmpty()) }
    var description by remember { mutableStateOf(item?.description.orEmpty()) }
    var price by remember { mutableStateOf(item?.price?.let { formatPrice(it) }.orEmpty()) }
    var minutes by remember { mutableStateOf(item?.durationMinutes?.toString().orEmpty()) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val kind = if (target.isAddon) "complemento" else "servicio"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Nuevo $kind" else "Editar $kind", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; errors = errors - "name" },
                    label = { Text("Nombre") }, singleLine = true,
                    isError = "name" in errors, supportingText = errors["name"]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!target.isAddon) {
                    OutlinedTextField(
                        value = description, onValueChange = { description = it },
                        label = { Text("Descripción (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { v -> price = v.filter { it.isDigit() || it == '.' }; errors = errors - "price" },
                    label = { Text("Precio ($)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = "price" in errors, supportingText = errors["price"]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { v -> minutes = v.filter { it.isDigit() }.take(3); errors = errors - "minutes" },
                    label = { Text(if (target.isAddon) "Minutos extra" else "Duración (minutos)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = "minutes" in errors, supportingText = errors["minutes"]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = price.toDoubleOrNull()
                val m = minutes.toIntOrNull()
                val e = mutableMapOf<String, String>()
                if (name.trim().length < 2) e["name"] = "Escribe el nombre"
                if (p == null || p < 0) e["price"] = "Escribe un precio válido"
                if (m == null) e["minutes"] = "Escribe los minutos"
                else if (!target.isAddon && m < 5) e["minutes"] = "Mínimo 5 minutos"
                else if (m > 600) e["minutes"] = "Máximo 600 minutos"
                if (e.isEmpty()) onSave(name.trim(), description.trim(), p!!, m!!) else errors = e
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun formatPrice(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.US, "%.2f", value)
