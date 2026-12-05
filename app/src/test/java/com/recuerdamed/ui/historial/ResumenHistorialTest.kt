package com.recuerdamed.ui.historial

import com.recuerdamed.data.local.EstadoToma
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ResumenHistorialTest {

    private fun registro(
        id: Long,
        hora: LocalDateTime,
        estado: EstadoToma,
        real: LocalDateTime? = null,
        nombre: String = "Paracetamol"
    ) = RegistroHistorial(id, hora, nombre, "1 pastilla", estado, real)

    @Test
    fun sinRegistros_avisaQueNoHayTomas() {
        val texto = ResumenHistorial.construir("Últimos 7 días", emptyList())
        assertTrue(texto.contains("No hay tomas registradas"))
    }

    @Test
    fun cuentaTomadasYOmitidas() {
        val base = LocalDateTime.of(2026, 11, 12, 8, 0)
        val registros = listOf(
            registro(1, base, EstadoToma.TOMADA, base.plusMinutes(5)),
            registro(2, base.plusHours(12), EstadoToma.OMITIDA),
            registro(3, base.plusDays(1), EstadoToma.TOMADA, base.plusDays(1))
        )
        val texto = ResumenHistorial.construir("Últimos 7 días", registros)
        assertTrue(texto.contains("Tomadas: 2"))
        assertTrue(texto.contains("Omitidas: 1"))
    }

    @Test
    fun incluyeNombreYMarcaLaOmitida() {
        val base = LocalDateTime.of(2026, 11, 12, 20, 0)
        val texto = ResumenHistorial.construir(
            "Todo el historial",
            listOf(registro(1, base, EstadoToma.OMITIDA, nombre = "Metformina"))
        )
        assertTrue(texto.contains("Metformina"))
        assertTrue(texto.contains("omitida"))
    }
}
