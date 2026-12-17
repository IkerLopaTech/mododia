package com.modododia.app

enum class EstadoDia(
    val rotulo: String,
    val emoji: String
) {
    NAO_SILABICO("Não silábico", "🔇"),
    MONOSSILABICO("Monossilábico", "💬"),
    TAGARELA("Tagarela", "🗣️")
}