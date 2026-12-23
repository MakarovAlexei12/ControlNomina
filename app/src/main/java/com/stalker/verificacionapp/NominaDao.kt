package com.stalker.verificacionapp

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NominaDao {
    @Query("SELECT * FROM nominas WHERE cerrada = 0 ORDER BY id DESC")
    fun getActivas(): Flow<List<Nomina>>

    @Query("SELECT * FROM nominas WHERE cerrada = 1 ORDER BY cierreId DESC, id DESC")
    fun getCerradas(): Flow<List<Nomina>>

    @Query("SELECT * FROM nominas WHERE cerrada = 0 AND `of` = :numeroOf LIMIT 1")
    suspend fun buscarActivaPorOf(numeroOf: String): Nomina?

    @Insert
    suspend fun insert(nomina: Nomina)

    @Update
    suspend fun update(nomina: Nomina)

    @Query("DELETE FROM nominas WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM nominas WHERE cierreId = :cierreId")
    suspend fun deleteByCierreId(cierreId: Long)

    @Query("UPDATE nominas SET cerrada = 1, cierreId = :cierreId WHERE cerrada = 0")
    suspend fun cerrarActivas(cierreId: Long)

    @Query("SELECT * FROM nominas WHERE cierreId = :cierreId ORDER BY id ASC")
    suspend fun getPorCierre(cierreId: Long): List<Nomina>

    @Query("DELETE FROM nominas WHERE cerrada = 0")
    suspend fun borrarActivas()

    @Query("SELECT * FROM nominas ORDER BY id ASC")
    suspend fun getAllParaRespaldo(): List<Nomina>

    @Query("UPDATE nominas SET quienNomina = :nuevoMovil WHERE cierreId = :cierreId")
    suspend fun updateMovilDeCierre(cierreId: Long, nuevoMovil: String)
}