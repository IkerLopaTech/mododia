package com.modododia.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.ui.HomeScreen
import com.modododia.app.ui.PlaceholderScreen
import com.modododia.app.ui.SettingsScreen
import com.modododia.app.ui.TarefasScreen
import com.modododia.app.ui.TrackingScreen
import com.modododia.app.ui.components.KawaiiHeartDivider
import com.modododia.app.ui.components.PastelBadgePill
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.components.PastelPillButton
import com.modododia.app.ui.components.PastelTextField
import com.modododia.app.ui.theme.*
import com.modododia.app.util.avatarEstado
import com.modododia.app.widget.CoupleWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ModoTela { CARREGANDO, PAREAMENTO, APP }

enum class Aba(val label: String, val icon: ImageVector) {
    HOJE("Hoje", Icons.Rounded.WbSunny),
    TAREFAS("Tarefas", Icons.AutoMirrored.Rounded.EventNote),
    RASTREIO("Rastreio", Icons.Rounded.LocationOn),
    AJUSTES("Ajustes", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ao abrir/voltar para o app, considera o status atual como "já visto"
        // (evita notificação de algo que a pessoa acabou de ver na tela).
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                lifecycleScope.launch(Dispatchers.IO) {
                    CasalRepository.garantirLogin(this@MainActivity)
                    CoupleWidget.sincronizar(this@MainActivity)
                }
            }
        })

        setContent {
            ModoDoDiaTheme {
                AppTela()
            }
        }
    }
}

@Composable
fun AppTela() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nome by remember { mutableStateOf("") }
    var modo by remember { mutableStateOf(ModoTela.CARREGANDO) }
    var abaAtual by remember { mutableStateOf(Aba.HOJE) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            CasalRepository.garantirLogin(context)
        }
        val casalId = CasalRepository.obterCasalId(context)
        nome = CasalRepository.obterNome(context) ?: ""
        modo = if (casalId != null) ModoTela.APP else ModoTela.PAREAMENTO
        // Garante que o widget mostre o status mais recente do parceiro ao abrir o app.
        CoupleWidget.sincronizar(context)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = CreamBackground
    ) {
        if (modo == ModoTela.CARREGANDO) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CreamBackground),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(CoralSoft, RoundedCornerShape(24.dp))
                            .border(1.5.dp, CoralBorder, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    CircularProgressIndicator(
                        color = CoralPrimary,
                        trackColor = CardBorder,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Preparando seu cantinho...",
                        color = TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            return@Surface
        }

        Scaffold(
            containerColor = CreamBackground,
            bottomBar = {
                if (modo == ModoTela.APP) {
                    val navShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
                    NavigationBar(
                        containerColor = CardSurface,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(navShape)
                            .border(
                                width = 1.25.dp,
                                color = CardBorder,
                                shape = navShape
                            )
                    ) {
                        Aba.entries.forEach { aba ->
                            val selecionada = abaAtual == aba
                            NavigationBarItem(
                                selected = selecionada,
                                onClick = { abaAtual = aba },
                                icon = {
                                    Icon(
                                        imageVector = aba.icon,
                                        contentDescription = aba.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = aba.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selecionada) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CoralPrimary,
                                    selectedTextColor = TextPrimary,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                    indicatorColor = CoralSoft
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (modo) {
                    ModoTela.CARREGANDO -> Unit
                    ModoTela.PAREAMENTO -> TelaPareamento(
                        nomeDigitado = nome,
                        onNomeChange = { nome = it },
                        onCriarCasal = { nomeDigitado, estiloEscolhido ->
                            scope.launch {
                                CasalRepository.criarCasal(
                                    context,
                                    nomeDigitado.trim(),
                                    estiloEscolhido
                                )
                                nome = nomeDigitado.trim()
                                abaAtual = Aba.HOJE
                                modo = ModoTela.APP
                            }
                        },
                        onEntrarCodigo = { nomeDigitado, codigoDigitado, estiloEscolhido ->
                            scope.launch {
                                val ok = CasalRepository.entrarComCodigo(
                                    context,
                                    codigoDigitado,
                                    nomeDigitado.trim(),
                                    estiloEscolhido
                                )
                                if (ok) {
                                    nome = nomeDigitado.trim()
                                    abaAtual = Aba.HOJE
                                    modo = ModoTela.APP
                                } else {
                                    Toast.makeText(context, "Código inválido", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                    ModoTela.APP -> {
                        when (abaAtual) {
                            Aba.HOJE -> HomeScreen(
                                meuNome = nome,
                                onDesparear = {
                                    scope.launch {
                                        CasalRepository.limparPareamento(context)
                                        modo = ModoTela.PAREAMENTO
                                    }
                                }
                            )
                            Aba.TAREFAS -> TarefasScreen(meuNome = nome)
                            Aba.RASTREIO -> TrackingScreen(meuNome = nome)
                            Aba.AJUSTES -> SettingsScreen(
                                meuNome = nome,
                                onDesparear = {
                                    scope.launch {
                                        CasalRepository.limparPareamento(context)
                                        modo = ModoTela.PAREAMENTO
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TelaPareamento(
    nomeDigitado: String,
    onNomeChange: (String) -> Unit,
    onCriarCasal: (String, EstiloAvatar) -> Unit,
    onEntrarCodigo: (String, String, EstiloAvatar) -> Unit
) {
    var codigoDigitado by remember { mutableStateOf("") }
    var estiloEscolhido by remember { mutableStateOf<EstiloAvatar?>(null) }
    var processando by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Ilustração de boas-vindas usando os ícones predefinidos
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(TagarelaBg, RoundedCornerShape(22.dp))
                    .border(1.5.dp, TagarelaBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_mulher_tagarela),
                    contentDescription = null,
                    modifier = Modifier.size(62.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(CoralSoft, CircleShape)
                    .border(1.25.dp, CoralBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MonossilabicoBg, RoundedCornerShape(22.dp))
                    .border(1.5.dp, MonossilabicoBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_homem_monossilabico),
                    contentDescription = null,
                    modifier = Modifier.size(62.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        PastelBadgePill(
            text = "Modo do Dia",
            bgColor = CoralSoft,
            borderColor = CoralBorder,
            textColor = TagarelaAccent
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Conecte o seu dia ao de quem você ama",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        PastelCard(
            cornerRadius = 28.dp,
            borderWidth = 1.5.dp,
            contentPadding = PaddingValues(22.dp)
        ) {
            Text(
                text = "Seu apelido ou nome",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            PastelTextField(
                value = nomeDigitado,
                onValueChange = onNomeChange,
                placeholder = "Ex: Ana, João..."
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seu perfil é de:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Define como seu amor te vê",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EstiloAvatar.entries.forEach { opcao ->
                    val selecionado = estiloEscolhido == opcao
                    val bgAnim by animateColorAsState(
                        targetValue = if (selecionado) TagarelaBg else CardSurfaceMuted.copy(alpha = 0.55f),
                        label = "pareamentoPerfilBg"
                    )
                    val borderAnim by animateColorAsState(
                        targetValue = if (selecionado) CoralPrimary else CardBorder,
                        label = "pareamentoPerfilBorder"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(bgAnim, RoundedCornerShape(20.dp))
                            .border(
                                width = if (selecionado) 2.dp else 1.25.dp,
                                color = borderAnim,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { estiloEscolhido = opcao }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(CardSurface, RoundedCornerShape(16.dp))
                                .border(1.dp, if (selecionado) CoralBorder else CardBorder, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = avatarEstado(EstadoDia.TAGARELA, opcao)),
                                contentDescription = opcao.rotulo,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Text(
                            text = opcao.rotulo,
                            fontSize = 13.sp,
                            fontWeight = if (selecionado) FontWeight.Bold else FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val perfilSelecionado = estiloEscolhido
            PastelPillButton(
                text = "✨ Criar novo casal",
                enabled = nomeDigitado.isNotBlank() && perfilSelecionado != null && !processando,
                onClick = {
                    if (nomeDigitado.isNotBlank() && perfilSelecionado != null && !processando) {
                        processando = true
                        onCriarCasal(nomeDigitado, perfilSelecionado)
                    }
                }
            )

            Spacer(modifier = Modifier.height(18.dp))
            KawaiiHeartDivider(text = "ou entre com um convite")
            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Código de 6 dígitos",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            PastelTextField(
                value = codigoDigitado,
                onValueChange = {
                    val limpo = it.filter { ch -> ch.isLetterOrDigit() }.take(6).uppercase()
                    codigoDigitado = limpo
                },
                placeholder = "Ex: ABC123"
            )

            Spacer(modifier = Modifier.height(14.dp))

            PastelPillButton(
                text = "Entrar com código",
                containerColor = LavenderSoft,
                contentColor = TextPrimary,
                borderColor = LavenderBorder,
                enabled = nomeDigitado.isNotBlank() &&
                    perfilSelecionado != null &&
                    codigoDigitado.length == 6 &&
                    !processando,
                onClick = {
                    if (nomeDigitado.isNotBlank() &&
                        perfilSelecionado != null &&
                        codigoDigitado.length == 6 &&
                        !processando
                    ) {
                        processando = true
                        onEntrarCodigo(nomeDigitado, codigoDigitado, perfilSelecionado)
                        processando = false
                    }
                }
            )
        }
    }
}
