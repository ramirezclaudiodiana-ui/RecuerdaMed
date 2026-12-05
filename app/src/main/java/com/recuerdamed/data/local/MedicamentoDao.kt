package com.recuerdamed.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicamentoDao {

    @Insert
    suspend fun insertar(medicamento: Medicamento): Long   // devuelve el id generado

    @Update
    suspend fun actualizar(medicamento: Medicamento)

    @Query("SELECT * FROM medicamento WHERE id = :id")
    suspend fun obtenerPorId(id: Long): Medicamento?

    // Para la pantalla Medicinas (se actualiza sola cuando cambian los datos)
    @Query("SELECT * FROM medicamento WHERE activo = 1 ORDER BY nombre")
    fun observarActivos(): Flow<List<Medicamento>>

    // Para el Worker que genera las tomas
    @Query("SELECT * FROM medicamento WHERE activo = 1")
    suspend fun obtenerActivos(): List<Medicamento>

    // "Borrar" un medicamento = desactivarlo, para conservar su historial
    @Query("""
        UPDATE medicamento SET activo = 0, sincronizado = 0,
        updatedAt = CAST(strftime('%s','now') AS INTEGER) * 1000
        WHERE id = :id
    """)
    suspend fun desactivar(id: Long)

    // ---------- Sincronización con la nube ----------

    @Query("SELECT * FROM medicamento WHERE sincronizado = 0")
    suspend fun obtenerPendientesDeSubir(): List<Medicamento>

    // Solo marca como sincronizado si no cambió mientras se subía (updatedAt igual)
    @Query("UPDATE medicamento SET sincronizado = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun marcarSincronizado(id: Long, updatedAt: Long): Int

    @Query("SELECT COUNT(*) FROM medicamento WHERE sincronizado = 0")
    fun observarPendientesDeSubir(): Flow<Int>

    @Query("SELECT * FROM medicamento WHERE uuid = :uuid")
    suspend fun obtenerPorUuid(uuid: String): Medicamento?

    // Estas dos no tocan updatedAt ni sincronizado: solo guardan datos de la foto
    @Query("UPDATE medicamento SET fotoNube = :referencia WHERE id = :id")
    suspend fun guardarFotoNube(id: Long, referencia: String?)

    @Query("UPDATE medicamento SET fotoRuta = :ruta WHERE id = :id")
    suspend fun guardarFotoLocal(id: Long, ruta: String?)
}
