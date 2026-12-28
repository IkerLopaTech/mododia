package com.modododia.app.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.modododia.app.EstadoDia
import com.modododia.app.ModoDoDiaApp
import com.modododia.app.alarme.AlarmeService
import com.modododia.app.alarme.DespertadorReceiver
import com.modododia.app.data.AlarmeRepository
import com.modododia.app.data.CacheParceiro
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.data.StatusDiaFire
import com.modododia.app.data.StatusRepository
import com.modododia.app.data.TarefaFire
import com.modododia.app.data.TarefaRepository
import com.modododia.app.data.VistoParceiro
import com.modododia.app.monitor.MonitorParceiro
import com.modododia.app.ui.components.ModalAlarme
import com.modododia.app.ui.components.ModalNovaTarefa
import com.modododia.app.ui.components.MoodCardOption
import com.modododia.app.ui.components.PastelBadgePill
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.components.PastelPillButton
import com.modododia.app.ui.components.PastelTextField
import com.modododia.app.ui.theme.*
import com.modododia.app.util.Agenda
import com.modododia.app.util.avatarEstado
import com.modododia.app.widget.CoupleWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val NOTA_MAX = 40
private val RECADOS_RAPIDOS = listOf(
    "Em reunião",
    "Estudando",
    "No trânsito",
    "Com sono",
    "Com saudade",
    "No café"
)

@Composable
fun HomeScreen(
    meuNome: String,
    @Suppress("UNUSED_PARAMETER") onDesparear: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }

    var casalId by remember { mutableStateOf("") }
    var meuEstado by remember { mutableStateOf<EstadoDia?>(null) }
    var minhaNota by remember { mutableStateOf("") }
    var notaSalva by remember { mutableStateOf("") }
    var statusParceiro by remember { mutableStateOf<StatusDiaFire?>(null) }
    var nomeParceiro by remember { mutableStateOf("") }
    var estiloParceiro by remember { mutableStateOf(EstiloAvatar.MULHER) }
    var tarefas by remember { mutableStateOf<List<TarefaFire>>(emptyList()) }
    var estilo by remember { mutableStateOf(EstiloAvatar.MULHER) }
    var mostrarModal by remember { mutableStateOf(false) }
    var mostrarModalAlarme by remember { mutableStateOf(false) }
    var enviandoAlarme by remember { mutableStateOf(false) }
    var agora by remember { mutableStateOf(System.currentTimeMillis()) }
    val formatoDia = remember { SimpleDateFormat("EEE, d 'de' MMM", Locale("pt", "BR")) }

    // ---------- dados ----------
    DisposableEffect(uid) {
        if (uid.isEmpty()) return@DisposableEffect onDispose {}
        var perfilListener: com.google.firebase.firestore.ListenerRegistration? = null
        var alarmeListener: com.google.firebase.firestore.ListenerRegistration? = null
        val job = scope.launch {
            estilo = PreferenciasRepository.obterEstilo(context)
            val cid = CasalRepository.obterCasalId(context) ?: return@launch
            casalId = cid

            val parceiroUid = CasalRepository.obterParceiroUid(uid, cid)
            val perfil = CasalRepository.obterPerfilParceiro(parceiroUid)
            nomeParceiro = perfil.nome
            estiloParceiro = perfil.estilo

            // Escuta alarmes não processados do parceiro em tempo real e agenda o despertador nativo.
            alarmeListener = AlarmeRepository.observarAlarmesNaoProcessados(context, cid, uid) { alarme ->
                scope.launch {
                    DespertadorReceiver.agendar(
                        context = context,
                        triggerAtMillis = alarme.dataHoraMillis,
                        deNome = alarme.deNome,
                        casalId = cid,
                        alarmeId = alarme.id
                    )
                    AlarmeRepository.marcarAlarmeAgendado(context, alarme.id)
                }
            }


            perfilListener = CasalRepository.observarPerfilParceiro(parceiroUid) { atualizado ->
                nomeParceiro = atualizado.nome
                estiloParceiro = atualizado.estilo
                val atual = statusParceiro
                if (atual != null) {
                    scope.launch {
                        PreferenciasRepository.salvarCacheParceiro(
                            context,
                            CacheParceiro(
                                estado = atual.estado,
                                nota = atual.nota,
                                atualizadoEm = atual.atualizadoEm,
                                nome = atualizado.nome,
                                estilo = atualizado.estilo.name
                            )
                        )
                        CoupleWidget.atualizar(context)
                    }
                }
            }

            val meu = StatusRepository.obterStatusHoje(cid, uid)
            meuEstado = meu?.estado?.toEstadoDia()
            minhaNota = meu?.nota ?: ""
            notaSalva = minhaNota

            StatusRepository.observarStatusHoje(cid, uid, parceiroUid) { meuUpdate, parceiroUpdate ->
                meuUpdate?.let {
                    meuEstado = it.estado.toEstadoDia()
                    // Não sobrescreve o que a pessoa está digitando: só adota a nota
                    // remota quando não há edição pendente.
                    if (minhaNota == notaSalva) {
                        minhaNota = it.nota
                    }
                    notaSalva = it.nota
                }
                statusParceiro = parceiroUpdate

                // Mantém o widget sempre com o último status e perfil do parceiro.
                val cache = parceiroUpdate
                scope.launch {
                    if (cache == null) {
                        PreferenciasRepository.limparCacheParceiro(context)
                    } else {
                        PreferenciasRepository.salvarCacheParceiro(
                            context,
                            CacheParceiro(
                                estado = cache.estado,
                                nota = cache.nota,
                                atualizadoEm = cache.atualizadoEm,
                                nome = nomeParceiro,
                                estilo = estiloParceiro.name
                            )
                        )
                        // App aberto = a pessoa está vendo o status agora, então não
                        // precisa notificar depois sobre esta mesma mudança.
                        if (ModoDoDiaApp.emPrimeiroPlano) {
                            PreferenciasRepository.salvarVisto(
                                context,
                                VistoParceiro(
                                    StatusRepository.chaveDiaHoje(),
                                    cache.estado,
                                    cache.nota
                                )
                            )
                        }
                    }
                    CoupleWidget.atualizar(context)
                }
            }
        }
        onDispose {
            job.cancel()
            perfilListener?.remove()
            alarmeListener?.remove()
        }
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

    // tick para o "atualizado há X"
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            agora = System.currentTimeMillis()
        }
    }

    // permissão de notificações (Android 13+) e token FCM
    val permissaoNotif = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            permissaoNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uid, casalId) {
        if (uid.isEmpty() || casalId.isEmpty()) return@LaunchedEffect
        try {
            val meuEstiloLocal = PreferenciasRepository.obterEstilo(context)
            val token = FirebaseMessaging.getInstance().token.await()
            FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(uid)
                .set(
                    mapOf(
                        "fcmToken" to token,
                        "estilo" to meuEstiloLocal.name
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (_: Exception) {
            // token será reenviado na próxima abertura
        }
        CoupleWidget.sincronizar(context)
    }

    // ---------- salvar ----------
    fun salvarEstado(estado: EstadoDia, nota: String) {
        if (casalId.isEmpty()) return
        meuEstado = estado
        scope.launch {
            withContext(Dispatchers.Default) {
                StatusRepository.salvarStatus(casalId, uid, estado.name, nota)
                CoupleWidget.atualizar(context)
            }
            notaSalva = nota
        }
    }

    // Salva a nota automaticamente (com debounce), para o parceiro e o widget
    // receberem o texto sem precisar tocar em nada.
    LaunchedEffect(minhaNota) {
        if (casalId.isEmpty() || minhaNota == notaSalva) return@LaunchedEffect
        delay(900)
        val texto = minhaNota
        withContext(Dispatchers.Default) {
            StatusRepository.salvarStatus(casalId, uid, meuEstado?.name ?: "", texto)
            CoupleWidget.atualizar(context)
        }
        notaSalva = texto
    }

    val proximaTarefa = Agenda.proximaTarefa(tarefas, agora)
    val nomeParceiroExibicao = nomeParceiro.trim().ifBlank { "seu par" }
    val rotuloAlarme = if (nomeParceiro.isNotBlank()) "Despertar $nomeParceiro" else "Despertar parceiro"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ================= 1. CABEÇALHO KAWAII =================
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
                        .background(CoralSoft, RoundedCornerShape(14.dp))
                        .border(1.25.dp, CoralBorder, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Coração",
                        tint = CoralPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Nós • Hoje",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    if (meuNome.isNotBlank()) {
                        Text(
                            text = "Oi, $meuNome 🌸",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            PastelBadgePill(
                text = formatoDia.format(Date(agora)),
                bgColor = LavenderSoft,
                borderColor = LavenderBorder,
                textColor = TextPrimary
            )
        }

        // ================= 2. CARD DO PARCEIRO =================
        CartaoParceiro(
            nome = nomeParceiro,
            status = statusParceiro,
            estilo = estiloParceiro,
            agora = agora
        )

        // ================= 2.1 ALARME REMOTO =================
        PastelPillButton(
            text = rotuloAlarme,
            onClick = { mostrarModalAlarme = true },
            enabled = casalId.isNotEmpty() && !enviandoAlarme,
            containerColor = ButterSoft,
            contentColor = TextPrimary,
            borderColor = ButterBorder,
            height = 50.dp,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = MonossilabicoAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        // ================= 3. SELETOR DO MEU HUMOR =================
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Como você está hoje?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                val meuPalette = moodPalette(meuEstado)
                PastelBadgePill(
                    text = meuEstado?.let { "${it.emoji} ${it.rotulo}" } ?: "Escolha um",
                    bgColor = meuPalette.pillBg,
                    borderColor = meuPalette.border,
                    textColor = TextPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EstadoDia.entries.forEach { estado ->
                    val palette = moodPalette(estado)
                    MoodCardOption(
                        label = estado.rotulo,
                        illustrationRes = avatarEstado(estado, estilo),
                        selected = meuEstado == estado,
                        bgColor = palette.bg,
                        accentBorderColor = palette.border,
                        accentColor = palette.accent,
                        onClick = { salvarEstado(estado, minhaNota) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ================= 4. RECADINHOS & BALÃO DE NOTA =================
        PastelCard(
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recadinho para $nomeParceiroExibicao 💌",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                PastelBadgePill(
                    text = "${minhaNota.length}/$NOTA_MAX",
                    bgColor = CardSurfaceMuted,
                    borderColor = CardBorder,
                    textColor = TextSecondary
                )
            }

            if (casalId.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RECADOS_RAPIDOS) { recado ->
                        val ativo = minhaNota == recado
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (ativo) CoralSoft else LavenderSoft.copy(alpha = 0.7f),
                                    CircleShape
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (ativo) CoralBorder else LavenderBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    minhaNota = recado
                                    salvarEstado(meuEstado ?: EstadoDia.NAO_SILABICO, recado)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = recado,
                                fontSize = 12.sp,
                                fontWeight = if (ativo) FontWeight.Bold else FontWeight.Medium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val pendente = minhaNota != notaSalva
            PastelTextField(
                value = minhaNota,
                onValueChange = { if (it.length <= NOTA_MAX) minhaNota = it },
                placeholder = "Escreva algo fofo (opcional)...",
                trailingIcon = {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (pendente) CoralPrimary else MintSoft, CircleShape)
                            .border(
                                1.dp,
                                if (pendente) CoralPrimary else MintBorder,
                                CircleShape
                            )
                            .clickable(enabled = casalId.isNotEmpty() && pendente) {
                                val texto = minhaNota
                                scope.launch {
                                    withContext(Dispatchers.Default) {
                                        StatusRepository.salvarStatus(
                                            casalId,
                                            uid,
                                            meuEstado?.name ?: "",
                                            texto
                                        )
                                        CoupleWidget.atualizar(context)
                                    }
                                    notaSalva = texto
                                    Toast.makeText(context, "Nota salva 💌", Toast.LENGTH_SHORT).show()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (pendente) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Check,
                            contentDescription = if (pendente) "Salvar nota" else "Salvo",
                            tint = if (pendente) Color.White else MintAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }

        // ================= 5. AGENDA DO CASAL =================
        CartaoAgenda(
            proxima = proximaTarefa,
            onNovaTarefa = { mostrarModal = true }
        )

        Spacer(modifier = Modifier.height(6.dp))
    }

    // ================= MODAL ALARME REMOTO =================
    if (mostrarModalAlarme) {
        ModalAlarme(
            nomeParceiro = nomeParceiro,
            enviando = enviandoAlarme,
            onDismiss = { if (!enviandoAlarme) mostrarModalAlarme = false },
            onConfirmar = { hora, minuto ->
                if (!enviandoAlarme) {
                    enviandoAlarme = true
                    scope.launch {
                        // Calcula o millis do horário escolhido para hoje ou amanhã
                        val cal = java.util.Calendar.getInstance().apply {
                            set(java.util.Calendar.HOUR_OF_DAY, hora)
                            set(java.util.Calendar.MINUTE, minuto)
                            set(java.util.Calendar.SECOND, 0)
                            set(java.util.Calendar.MILLISECOND, 0)
                        }
                        if (cal.timeInMillis <= System.currentTimeMillis()) {
                            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                        }
                        val millis = cal.timeInMillis

                        val ok = runCatching {
                            AlarmeRepository.agendarAlarme(
                                casalId = casalId,
                                deUid = uid,
                                deNome = meuNome,
                                dataHoraMillis = millis,
                                hora = hora,
                                minuto = minuto
                            )
                        }.getOrDefault(false)
                        enviandoAlarme = false
                        if (ok) {
                            mostrarModalAlarme = false
                            val formatoH = String.format(java.util.Locale("pt", "BR"), "%02d:%02d", hora, minuto)
                            Toast.makeText(
                                context,
                                if (nomeParceiro.isNotBlank()) {
                                    "Despertador para $nomeParceiro agendado para as $formatoH ⏰"
                                } else {
                                    "Despertador agendado para as $formatoH ⏰"
                                },
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Não foi possível agendar o despertador. Tente de novo.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        )
    }

    // ================= MODAL NOVA TAREFA =================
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
                        CoupleWidget.atualizar(context)
                    }
                    mostrarModal = false
                    Toast.makeText(context, "Tarefa criada! 🗓️", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

/* ========================= CARD DO PARCEIRO ========================= */

@Composable
private fun CartaoParceiro(
    nome: String,
    status: StatusDiaFire?,
    estilo: EstiloAvatar,
    agora: Long
) {
    val exibicaoNome = if (nome.isNotBlank()) nome else "Seu par"
    val estado = status?.estado?.toEstadoDia()
    val palette = moodPalette(estado)
    val bgAnimado by animateColorAsState(targetValue = palette.bg, label = "parceiroBg")
    val bordaAnimada by animateColorAsState(targetValue = palette.border, label = "parceiroBorder")
    val textoEstado = if (estado != null) "${estado.emoji} ${estado.rotulo}" else "💤 Sem status hoje"
    val inicial = exibicaoNome.trim().take(1).uppercase().ifBlank { "💞" }

    PastelCard(
        containerColor = bgAnimado,
        borderColor = bordaAnimada,
        borderWidth = 1.5.dp,
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar predefinido do humor em moldura flat arredondada
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .background(CardSurface, RoundedCornerShape(22.dp))
                    .border(1.25.dp, bordaAnimada, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (estado != null) {
                    Image(
                        painter = painterResource(id = avatarEstado(estado, estilo)),
                        contentDescription = "Avatar de $exibicaoNome",
                        modifier = Modifier.size(68.dp)
                    )
                } else {
                    Text(
                        text = inicial,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoralPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exibicaoNome,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    if (status != null && status.atualizadoEm > 0) {
                        Text(
                            text = Agenda.tempoRelativo(agora, status.atualizadoEm),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary
                        )
                    }
                }

                PastelBadgePill(
                    text = textoEstado,
                    bgColor = palette.pillBg,
                    borderColor = bordaAnimada,
                    textColor = TextPrimary
                )

                if (status == null || status.atualizadoEm <= 0) {
                    Text(
                        text = "Aguardando o primeiro status...",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }
        }

        if (!status?.nota.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardSurface,
                border = BorderStroke(1.25.dp, bordaAnimada),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp
            ) {
                Text(
                    text = "“${status?.nota}”",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/* ========================= AGENDA DO CASAL ========================= */

@Composable
private fun CartaoAgenda(
    proxima: Pair<TarefaFire, Long>?,
    onNovaTarefa: () -> Unit
) {
    val formatoDia = remember { SimpleDateFormat("EEE, d 'de' MMM", Locale("pt", "BR")) }

    PastelCard(
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(ButterSoft, RoundedCornerShape(11.dp))
                        .border(1.dp, ButterBorder, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.EventNote,
                        contentDescription = null,
                        tint = MonossilabicoAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Agenda do Casal",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
            }

            if (proxima != null) {
                PastelBadgePill(
                    text = "Próxima",
                    bgColor = MintSoft,
                    borderColor = MintBorder,
                    textColor = MintAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (proxima == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardSurfaceMuted.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 0.dp
            ) {
                Text(
                    text = "Nada agendado ainda 🌷",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        } else {
            val (tarefa, quando) = proxima
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardSurfaceMuted.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tarefa.titulo,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PastelBadgePill(
                            text = formatoDia.format(Date(quando)),
                            bgColor = LavenderSoft,
                            borderColor = LavenderBorder,
                            textColor = TextPrimary,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = LavenderAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        )
                        PastelBadgePill(
                            text = "%02d:%02d".format(tarefa.hora, tarefa.minuto),
                            bgColor = ButterSoft,
                            borderColor = ButterBorder,
                            textColor = TextPrimary,
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.AccessTime,
                                    contentDescription = null,
                                    tint = MonossilabicoAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        PastelPillButton(
            text = "Nova tarefa",
            onClick = onNovaTarefa,
            height = 46.dp,
            containerColor = CoralSoft,
            contentColor = TextPrimary,
            borderColor = CoralBorder,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}

/* ========================= HELPERS ========================= */

private fun String.toEstadoDia(): EstadoDia? = when (this) {
    "NAO_SILABICO" -> EstadoDia.NAO_SILABICO
    "MONOSSILABICO" -> EstadoDia.MONOSSILABICO
    "TAGARELA" -> EstadoDia.TAGARELA
    else -> null
}
