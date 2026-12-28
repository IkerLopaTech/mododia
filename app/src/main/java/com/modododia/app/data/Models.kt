package com.modododia.app.data

data class UsuarioFire(
    val uid: String = "",
    val casalId: String = "",
    val nome: String = "",
    val parceiroUid: String = "",
    val fcmToken: String = "",
    val estilo: String = "MULHER"
)

data class CasalFire(
    val id: String = "",
    val codigo: String = "",
    val usuarioA: String = "",
    val usuarioB: String = "",
    val criadoEm: Long = 0L
)

data class StatusDiaFire(
    val estado: String = "",          // NAO_SILABICO | MONOSSILABICO | TAGARELA
    val nota: String = "",
    val atualizadoEm: Long = 0L,
    val uid: String = "",
    val casalId: String = ""          // usado pelas regras do Firestore
)

data class TarefaFire(
    val id: String = "",
    val titulo: String = "",
    val descricao: String = "",
    val dataHoraMillis: Long = 0L,
    val atribuidoPara: String = "ambos",   // ambos | usuarioA | usuarioB
    val criadoPor: String = "",
    val recorrente: String = "nenhuma",    // nenhuma | diaria | semanal | mensal
    val diaSemana: Int = -1,               // 1=seg ... 7=dom (se semanal)
    val diaMes: Int = -1,                  // 1..31 (se mensal)
    val hora: Int = 9,
    val minuto: Int = 0,
    val dataInicioMillis: Long = 0L,       // data da primeira ocorrência
    val concluida: Boolean = false,
    val concluidaPor: String = "",
    val concluidaEmMillis: Long = 0L,
    val casalId: String = "",
    val atualizadoEm: Long = 0L
)

data class SalvarTarefaParams(
    val titulo: String,
    val descricao: String = "",
    val dataHoraMillis: Long,
    val atribuidoPara: String,
    val recorrente: String,
    val diaSemana: Int = -1,
    val diaMes: Int = -1,
    val hora: Int = 9,
    val minuto: Int = 0,
    val dataInicioMillis: Long
)

data class LocalizacaoFire(
    val uid: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timestamp: Long = 0L,
    val compartilhando: Boolean = true
)

data class AlarmeFire(
    val id: String = "",
    val casalId: String = "",
    val deUid: String = "",
    val deNome: String = "",
    val criadoEm: Long = 0L,
    val tipo: String = "ACORDA",
    val processado: Boolean = false,
    /** Timestamp exato em que o despertador deve tocar. */
    val dataHoraMillis: Long = 0L,
    val hora: Int = 7,
    val minuto: Int = 0
)
