package com.stalker.verificacionapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NominaScreen()
                }
            }
        }
    }
}

@Composable
fun NominaScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("prefs", Context.MODE_PRIVATE) }
    val db = remember { AppDatabase.getDatabase(context) }
    val dao = db.nominaDao()
    val scope = rememberCoroutineScope()

    val nominas by dao.getActivas().collectAsState(initial = emptyList())

    var quienNomina by remember { mutableStateOf(prefs.getString("quien", "") ?: "") }
    var busqueda by remember { mutableStateOf("") }
    var mostrarDialogo by remember { mutableStateOf(false) }
    var mostrarHistorial by remember { mutableStateOf(false) }

    var ofInput by remember { mutableStateOf("") }
    var bultosInput by remember { mutableStateOf("") }
    var estadoInput by remember { mutableStateOf("Nominado") }
    var notaInput by remember { mutableStateOf("") }
    var campoActivo by remember { mutableStateOf("OF") }
    var editandoId by remember { mutableStateOf<Int?>(null) }

    var nominaAEliminar by remember { mutableStateOf<Nomina?>(null) }

    val totalBultos = nominas.sumOf { it.bultos }
    val nominasFiltradas = if (busqueda.isBlank()) nominas
    else nominas.filter { it.of.contains(busqueda.trim(), ignoreCase = true) }

    fun guardarOf() {
        if (ofInput.isBlank()) return
        val bultos = bultosInput.toIntOrNull() ?: 1
        scope.launch {
            if (editandoId != null) {
                val existente = nominas.firstOrNull { it.id == editandoId }
                if (existente != null) {
                    dao.update(
                        existente.copy(
                            of = ofInput.trim(),
                            bultos = bultos,
                            estado = estadoInput,
                            nota = notaInput.trim()
                        )
                    )
                }
            } else {
                val dup = dao.buscarActivaPorOf(ofInput.trim())
                if (dup != null) {
                    Toast.makeText(context, "Esa OF ya está en la nómina", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                dao.insert(
                    Nomina(
                        of = ofInput.trim(),
                        bultos = bultos,
                        estado = estadoInput,
                        nota = notaInput.trim(),
                        quienNomina = quienNomina
                    )
                )
            }
            ofInput = ""
            bultosInput = ""
            estadoInput = "Nominado"
            notaInput = ""
            campoActivo = "OF"
            editandoId = null
            mostrarDialogo = false
        }
    }

    fun cerrarNomina() {
        if (nominas.isEmpty()) return
        prefs.edit().putString("quien", quienNomina).apply()
        val cierreId = System.currentTimeMillis()
        val listaParaExportar = nominas.toList()
        scope.launch {
            // 1. Exportar automáticamente el Excel de la nómina antes de cerrar
            ExportadorExcel.exportarCerrada(context, quienNomina, listaParaExportar)
            // 2. Marcar las OF activas como cerradas con un cierreId común
            dao.cerrarActivas(cierreId)
            Toast.makeText(context, "Nómina cerrada, guardada y exportada", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "NOMINACION ENTREGA A DOMICILIO",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        OutlinedTextField(
            value = quienNomina,
            onValueChange = {
                quienNomina = it
                prefs.edit().putString("quien", it).apply()
            },
            label = { Text("¿Quién nomina?") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${nominas.size} OF · $totalBultos bultos", fontWeight = FontWeight.Medium)
            Row {
                IconButton(onClick = { mostrarHistorial = true }) {
                    Icon(Icons.Default.History, contentDescription = "Historial")
                }
                Button(onClick = {
                    ofInput = ""
                    bultosInput = ""
                    estadoInput = "Nominado"
                    notaInput = ""
                    campoActivo = "OF"
                    editandoId = null
                    mostrarDialogo = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Agregar OF")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = busqueda,
            onValueChange = { busqueda = it },
            label = { Text("Buscar OF") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(nominasFiltradas, key = { it.id }) { nomina ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("OF: ${nomina.of}", fontWeight = FontWeight.Bold)
                            Text("Bultos: ${nomina.bultos}  ·  ${nomina.estado}")
                            if (nomina.nota.isNotBlank()) {
                                Text("Nota: ${nomina.nota}", fontSize = 12.sp, color = Color.Gray)
                            }
                            val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nomina.fechaHora))
                            Text("Hora: $hora", fontSize = 11.sp, color = Color.Gray)
                        }
                        IconButton(onClick = {
                            ofInput = nomina.of
                            bultosInput = nomina.bultos.toString()
                            estadoInput = nomina.estado
                            notaInput = nomina.nota
                            campoActivo = "OF"
                            editandoId = nomina.id
                            mostrarDialogo = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { nominaAEliminar = nomina }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Eliminar",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { cerrarNomina() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64))
            ) {
                Text("Cerrar nómina")
            }
            Button(
                onClick = {
                    val uri = ExportadorExcel.exportar(context, quienNomina, nominas)
                    if (uri != null) {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "No hay app para abrir Excel", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        Toast.makeText(context, "Error al exportar", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Excel")
            }
            IconButton(onClick = {
                val uri = ExportadorExcel.exportar(context, quienNomina, nominas)
                if (uri != null) ExportadorExcel.compartir(context, uri)
            }) {
                Icon(Icons.Default.Share, contentDescription = "Compartir")
            }
        }
    }

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = {
                mostrarDialogo = false
                editandoId = null
            },
            title = { Text(if (editandoId == null) "Agregar OF" else "Editar OF") },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { campoActivo = "OF" },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (campoActivo == "OF") Color(0xFF2E7D32) else Color(0xFF4A4A4A)
                            )
                        ) { Text("OF") }
                        Button(
                            onClick = { campoActivo = "BULTOS" },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (campoActivo == "BULTOS") Color(0xFF2E7D32) else Color(0xFF4A4A4A)
                            )
                        ) { Text("Bultos") }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    CajaTexto(
                        valor = ofInput,
                        placeholder = "OF",
                        activo = campoActivo == "OF"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CajaTexto(
                        valor = bultosInput,
                        placeholder = "Bultos por OF (vacío = 1)",
                        activo = campoActivo == "BULTOS"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Nominado", "Pendiente", "En otra nómina").forEach { est ->
                            FilterChip(
                                selected = estadoInput == est,
                                onClick = { estadoInput = est },
                                label = { Text(est, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = notaInput,
                        onValueChange = { notaInput = it },
                        label = { Text("Nota (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    TecladoCalculadora(
                        onTecla = { tecla ->
                            when (tecla) {
                                "DEL" -> {
                                    if (campoActivo == "OF") ofInput = ofInput.dropLast(1)
                                    else bultosInput = bultosInput.dropLast(1)
                                }
                                "ENTER" -> {
                                    if (campoActivo == "OF" && ofInput.isNotBlank()) {
                                        campoActivo = "BULTOS"
                                    } else {
                                        guardarOf()
                                    }
                                }
                                "." -> { /* ignorar el punto */ }
                                else -> {
                                    if (campoActivo == "OF") ofInput += tecla
                                    else bultosInput += tecla
                                }
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { guardarOf() }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    mostrarDialogo = false
                    editandoId = null
                }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (mostrarHistorial) {
        HistorialDialog(
            dao = dao,
            context = context,
            onClose = { mostrarHistorial = false }
        )
    }

    nominaAEliminar?.let { nomina ->
        AlertDialog(
            onDismissRequest = { nominaAEliminar = null },
            title = { Text("Eliminar OF") },
            text = { Text("¿Seguro que quieres eliminar la OF ${nomina.of} (${nomina.bultos} bultos)?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.deleteById(nomina.id)
                        nominaAEliminar = null
                    }
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { nominaAEliminar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun CajaTexto(valor: String, placeholder: String, activo: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(
                Modifier.border(
                    border = BorderStroke(2.dp, if (activo) Color(0xFF2E7D32) else Color.Gray),
                    shape = RoundedCornerShape(4.dp)
                )
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = if (valor.isEmpty()) placeholder else valor,
            color = if (valor.isEmpty()) Color.Gray else Color.White,
            fontWeight = if (activo) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun HistorialDialog(dao: NominaDao, context: Context, onClose: () -> Unit) {
    val cerradas by dao.getCerradas().collectAsState(initial = emptyList())

    val grupos = cerradas.groupBy { it.cierreId }
        .toList()
        .sortedByDescending { it.first }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Historial de nóminas") },
        text = {
            if (grupos.isEmpty()) {
                Text("No hay nóminas cerradas todavía.")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    grupos.forEach { (cierreId, lista) ->
                        item(key = "grupo_$cierreId") {
                            val fecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                .format(Date(cierreId))
                            val totalBultos = lista.sumOf { it.bultos }
                            val quien = lista.firstOrNull()?.quienNomina ?: "(sin nombre)"
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Cierre: $fecha", fontWeight = FontWeight.Bold)
                                    Text("Quién: $quien")
                                    Text("${lista.size} OF · $totalBultos bultos")
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            val uri = ExportadorExcel.exportarCerrada(context, quien, lista)
                                            if (uri != null) {
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                try {
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                }
                                            }
                                        }) { Text("Ver Excel") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Cerrar") }
        }
    )
}

@Composable
fun TecladoCalculadora(onTecla: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Tecla("7", 1f, onTecla)
            Tecla("8", 1f, onTecla)
            Tecla("9", 1f, onTecla)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Tecla("4", 1f, onTecla)
            Tecla("5", 1f, onTecla)
            Tecla("6", 1f, onTecla)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Tecla("1", 1f, onTecla)
            Tecla("2", 1f, onTecla)
            Tecla("3", 1f, onTecla)
            IconoTecla(Icons.AutoMirrored.Filled.Backspace, 0.7f, Color(0xFF424242), onTecla, "DEL")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Tecla("0", 2f, onTecla)
            Tecla(".", 1f, onTecla)
            IconoTecla(Icons.Default.Check, 0.7f, Color(0xFF2E7D32), onTecla, "ENTER")
        }
    }
}

@Composable
fun RowScope.Tecla(texto: String, peso: Float, onTecla: (String) -> Unit) {
    Button(
        onClick = { onTecla(texto) },
        modifier = Modifier
            .weight(peso)
            .height(56.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A4A4A))
    ) {
        Text(texto, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RowScope.IconoTecla(
    icono: ImageVector,
    peso: Float,
    color: Color,
    onTecla: (String) -> Unit,
    tecla: String
) {
    Button(
        onClick = { onTecla(tecla) },
        modifier = Modifier
            .weight(peso)
            .height(56.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Icon(icono, contentDescription = tecla)
    }
}