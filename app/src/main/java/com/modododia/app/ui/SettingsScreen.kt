package com.modododia.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.EstadoDia
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.ui.components.PastelBadgePill
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.components.PastelPillButton
import com.modododia.app.ui.theme.*
import com.modododia.app.util.avatarEstado
import com.modododia.app.widget.CoupleWidget
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    meuNome: String,
    onDesparear: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }

    var casalId by remember { mutableStateOf("") }
    var codigoCasal by remember { mutableStateOf("...") }
    var nomeParceiro by remember { mutableStateOf("") }
    var estilo by remember { mutableStateOf(EstiloAvatar.MULHER) }
    var estiloParceiro by remember { mutableStateOf(EstiloAvatar.MULHER) }
    var notificaoStatus by remember { mutableStateOf(true) }
    var notificacaoTarefas by remember { mutableStateOf(true) }
    var confirmarDesconectar by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        estilo = PreferenciasRepository.obterEstilo(context)
    }

    DisposableEffect(uid) {
        var listener: com.google.firebase.firestore.ListenerRegistration? = null
        val job = scope.launch {
            val cid = CasalRepository.obterCasalId(context) ?: return@launch
            casalId = cid
            codigoCasal = cid.removePrefix("casal_")
            val parceiroUid = CasalRepository.obterParceiroUid(uid, cid)
            val perfil = CasalRepository.obterPerfilParceiro(parceiroUid)
            nomeParceiro = perfil.nome
            estiloParceiro = perfil.estilo
            listener = CasalRepository.observarPerfilParceiro(parceiroUid) { atualizado ->
                nomeParceiro = atualizado.nome
                estiloParceiro = atualizado.estilo
            }
        }
        onDispose {
            job.cancel()
            listener?.remove()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cabeçalho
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
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "Ajustes do Casal",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Personalize o cantinho de vocês",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        // ================= 1. NOSSOS PERFIS =================
        PastelCard(cornerRadius = 26.dp) {
            SectionTitle(
                icon = Icons.Rounded.Favorite,
                iconBg = CoralSoft,
                iconBorder = CoralBorder,
                iconTint = CoralPrimary,
                title = "Nossos Perfis"
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ItemPerfil(
                    rotulo = "Você (${estilo.rotulo})",
                    nome = meuNome.ifBlank { "Você" },
                    resId = avatarEstado(EstadoDia.MONOSSILABICO, estilo),
                    bgColor = ButterSoft,
                    borderColor = ButterBorder,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(CoralSoft, CircleShape)
                        .border(1.dp, CoralBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                ItemPerfil(
                    rotulo = "${nomeParceiro.ifBlank { "Par" }} (${estiloParceiro.rotulo})",
                    nome = nomeParceiro.ifBlank { "Aguardando par" },
                    resId = avatarEstado(EstadoDia.TAGARELA, estiloParceiro),
                    bgColor = TagarelaBg,
                    borderColor = TagarelaBorder,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ================= 2. SEU PERFIL (MENINA OU MENINO) =================
        PastelCard(cornerRadius = 26.dp) {
            SectionTitle(
                icon = Icons.Rounded.Palette,
                iconBg = LavenderSoft,
                iconBorder = LavenderBorder,
                iconTint = LavenderAccent,
                title = "Seu perfil"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Escolha se você é menina ou menino. Isso define como ${nomeParceiro.ifBlank { "seu par" }} recebe seus humores, widget e notificações.",
                fontSize = 12.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EstiloAvatar.entries.forEach { item ->
                    SeletorEstilo(
                        estilo = item,
                        selecionado = estilo == item,
                        onClick = {
                            if (estilo != item) {
                                estilo = item
                                scope.launch {
                                    CasalRepository.atualizarEstilo(context, item)
                                    CoupleWidget.atualizar(context)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ================= 3. CÓDIGO DO CASAL =================
        PastelCard(cornerRadius = 26.dp) {
            SectionTitle(
                icon = Icons.Rounded.VpnKey,
                iconBg = ButterSoft,
                iconBorder = ButterBorder,
                iconTint = MonossilabicoAccent,
                title = "Código do Casal"
            )
            Spacer(modifier = Modifier.height(12.dp))

            val codFormatado = if (codigoCasal.length == 6) {
                "${codigoCasal.substring(0, 3)} - ${codigoCasal.substring(3)}"
            } else {
                codigoCasal
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardSurfaceMuted.copy(alpha = 0.7f),
                border = BorderStroke(1.25.dp, CardBorder),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = codFormatado,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = TextPrimary
                    )

                    OutlinedButton(
                        onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Código", codigoCasal))
                            Toast.makeText(context, "Código copiado! 📋", Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                        border = BorderStroke(1.25.dp, CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CardSurface,
                            contentColor = TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Compartilhe esse código com ${nomeParceiro.ifBlank { "seu par" }} para sincronizar o dia.",
                fontSize = 11.sp,
                color = TextSecondary
            )
        }

        // ================= 4. PRÉVIA DO WIDGET =================
        PastelCard(cornerRadius = 26.dp) {
            SectionTitle(
                icon = Icons.Rounded.Widgets,
                iconBg = MintSoft,
                iconBorder = MintBorder,
                iconTint = MintAccent,
                title = "Widget na Tela Inicial"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Veja em tempo real o humor e o recadinho na sua tela inicial.",
                fontSize = 12.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Prévia fiel ao estilo do CoupleWidget redesenhado
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = CreamBackground,
                border = BorderStroke(1.5.dp, TagarelaBorder),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(TagarelaBg, RoundedCornerShape(20.dp))
                            .border(1.25.dp, TagarelaBorder, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = avatarEstado(EstadoDia.TAGARELA, estiloParceiro)),
                            contentDescription = "Prévia do widget",
                            modifier = Modifier.size(62.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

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
                                text = nomeParceiro.ifBlank { "Seu par" },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            PastelBadgePill(
                                text = "🗣️ Tagarela",
                                bgColor = TagarelaBg,
                                borderColor = TagarelaBorder,
                                textColor = TextPrimary
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, CardBorder),
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = "“dia de reuniões!” 🤯",
                                fontSize = 12.sp,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PastelPillButton(
                text = "Como adicionar na tela inicial?",
                containerColor = LavenderSoft,
                contentColor = LavenderAccent,
                borderColor = LavenderBorder,
                height = 44.dp,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = null,
                        tint = LavenderAccent,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    Toast.makeText(
                        context,
                        "Pressione um espaço vazio da Tela Inicial > Widgets > Modo do Dia 💖",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // ================= 5. NOTIFICAÇÕES =================
        PastelCard(cornerRadius = 26.dp) {
            SectionTitle(
                icon = Icons.Rounded.NotificationsNone,
                iconBg = CoralSoft,
                iconBorder = CoralBorder,
                iconTint = CoralPrimary,
                title = "Notificações"
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Avisar quando ${nomeParceiro.ifBlank { "seu par" }} mudar de status",
                    fontSize = 13.sp,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = notificaoStatus,
                    onCheckedChange = { notificaoStatus = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CoralPrimary,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = CardSurfaceMuted,
                        uncheckedBorderColor = CardBorder
                    )
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                thickness = 1.dp,
                color = CardBorder.copy(alpha = 0.7f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lembrete de tarefas agendadas",
                    fontSize = 13.sp,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = notificacaoTarefas,
                    onCheckedChange = { notificacaoTarefas = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CoralPrimary,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = CardSurfaceMuted,
                        uncheckedBorderColor = CardBorder
                    )
                )
            }
        }

        // ================= 6. DESCONECTAR =================
        PastelPillButton(
            text = "Desconectar deste casal",
            containerColor = CoralSoft,
            contentColor = TagarelaAccent,
            borderColor = CoralBorder,
            height = 48.dp,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.LinkOff,
                    contentDescription = null,
                    tint = TagarelaAccent,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = { confirmarDesconectar = true }
        )

        Spacer(modifier = Modifier.height(6.dp))
    }

    if (confirmarDesconectar) {
        AlertDialog(
            onDismissRequest = { confirmarDesconectar = false },
            containerColor = CardSurface,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text("Desconectar casal?", color = TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Você sairá deste pareamento neste aparelho e poderá entrar em outro depois.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarDesconectar = false
                    onDesparear()
                }) {
                    Text("Desconectar", color = CoralPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarDesconectar = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(
    icon: ImageVector,
    iconBg: Color,
    iconBorder: Color,
    iconTint: Color,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(iconBg, RoundedCornerShape(10.dp))
                .border(1.dp, iconBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = TextPrimary
        )
    }
}

@Composable
private fun ItemPerfil(
    rotulo: String,
    nome: String,
    resId: Int,
    bgColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = CardSurfaceMuted.copy(alpha = 0.55f),
        border = BorderStroke(1.25.dp, CardBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(bgColor, RoundedCornerShape(18.dp))
                    .border(1.25.dp, borderColor, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = nome,
                    modifier = Modifier.size(46.dp)
                )
            }
            Text(
                text = rotulo,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TextPrimary
            )
            Text(
                text = nome,
                fontSize = 11.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SeletorEstilo(
    estilo: EstiloAvatar,
    selecionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selecionado) TagarelaBg else CardSurfaceMuted.copy(alpha = 0.45f),
        label = "estiloBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selecionado) CoralPrimary else CardBorder,
        label = "estiloBorder"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor, RoundedCornerShape(20.dp))
            .border(
                width = if (selecionado) 2.dp else 1.25.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(CardSurface, RoundedCornerShape(18.dp))
                .border(1.dp, if (selecionado) CoralBorder else CardBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = avatarEstado(EstadoDia.TAGARELA, estilo)),
                contentDescription = estilo.rotulo,
                modifier = Modifier.size(56.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = estilo.rotulo,
            fontSize = 13.sp,
            fontWeight = if (selecionado) FontWeight.Bold else FontWeight.SemiBold,
            color = TextPrimary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (selecionado) "Ativo ✓" else "Toque",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selecionado) TagarelaAccent else TextMuted
        )
    }
}
