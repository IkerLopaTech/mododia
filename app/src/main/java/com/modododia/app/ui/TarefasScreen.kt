package com.modododia.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.ModoDoDiaApp
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.TarefaFire
import com.modododia.app.data.TarefaRepository
import com.modododia.app.monitor.MonitorParceiro
import com.modododia.app.ui.components.ModalNovaTarefa
import com.modododia.app.ui.components.PastelBadgePill
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.components.PastelPillButton
import com.modododia.app.ui.theme.*
import com.modododia.app.util.Agenda
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FiltroTarefas(val rotulo: String) {
    TODAS("Todas"),
    PENDENTES("Pendentes"),
    FEITAS("Feitas")
}

@Composable
fun TarefasScreen(meuNome: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }
    val formatoDia = remember { SimpleDateFormat("EEE, d 'de' MMM", Locale("pt", "BR")) }

    var casalId by remember { mutableStateOf("") }
    var tarefas by remember { mutableStateOf<List<TarefaFire>>(emptyList()) }
    var filtro by remember { mutableStateOf(FiltroTarefas.TODAS) }
    var mostrarModal by remember { mutableStateOf(false) }
    var tarefaParaExcluir by remember { mutableStateOf<TarefaFire?>(null) }
    var agora by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(uid) {
        if (uid.isEmpty()) return@LaunchedEffect
        casalId = CasalRepository.obterCasalId(context) ?: ""
    }

    LaunchedEffect(casalId) {
        if (casalId.isEmpty()) return@LaunchedEffect
        TarefaRepository.observarTarefas(casalId) { lista ->
            tarefas = lista
            // Tarefa visível na tela não precisa virar notificação depois.
            if (ModoDoDiaApp.emPrimeiroPlano && lista.isNotEmpty()) {
                scope.launch { MonitorParceiro.marcarTarefasVistas(context, lista.map { it.id }) }
            }
        }
    }

    // mantém "próxima ocorrência" atualizada
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            agora = System.currentTimeMillis()
        }
    }

    val ordenadas = tarefas.sortedWith(
        compareBy<TarefaFire> { it.concluida }
            .thenBy { Agenda.proximaOcorrencia(it, agora) ?: it.dataHoraMillis }
    )
    val pendentes = ordenadas.count { !it.concluida }
    val filtradas = when (filtro) {
        FiltroTarefas.TODAS -> ordenadas
        FiltroTarefas.PENDENTES -> ordenadas.filter { !it.concluida }
        FiltroTarefas.FEITAS -> ordenadas.filter { it.concluida }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(ButterSoft, RoundedCornerShape(14.dp))
                        .border(1.25.dp, ButterBorder, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.EventNote,
                        contentDescription = null,
                        tint = MonossilabicoAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Agenda de Tarefas",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Planos compartilhados",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }

            PastelBadgePill(
                text = when (pendentes) {
                    0 -> "Tudo em dia ✨"
                    1 -> "1 pendente"
                    else -> "$pendentes pendentes"
                },
                bgColor = if (pendentes == 0) MintSoft else CoralSoft,
                borderColor = if (pendentes == 0) MintBorder else CoralBorder,
                textColor = if (pendentes == 0) MintAccent else TagarelaAccent
            )
        }

        PastelPillButton(
            text = "Nova tarefa",
            onClick = { mostrarModal = true },
            height = 48.dp,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        if (ordenadas.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FiltroTarefas.entries.forEach { item ->
                    val ativo = filtro == item
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (ativo) LavenderSoft else CardSurface, CircleShape)
                            .border(
                                width = 1.25.dp,
                                color = if (ativo) LavenderBorder else CardBorder,
                                shape = CircleShape
                            )
                            .clickable { filtro = item }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = item.rotulo,
                            fontSize = 12.sp,
                            fontWeight = if (ativo) FontWeight.Bold else FontWeight.Medium,
                            color = if (ativo) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }

        if (filtradas.isEmpty()) {
            CartaoSemTarefas(temFiltro = ordenadas.isNotEmpty())
        } else {
            filtradas.forEach { tarefa ->
                CartaoTarefa(
                    tarefa = tarefa,
                    quando = Agenda.proximaOcorrencia(tarefa, agora) ?: tarefa.dataHoraMillis,
                    formatoDia = formatoDia,
                    onConcluir = {
                        scope.launch {
                            TarefaRepository.alternarConcluida(
                                casalId,
                                tarefa.id,
                                !tarefa.concluida,
                                meuNome
                            )
                        }
                    },
                    onExcluir = { tarefaParaExcluir = tarefa }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }

    if (mostrarModal) {
        ModalNovaTarefa(
            onDismiss = { mostrarModal = false },
            onSalvar = { titulo, dataMillis, hora, minuto ->
                scope.launch {
                    withContext(Dispatchers.Default) {
                        val millis = Agenda.millisDoDiaEscolhido(dataMillis, hora, minuto)
                        TarefaRepository.salvarTarefa(
                            casalId,
                            TarefaFire(
                                titulo = titulo,
                                dataHoraMillis = millis,
                                hora = hora,
                                minuto = minuto,
                                recorrente = "nenhuma",
                                dataInicioMillis = millis,
                                atribuidoPara = "ambos",
                                criadoPor = meuNome
                            )
                        )
                    }
                    mostrarModal = false
                    Toast.makeText(context, "Tarefa criada! 🗓️", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    tarefaParaExcluir?.let { tarefa ->
        AlertDialog(
            onDismissRequest = { tarefaParaExcluir = null },
            containerColor = CardSurface,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text("Excluir tarefa?", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "“${tarefa.titulo}” será removida para vocês dois.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    tarefaParaExcluir = null
                    scope.launch { TarefaRepository.deletarTarefa(casalId, tarefa.id) }
                }) {
                    Text("Excluir", color = CoralPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { tarefaParaExcluir = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CartaoTarefa(
    tarefa: TarefaFire,
    quando: Long,
    formatoDia: SimpleDateFormat,
    onConcluir: () -> Unit,
    onExcluir: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (tarefa.concluida) CardSurfaceMuted.copy(alpha = 0.6f) else CardSurface,
        border = BorderStroke(1.25.dp, if (tarefa.concluida) MintBorder else CardBorder),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox flat arredondado
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (tarefa.concluida) MintSoft else CardSurface, CircleShape)
                    .border(
                        width = 1.5.dp,
                        color = if (tarefa.concluida) MintAccent else CoralBorder,
                        shape = CircleShape
                    )
                    .clickable(onClick = onConcluir),
                contentAlignment = Alignment.Center
            ) {
                if (tarefa.concluida) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Concluída",
                        tint = MintAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tarefa.titulo,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tarefa.concluida) TextSecondary else TextPrimary,
                    textDecoration = if (tarefa.concluida) TextDecoration.LineThrough else null
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PastelBadgePill(
                        text = "${formatoDia.format(Date(quando))} • %02d:%02d".format(
                            tarefa.hora,
                            tarefa.minuto
                        ),
                        bgColor = if (tarefa.concluida) CardSurface else LavenderSoft,
                        borderColor = if (tarefa.concluida) CardBorder else LavenderBorder,
                        textColor = TextSecondary
                    )

                    if (tarefa.recorrente != "nenhuma") {
                        PastelBadgePill(
                            text = rotuloRecorrencia(tarefa.recorrente),
                            bgColor = ButterSoft,
                            borderColor = ButterBorder,
                            textColor = MonossilabicoAccent,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    tint = MonossilabicoAccent,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        )
                    }
                }

                if (tarefa.concluida && tarefa.concluidaPor.isNotBlank()) {
                    PastelBadgePill(
                        text = "✓ Feito por ${tarefa.concluidaPor}",
                        bgColor = MintSoft,
                        borderColor = MintBorder,
                        textColor = MintAccent
                    )
                }
            }

            IconButton(onClick = onExcluir) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir tarefa",
                    tint = TextMuted
                )
            }
        }
    }
}

@Composable
private fun CartaoSemTarefas(temFiltro: Boolean) {
    PastelCard(
        containerColor = CardSurface,
        borderColor = CardBorder,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(ButterSoft, RoundedCornerShape(18.dp))
                    .border(1.25.dp, ButterBorder, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = if (temFiltro) "✨" else "🌷", fontSize = 24.sp)
            }
            Text(
                text = if (temFiltro) "Nenhuma tarefa neste filtro" else "Nada agendado ainda",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = if (temFiltro) "Toque em outro filtro acima para ver." else "Toque em “Nova tarefa” para começar.",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

private fun rotuloRecorrencia(r: String): String = when (r) {
    "diaria" -> "Diária"
    "semanal" -> "Semanal"
    "mensal" -> "Mensal"
    else -> "Nenhuma"
}
