package com.example.ui.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.AuthRepository
import com.example.data.validation.Validators
import com.example.ui.viewmodel.SessionViewModel

/** Alterna entre "Iniciar sesión" y "Crear cuenta". */
@Composable
fun AuthFlow(sessionViewModel: SessionViewModel) {
    var showRegister by rememberSaveable { mutableStateOf(false) }
    if (showRegister) {
        RegisterScreen(sessionViewModel, onGoToLogin = {
            sessionViewModel.resetRegisterForm()
            showRegister = false
        })
    } else {
        LoginScreen(sessionViewModel, onGoToRegister = { showRegister = true })
    }
}

@Composable
fun LoginScreen(viewModel: SessionViewModel, onGoToRegister: () -> Unit) {
    val form by viewModel.login.collectAsStateWithLifecycle()

    AuthScaffold(title = "Iniciar sesión", subtitle = "Agenda y administra tus citas") {
        AuthField(
            value = form.email, onChange = viewModel::onLoginEmailChange,
            label = "Correo electrónico", icon = Icons.Default.Email,
            keyboardType = KeyboardType.Email, tag = "login_email"
        )
        PasswordField(
            value = form.password, onChange = viewModel::onLoginPasswordChange,
            label = "Contraseña", tag = "login_password"
        )
        form.error?.let { ErrorText(it) }

        PrimaryButton("Entrar", form.isLoading, "login_submit") { viewModel.submitLogin() }

        TextButton(onClick = onGoToRegister, modifier = Modifier.testTag("go_to_register")) {
            Text("¿No tienes cuenta? Crear una cuenta")
        }

        // Cuentas de prueba para revisar cada rol
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Cuentas de prueba", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text("Administrador: ${AuthRepository.SEED_ADMIN_EMAIL} / ${AuthRepository.SEED_ADMIN_PASSWORD}", style = MaterialTheme.typography.bodySmall)
                Text("Cliente (barbería): ${AuthRepository.SEED_CLIENTE_EMAIL} / ${AuthRepository.SEED_CLIENTE_PASSWORD}", style = MaterialTheme.typography.bodySmall)
                Text("Usuario: ${AuthRepository.SEED_USUARIO_EMAIL} / ${AuthRepository.SEED_USUARIO_PASSWORD}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun RegisterScreen(viewModel: SessionViewModel, onGoToLogin: () -> Unit) {
    BackHandler { onGoToLogin() }
    val form by viewModel.register.collectAsStateWithLifecycle()

    AuthScaffold(title = "Crear cuenta", subtitle = "Regístrate para solicitar citas en los negocios") {
        AuthField(form.name, viewModel::onRegisterNameChange, "Nombre completo", Icons.Default.Person,
            error = form.nameError, tag = "register_name")
        AuthField(form.email, viewModel::onRegisterEmailChange, "Correo electrónico", Icons.Default.Email,
            keyboardType = KeyboardType.Email, error = form.emailError, tag = "register_email")
        AuthField(form.phone, viewModel::onRegisterPhoneChange, "Teléfono (10 dígitos)", Icons.Default.Phone,
            keyboardType = KeyboardType.Number,
            error = form.phoneError,
            helper = "${form.phone.length}/${Validators.PHONE_LENGTH} dígitos",
            tag = "register_phone")
        PasswordField(form.password, viewModel::onRegisterPasswordChange, "Contraseña",
            error = form.passwordError,
            helper = "Mínimo ${Validators.MIN_PASSWORD_LENGTH} caracteres, con letras y números",
            tag = "register_password")
        PasswordField(form.confirmPassword, viewModel::onRegisterConfirmChange, "Confirmar contraseña",
            error = form.confirmError, tag = "register_confirm")
        form.generalError?.let { ErrorText(it) }

        PrimaryButton("Crear cuenta", form.isLoading, "register_submit") { viewModel.submitRegister() }

        TextButton(onClick = onGoToLogin, modifier = Modifier.testTag("go_to_login")) {
            Text("¿Ya tienes cuenta? Inicia sesión")
        }
    }
}

// --- Componentes compartidos de las pantallas de acceso ---

@Composable
private fun AuthScaffold(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Respeta la barra de estado (hora, batería), la barra de navegación y el teclado
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Icon(
            Icons.Default.CalendarMonth, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp)
        )
        Text("CitaFácil", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            subtitle, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) { content() }
    }
}

@Composable
internal fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null,
    helper: String? = null,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        isError = error != null,
        supportingText = (error ?: helper)?.let { { Text(it) } },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

@Composable
internal fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String? = null,
    helper: String? = null,
    tag: String
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña"
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isError = error != null,
        supportingText = (error ?: helper)?.let { { Text(it) } },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PrimaryButton(text: String, loading: Boolean, tag: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag(tag)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(text, fontWeight = FontWeight.Bold)
        }
    }
}
