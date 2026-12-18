package com.stalker.verificacionapp

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nominas")
data class Nomina(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val of: String,
    val bultos: Int,
    val estado: String = "Nominado",
    val nota: String = "",
    val fechaHora: Long = System.currentTimeMillis(),
    val quienNomina: String = "",
    val cerrada: Boolean = false,
    val cierreId: Long = 0L
)