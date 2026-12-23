# Control Nómina

Aplicación Android nativa para registrar y controlar la nominación de entregas a domicilio en un centro de distribución. Reemplaza el uso de Excel en el teléfono por una interfaz táctil con teclado numérico propio, escaneo de etiquetas, historial de cierres, exportación a Excel/PDF y gestión por móvil (PDA).

## Características

- **Registro rápido de OF**: teclado numérico estilo calculadora (7-8-9 / 4-5-6 / 1-2-3 / 0 doble, borrar, enter verde) para anotar OF y bultos sin usar el teclado del sistema.
- **Escaneo de etiquetas**:
  - Código de **26 dígitos** (etiqueta): extrae la OF y el número de bulto (`001`, `002`, …) y lo suma a la OF.
  - Código de **9 dígitos** (OF sola): registra la OF.
  - Si el código no es reconocido, queda en la pantalla de escaneo con un botón para reintentar.
- **Bultos por OF**: se muestra como `escaneados/totales` (ej. `2/3`). Si se deja vacío, se asume `1`. Se limitan a 4 dígitos y mínimo 1.
- **Aviso de bulto ya escaneado**: si escaneas el mismo bulto de una OF dos veces, avisa "Ese bulto ya está escaneado".
- **Nota opcional** por OF (ej. "pistola no leyó", "revisar dirección").
- **Edición y eliminación** de OF con confirmación.
- **Validación de OF duplicada** en la nómina activa.
- **Aviso de OF ya nominada**: si la OF ya salió en un cierre anterior, pregunta si agregarla igual.
- **Buscador** de OF en la lista.
- **Orden visible**: alterna entre Recientes y N° OF.
- **Contador visible**: cantidad de OF y total de bultos.
- **Hora automática** por OF.
- **Cerrar nómina**: pide el móvil (PDA), valida que no esté vacío, exporta Excel + PDF y archiva el cierre. Si la exportación falla, la nómina sigue abierta.
- **Nóminas por PDA**: filtros por día y por móvil, agrupa por cierre, permite cambiar el móvil de un cierre, abrir Excel/PDF, eliminar cierre y ver las OF con sus bultos escaneados.
- **Historial**: busca una OF para saber en qué cierre salió; abre o envía (comparte) Excel/PDF; elimina cierres.
- **Exportación a Excel** (una sola hoja) y **PDF** con el mismo nombre base:
  - Pantalla principal: `Nomina.xlsx` / `Nomina.pdf` (sobrescriben).
  - Cierre: `Nomina_<ddMMyy_HHmm>_<movil>.xlsx` / `.pdf` (sobrescriben si re-exportas el mismo cierre).
  - Guardado en `Descargas/VerificacionApp/` y copia interna en `files/Documents/`.
- **Respaldar y restaurar base**: copia JSON de todas las nóminas en `Descargas/VerificacionApp/backup/`; restaurar agrega las OF que faltan sin borrar las actuales.
- **Temas**: Sistema / Claro / Oscuro desde el menú.
- **Ayuda** integrada en el menú, con secciones de uso.
- **Menú lateral (Drawer)** con Nóminas por PDA, Historial, Restaurar respaldo, Respaldar base, Tema y Ayuda.
- **Persistencia al girar**: los campos del diálogo y la búsqueda se conservan al rotar el teléfono.

## Stack técnico

- **Lenguaje**: Kotlin
- **UI**: Jetpack Compose (Material 3)
- **Base de datos local**: Room (SQLite), versión 4 (con migración 3 → 4)
- **Exportación a Excel**: [fastexcel](https://github.com/dhatim/fastexcel) 0.18.0
- **PDF**: `android.graphics.pdf.PdfDocument` (nativo)
- **Escáner**: CameraX + ML Kit Barcode Scanning
- **Android mínimo**: API 30 (Android 11)
- **Arquitectura**: una pantalla principal con diálogos, offline-first, sin dependencias de red

## Estructura del proyecto

```text
app/src/main/java/com/stalker/verificacionapp/
├── MainActivity.kt        # UI principal, drawer, diálogos, ayuda, historial
├── MovilesScreen.kt       # Nóminas por PDA (filtros, editar móvil, eliminar cierre)
├── EscanerScreen.kt       # Escáner de código de barras (CameraX + ML Kit)
├── Nomina.kt              # Entidad Room
├── NominaDao.kt           # Consultas (activas, cerradas, búsqueda, cierre, respaldo)
├── AppDatabase.kt         # Configuración de Room y migración 3 → 4
├── ExportadorExcel.kt     # Generación de .xlsx, guardado, abrir, compartir, respaldo
└── ExportadorPDF.kt       # Generación de .pdf, guardado, abrir
```

Uso

- Pulsa Agregar OF (o el ícono de cámara para escanear la etiqueta).

- Si escaneas, se lee la OF y el número de bulto; si es la primera vez de la OF, se registra; si repites el bulto, avisa.

- Si escribes a mano, usa el teclado numérico: OF, Bultos (vacío = 1), Nota y Guardar.

- Repite para cada OF de la nómina.

- Al terminar, pulsa Cerrar nómina, escribe el Móvil a nominar y confirma. Se exportan Excel y PDF y la nómina pasa al historial.

- Para revisar cierres: menú ☰ → Nóminas por PDA (filtros por día y móvil, editar móvil, Excel/PDF, eliminar cierre) o Historial (buscar OF, abrir/enviar Excel y PDF).

Dónde se guarda el Excel/PDF

- En el teléfono: Archivos → Descargas → VerificacionApp → Nomina...xlsx / .pdf

- Copia interna: /Android/data/com.stalker.verificacionapp/files/Documents/

- Respaldos: Descargas/VerificacionApp/backup/

Notas

- La app es offline-first: no requiere internet ni conexión a ningún sistema externo.

- La base de datos local se llama nominacion_db. Si se desinstala la app, se pierden las nóminas activas y el historial (los Excel/PDF exportados quedan en Descargas).

- Se usa rememberSaveable en los campos del diálogo para no perder lo escrito al girar el teléfono.

- La tabla nominas incluye bultosEscaneados y bultosLista para distinguir los bultos escaneados (ej. 1,2).

- El campo estado quedó en la entidad pero ya no se muestra ni se pide (se guarda "Nominado" por defecto).

Licencia
Proyecto personal. Todos los derechos reservados.
