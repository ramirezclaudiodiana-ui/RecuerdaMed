package com.recuerdamed.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@Entity(tableName = "medicamento", indices = [Index(value = ["uuid"], unique = true)])
data class Medicamento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val dosis: String,
    val fotoRuta: String? = null,
    val tipoHorario: TipoHorario,
    val intervaloHoras: Int? = null,      // solo si es CADA_X_HORAS
    val horaInicio: LocalTime? = null,    // solo si es CADA_X_HORAS
    val diasSemana: Set<DayOfWeek> = DayOfWeek.values().toSet(),
    val fechaInicio: LocalDate,
    val fechaFin: LocalDate? = null,
    val activo: Boolean = true,

    // ---------- Sincronización con la nube ----------
    /** Identificador estable: es el id del documento en Firestore (el id de Room cambia de un teléfono a otro). */
    val uuid: String = UUID.randomUUID().toString(),
    /** Última modificación (milisegundos). Si hay conflicto, gana el cambio más reciente. */
    val updatedAt: Long = System.currentTimeMillis(),
    /** false = tiene cambios que todavía no se suben a la nube. */
    val sincronizado: Boolean = false,
    /** Referencia a la foto ya subida (null = aún no se sube). */
    val fotoNube: String? = null
)