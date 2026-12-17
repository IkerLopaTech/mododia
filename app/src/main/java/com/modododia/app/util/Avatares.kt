package com.modododia.app.util

import androidx.annotation.DrawableRes
import com.modododia.app.EstadoDia
import com.modododia.app.R
import com.modododia.app.data.EstiloAvatar

/** Mapeia o estado do dia para a ilustração predefinida do perfil escolhido (menina ou menino). */
@DrawableRes
fun avatarEstado(estado: EstadoDia, estilo: EstiloAvatar): Int = when (estilo) {
    EstiloAvatar.MULHER -> when (estado) {
        EstadoDia.NAO_SILABICO -> R.drawable.ic_mulher_nao_silabico
        EstadoDia.MONOSSILABICO -> R.drawable.ic_mulher_monossilabico
        EstadoDia.TAGARELA -> R.drawable.ic_mulher_tagarela
    }
    EstiloAvatar.HOMEM -> when (estado) {
        EstadoDia.NAO_SILABICO -> R.drawable.ic_homem_nao_silabico
        EstadoDia.MONOSSILABICO -> R.drawable.ic_homem_monossilabico
        EstadoDia.TAGARELA -> R.drawable.ic_homem_tagarela
    }
}
