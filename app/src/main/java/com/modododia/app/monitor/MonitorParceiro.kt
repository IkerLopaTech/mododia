package com.modododia.app.monitor

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.modododia.app.ModoDoDiaApp
import com.modododia.app.data.CacheParceiro
import com.modododia.app.data.CasalRepository
import com.modododia.app.data.EstiloAvatar
import com.modododia.app.data.PreferenciasRepository
import com.modododia.app.data.StatusRepository
import com.modododia.app.data.TarefaRepository
import com.modododia.app.data.VistoParceiro
import com.modododia.app.push.Notificacoes
import com.modododia.app.widget.CoupleWidget

/**
 * Acompanha as novidades do parceiro em segundo plano.
 *
 * Sem servidor (plano Spark não roda Cloud Functions), a checagem acontece:
 *  - a cada ~15 min pelo WorkerManager (ver WidgetRefreshWorker);
 *  - sempre que o app é aberto;
 *  - em tempo real enquanto o app está aberto (listeners do Firestore).
 *
 * Notifica apenas o que é novo (humor/mensagem diferentes da última vez e
 * tarefas que a pessoa ainda não tinha visto), e nunca duas vezes pelo mesmo
 * conteúdo.
 */
object MonitorParceiro {

    /**
     * Busca novidades do parceiro, atualiza o cache/widget e, se [notificar],
     * dispara notificações do que mudou.
     *
     * @param contexto Contexto da aplicação
     * @param notificar Se true, dispara notificações (quando app não está em primeiro plano)
     * @return true se o status do parceiro mudou desde a última checagem.
     */
    suspend fun verificar(contexto: Context, notificar: Boolean): Boolean {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
        val casalId = CasalRepository.obterCasalId(contexto) ?: return false
        if (casalId.isEmpty()) return false

        val parceiroUid = CasalRepository.obterParceiroUid(uid, casalId)
        if (parceiroUid.isEmpty()) {
            PreferenciasRepository.limparCacheParceiro(contexto)
            CoupleWidget.atualizar(contexto)
            return false
        }

        // Verificar status e perfil (menino/menina) do parceiro
        val st = StatusRepository.obterStatusHoje(casalId, parceiroUid)
        if (st == null) {
            PreferenciasRepository.limparCacheParceiro(contexto)
            CoupleWidget.atualizar(contexto)
            return false
        }

        val perfilParceiro = runCatching { CasalRepository.obterPerfilParceiro(parceiroUid) }
            .getOrDefault(com.modododia.app.data.PerfilParceiro())
        val nomeParceiro = perfilParceiro.nome
        val estiloParceiro = perfilParceiro.estilo

        // Atualizar widget com o perfil do parceiro
        PreferenciasRepository.salvarCacheParceiro(
            contexto,
            CacheParceiro(st.estado, st.nota, st.atualizadoEm, nomeParceiro, estiloParceiro.name)
        )
        CoupleWidget.atualizar(contexto)

        val hoje = StatusRepository.chaveDiaHoje()
        val visto = PreferenciasRepository.obterVisto(contexto)
        val statusMudou = visto == null ||
                visto.dia != hoje ||
                visto.estado != st.estado ||
                visto.nota != st.nota

        // Verificar novas tarefas
        val tarefas = TarefaRepository.listarTarefas(casalId)
        val ids = tarefas.map { it.id }.filter { it.isNotBlank() }.toSet()
        val vistosTarefas = PreferenciasRepository.obterTarefasVistas(contexto) ?: emptySet()

        val meuNome = CasalRepository.obterNome(contexto) ?: ""
        val novasTarefas = tarefas
            .filter { it.id in ids && it.id !in vistosTarefas && !it.concluida }
            .filter { it.criadoPor.isNotEmpty() && it.criadoPor != meuNome }
            .sortedByDescending { it.atualizadoEm }

        val tarefasNovas = novasTarefas.map { it.titulo }

        // Marcar tarefas como vistas para não notificar de novo
        if (tarefas.isNotEmpty() && tarefasNovas.isEmpty()) {
            // Primeira sincronização: registra o que já existe
            if (vistosTarefas.isEmpty()) {
                PreferenciasRepository.salvarTarefasVistas(contexto, ids)
            }
        }

        // Salvar o que viu
        if (statusMudou) {
            PreferenciasRepository.salvarVisto(
                contexto,
                VistoParceiro(hoje, st.estado, st.nota)
            )
        }

        // Disparar notificações personalizadas pelo perfil do parceiro
        if (notificar && !ModoDoDiaApp.emPrimeiroPlano) {
            val sujeito = nomeParceiro.ifBlank { Notificacoes.pronomeSujeito(estiloParceiro) }
            val posse = Notificacoes.pronomePosse(estiloParceiro)
            when {
                statusMudou && tarefasNovas.isNotEmpty() -> {
                    Notificacoes.mostrarStatusComTarefa(
                        context = contexto,
                        estado = st.estado,
                        nota = st.nota,
                        titularesTarefas = tarefasNovas.take(3),
                        estilo = estiloParceiro,
                        nomeParceiro = nomeParceiro
                    )
                }
                statusMudou && (st.estado.isNotEmpty() || st.nota.isNotBlank()) -> {
                    Notificacoes.mostrar(
                        context = contexto,
                        titulo = "$sujeito atualizou 💞",
                        corpo = corpoNotificacao(st.estado, st.nota, estiloParceiro),
                        estado = st.estado,
                        estilo = estiloParceiro
                    )
                }
                tarefasNovas.isNotEmpty() && vistosTarefas.isNotEmpty() -> {
                    val titulo = if (tarefasNovas.size == 1) {
                        "Nova tarefa $posse 💞"
                    } else {
                        "${tarefasNovas.size} tarefas novas $posse 💞"
                    }
                    val corpo = tarefasNovas.take(3).joinToString(separator = "\n") { "• $it" } +
                            if (tarefasNovas.size > 3) "\n• e mais ${tarefasNovas.size - 3}…" else ""
                    Notificacoes.mostrar(
                        context = contexto,
                        titulo = titulo,
                        corpo = corpo,
                        id = Notificacoes.ID_TAREFA,
                        estado = st.estado,
                        estilo = estiloParceiro
                    )
                }
            }
        }

        return statusMudou
    }

    /**
     * Marca as tarefas visíveis na tela como já vistas, para não notificar
     * depois algo que a pessoa acabou de ver.
     */
    suspend fun marcarTarefasVistas(contexto: Context, tarefas: List<String>) {
        val limpos = tarefas.filter { it.isNotBlank() }.toSet()
        PreferenciasRepository.salvarTarefasVistas(contexto, limpos)
    }

    private fun corpoNotificacao(estado: String, nota: String, estilo: EstiloAvatar): String {
        val pronome = Notificacoes.pronomeSujeito(estilo)
        val rotulo = Notificacoes.rotuloEstado(estado)
        return when {
            rotulo.isNotEmpty() && nota.isNotBlank() -> "$pronome está: $rotulo — \"$nota\""
            rotulo.isNotEmpty() -> "$pronome está: $rotulo"
            else -> "$pronome escreveu: \"$nota\""
        }
    }
}
