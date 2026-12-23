package com.stalker.verificacionapp

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovilesScreen(
    dao: NominaDao,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cerradas by dao.getCerradas().collectAsState(initial = emptyList())

    BackHandler(onBack = onClose)

    var diaFiltro by remember { mutableStateOf<String?>(null) }
    var movilFiltro by remember { mutableStateOf<String?>(null) }
    var expandido by remember { mutableStateOf<Long?>(null) }
    var editandoCierre by remember { mutableStateOf<Long?>(null) }
    var movilEditado by remember { mutableStateOf("") }
    var cierreAEliminar by remember { mutableStateOf<Long?>(null) }

    val formatoDia = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    val formatoFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    val diasDisponibles = cerradas.map { formatoDia.format(Date(it.cierreId)) }.distinct().sortedDescending()
    val movilesDisponibles = cerradas.map { it.quienNomina.ifBlank { "(sin móvil)" } }.distinct().sorted()

    val filtradas = cerradas.filter { n ->
        val diaOk = diaFiltro == null || formatoDia.format(Date(n.cierreId)) == diaFiltro
        val movilOk = movilFiltro == null || (n.quienNomina.ifBlank { "(sin móvil)" }) == movilFiltro
        diaOk && movilOk
    }

    val grupos = filtradas.groupBy { it.cierreId }.toList().sortedByDescending { it.first }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Nóminas por PDA", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1B5E20),
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp)
        ) {
            var mostrarMenuDia by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { mostrarMenuDia = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Día: ${diaFiltro ?: "Todos"}")
                }
                DropdownMenu(expanded = mostrarMenuDia, onDismissRequest = { mostrarMenuDia = false }) {
                    DropdownMenuItem(text = { Text("Todos") }, onClick = { diaFiltro = null; mostrarMenuDia = false })
                    diasDisponibles.forEach { d ->
                        DropdownMenuItem(text = { Text(d) }, onClick = { diaFiltro = d; mostrarMenuDia = false })
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            var mostrarMenuMovil by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { mostrarMenuMovil = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("PDA: ${movilFiltro ?: "Todos"}")
                }
                DropdownMenu(expanded = mostrarMenuMovil, onDismissRequest = { mostrarMenuMovil = false }) {
                    DropdownMenuItem(text = { Text("Todos") }, onClick = { movilFiltro = null; mostrarMenuMovil = false })
                    movilesDisponibles.forEach { m ->
                        DropdownMenuItem(text = { Text(m) }, onClick = { movilFiltro = m; mostrarMenuMovil = false })
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (grupos.isEmpty()) {
                Text("No hay nóminas cerradas con esos filtros.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    grupos.forEach { (cierreId, lista) ->
                        item(key = "grupo_$cierreId") {
                            val fecha = formatoFecha.format(Date(cierreId))
                            val totalBultos = lista.sumOf { it.bultos }
                            val movil = lista.firstOrNull()?.quienNomina?.ifBlank { "(sin móvil)" } ?: "(sin móvil)"
                            val abierto = expandido == cierreId
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("PDA: $movil", fontWeight = FontWeight.Bold)
                                            Text("Cierre: $fecha")
                                            Text("${lista.size} OF · $totalBultos bultos")
                                        }
                                        IconButton(onClick = { expandido = if (abierto) null else cierreId }) {
                                            Icon(
                                                if (abierto) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = "Ver OF",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        IconButton(onClick = {
                                            editandoCierre = cierreId
                                            movilEditado = lista.firstOrNull()?.quienNomina ?: ""
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Editar móvil", tint = MaterialTheme.colorScheme.onSurface)
                                        }
                                        IconButton(onClick = { cierreAEliminar = cierreId }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar cierre", tint = Color(0xFFC62828))
                                        }
                                    }
                                    if (abierto) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        lista.forEach { n ->
                                            Text(
                                                "• ${n.of} (${n.bultos})",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            val uri = ExportadorExcel.exportar(context, movil, lista, cierreId)
                                            if (uri != null) ExportadorExcel.abrir(context, uri)
                                        }) { Text("Excel", color = Color(0xFF2E7D32)) }
                                        TextButton(onClick = {
                                            val uri = ExportadorPDF.exportar(context, movil, lista, cierreId)
                                            if (uri != null) ExportadorPDF.abrir(context, uri)
                                        }) { Text("PDF", color = Color(0xFF2E7D32)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editandoCierre?.let { cierreId ->
        AlertDialog(
            onDismissRequest = { editandoCierre = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Editar móvil del cierre") },
            text = {
                OutlinedTextField(
                    value = movilEditado,
                    onValueChange = { movilEditado = it.replace("/", "") },
                    label = { Text("Móvil") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.updateMovilDeCierre(cierreId, movilEditado.trim())
                        editandoCierre = null
                        Toast.makeText(context, "Móvil actualizado", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Guardar", color = Color(0xFF2E7D32)) }
            },
            dismissButton = {
                TextButton(onClick = { editandoCierre = null }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }

    cierreAEliminar?.let { cierreId ->
        val lista = grupos.firstOrNull { it.first == cierreId }?.second ?: emptyList()
        val fecha = formatoFecha.format(Date(cierreId))
        val movil = lista.firstOrNull()?.quienNomina?.ifBlank { "(sin móvil)" } ?: "(sin móvil)"
        AlertDialog(
            onDismissRequest = { cierreAEliminar = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Eliminar cierre") },
            text = { Text("¿Eliminar el cierre del $fecha (PDA $movil) con ${lista.size} OF? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.deleteByCierreId(cierreId)
                        cierreAEliminar = null
                        Toast.makeText(context, "Cierre eliminado", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Eliminar", color = Color(0xFFC62828)) }
            },
            dismissButton = {
                TextButton(onClick = { cierreAEliminar = null }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }
}