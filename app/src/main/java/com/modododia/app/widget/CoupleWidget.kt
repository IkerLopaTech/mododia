package com.modododia.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.modododia.app.EstadoDia
import com.modododia.app.MainActivity
import com.modododia.app.R
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.monitor.MonitorParceiro
import com.modododia.app.util.avatarEstado

class CoupleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CoupleWidget()
}

private data class WidgetVisuals(
    val cardBgRes: Int,
    val avatarBgRes: Int,
    val pillBgRes: Int,
    val avatarRes: Int,
    val moodLabel: String
)

class CoupleWidget : GlanceAppWidget() {

    companion object {
        suspend fun atualizar(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(CoupleWidget::class.java).forEach { id ->
                CoupleWidget().update(context, id)
            }
        }

        /**
         * Atualiza o cache local a partir do Firestore e redesenha o widget.
         * Não notifica: é chamado quando a pessoa já está vendo o app.
         */
        suspend fun sincronizar(context: Context) {
            MonitorParceiro.verificar(context, notificar = false)
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Desenha a partir do cache local: instantâneo e funciona offline.
        // Usa o perfil escolhido pelo parceiro (menino ou menina).
        val cache = runCatching { PreferenciasRepository.obterCacheParceiro(context) }
            .getOrNull()
        val estilo = EstiloAvatar.fromString(cache?.estilo)

        val estado = when (cache?.estado) {
            "NAO_SILABICO" -> EstadoDia.NAO_SILABICO
            "MONOSSILABICO" -> EstadoDia.MONOSSILABICO
            "TAGARELA" -> EstadoDia.TAGARELA
            else -> null
        }

        val visuals = when (estado) {
            EstadoDia.NAO_SILABICO -> WidgetVisuals(
                cardBgRes = R.drawable.widget_card_nao_silabico,
                avatarBgRes = R.drawable.widget_avatar_nao_silabico,
                pillBgRes = R.drawable.widget_pill_nao_silabico,
                avatarRes = avatarEstado(EstadoDia.NAO_SILABICO, estilo),
                moodLabel = "${EstadoDia.NAO_SILABICO.emoji} ${EstadoDia.NAO_SILABICO.rotulo}"
            )
            EstadoDia.MONOSSILABICO -> WidgetVisuals(
                cardBgRes = R.drawable.widget_card_monossilabico,
                avatarBgRes = R.drawable.widget_avatar_monossilabico,
                pillBgRes = R.drawable.widget_pill_monossilabico,
                avatarRes = avatarEstado(EstadoDia.MONOSSILABICO, estilo),
                moodLabel = "${EstadoDia.MONOSSILABICO.emoji} ${EstadoDia.MONOSSILABICO.rotulo}"
            )
            EstadoDia.TAGARELA -> WidgetVisuals(
                cardBgRes = R.drawable.widget_card_tagarela,
                avatarBgRes = R.drawable.widget_avatar_tagarela,
                pillBgRes = R.drawable.widget_pill_tagarela,
                avatarRes = avatarEstado(EstadoDia.TAGARELA, estilo),
                moodLabel = "${EstadoDia.TAGARELA.emoji} ${EstadoDia.TAGARELA.rotulo}"
            )
            null -> WidgetVisuals(
                cardBgRes = R.drawable.widget_card_default,
                avatarBgRes = R.drawable.widget_avatar_default,
                pillBgRes = R.drawable.widget_pill_default,
                avatarRes = avatarEstado(EstadoDia.NAO_SILABICO, estilo),
                moodLabel = "💤 Sem status"
            )
        }

        val nota = cache?.nota ?: ""
        val nomeParceiro = cache?.nome?.takeIf { it.isNotBlank() } ?: "Seu amor"

        provideContent {
            ConteudoWidget(
                visuals = visuals,
                nomeParceiro = nomeParceiro,
                nota = nota
            )
        }
    }

    @Composable
    private fun ConteudoWidget(
        visuals: WidgetVisuals,
        nomeParceiro: String,
        nota: String
    ) {
        val texto = Color(0xFF4A3831)
        val textoSecundario = Color(0xFF8B746A)

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(visuals.cardBgRes))
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar predefinido do humor em moldura pastel com borda fina
                Box(
                    modifier = GlanceModifier
                        .size(84.dp)
                        .background(ImageProvider(visuals.avatarBgRes)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(visuals.avatarRes),
                        contentDescription = "Avatar de $nomeParceiro",
                        modifier = GlanceModifier.size(72.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(12.dp))

                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = nomeParceiro,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = ColorProvider(texto),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(ImageProvider(visuals.pillBgRes))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = visuals.moodLabel,
                                style = TextStyle(
                                    color = ColorProvider(texto),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    // Balão de recadinho flat limpo
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(ImageProvider(R.drawable.widget_note_bubble))
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        if (nota.isNotBlank()) {
                            Text(
                                text = "“$nota”",
                                style = TextStyle(
                                    color = ColorProvider(texto),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 2
                            )
                        } else {
                            Text(
                                text = "Sem recadinho hoje 🌷",
                                style = TextStyle(
                                    color = ColorProvider(textoSecundario),
                                    fontSize = 12.sp
                                ),
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}
