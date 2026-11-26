package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.local.AppPreferences
import com.example.data.local.PermissionChoice

/**
 * Permisos que la app solicita en tiempo de ejecución.
 * - POST_NOTIFICATIONS (Android 13+): recordatorios y avisos de citas.
 * Si en el futuro se necesitan más (cámara, contactos...), solo se agregan a esta lista
 * y al AndroidManifest.xml.
 */
fun requiredRuntimePermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        emptyArray() // En Android 12 o menor estas notificaciones no requieren permiso en tiempo de ejecución
    }

fun hasAllPermissions(context: Context): Boolean =
    requiredRuntimePermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

/** Abre la pantalla de información de la app en Ajustes del sistema (ahí están los permisos). */
fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private enum class PermissionDialog { NONE, ASK, GO_TO_SETTINGS }

/**
 * Se coloca una sola vez al iniciar la app (en MainActivity).
 *
 * Flujo:
 *  1. Al entrar se muestra un diálogo con 3 opciones:
 *     - "Permitir en todo momento": pide el permiso al sistema y guarda la elección
 *       (no se vuelve a preguntar mientras el permiso siga activo).
 *     - "Permitir solo una vez": pide el permiso al sistema solo para esta sesión;
 *       la próxima vez que se abra la app se vuelve a preguntar.
 *     - "Nunca": se guarda la elección y se muestra un diálogo con el botón
 *       "Ir a Ajustes" que abre los permisos de la app en el sistema.
 *  2. Si el sistema bloqueó el permiso (el usuario lo negó varias veces), también se
 *     manda a Ajustes porque Android ya no muestra su propio diálogo.
 *  3. Al regresar de Ajustes se vuelve a revisar; si ya se activó, se guarda como "en todo momento".
 */
@Composable
fun PermissionsGate() {
    val context = LocalContext.current
    val preferences = remember { AppPreferences(context) }

    // rememberSaveable: la decisión de esta sesión sobrevive a rotaciones de pantalla
    var handledThisSession by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(PermissionDialog.NONE) }
    var rememberAlways by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            if (rememberAlways) preferences.permissionChoice = PermissionChoice.ALWAYS
            dialog = PermissionDialog.NONE
        } else {
            // Si Android ya no mostrará su diálogo ("no volver a preguntar"), solo queda ir a Ajustes
            val activity = context.findActivity()
            val blockedBySystem = activity != null && results.keys.any { permission ->
                results[permission] == false &&
                    !activity.shouldShowRequestPermissionRationale(permission)
            }
            dialog = if (blockedBySystem) PermissionDialog.GO_TO_SETTINGS else PermissionDialog.NONE
        }
    }

    fun requestSystemPermissions(always: Boolean) {
        rememberAlways = always
        handledThisSession = true
        val permissions = requiredRuntimePermissions()
        if (permissions.isEmpty() || hasAllPermissions(context)) {
            // Android 12 o menor, o ya concedidos: no hay diálogo del sistema que mostrar
            if (always) preferences.permissionChoice = PermissionChoice.ALWAYS
            dialog = PermissionDialog.NONE
        } else {
            dialog = PermissionDialog.NONE
            launcher.launch(permissions)
        }
    }

    // Decide qué mostrar al entrar a la app
    LaunchedEffect(Unit) {
        if (handledThisSession) return@LaunchedEffect
        val granted = hasAllPermissions(context)
        dialog = when (preferences.permissionChoice) {
            PermissionChoice.ALWAYS ->
                // Si los quitó desde Ajustes, se vuelve a preguntar
                if (granted) PermissionDialog.NONE else PermissionDialog.ASK
            PermissionChoice.NEVER ->
                if (granted) PermissionDialog.NONE else PermissionDialog.GO_TO_SETTINGS
            PermissionChoice.NOT_ASKED -> PermissionDialog.ASK
        }
    }

    // Al volver de Ajustes del sistema, revisar si ya se activaron
    LifecycleResumeEffect(Unit) {
        val granted = hasAllPermissions(context)
        if (granted && dialog == PermissionDialog.GO_TO_SETTINGS) {
            preferences.permissionChoice = PermissionChoice.ALWAYS
            dialog = PermissionDialog.NONE
            handledThisSession = true
        }
        onPauseOrDispose { }
    }

    when (dialog) {
        PermissionDialog.ASK -> AlertDialog(
            onDismissRequest = { /* Obliga a elegir una opción */ },
            icon = { Icon(Icons.Default.Security, contentDescription = null) },
            title = { Text("Permisos de la aplicación", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Para funcionar correctamente, la app necesita tu permiso para:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enviarte notificaciones y recordatorios de tus citas")
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = { requestSystemPermissions(always = true) },
                        modifier = Modifier.fillMaxWidth().testTag("perm_allow_always")
                    ) { Text("Permitir en todo momento") }

                    OutlinedButton(
                        onClick = { requestSystemPermissions(always = false) },
                        modifier = Modifier.fillMaxWidth().testTag("perm_allow_once")
                    ) { Text("Permitir solo una vez") }

                    TextButton(
                        onClick = {
                            preferences.permissionChoice = PermissionChoice.NEVER
                            handledThisSession = true
                            dialog = PermissionDialog.GO_TO_SETTINGS
                        },
                        modifier = Modifier.fillMaxWidth().testTag("perm_never")
                    ) { Text("Nunca", color = MaterialTheme.colorScheme.error) }
                }
            }
        )

        PermissionDialog.GO_TO_SETTINGS -> AlertDialog(
            onDismissRequest = { dialog = PermissionDialog.NONE },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Permisos desactivados", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Sin estos permisos la app no podrá avisarte de tus citas. " +
                        "Puedes activarlos cuando quieras desde Ajustes > Permisos > Notificaciones."
                )
            },
            confirmButton = {
                Button(
                    onClick = { openAppSettings(context) },
                    modifier = Modifier.testTag("perm_go_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ir a Ajustes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dialog = PermissionDialog.NONE },
                    modifier = Modifier.testTag("perm_dismiss")
                ) { Text("Ahora no") }
            }
        )

        PermissionDialog.NONE -> Unit
    }
}

/**
 * Tarjeta para la pantalla de Configuración: muestra si los permisos están activos
 * y siempre ofrece el botón para abrir los Ajustes del sistema.
 */
@Composable
fun PermissionsSettingsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAllPermissions(context)) }

    // Se actualiza al volver de Ajustes del sistema
    LifecycleResumeEffect(Unit) {
        granted = hasAllPermissions(context)
        onPauseOrDispose { }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth().testTag("settings_permissions_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Permisos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (granted) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (granted) "Notificaciones: permitidas" else "Notificaciones: desactivadas",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = { openAppSettings(context) },
                modifier = Modifier.fillMaxWidth().testTag("settings_open_permissions_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Administrar permisos en Ajustes", fontWeight = FontWeight.Bold)
            }
        }
    }
}
