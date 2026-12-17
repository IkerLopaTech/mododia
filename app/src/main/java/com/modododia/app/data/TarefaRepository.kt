package com.modododia.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

object TarefaRepository {

    private fun db() = FirebaseFirestore.getInstance()

    suspend fun salvarTarefa(casalId: String, tarefa: TarefaFire): String {
        val id = if (tarefa.id.isNotBlank()) tarefa.id else UUID.randomUUID().toString()
        val doc = tarefa.copy(
            id = id,
            casalId = casalId,
            atualizadoEm = System.currentTimeMillis()
        )
        db().collection("casais")
            .document(casalId)
            .collection("tarefas")
            .document(id)
            .set(doc)
            .await()
        return id
    }

    suspend fun alternarConcluida(
        casalId: String,
        tarefaId: String,
        concluida: Boolean,
        usuarioNomeOuUid: String
    ) {
        val updates = mapOf(
            "concluida" to concluida,
            "concluidaPor" to if (concluida) usuarioNomeOuUid else "",
            "concluidaEmMillis" to if (concluida) System.currentTimeMillis() else 0L,
            "atualizadoEm" to System.currentTimeMillis()
        )
        db().collection("casais")
            .document(casalId)
            .collection("tarefas")
            .document(tarefaId)
            .update(updates)
            .await()
    }

    suspend fun deletarTarefa(casalId: String, tarefaId: String) {
        db().collection("casais")
            .document(casalId)
            .collection("tarefas")
            .document(tarefaId)
            .delete()
            .await()
    }

    fun observarTarefas(
        casalId: String,
        onUpdate: (List<TarefaFire>) -> Unit
    ) {
        db().collection("casais")
            .document(casalId)
            .collection("tarefas")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val lista = snapshot.documents.mapNotNull { it.toObject(TarefaFire::class.java) }
                onUpdate(lista)
            }
    }

    suspend fun listarTarefas(casalId: String): List<TarefaFire> {
        return db().collection("casais")
            .document(casalId)
            .collection("tarefas")
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(TarefaFire::class.java) }
    }
}
