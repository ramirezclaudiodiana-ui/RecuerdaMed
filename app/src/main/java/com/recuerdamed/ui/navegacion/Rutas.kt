package com.recuerdamed.ui.navegacion

/** Nombres de las pantallas para la navegación. */
object Rutas {
    const val BIENVENIDA = "bienvenida"
    const val HOY = "hoy"
    const val MEDICINAS = "medicinas"
    const val HISTORIAL = "historial"
    const val AJUSTES = "ajustes"

    const val ARG_ID = "id"
    const val EDITAR_RUTA = "editar?id={id}"

    /** Sin id (o -1) = medicamento nuevo; con id = editar ese medicamento. */
    fun editar(id: Long = -1L): String = "editar?id=$id"
}
