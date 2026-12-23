package com.stalker.verificacionapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VerdeMarca = Color(0xFF2E7D32)
private val VerdeOscuro = Color(0xFF1B5E20)
private val GrisBoton = Color(0xFF455A64)
private val Ambar = Color(0xFFFFA000)
private val RojoError = Color(0xFFC62828)

@ExperimentalGetImage
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("prefs", Context.MODE_PRIVATE)
        setContent {
            var tema by remember { mutableStateOf(prefs.getString("tema", "Sistema") ?: "Sistema") }
            val oscuro = when (tema) {
                "Claro" -> false
                "Oscuro" -> true
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                val transparente = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(transparente),
                    navigationBarStyle = if (oscuro) SystemBarStyle.dark(transparente)
                    else SystemBarStyle.light(transparente, transparente)
                )
            }
            val colores = if (oscuro) {
                darkColorScheme(
                    primary = VerdeMarca,
                    onPrimary = Color.White,
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E),
                    surfaceVariant = Color(0xFF2A2A2A)
                )
            } else {
                lightColorScheme(
                    primary = VerdeMarca,
                    onPrimary = Color.White,
                    background = Color(0xFFF5F5F5),
                    surface = Color.White,
                    surfaceVariant = Color(0xFFE6E6E6)
                )
            }
            MaterialTheme(colorScheme = colores) {
                AppRoot(
                    tema = tema,
                    onCambiarTema = {
                        tema = when (tema) {
                            "Sistema" -> "Claro"
                            "Claro" -> "Oscuro"
                            else -> "Sistema"
                        }
                        prefs.edit().putString("tema", tema).apply()
                    }
                )
            }
        }
    }
}

@ExperimentalGetImage
@Composable
fun AppRoot(tema: String, onCambiarTema: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("prefs", Context.MODE_PRIVATE) }
    val db = remember { AppDatabase.getDatabase(context) }
    val dao = db.nominaDao()
    val scope = rememberCoroutineScope()

    var mostrarMoviles by rememberSaveable { mutableStateOf(false) }

    if (mostrarMoviles) {
        MovilesScreen(dao = dao, onClose = { mostrarMoviles = false })
    } else {
        NominaScreen(
            prefs = prefs,
            dao = dao,
            scope = scope,
            tema = tema,
            onCambiarTema = onCambiarTema,
            onAbrirMoviles = { mostrarMoviles = true }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalGetImage
@Composable
fun NominaScreen(
    prefs: android.content.SharedPreferences,
    dao: NominaDao,
    scope: kotlinx.coroutines.CoroutineScope,
    tema: String,
    onCambiarTema: () -> Unit,
    onAbrirMoviles: () -> Unit
) {
    val context = LocalContext.current
    val nominas by dao.getActivas().collectAsState(initial = emptyList())

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var busqueda by rememberSaveable { mutableStateOf("") }
    var mostrarDialogo by rememberSaveable { mutableStateOf(false) }
    var mostrarHistorial by remember { mutableStateOf(false) }
    var mostrarEscaner by remember { mutableStateOf(false) }
    var orden by remember { mutableStateOf(prefs.getString("orden", "reciente") ?: "reciente") }

    var ofInput by rememberSaveable { mutableStateOf("") }
    var bultosInput by rememberSaveable { mutableStateOf("") }
    var notaInput by rememberSaveable { mutableStateOf("") }
    var campoActivo by rememberSaveable { mutableStateOf("OF") }
    var editandoId by rememberSaveable { mutableStateOf<Int?>(null) }

    var nominaAEliminar by remember { mutableStateOf<Nomina?>(null) }
    var mostrarConfirmCerrar by rememberSaveable { mutableStateOf(false) }
    var mostrarConfirmBorrarTodo by remember { mutableStateOf(false) }
    var movilCierre by rememberSaveable { mutableStateOf(prefs.getString("movil", "") ?: "") }

    var mostrarAyuda by rememberSaveable { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var avisoRepetida by remember { mutableStateOf<String?>(null) }

    val selectorRespaldo = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val n = restaurarRespaldo(context, dao, uri)
                Toast.makeText(context, "Restauradas $n OF", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "No se pudo restaurar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val totalBultos = nominas.sumOf { it.bultos }

    val nominasFiltradas = nominas
        .filter { busqueda.isBlank() || it.of.contains(busqueda.trim(), ignoreCase = true) }
        .let { lista ->
            when (orden) {
                "of" -> lista.sortedBy { it.of }
                else -> lista.sortedByDescending { it.id }
            }
        }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    fun vibrar() {
        try {
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(30)
            }
        } catch (_: Exception) {}
    }

    fun guardarOf(confirmada: Boolean = false) {
        if (ofInput.isBlank() || guardando) return
        val ofLimpia = ofInput.trim().take(12)
        val bultos = (bultosInput.toIntOrNull() ?: 1).coerceAtLeast(1)
        guardando = true
        scope.launch {
          try {
            val dup = dao.buscarActivaPorOf(ofLimpia)
            if (dup != null && dup.id != editandoId) {
                Toast.makeText(context, "Esa OF ya está en la nómina", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val ofAnterior = nominas.firstOrNull { it.id == editandoId }?.of
            if (!confirmada && ofAnterior != ofLimpia) {
                val previa = dao.getCerradas().first()
                    .filter { it.of == ofLimpia }
                    .maxByOrNull { it.cierreId }
                if (previa != null) {
                    val fecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(previa.cierreId))
                    avisoRepetida = "La OF $ofLimpia ya se nominó el $fecha (móvil ${previa.quienNomina}). ¿Agregarla igual?"
                    return@launch
                }
            }
            if (editandoId != null) {
                val existente = nominas.firstOrNull { it.id == editandoId }
                if (existente != null) {
                    dao.update(
                        existente.copy(
                            of = ofLimpia,
                            bultos = bultos,
                            nota = notaInput.trim()
                        )
                    )
                }
            } else {
                dao.insert(
                    Nomina(
                        of = ofLimpia,
                        bultos = bultos,
                        estado = "Nominado",
                        nota = notaInput.trim(),
                        quienNomina = ""
                    )
                )
                vibrar()
            }
            ofInput = ""
            bultosInput = ""
            notaInput = ""
            campoActivo = "OF"
            editandoId = null
            mostrarDialogo = false
          } finally {
            guardando = false
          }
        }
    }

    fun cerrarNominaConMovil(movil: String) {
        if (nominas.isEmpty()) return
        prefs.edit().putString("movil", movil).apply()
        val cierreId = System.currentTimeMillis()
        val lista = nominas.map { it.copy(quienNomina = movil) }
        scope.launch {
            try {
                val exportado = withContext(Dispatchers.IO) {
                    val excel = ExportadorExcel.exportar(context, movil, lista, cierreId)
                    val pdf = ExportadorPDF.exportar(context, movil, lista, cierreId)
                    excel != null && pdf != null
                }
                if (!exportado) {
                    Toast.makeText(context, "Falló la exportación; la nómina sigue abierta", Toast.LENGTH_LONG).show()
                    return@launch
                }
                lista.forEach { dao.update(it) }
                dao.cerrarActivas(cierreId)
                Toast.makeText(context, "Nómina cerrada, guardada y exportada (Excel + PDF)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error al cerrar: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Text("Menú", modifier = Modifier.padding(16.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Nóminas por PDA") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onAbrirMoviles()
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Historial") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        mostrarHistorial = true
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Restaurar respaldo") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        selectorRespaldo.launch(arrayOf("application/json", "application/octet-stream"))
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Respaldar base") },
                    selected = false,
                    onClick = {
                        scope.launch {
                            drawerState.close()
                            val todas = dao.getAllParaRespaldo()
                            val ruta = ExportadorExcel.respaldarBase(context, todas)
                            Toast.makeText(context, "Respaldo: $ruta", Toast.LENGTH_LONG).show()
                        }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Tema: $tema") },
                    selected = false,
                    onClick = onCambiarTema
                )
                NavigationDrawerItem(
                    label = { Text("Ayuda") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        mostrarAyuda = true
                    }
                )
            }
        },
        gesturesEnabled = true
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("NOMINACIÓN", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Entrega a domicilio", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menú", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VerdeOscuro,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = {},
                            label = { Text("${nominas.size} OF", fontWeight = FontWeight.Bold) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = VerdeMarca.copy(alpha = 0.25f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("$totalBultos bultos", fontWeight = FontWeight.Bold) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = GrisBoton.copy(alpha = 0.5f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { mostrarEscaner = true }) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = "Escanear etiqueta", tint = VerdeMarca)
                        }
                        Button(
                            onClick = {
                                ofInput = ""
                                bultosInput = ""
                                notaInput = ""
                                campoActivo = "OF"
                                editandoId = null
                                mostrarDialogo = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VerdeMarca)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Agregar OF")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = busqueda,
                        onValueChange = { busqueda = it },
                        label = { Text("Buscar OF") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VerdeMarca,
                            unfocusedBorderColor = Color.Gray
                        )
                    )
                    TextButton(onClick = {
                        orden = if (orden == "of") "reciente" else "of"
                        prefs.edit().putString("orden", orden).apply()
                    }) {
                        Icon(Icons.Default.Sort, contentDescription = "Ordenar", tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (orden == "of") "N° OF" else "Recientes", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(nominasFiltradas, key = { it.id }) { nomina ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, VerdeMarca.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("OF ${nomina.of}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${nomina.bultos} bultos", fontSize = 13.sp, color = VerdeMarca)
                                    if (nomina.nota.isNotBlank()) {
                                        Text("Nota: ${nomina.nota}", fontSize = 12.sp, color = Color.Gray)
                                    }
                                    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nomina.fechaHora))
                                    Text("Hora: $hora", fontSize = 11.sp, color = Color.Gray)
                                }
                                IconButton(onClick = {
                                    ofInput = nomina.of
                                    bultosInput = nomina.bultos.toString()
                                    notaInput = nomina.nota
                                    campoActivo = "OF"
                                    editandoId = nomina.id
                                    mostrarDialogo = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(onClick = { nominaAEliminar = nomina }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = RojoError)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        movilCierre = prefs.getString("movil", "") ?: ""
                        mostrarConfirmCerrar = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GrisBoton)
                ) { Text("Cerrar nómina") }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { mostrarConfirmBorrarTodo = true }) {
                        Text("Borrar nómina activa", color = RojoError, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (mostrarEscaner) {
        EscanerScreen(
            onCodigoLeido = { codigo ->
                mostrarEscaner = false
                val limpio = codigo.trim()
                val ofExtraida: String
                val bultosExtraidos: String
                if (limpio.length >= 26 && limpio.all { it.isDigit() }) {
                    ofExtraida = limpio.substring(14, 23)
                    bultosExtraidos = limpio.substring(23, 26).toIntOrNull()?.toString() ?: ""
                } else {
                    ofExtraida = limpio.replace(".", "").take(12)
                    bultosExtraidos = ""
                }
                ofInput = ofExtraida
                bultosInput = bultosExtraidos
                notaInput = ""
                campoActivo = "BULTOS"
                editandoId = null
                mostrarDialogo = true
            },
            onClose = { mostrarEscaner = false }
        )
    }

    if (mostrarDialogo) {
        AlertDialog(
            onDismissRequest = {
                mostrarDialogo = false
                editandoId = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (editandoId == null) "Agregar OF" else "Editar OF", fontWeight = FontWeight.Bold) },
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
                                containerColor = if (campoActivo == "OF") VerdeMarca else Color(0xFF4A4A4A)
                            )
                        ) { Text("OF") }
                        Button(
                            onClick = { campoActivo = "BULTOS" },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (campoActivo == "BULTOS") VerdeMarca else Color(0xFF4A4A4A)
                            )
                        ) { Text("Bultos") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CajaTexto(valor = ofInput, placeholder = "OF", activo = campoActivo == "OF")
                    Spacer(modifier = Modifier.height(8.dp))
                    CajaTexto(valor = bultosInput, placeholder = "Bultos por OF (vacío = 1)", activo = campoActivo == "BULTOS")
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
                                    if (campoActivo == "OF" && ofInput.isNotBlank()) campoActivo = "BULTOS"
                                    else guardarOf()
                                }
                                "." -> {}
                                else -> {
                                    if (campoActivo == "OF") {
                                        if (ofInput.length < 12) ofInput += tecla
                                    } else {
                                        val nuevo = (bultosInput + tecla).trimStart('0')
                                        if (nuevo.length <= 4) bultosInput = nuevo
                                    }
                                }
                            }
                        }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { guardarOf() }) { Text("Guardar", color = VerdeMarca) } },
            dismissButton = {
                TextButton(onClick = { mostrarDialogo = false; editandoId = null }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }

    avisoRepetida?.let { mensaje ->
        AlertDialog(
            onDismissRequest = { avisoRepetida = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("OF repetida") },
            text = { Text(mensaje) },
            confirmButton = {
                TextButton(onClick = {
                    avisoRepetida = null
                    guardarOf(confirmada = true)
                }) { Text("Agregar igual", color = Ambar) }
            },
            dismissButton = {
                TextButton(onClick = { avisoRepetida = null }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }

    if (mostrarConfirmCerrar) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmCerrar = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Cerrar nómina") },
            text = {
                Column {
                    Text("Se exportará el Excel y el PDF, y se archivará la nómina actual (${nominas.size} OF, $totalBultos bultos). ¿Continuar?")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = movilCierre,
                        onValueChange = { movilCierre = it.replace("/", "") },
                        label = { Text("Móvil a nominar") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = movilCierre.isNotBlank(),
                    onClick = {
                        mostrarConfirmCerrar = false
                        cerrarNominaConMovil(movilCierre.trim())
                    }
                ) { Text("Cerrar y exportar", color = if (movilCierre.isNotBlank()) VerdeMarca else Color.Gray) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmCerrar = false }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }

    if (mostrarConfirmBorrarTodo) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmBorrarTodo = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Borrar nómina activa") },
            text = { Text("Se eliminarán las ${nominas.size} OF de la nómina actual. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    mostrarConfirmBorrarTodo = false
                    scope.launch { dao.borrarActivas() }
                }) { Text("Borrar todo", color = RojoError) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmBorrarTodo = false }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }

    if (mostrarAyuda) {
        AyudaDialog(onClose = { mostrarAyuda = false })
    }

    if (mostrarHistorial) {
        HistorialDialog(dao = dao, context = context, onClose = { mostrarHistorial = false })
    }

    nominaAEliminar?.let { nomina ->
        AlertDialog(
            onDismissRequest = { nominaAEliminar = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Eliminar OF") },
            text = { Text("¿Seguro que quieres eliminar la OF ${nomina.of} (${nomina.bultos} bultos)?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.deleteById(nomina.id)
                        nominaAEliminar = null
                    }
                }) { Text("Eliminar", color = RojoError) }
            },
            dismissButton = {
                TextButton(onClick = { nominaAEliminar = null }) { Text("Cancelar", color = Color.Gray) }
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
                    border = BorderStroke(2.dp, if (activo) VerdeMarca else Color.Gray),
                    shape = RoundedCornerShape(4.dp)
                )
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = if (valor.isEmpty()) placeholder else valor,
            color = if (valor.isEmpty()) Color.Gray else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (activo) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun HistorialDialog(dao: NominaDao, context: Context, onClose: () -> Unit) {
    val cerradas by dao.getCerradas().collectAsState(initial = emptyList())
    val grupos = cerradas.groupBy { it.cierreId }.toList().sortedByDescending { it.first }
    var expandido by remember { mutableStateOf<Long?>(null) }
    var cierreAEliminar by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    var buscarOf by remember { mutableStateOf("") }
    val visibles = grupos.filter { (_, lista) ->
        buscarOf.isBlank() || lista.any { it.of.contains(buscarOf.trim()) }
    }
    val formatoFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Historial de nóminas", fontWeight = FontWeight.Bold) },
        text = {
            if (grupos.isEmpty()) {
                Text("No hay nóminas cerradas todavía.")
            } else {
              Column {
                OutlinedTextField(
                    value = buscarOf,
                    onValueChange = { buscarOf = it },
                    label = { Text("Buscar OF") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (visibles.isEmpty()) Text("Esa OF no está en el historial.")
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    visibles.forEach { (cierreId, lista) ->
                        item(key = "grupo_$cierreId") {
                            val fecha = formatoFecha.format(Date(cierreId))
                            val totalBultos = lista.sumOf { it.bultos }
                            val movil = lista.firstOrNull()?.quienNomina?.ifBlank { "(sin móvil)" } ?: "(sin móvil)"
                            val abierto = expandido == cierreId || buscarOf.isNotBlank()
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Cierre: $fecha", fontWeight = FontWeight.Bold)
                                            Text("Móvil: $movil")
                                            Text("${lista.size} OF · $totalBultos bultos")
                                        }
                                        TextButton(onClick = {
                                            expandido = if (abierto) null else cierreId
                                        }) { Text(if (abierto) "Ocultar" else "Ver OF", color = VerdeMarca) }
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
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = {
                                            val uri = ExportadorExcel.exportar(context, movil, lista, cierreId)
                                            if (uri != null) ExportadorExcel.abrir(context, uri)
                                        }) { Text("Excel", color = VerdeMarca) }
                                        TextButton(onClick = {
                                            val uri = ExportadorPDF.exportar(context, movil, lista, cierreId)
                                            if (uri != null) ExportadorPDF.abrir(context, uri)
                                        }) { Text("PDF", color = VerdeMarca) }
                                        IconButton(onClick = { cierreAEliminar = cierreId }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar cierre", tint = RojoError)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            val uri = ExportadorPDF.exportar(context, movil, lista, cierreId)
                                            if (uri != null) enviarPdf(context, uri)
                                        }) { Text("Enviar PDF", color = VerdeMarca) }
                                        TextButton(onClick = {
                                            val uri = ExportadorExcel.exportar(context, movil, lista, cierreId)
                                            if (uri != null) ExportadorExcel.compartir(context, uri)
                                        }) { Text("Enviar Excel", color = VerdeMarca) }
                                    }
                                }
                            }
                        }
                    }
                }
              }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar", color = VerdeMarca) } }
    )

    cierreAEliminar?.let { cierreId ->
        val lista = grupos.firstOrNull { it.first == cierreId }?.second ?: emptyList()
        val fecha = formatoFecha.format(Date(cierreId))
        val movil = lista.firstOrNull()?.quienNomina?.ifBlank { "(sin móvil)" } ?: "(sin móvil)"
        AlertDialog(
            onDismissRequest = { cierreAEliminar = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Eliminar cierre") },
            text = { Text("¿Eliminar el cierre del $fecha (Móvil $movil) con ${lista.size} OF? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        dao.deleteByCierreId(cierreId)
                        cierreAEliminar = null
                        Toast.makeText(context, "Cierre eliminado", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Eliminar", color = RojoError) }
            },
            dismissButton = {
                TextButton(onClick = { cierreAEliminar = null }) { Text("Cancelar", color = Color.Gray) }
            }
        )
    }
}

@Composable
fun TecladoCalculadora(onTecla: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tecla("7", 1f, onTecla); Tecla("8", 1f, onTecla); Tecla("9", 1f, onTecla)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tecla("4", 1f, onTecla); Tecla("5", 1f, onTecla); Tecla("6", 1f, onTecla)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tecla("1", 1f, onTecla); Tecla("2", 1f, onTecla); Tecla("3", 1f, onTecla)
            IconoTecla(Icons.AutoMirrored.Filled.Backspace, 0.7f, Color(0xFF424242), onTecla, "DEL")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Tecla("0", 2f, onTecla); Tecla(".", 1f, onTecla)
            IconoTecla(Icons.Default.Check, 0.7f, VerdeMarca, onTecla, "ENTER")
        }
    }
}

@Composable
fun RowScope.Tecla(texto: String, peso: Float, onTecla: (String) -> Unit) {
    Button(
        onClick = { onTecla(texto) },
        modifier = Modifier.weight(peso).height(56.dp),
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
        modifier = Modifier.weight(peso).height(56.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Icon(icono, contentDescription = tecla)
    }
}

private fun enviarPdf(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir nómina"))
}

// Agrega lo que falta sin borrar nada; devuelve cuántas OF restauró
private suspend fun restaurarRespaldo(context: Context, dao: NominaDao, uri: Uri): Int {
    val respaldo = withContext(Dispatchers.IO) {
        val texto = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("no se pudo leer el archivo")
        val arr = JSONArray(texto)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Nomina(
                of = o.getString("of"),
                bultos = o.getInt("bultos"),
                estado = o.optString("estado", "Nominado"),
                nota = o.optString("nota", ""),
                fechaHora = o.getLong("fechaHora"),
                quienNomina = o.optString("quienNomina", ""),
                cerrada = o.optBoolean("cerrada", false),
                cierreId = o.optLong("cierreId", 0L)
            )
        }
    }
    val existentes = dao.getAllParaRespaldo()
    val claves = existentes.map { it.of to it.fechaHora }.toSet()
    val activas = existentes.filter { !it.cerrada }.map { it.of }.toMutableSet()
    var cantidad = 0
    respaldo.forEach { n ->
        if ((n.of to n.fechaHora) !in claves && (n.cerrada || activas.add(n.of))) {
            dao.insert(n)
            cantidad++
        }
    }
    return cantidad
}

@Composable
fun AyudaDialog(onClose: () -> Unit) {
    val secciones = listOf(
        "Para qué sirve" to "Es una segunda comprobación de la nominación, para que nada salga sin nominar. El registro oficial sigue siendo el DLS.",
        "Agregar OF" to "Toca \"Agregar OF\", escribe el número y los bultos y toca Guardar. Si dejas los bultos vacíos se guarda 1. La nota es opcional.",
        "Escanear" to "Toca el icono de cámara y apunta al código de la etiqueta. Revisa los datos y toca Guardar.",
        "OF repetidas" to "No se puede repetir una OF en la nómina activa. Si ya salió en un cierre anterior, aparece un aviso y puedes agregarla igual.",
        "Editar y eliminar" to "Usa el lápiz o el basurero de cada OF.",
        "Buscar y ordenar" to "Busca por número de OF. El botón de orden cambia entre Recientes y N° OF.",
        "Cerrar nómina" to "Indica el móvil. Se crean el Excel y el PDF en Descargas/VerificacionApp y la nómina pasa al Historial. Si la exportación falla, sigue abierta.",
        "Borrar nómina activa" to "Elimina todas las OF sin cerrar. No se puede deshacer.",
        "Nóminas por PDA" to "Filtra los cierres por día y por móvil. Permite cambiar el móvil, abrir el Excel o PDF y eliminar un cierre.",
        "Historial" to "Busca una OF para saber en qué cierre salió. Puedes abrir o enviar el Excel y el PDF, o eliminar el cierre.",
        "Respaldar base" to "Guarda una copia de todas las nóminas en Descargas/VerificacionApp/backup. Hazlo seguido y guarda una copia fuera del teléfono.",
        "Restaurar respaldo" to "Elige un archivo de respaldo. Agrega las OF que faltan sin borrar las actuales.",
        "Tema" to "En el menú, toca Tema para cambiar entre Sistema, Claro y Oscuro."
    )
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Ayuda", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                secciones.forEach { (titulo, detalle) ->
                    Text(titulo, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(detalle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar", color = VerdeMarca) } }
    )
}
