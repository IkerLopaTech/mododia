package com.modododia.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.modododia.app.EstadoDia
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.ui.components.PastelBadgePill
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.theme.*
import com.modododia.app.util.avatarEstado

@Composable
fun PlaceholderScreen(titulo: String) {
    val context = LocalContext.current
    var estilo by remember { mutableStateOf(EstiloAvatar.MULHER) }

    LaunchedEffect(Unit) {
        estilo = PreferenciasRepository.obterEstilo(context)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        PastelCard(
            cornerRadius = 28.dp,
            borderWidth = 1.5.dp,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EstadoDia.entries.forEach { estado ->
                        val palette = moodPalette(estado)
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .background(palette.bg, RoundedCornerShape(18.dp))
                                .border(1.25.dp, palette.border, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = avatarEstado(estado, estilo)),
                                contentDescription = estado.rotulo,
                                modifier = Modifier.size(52.dp)
                            )
                        }
                    }
                }

                PastelBadgePill(
                    text = "Em breve 🌸",
                    bgColor = LavenderSoft,
                    borderColor = LavenderBorder,
                    textColor = LavenderAccent
                )

                Text(
                    text = titulo,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Logo vocês poderão acompanhar os humores e recadinhos dos dias anteriores por aqui.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
