package com.stalker.verificacionapp

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportadorPDF {

    fun exportar(
        context: Context,
        movilNomina: String,
        nominas: List<Nomina>,
        cierreId: Long? = null
    ): Uri? {
        val nombreArchivo = nombreArchivo(cierreId, movilNomina)

        val dirInterno = File(context.filesDir, "Documents")
        if (!dirInterno.exists()) dirInterno.mkdirs()
        val archivo = File(dirInterno, nombreArchivo)

        val doc = PdfDocument()
        val tituloPaint = Paint().apply {
            isAntiAlias = true
            textSize = 16f
            isFakeBoldText = true
            color = Color.BLACK
        }
        val textoPaint = Paint().apply {
            isAntiAlias = true
            textSize = 11f
            color = Color.BLACK
        }
        val negritaPaint = Paint().apply {
            isAntiAlias = true
            textSize = 11f
            isFakeBoldText = true
            color = Color.BLACK
        }
        val lineaPaint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 0.7f
        }

        val anchoPagina = 595
        val altoPagina = 842
        val margen = 40f
        val lineHeight = 18f
        val colOf = margen
        val colBultos = margen + 150f
        val colHora = margen + 230f
        val colNota = margen + 380f

        val formatoHora = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

        var paginaNum = 1
        var pagina = doc.startPage(PdfDocument.PageInfo.Builder(anchoPagina, altoPagina, paginaNum).create())
        var canvas = pagina.canvas
        var y = margen

        fun dibujarCabecera() {
            canvas.drawText("NOMINACIÓN ENTREGA A DOMICILIO", margen, y + 16f, tituloPaint)
            y += 30f
            canvas.drawText("Móvil a nominar: ${if (movilNomina.isBlank()) "(sin móvil)" else movilNomina}", margen, y, textoPaint)
            y += 16f
            val fechaCab = if (cierreId != null) formatoHora.format(Date(cierreId)) else formatoHora.format(Date())
            canvas.drawText("Fecha: $fechaCab", margen, y, textoPaint)
            y += 24f
            canvas.drawText("OF", colOf, y, negritaPaint)
            canvas.drawText("Bultos", colBultos, y, negritaPaint)
            canvas.drawText("Hora", colHora, y, negritaPaint)
            canvas.drawText("Nota", colNota, y, negritaPaint)
            y += 6f
            canvas.drawLine(margen, y, anchoPagina - margen, y, lineaPaint)
            y += lineHeight
        }

        fun nuevaPagina() {
            doc.finishPage(pagina)
            paginaNum++
            pagina = doc.startPage(PdfDocument.PageInfo.Builder(anchoPagina, altoPagina, paginaNum).create())
            canvas = pagina.canvas
            y = margen
            dibujarCabecera()
        }

        dibujarCabecera()

        var totalBultos = 0
        nominas.forEach { n ->
            if (y > altoPagina - margen - 60) nuevaPagina()
            canvas.drawText(n.of, colOf, y, textoPaint)
            canvas.drawText(n.bultos.toString(), colBultos, y, textoPaint)
            canvas.drawText(formatoHora.format(Date(n.fechaHora)), colHora, y, textoPaint)
            canvas.drawText(n.nota, colNota, y, textoPaint)
            y += lineHeight
            totalBultos += n.bultos
        }

        y += 8f
        canvas.drawLine(margen, y, anchoPagina - margen, y, lineaPaint)
        y += 20f
        canvas.drawText("TOTAL: ${nominas.size} OF · $totalBultos bultos", margen, y, negritaPaint)
        y += 28f
        canvas.drawText("Generado por Control Nómina - ${formatoHora.format(Date())}", margen, y, textoPaint)

        doc.finishPage(pagina)
        FileOutputStream(archivo).use { out -> doc.writeTo(out) }
        doc.close()

        val resolver = context.contentResolver
        val sel = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(nombreArchivo, "%VerificacionApp%")
        try {
            resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, sel, args)
        } catch (_: Exception) {
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombreArchivo)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VerificacionApp")
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        uri?.let {
            resolver.openOutputStream(it)?.use { out -> archivo.inputStream().copyTo(out) }
        }
        return uri
    }

    fun abrir(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun nombreArchivo(cierreId: Long?, movil: String): String {
        return if (cierreId == null) {
            "Nomina.pdf"
        } else {
            val fecha = SimpleDateFormat("ddMMyy_HHmm", Locale.getDefault()).format(Date(cierreId))
            val movilLimpio = movil.trim()
            if (movilLimpio.isBlank()) "Nomina_$fecha.pdf" else "Nomina_${fecha}_${movilLimpio}.pdf"
        }
    }
}