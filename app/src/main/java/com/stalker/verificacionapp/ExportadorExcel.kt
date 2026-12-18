package com.stalker.verificacionapp

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import org.dhatim.fastexcel.Workbook
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportadorExcel {

    fun exportar(
        context: Context,
        quienNomina: String,
        nominas: List<Nomina>,
        nombreBase: String = "Nomina"
    ): Uri? {
        val fecha = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val nombreArchivo = "${nombreBase}_$fecha.xlsx"

        val dirInterno = File(context.filesDir, "Documents")
        if (!dirInterno.exists()) dirInterno.mkdirs()
        val archivoInterno = File(dirInterno, nombreArchivo)
        escribirExcel(archivoInterno, quienNomina, nominas)

        val resolver = context.contentResolver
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

    fun exportarCerrada(
        context: Context,
        quienNomina: String,
        nominas: List<Nomina>
    ): Uri? = exportar(context, quienNomina, nominas, "NominaCerrada")

    fun compartir(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir nómina"))
    }

    private fun escribirExcel(
        archivo: File,
        quienNomina: String,
        nominas: List<Nomina>
    ) {
        val formatoFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        FileOutputStream(archivo).use { out ->
            val wb = Workbook(out, "VerificacionApp", "1.0")
            val ws = wb.newWorksheet("Nominacion")

            ws.value(0, 0, "NOMINACION ENTREGA A DOMICILIO")
            ws.style(0, 0).bold().set()

            ws.value(1, 0, "¿Quién nomina?")
            ws.value(1, 1, if (quienNomina.isBlank()) "(sin nombre)" else quienNomina)
            ws.value(2, 0, "Fecha")
            ws.value(2, 1, formatoFecha.format(Date()))

            val encabezados = listOf("OF", "Bultos", "Progreso", "Estado", "Nota", "Hora")
            encabezados.forEachIndexed { i, titulo ->
                ws.value(4, i, titulo)
                ws.style(4, i).bold().set()
            }

            var total = 0
            nominas.forEachIndexed { index, n ->
                val fila = 5 + index
                ws.value(fila, 0, n.of)
                ws.value(fila, 1, n.bultos)
                ws.value(fila, 2, "0/${n.bultos}")
                ws.value(fila, 3, n.estado)
                ws.value(fila, 4, n.nota)
                ws.value(fila, 5, formatoFecha.format(Date(n.fechaHora)))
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
            ws.width(2, 10.0)
            ws.width(3, 16.0)
            ws.width(4, 24.0)
            ws.width(5, 18.0)

            wb.finish()
        }
    }
}