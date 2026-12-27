package com.modododia.app.alarme

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.modododia.app.ui.components.PastelCard
import com.modododia.app.ui.components.PastelPillButton
import com.modododia.app.ui.theme.CoralBorder
import com.modododia.app.ui.theme.CoralPrimary
import com.modododia.app.ui.theme.CoralSoft
import com.modododia.app.ui.theme.CreamBackground
import com.modododia.app.ui.theme.ModoDoDiaTheme
import com.modododia.app.ui.theme.TextMuted
import com.modododia.app.ui.theme.TextPrimary
import com.modododia.app.ui.theme.TextSecondary

/** Tela cheia exibida sobre a tela bloqueada quando o alarme remoto toca. */
class AlarmeActivity : ComponentActivity() {

    private var deNome by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        deNome = intent.getStringExtra(EXTRA_DE_NOME).orEmpty()

        setContent {
            ModoDoDiaTheme {
                val tocando by AlarmeService.ativo.collectAsState()
                LaunchedEffect(tocando) {
                    if (!tocando) finish()
                }
                TelaAlarme(
                    deNome = deNome,
                    onAcordei = {
                        startService(
                            Intent(this@AlarmeActivity, AlarmeService::class.java).apply {
                                action = AlarmeService.ACTION_PARAR
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deNome = intent.getStringExtra(EXTRA_DE_NOME).orEmpty()
    }

    companion object {
        const val EXTRA_DE_NOME = "deNome"
    }
}

@Composable
private fun TelaAlarme(
    deNome: String,
    onAcordei: () -> Unit
) {
    val nome = deNome.trim().ifBlank { "Seu par" }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        PastelCard(
            cornerRadius = 30.dp,
            borderColor = CoralBorder,
            borderWidth = 1.5.dp,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .background(CoralSoft, RoundedCornerShape(26.dp))
                        .border(1.5.dp, CoralBorder, RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = CoralPrimary,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Text(
                    text = "$nome está te chamando!",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Toque no botão quando já estiver de pé para parar o alarme.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                PastelPillButton(
                    text = "Já acordei",
                    onClick = onAcordei,
                    containerColor = CoralPrimary,
                    contentColor = Color.White,
                    height = 54.dp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                Text(
                    text = "O alarme para sozinho em até 5 minutos.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
