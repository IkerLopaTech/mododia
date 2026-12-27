package com.modododia.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.LocalizacaoFire
import com.modododia.app.data.LocalizacaoRepository
import com.modododia.app.data.RastreioPrefs
import com.modododia.app.service.LocationForegroundService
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

/**
 * Mapa do provedor Google mantido no código, mas inativo (exige chave/billing).
 * Para reativar: configure a chave em AndroidManifest.xml e mude para `true`.
 */
private val USAR_GOOGLE_MAPS = false

private const val ZOOM_MAPA = 16.0

@Composable
private fun OsmMapaLocalizacao(
    latitude: Double,
    longitude: Double,
    titulo: String,
    recentralizarEm: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val posicao = remember(latitude, longitude) { GeoPoint(latitude, longitude) }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(ZOOM_MAPA)
            controller.setCenter(posicao)
        }
    }

    // Ciclo de vida do MapView (pausa/retoma o carregamento de tiles)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = {
            val marker = Marker(mapView).apply {
                position = posicao
                this.title = titulo
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            mapView.overlays.add(CopyrightOverlay(context))
            mapView.overlays.add(marker)
            mapView
        },
        update = { map ->
            val marker = map.overlays.filterIsInstance<Marker>().firstOrNull()
            val mudouPosicao = marker != null && marker.position != posicao
            if (marker != null) {
                marker.position = posicao
                marker.title = titulo
            }
            val ultimoRecenter = map.tag as? Int ?: 0
            if (mudouPosicao || recentralizarEm != ultimoRecenter) {
                map.controller.animateTo(posicao)
                map.tag = recentralizarEm
            }
            map.invalidate()
        },
        modifier = modifier
    )
}

private fun temPermissaoLocalizacao(context: Context): Boolean {
    val fina = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val aproximada = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fina || aproximada
}

private fun temPermissaoSegundoPlano(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_BACKGROUND_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
}

/** Abre as coordenadas no app de mapas padrão; se não houver, abre no OSM web. */
private fun abrirNoMapaExterno(
    context: Context,
    latitude: Double,
    longitude: Double,
    titulo: String
) {
    val rotulo = Uri.encode(titulo)
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($rotulo)")
    val aberto = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
    }.isSuccess
    if (!aberto) {
        val webUri = Uri.parse(
            "https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=16/$latitude/$longitude"
        )
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

@Composable
fun TrackingScreen(meuNome: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "" }

    var casalId by remember { mutableStateOf("") }
    var parceiroUid by remember { mutableStateOf("") }
    var nomeParceiro by remember { mutableStateOf("") }
    var locParceiro by remember { mutableStateOf<LocalizacaoFire?>(null) }
    var compartilhando by remember { mutableStateOf(RastreioPrefs.ativo(context)) }
    var consentimentoAceito by remember {
        mutableStateOf(RastreioPrefs.consentimentoAceito(context))
    }
    var mostrarConsentimento by remember { mutableStateOf(false) }
    var recentralizar by remember { mutableStateOf(0) }
    var permissaoSegundoPlanoOk by remember {
        mutableStateOf(temPermissaoSegundoPlano(context))
    }
    var agora by remember { mutableStateOf(System.currentTimeMillis()) }

    // Atualiza o estado da permissão de segundo plano ao voltar das configurações
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissaoSegundoPlanoOk = temPermissaoSegundoPlano(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Se o rastreamento já estava ativo, garante que o serviço esteja rodando
    LaunchedEffect(compartilhando, casalId, nomeParceiro) {
        if (compartilhando && casalId.isNotEmpty() && temPermissaoLocalizacao(context)) {
            LocationForegroundService.startService(context, nomeParceiro)
        }
    }

    // ---------- dados ----------
    LaunchedEffect(uid) {
        if (uid.isEmpty()) return@LaunchedEffect
        val cid = CasalRepository.obterCasalId(context) ?: return@LaunchedEffect
        casalId = cid
        val pUid = CasalRepository.obterParceiroUid(uid, cid)
        parceiroUid = pUid
        nomeParceiro = CasalRepository.obterNomeParceiro(pUid)
    }

    DisposableEffect(casalId, parceiroUid) {
        val reg = if (casalId.isNotEmpty() && parceiroUid.isNotEmpty()) {
            LocalizacaoRepository.observarLocalizacaoParceiro(casalId, parceiroUid) { loc ->
                locParceiro = loc
            }
        } else null
        onDispose { reg?.remove() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            agora = System.currentTimeMillis()
        }
    }

    // ---------- ações de rastreamento ----------
    fun iniciarRastreamento() {
        if (casalId.isEmpty()) return
        compartilhando = true
        RastreioPrefs.definirAtivo(context, true)
        LocationForegroundService.startService(context, nomeParceiro)
    }

    fun pararRastreamento() {
        compartilhando = false
        RastreioPrefs.definirAtivo(context, false)
        LocationForegroundService.stopService(context)
        scope.launch {
            withContext(Dispatchers.IO) {
                if (casalId.isNotEmpty() && uid.isNotEmpty()) {
                    runCatching {
                        LocalizacaoRepository.marcarCompartilhando(casalId, uid, false)
                    }
                }
            }
        }
    }

    fun abrirConfiguracoesLocalizacao() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    val permissaoSegundoPlano = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        permissaoSegundoPlanoOk = concedida || temPermissaoSegundoPlano(context)
    }

    fun solicitarSegundoPlano() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || temPermissaoSegundoPlano(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ exige que o usuário escolha "Sempre permitir" nas configurações
            abrirConfiguracoesLocalizacao()
        } else {
            permissaoSegundoPlano.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    val permissaoLocalizacao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { mapa ->
        val concedida = mapa.values.any { it } || temPermissaoLocalizacao(context)
        if (concedida) {
            iniciarRastreamento()
            solicitarSegundoPlano()
        }
    }

    fun prosseguirAtivacao() {
        if (temPermissaoLocalizacao(context)) {
            iniciarRastreamento()
            solicitarSegundoPlano()
        } else {
            val permissoes = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissoes.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissaoLocalizacao.launch(permissoes.toTypedArray())
        }
    }

    fun alternarCompartilhamento(ativar: Boolean) {
        if (!ativar) {
            pararRastreamento()
            return
        }
        if (!consentimentoAceito) {
            mostrarConsentimento = true
            return
        }
        prosseguirAtivacao()
    }

    val nomeParceiroExibicao = nomeParceiro.trim().ifBlank { "seu par" }
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale("pt", "BR")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ================= CABEÇALHO =================
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(CoralSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Rastreio",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Localização em tempo real",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        // ================= COMPARTILHAR MINHA LOCALIZAÇÃO =================
        PastelCard {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compartilhar minha localização",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (compartilhando) {
                            "Ativo — $nomeParceiroExibicao pode ver onde você está"
                        } else {
                            "Desativado — sua localização não é compartilhada"
                        },
                        fontSize = 12.sp,
                        color = if (compartilhando) MintAccent else TextSecondary
                    )
                }
                Switch(
                    checked = compartilhando,
                    onCheckedChange = { alternarCompartilhamento(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CoralPrimary,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = CardBorderStrong
                    )
                )
            }
            if (compartilhando && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                !permissaoSegundoPlanoOk
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Permita \"Sempre permitir\" nas configurações de localização para continuar rastreando com o app fechado.",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                PastelPillButton(
                    text = "Permitir em segundo plano",
                    onClick = { solicitarSegundoPlano() }
                )
            }
        }

        // ================= LOCALIZAÇÃO DO PARCEIRO =================
        PastelCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (nomeParceiro.isNotBlank()) nomeParceiro else "Seu par",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            val loc = locParceiro
            if (loc == null) {
                Text(
                    text = "Aguardando a primeira localização... 💤",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (!loc.compartilhando) {
                Text(
                    text = "$nomeParceiroExibicao desativou o compartilhamento de localização.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val posicao = LatLng(loc.latitude, loc.longitude)
                val tituloMapa = if (nomeParceiro.isNotBlank()) nomeParceiro else "Seu par"
                if (USAR_GOOGLE_MAPS) {
                    // ---------- Google Maps (inativo: exige chave/billing) ----------
                    key(posicao.latitude, posicao.longitude) {
                        val cameraPositionState = rememberCameraPositionState {
                            position = CameraPosition.fromLatLngZoom(posicao, 15f)
                        }
                        GoogleMap(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(20.dp)),
                            cameraPositionState = cameraPositionState
                        ) {
                            Marker(
                                state = rememberMarkerState(position = posicao),
                                title = tituloMapa
                            )
                        }
                    }
                } else {
                    // ---------- OpenStreetMap via osmdroid (ativo, sem chave) ----------
                    OsmMapaLocalizacao(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        titulo = tituloMapa,
                        recentralizarEm = recentralizar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PastelPillButton(
                        text = "Centralizar",
                        containerColor = CardSurfaceMuted,
                        contentColor = TextPrimary,
                        borderColor = CardBorder,
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { recentralizar++ }
                    )
                    PastelPillButton(
                        text = "Abrir no mapa",
                        containerColor = LavenderSoft,
                        contentColor = LavenderAccent,
                        borderColor = LavenderBorder,
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            abrirNoMapaExterno(context, loc.latitude, loc.longitude, tituloMapa)
                        }
                    )
                }

                val desatualizada = loc.timestamp > 0L &&
                    (agora - loc.timestamp) > 5 * 60_000L
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Atualizado às ${formatoHora.format(Date(loc.timestamp))} • ${Agenda.tempoRelativo(agora, loc.timestamp)}",
                    fontSize = 11.sp,
                    color = if (desatualizada) MonossilabicoAccent else TextMuted,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                if (desatualizada) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        PastelBadgePill(
                            text = "⚠️ Pode estar desatualizada",
                            bgColor = ButterSoft,
                            borderColor = ButterBorder,
                            textColor = MonossilabicoAccent
                        )
                    }
                }
            }
        }

        // ================= AVISO DE PRIVACIDADE =================
        Text(
            text = "O rastreamento só funciona com o consentimento dos dois. Ative apenas se ambos concordarem.",
            fontSize = 11.sp,
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
    }

    if (mostrarConsentimento) {
        AlertDialog(
            onDismissRequest = { mostrarConsentimento = false },
            containerColor = CardSurface,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Compartilhar localização?",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Com o rastreio ativo, $nomeParceiroExibicao vê sua localização no mapa " +
                        "enquanto o compartilhamento estiver ligado. O app mostra uma " +
                        "notificação permanente e continua atualizando com a tela fechada. " +
                        "Você pode desligar quando quiser — e o rastreio para ao desparear.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    mostrarConsentimento = false
                    RastreioPrefs.aceitarConsentimento(context)
                    consentimentoAceito = true
                    prosseguirAtivacao()
                }) {
                    Text("Concordo e ativar", color = CoralPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConsentimento = false }) {
                    Text("Agora não", color = TextSecondary)
                }
            }
        )
    }
}
