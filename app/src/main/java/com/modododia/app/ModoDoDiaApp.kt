package com.modododia.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.modododia.app.push.Notificacoes
import com.modododia.app.widget.WidgetRefreshWorker
import com.modododia.app.worker.AlarmeWorker
import com.modododia.app.alarme.AlarmeForegroundService
import com.modododia.app.data.CasalRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class ModoDoDiaApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Configuração do osmdroid (OpenStreetMap): User-Agent identifica o app no servidor de tiles
        Configuration.getInstance().apply {
            load(this@ModoDoDiaApp, getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = packageName
        }

        Notificacoes.criarCanal(this)
        WidgetRefreshWorker.agendar(this)
        runCatching { AlarmeWorker.agendar(this) }

        // Inicia o foreground service de alarmes em segundo plano (plano Spark)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val casalId = CasalRepository.obterCasalId(this@ModoDoDiaApp)
                if (casalId != null) {
                    AlarmeForegroundService.iniciar(this@ModoDoDiaApp, casalId, uid)
                }
            }
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var atividadesAbertas = 0

            override fun onActivityStarted(activity: Activity) {
                atividadesAbertas++
                emPrimeiroPlano = true
            }

            override fun onActivityStopped(activity: Activity) {
                atividadesAbertas = (atividadesAbertas - 1).coerceAtLeast(0)
                if (atividadesAbertas == 0) emPrimeiroPlano = false
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    companion object {
        /** True quando alguma tela do app está visível para a pessoa. */
        @Volatile
        var emPrimeiroPlano: Boolean = false
            private set
    }
}
