package com.stalker.verificacionapp

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import org.dhatim.fastexcel.Workbook
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportadorExcel {

    fun exportar(
        context: Context,
        movilNomina: String,
        nominas: List<Nomina>,
        cierreId: Long? = null
    ): Uri? {
        val nombreArchivo = nombreArchivo("xlsx", cierreId, movilNomina)

        val dirInterno = File(context.filesDir, "Documents")
        if (!dirInterno.exists()) dirInterno.mkdirs()
        val archivoInterno = File(dirInterno, nombreArchivo)
        escribirExcel(archivoInterno, movilNomina, nominas, cierreId)

        val resolver = context.contentResolver
        val sel = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(nombreArchivo, "%VerificacionApp%")
        try {
            resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, sel, args)
        } catch (_: Exception) {
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombreArchivo)
            put(MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VerificacionApp")
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        uri?.let {
            resolver.openOutputStream(it)?.use { out ->
                archivoInterno.inputStream().copyTo(out)
            }
        }
        return uri
    }

    fun abrir(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun compartir(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir nómina"))
    }

    fun respaldarBase(context: Context, todas: List<Nomina>): String {
        val fecha = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val nombreArchivo = "Respaldo_$fecha.json"

        val arr = JSONArray()
        todas.forEach { n ->
            val o = JSONObject()
            o.put("id", n.id)
            o.put("of", n.of)
            o.put("bultos", n.bultos)
            o.put("estado", n.estado)
            o.put("nota", n.nota)
            o.put("fechaHora", n.fechaHora)
            o.put("quienNomina", n.quienNomina)
            o.put("cerrada", n.cerrada)
            o.put("cierreId", n.cierreId)
            arr.put(o)
        }

        val dirInterno = File(context.filesDir, "Documents")
        if (!dirInterno.exists()) dirInterno.mkdirs()
        val archivoInterno = File(dirInterno, nombreArchivo)
        archivoInterno.writeText(arr.toString(2))

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombreArchivo)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VerificacionApp/backup")
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        uri?.let {
            resolver.openOutputStream(it)?.use { out ->
                archivoInterno.inputStream().copyTo(out)
            }
        }
        return "Descargas/VerificacionApp/backup/$nombreArchivo"
    }

    // Nombre: pantalla principal -> "Nomina.ext"
    // Cierre -> "Nomina_ddMMyy_HHmm_movil.ext" (o sin movil si está vacío)
    private fun nombreArchivo(ext: String, cierreId: Long?, movil: String): String {
        return if (cierreId == null) {
            "Nomina.$ext"
        } else {
            val fecha = SimpleDateFormat("ddMMyy_HHmm", Locale.getDefault()).format(Date(cierreId))
            val movilLimpio = movil.trim()
            if (movilLimpio.isBlank()) "Nomina_$fecha.$ext" else "Nomina_${fecha}_${movilLimpio}.$ext"
        }
    }

    private fun escribirExcel(
        archivo: File,
        movilNomina: String,
        nominas: List<Nomina>,
        cierreId: Long?
    ) {
        val formatoFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        FileOutputStream(archivo).use { out ->
            val wb = Workbook(out, "VerificacionApp", "1.0")
            val ws = wb.newWorksheet("Nominacion")

            ws.value(0, 0, "NOMINACION ENTREGA A DOMICILIO")
            ws.style(0, 0).bold().set()

            ws.value(1, 0, "Móvil a nominar")
            ws.value(1, 1, if (movilNomina.isBlank()) "(sin móvil)" else movilNomina)

            ws.value(2, 0, "Fecha")
            val fechaCab = if (cierreId != null) formatoFecha.format(Date(cierreId)) else formatoFecha.format(Date())
            ws.value(2, 1, fechaCab)

            val encabezados = listOf("OF", "Bultos", "Hora", "Nota")
            encabezados.forEachIndexed { i, titulo ->
                ws.value(4, i, titulo)
                ws.style(4, i).bold().set()
            }

            var total = 0
            nominas.forEachIndexed { index, n ->
                val fila = 5 + index
                ws.value(fila, 0, n.of)
                ws.value(fila, 1, n.bultos)
                ws.value(fila, 2, formatoFecha.format(Date(n.fechaHora)))
                ws.value(fila, 3, n.nota)
                total += n.bultos
            }

            val filaTotal = 5 + nominas.size + 1
            ws.value(filaTotal, 0, "TOTAL BULTOS")
            ws.style(filaTotal, 0).bold().set()
            ws.value(filaTotal, 1, total)
            ws.style(filaTotal, 1).bold().set()

            ws.value(filaTotal + 1, 0, "TOTAL OF")
            ws.style(filaTotal + 1, 0).bold().set()
            ws.value(filaTotal + 1, 1, nominas.size)

            ws.width(0, 18.0)
            ws.width(1, 10.0)
            ws.width(2, 20.0)
            ws.width(3, 26.0)

            wb.finish()
        }
    }
}