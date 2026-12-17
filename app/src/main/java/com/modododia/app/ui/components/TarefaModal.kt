package com.modododia.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.modododia.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalNovaTarefa(
    onDismiss: () -> Unit,
    onSalvar: (titulo: String, dataMillis: Long, hora: Int, minuto: Int) -> Unit
) {
    var titulo by remember { mutableStateOf("") }
    var mostrarData by remember { mutableStateOf(false) }
    var mostrarHora by remember { mutableStateOf(false) }
    var dataMillis by remember { mutableStateOf<Long?>(null) }
    var hora by remember { mutableStateOf(19) }
    var minuto by remember { mutableStateOf(0) }
    val formatoDia = remember { SimpleDateFormat("EEE, d 'de' MMM", Locale("pt", "BR")) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = CardSurface,
            border = BorderStroke(1.5.dp, CardBorder),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(CoralSoft, RoundedCornerShape(14.dp))
                            .border(1.dp, CoralBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.EventNote,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Nova tarefa",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Para vocês dois lembrarem juntos 💞",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                PastelTextField(
                    value = titulo,
                    onValueChange = { titulo = it },
                    placeholder = "Título (ex: jantar fora)"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { mostrarData = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.25.dp,
                            if (dataMillis != null) LavenderBorder else CardBorder
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (dataMillis != null) LavenderSoft else CardSurfaceMuted.copy(alpha = 0.6f),
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = LavenderAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dataMillis?.let { formatoDia.format(Date(it)) } ?: "Escolher data",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = { mostrarHora = true },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(46.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.25.dp, ButterBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ButterSoft,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = MonossilabicoAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "%02d:%02d".format(hora, minuto),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.25.dp, CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CardSurface,
                            contentColor = TextSecondary
                        )
                    ) {
                        Text("Cancelar", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }

                    Button(
                        onClick = {
                            val d = dataMillis
                            if (titulo.isNotBlank() && d != null) {
                                onSalvar(titulo.trim(), d, hora, minuto)
                            }
                        },
                        enabled = titulo.isNotBlank() && dataMillis != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralPrimary,
                            contentColor = Color.White,
                            disabledContainerColor = CardSurfaceMuted,
                            disabledContentColor = TextMuted
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp)
                    ) {
                        Text("Salvar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (mostrarData) {
        val estadoData = rememberDatePickerState(
            initialSelectedDateMillis = dataMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { mostrarData = false },
            colors = DatePickerDefaults.colors(containerColor = CardSurface),
            confirmButton = {
                TextButton(onClick = {
                    estadoData.selectedDateMillis?.let { dataMillis = it }
                    mostrarData = false
                }) { Text("OK", color = CoralPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarData = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        ) {
            DatePicker(
                state = estadoData,
                colors = DatePickerDefaults.colors(
                    containerColor = CardSurface,
                    selectedDayContainerColor = CoralPrimary,
                    todayDateBorderColor = CoralPrimary,
                    todayContentColor = CoralPrimary
                )
            )
        }
    }

    if (mostrarHora) {
        val estadoHora = rememberTimePickerState(
            initialHour = hora,
            initialMinute = minuto,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { mostrarHora = false },
            containerColor = CardSurface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    "Que horas? ⏰",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                TimePicker(
                    state = estadoHora,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = CardSurfaceMuted,
                        selectorColor = CoralPrimary,
                        timeSelectorSelectedContainerColor = CoralSoft,
                        timeSelectorUnselectedContainerColor = CardSurfaceMuted,
                        timeSelectorSelectedContentColor = TextPrimary,
                        timeSelectorUnselectedContentColor = TextSecondary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    hora = estadoHora.hour
                    minuto = estadoHora.minute
                    mostrarHora = false
                }) { Text("OK", color = CoralPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarHora = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}
