package com.recuerdamed.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formatos de fecha y hora en español de México, para que todas las pantallas se vean igual. */
object Formato {
    val LOCALE_MX: Locale = Locale.forLanguageTag("es-MX")

    private val formatoHora = DateTimeFormatter.ofPattern("h:mm a", LOCALE_MX)
    private val formatoFechaLarga = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LOCALE_MX)
    private val formatoFechaCorta = DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE_MX)

    fun hora(hora: LocalTime): String = hora.format(formatoHora)

    fun hora(fechaHora: LocalDateTime): String = fechaHora.toLocalTime().format(formatoHora)

    fun fechaLarga(fecha: LocalDate): String =
        fecha.format(formatoFechaLarga).replaceFirstChar { it.titlecase(LOCALE_MX) }

    fun fechaCorta(fecha: LocalDate): String = fecha.format(formatoFechaCorta)
}
