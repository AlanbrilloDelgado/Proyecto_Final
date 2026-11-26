package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.viewmodel.AppointmentViewModel
import java.util.Calendar

/**
 * Selector de fecha.
 * - Solo permite elegir de hoy en adelante (los días pasados aparecen deshabilitados).
 * - [initialDateMillis] es la fecha local; se convierte a UTC porque así trabaja el DatePicker.
 * - [onDateSelected] devuelve la fecha en UTC (el ViewModel la convierte a local).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    // Medianoche UTC de "hoy" según el calendario local
    val todayUtcMidnight = remember {
        AppointmentViewModel.localDateToUtcMidnight(System.currentTimeMillis())
    }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val futureOnly = remember {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis >= todayUtcMidnight

            override fun isSelectableYear(year: Int): Boolean = year >= currentYear
        }
    }

    val initialUtc = AppointmentViewModel.localDateToUtcMidnight(initialDateMillis)
        .coerceAtLeast(todayUtcMidnight)

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialUtc,
        selectableDates = futureOnly
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { onDateSelected(it) }
                    onDismiss()
                },
                enabled = datePickerState.selectedDateMillis != null,
                modifier = Modifier.testTag("date_picker_confirm")
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("date_picker_cancel")) {
                Text(stringResource(R.string.cancel))
            }
        },
        modifier = Modifier.testTag("date_picker_dialog")
    ) {
        DatePicker(state = datePickerState)
    }
}

/**
 * Selector de hora.
 * [validate] recibe (hora, minuto) y devuelve un mensaje de error si ese horario no se puede usar
 * (hora pasada u ocupada). Mientras haya error, el diálogo no se cierra con "Aceptar".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onTimeSelected: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
    validate: (hour: Int, minute: Int) -> String? = { _, _ -> null }
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false
    )

    // Se recalcula cada vez que el usuario mueve la hora o el minuto
    val currentError = validate(timePickerState.hour, timePickerState.minute)
    var triedToConfirm by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.testTag("time_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.select_time),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                TimePicker(state = timePickerState)

                // Aviso en vivo del problema con el horario elegido
                if (currentError != null) {
                    Text(
                        text = currentError,
                        color = MaterialTheme.colorScheme.error,
                        style = if (triedToConfirm) MaterialTheme.typography.bodyMedium
                                else MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("time_picker_error")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("time_picker_cancel")) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            if (currentError != null) {
                                triedToConfirm = true
                            } else {
                                onTimeSelected(timePickerState.hour, timePickerState.minute)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.testTag("time_picker_confirm")
                    ) {
                        Text("Aceptar")
                    }
                }
            }
        }
    }
}
