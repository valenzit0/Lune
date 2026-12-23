@file:Suppress("DEPRECATION")
package com.demonlab.lune.stats

import android.app.DatePickerDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class StatsRange(val label: String, val millisBack: Long?) {
    TODAY("Hoy", TimeUnit.DAYS.toMillis(1)),
    WEEK("7D", TimeUnit.DAYS.toMillis(7)),
    MONTH("30D", TimeUnit.DAYS.toMillis(30)),
    YEAR("1 Año", TimeUnit.DAYS.toMillis(365)),
    ALL("Todo", null),
    CUSTOM("Fechas", null)
}

private val SlideGradients = listOf(
    listOf(Color(0xFF1A0B2E), Color(0xFF3B1361), Color(0xFF0D0A1A)),
    listOf(Color(0xFF082032), Color(0xFF144272), Color(0xFF09121E)),
    listOf(Color(0xFF2B0A22), Color(0xFF6B184B), Color(0xFF120812)),
    listOf(Color(0xFF09241E), Color(0xFF145947), Color(0xFF071411)),
    listOf(Color(0xFF241608), Color(0xFF6E3B10), Color(0xFF120B06)),
    listOf(Color(0xFF110E26), Color(0xFF291D59), Color(0xFF080810))
)

private val SlideAccents = listOf(
    Color(0xFFC084FC),
    Color(0xFF38BDF8),
    Color(0xFFF472B6),
    Color(0xFF34D399),
    Color(0xFFFBBF24),
    Color(0xFFA78BFA)
)

private fun startOfDayMs(millis: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun endOfDayMs(millis: Long): Long {
    return Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

private fun startOfDayMs(year: Int, month: Int, day: Int): Long {
    return Calendar.getInstance().apply {
        set(year, month, day, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private fun endOfDayMs(year: Int, month: Int, day: Int): Long {
    return Calendar.getInstance().apply {
        set(year, month, day, 23, 59, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
}

private fun formatFullDate(ms: Long): String {
    val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    return fmt.format(Date(ms))
}

private fun formatRangeLabel(startMs: Long, endMs: Long): String {
    val startCal = Calendar.getInstance().apply { timeInMillis = startMs }
    val endCal = Calendar.getInstance().apply { timeInMillis = endMs }
    val sameYear = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
    val fmtShort = SimpleDateFormat("dd MMM", Locale.getDefault())
    val fmtWithYear = SimpleDateFormat("dd MMM yy", Locale.getDefault())
    return if (sameYear) {
        "${fmtShort.format(Date(startMs))} - ${fmtShort.format(Date(endMs))}"
    } else {
        "${fmtWithYear.format(Date(startMs))} - ${fmtWithYear.format(Date(endMs))}"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedScreen(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedRange by remember { mutableStateOf(StatsRange.MONTH) }
    var customStartMs by remember {
        mutableLongStateOf(startOfDayMs(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)))
    }
    var customEndMs by remember {
        mutableLongStateOf(endOfDayMs(System.currentTimeMillis()))
    }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var summary by remember { mutableStateOf<WrappedSummary?>(null) }
    var isSharing by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(pageCount = { 6 })

    val activeRangeLabel = remember(selectedRange, customStartMs, customEndMs) {
        if (selectedRange == StatsRange.CUSTOM) {
            formatRangeLabel(customStartMs, customEndMs)
        } else {
            selectedRange.label
        }
    }

    // Launcher para EXPORTAR JSON
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = ListeningTracker.exportToJson(context)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                Toast.makeText(
                    context,
                    if (ok) "Backup de Wrapped exportado con éxito" else "Error al exportar los datos",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Launcher para IMPORTAR JSON
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val importedCount = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() } ?: ""
                        ListeningTracker.importFromJson(context, json)
                    }.getOrDefault(-1)
                }
                if (importedCount >= 0) {
                    refreshTrigger++
                    Toast.makeText(
                        context,
                        "Se importaron $importedCount registros nuevos",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        "Archivo inválido o corrupto",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(selectedRange, customStartMs, customEndMs, refreshTrigger) {
        val (sinceMs, untilMs) = if (selectedRange == StatsRange.CUSTOM) {
            customStartMs to customEndMs
        } else {
            val s = selectedRange.millisBack?.let { System.currentTimeMillis() - it } ?: 0L
            s to Long.MAX_VALUE
        }
        summary = withContext(Dispatchers.IO) {
            ListeningTracker.getSummary(context, sinceMs, untilMs)
        }
    }

    val currentPage = pagerState.currentPage.coerceIn(0, SlideGradients.lastIndex)
    val bgBrush = Brush.verticalGradient(SlideGradients[currentPage])
    val accent = SlideAccents[currentPage]

    // Pulso suave del fondo
    val infiniteTransition = rememberInfiniteTransition(label = "bgGlow")
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowScale"
    )

    if (showDateRangeDialog) {
        CustomDateRangeDialog(
            initialStartMs = customStartMs,
            initialEndMs = customEndMs,
            accent = accent,
            onDismiss = { showDateRangeDialog = false },
            onConfirm = { newStart, newEnd ->
                customStartMs = newStart
                customEndMs = newEnd
                selectedRange = StatsRange.CUSTOM
                showDateRangeDialog = false
                scope.launch { pagerState.scrollToPage(0) }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF181526),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.8f),
            title = { Text("Restablecer Wrapped a 0", fontWeight = FontWeight.Bold) },
            text = {
                Text("Se borrará todo tu historial de reproducciones de Wrapped. Si querés conservarlo, exportalo antes.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                ListeningTracker.clearAll(context)
                            }
                            refreshTrigger++
                            pagerState.scrollToPage(0)
                            Toast.makeText(context, "Datos restablecidos a 0", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Borrar todo", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancelar", color = Color.White)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Brillos decorativos animados de fondo
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.18f),
                    radius = size.width * 0.72f * glowScale
                ),
                radius = size.width * 0.72f * glowScale,
                center = Offset(size.width * 0.85f, size.height * 0.18f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.82f),
                    radius = size.width * 0.65f * (2f - glowScale)
                ),
                radius = size.width * 0.65f * (2f - glowScale),
                center = Offset(size.width * 0.15f, size.height * 0.82f)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Barras de progreso estilo Stories
            val data = summary
            if (data != null && data.totalPlays > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(6) { index ->
                        val active = index <= currentPage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) Color.White else Color.White.copy(alpha = 0.25f)
                                )
                        )
                    }
                }
            }

            // Header con logo Lune + fecha actualización + botones + menú backup/reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LuneMoonLogo(size = 26.dp, color = accent)
                    Column {
                        Text(
                            text = "LUNE WRAPPED",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                        val updatedText = data?.let { formatTimestamp(it.generatedAtMs) } ?: "Cargando..."
                        Text(
                            text = "Actualizado • $updatedText",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { refreshTrigger++ }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar Wrapped",
                            tint = Color.White
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opciones de datos",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Exportar datos (.json)") },
                                onClick = {
                                    showMenu = false
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                    exportLauncher.launch("lune_wrapped_backup_$stamp.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Importar datos (.json)") },
                                onClick = {
                                    showMenu = false
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Restablecer a 0", color = Color(0xFFE53935)) },
                                onClick = {
                                    showMenu = false
                                    showResetDialog = true
                                }
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar Wrapped",
                            tint = Color.White
                        )
                    }
                }
            }

            // Selector de período (con rango personalizado)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsRange.entries.forEach { range ->
                    val isSelected = selectedRange == range
                    val chipText = if (range == StatsRange.CUSTOM && isSelected) {
                        activeRangeLabel
                    } else {
                        range.label
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) accent else Color.White.copy(alpha = 0.12f)
                            )
                            .clickable {
                                if (range == StatsRange.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    selectedRange = range
                                    scope.launch { pagerState.scrollToPage(0) }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (range == StatsRange.CUSTOM) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF0A0A12) else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = chipText,
                            color = if (isSelected) Color(0xFF0A0A12) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Contenido principal
            when {
                data == null -> {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                }
                data.totalPlays == 0 -> {
                    EmptyWrappedState(
                        rangeLabel = activeRangeLabel,
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        val isVisible = pagerState.currentPage == page
                        when (page) {
                            0 -> IntroMinutesSlide(
                                data = data,
                                rangeLabel = activeRangeLabel,
                                isCustomRange = selectedRange == StatsRange.CUSTOM,
                                accent = SlideAccents[0],
                                isVisible = isVisible
                            )
                            1 -> TopArtistsSlide(data, SlideAccents[1], isVisible)
                            2 -> TopSongsSlide(data, SlideAccents[2], isVisible)
                            3 -> AlbumsAndGenresSlide(data, SlideAccents[3], isVisible)
                            4 -> HourlyRhythmSlide(data, SlideAccents[4], isVisible)
                            5 -> ShareCardSlide(
                                data = data,
                                rangeLabel = activeRangeLabel,
                                accent = SlideAccents[5],
                                isVisible = isVisible,
                                isSharing = isSharing,
                                onShareClick = {
                                    if (!isSharing) {
                                        isSharing = true
                                        scope.launch {
                                            shareWrappedCard(context, data, activeRangeLabel)
                                            isSharing = false
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // Controles inferiores de navegación
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (currentPage > 0) {
                                    scope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                                }
                            },
                            enabled = currentPage > 0,
                            shape = CircleShape,
                            border = ButtonDefaults.outlinedButtonBorder(enabled = currentPage > 0),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Anterior")
                            Text("Atrás")
                        }

                        Text(
                            text = "${currentPage + 1} / 6",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Button(
                            onClick = {
                                if (currentPage < 5) {
                                    scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                                } else if (!isSharing) {
                                    isSharing = true
                                    scope.launch {
                                        shareWrappedCard(context, data, activeRangeLabel)
                                        isSharing = false
                                    }
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0A0A12)
                            )
                        ) {
                            Text(
                                text = if (currentPage < 5) "Siguiente" else "Compartir",
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = if (currentPage < 5) Icons.Default.KeyboardArrowRight else Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// DIÁLOGO SELECTOR DE FECHAS (DESDE / HASTA)
// -----------------------------------------------------------------------------
@Composable
private fun CustomDateRangeDialog(
    initialStartMs: Long,
    initialEndMs: Long,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val context = LocalContext.current
    var tempStartMs by remember { mutableLongStateOf(initialStartMs) }
    var tempEndMs by remember { mutableLongStateOf(initialEndMs) }

    fun openPicker(currentMs: Long, onDatePicked: (Int, Int, Int) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = currentMs }
        DatePickerDialog(
            context,
            { _, year, month, day -> onDatePicked(year, month, day) },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
            show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF181526),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = accent)
                Text("Elegir período", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tocá cada fecha para seleccionar el rango de tu Wrapped:",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 13.sp
                )

                DateFieldBox(
                    label = "DESDE",
                    dateText = formatFullDate(tempStartMs),
                    accent = accent,
                    onClick = {
                        openPicker(tempStartMs) { y, m, d ->
                            val pickedStart = startOfDayMs(y, m, d)
                            tempStartMs = pickedStart
                            if (pickedStart > tempEndMs) {
                                tempEndMs = endOfDayMs(y, m, d)
                            }
                        }
                    }
                )

                DateFieldBox(
                    label = "HASTA",
                    dateText = formatFullDate(tempEndMs),
                    accent = accent,
                    onClick = {
                        openPicker(tempEndMs) { y, m, d ->
                            val pickedEnd = endOfDayMs(y, m, d)
                            tempEndMs = pickedEnd
                            if (pickedEnd < tempStartMs) {
                                tempStartMs = startOfDayMs(y, m, d)
                            }
                        }
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(tempStartMs, tempEndMs) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF0A0A12)
                )
            ) {
                Text("Aplicar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Color.White.copy(alpha = 0.8f))
            }
        }
    )
}

@Composable
private fun DateFieldBox(
    label: String,
    dateText: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = label,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = dateText,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Icon(
            imageVector = Icons.Default.DateRange,
            contentDescription = null,
            tint = accent
        )
    }
}

// -----------------------------------------------------------------------------
// HELPER DE ANIMACIÓN ESCALONADA (STAGGERED)
// -----------------------------------------------------------------------------
@Composable
private fun StaggeredEntrance(
    visible: Boolean,
    delayMs: Int,
    scaleEffect: Boolean = false,
    content: @Composable () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            delay(delayMs.toLong())
            shown = true
        } else {
            shown = false
        }
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(420)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                initialOffsetY = { it / 2 }
            ) +
            if (scaleEffect) {
                scaleIn(
                    initialScale = 0.82f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            } else {
                fadeIn(tween(1))
            }
    ) {
        content()
    }
}

// -----------------------------------------------------------------------------
// SLIDE 1: PRESENTACIÓN + MINUTOS ESCUCHADOS
// -----------------------------------------------------------------------------
@Composable
private fun IntroMinutesSlide(
    data: WrappedSummary,
    rangeLabel: String,
    isCustomRange: Boolean,
    accent: Color,
    isVisible: Boolean
) {
    val targetMinutes = (data.totalMs / 60_000L).toInt().coerceAtLeast(1)
    val animatedMinutes by animateIntAsState(
        targetValue = if (isVisible) targetMinutes else 0,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "minutesAnim"
    )
    val animatedPlays by animateIntAsState(
        targetValue = if (isVisible) data.totalPlays else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "playsAnim"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 60) {
            Text(
                text = "LO QUE MÁS ESCUCHASTE",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        StaggeredEntrance(visible = isVisible, delayMs = 160) {
            val headline = if (isCustomRange) {
                "Del $rangeLabel,\ntu música no se detuvo."
            } else {
                "Tu música en $rangeLabel\nno se detuvo."
            }
            Text(
                text = headline,
                color = Color.White,
                fontSize = 25.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp
            )
        }
        Spacer(Modifier.height(32.dp))

        StaggeredEntrance(visible = isVisible, delayMs = 280, scaleEffect = true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                    .padding(vertical = 32.dp, horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$animatedMinutes",
                        color = accent,
                        fontSize = 76.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp
                    )
                    Text(
                        text = if (targetMinutes == 1) "MINUTO ESCUCHADO" else "MINUTOS ESCUCHADOS",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.5.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatBadge("$animatedPlays reproducciones", accent)
                        StatBadge("${data.uniqueTracks} temas", accent)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        StaggeredEntrance(visible = isVisible, delayMs = 450) {
            Text(
                text = "Deslizá para ver tus podios, álbumes, géneros y tu hora pico →",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// -----------------------------------------------------------------------------
// SLIDE 2: TOP ARTISTAS CON PORTADAS Y ANIMACIÓN DE PODIO
// -----------------------------------------------------------------------------
@Composable
private fun TopArtistsSlide(data: WrappedSummary, accent: Color, isVisible: Boolean) {
    val top1 = data.topArtists.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 60) {
            Text(
                text = "TU ARTISTA #1",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
        }
        Spacer(Modifier.height(14.dp))

        if (top1 != null) {
            StaggeredEntrance(visible = isVisible, delayMs = 160, scaleEffect = true) {
                CoverArtBox(
                    model = top1.coverModel,
                    fallbackLetter = top1.label.firstOrNull()?.uppercase() ?: "L",
                    size = 148.dp,
                    isCircle = true,
                    accent = accent
                )
            }
            Spacer(Modifier.height(14.dp))
            StaggeredEntrance(visible = isVisible, delayMs = 260) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = top1.label,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${top1.plays} ${if (top1.plays == 1) "reproducción" else "reproducciones"}  •  ${(top1.totalMs / 60_000L).coerceAtLeast(1)} min",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (data.topArtists.size > 1) {
            Spacer(Modifier.height(22.dp))
            StaggeredEntrance(visible = isVisible, delayMs = 340) {
                Text(
                    text = "TAMBIÉN SONARON FUERTE",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(10.dp))
            data.topArtists.drop(1).forEachIndexed { i, artist ->
                StaggeredEntrance(visible = isVisible, delayMs = 400 + i * 90) {
                    RankedItemCard(
                        rank = i + 2,
                        title = artist.label,
                        subtitle = "${(artist.totalMs / 60_000L).coerceAtLeast(1)} min",
                        rightText = "${artist.plays}x",
                        coverModel = artist.coverModel,
                        isCircle = true,
                        accent = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// SLIDE 3: TOP CANCIONES (POR REPRODUCCIONES) CON ANIMACIÓN DE PODIO
// -----------------------------------------------------------------------------
@Composable
private fun TopSongsSlide(data: WrappedSummary, accent: Color, isVisible: Boolean) {
    val top1 = data.topSongs.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 60) {
            Text(
                text = "TU CANCIÓN EN LOOP",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
        }
        Spacer(Modifier.height(14.dp))

        if (top1 != null) {
            StaggeredEntrance(visible = isVisible, delayMs = 160, scaleEffect = true) {
                CoverArtBox(
                    model = top1.coverModel,
                    fallbackLetter = top1.label.firstOrNull()?.uppercase() ?: "♫",
                    size = 144.dp,
                    isCircle = false,
                    accent = accent
                )
            }
            Spacer(Modifier.height(14.dp))
            StaggeredEntrance(visible = isVisible, delayMs = 260) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = top1.label,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = top1.subtitle,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${top1.plays} ${if (top1.plays == 1) "vez" else "veces"}  •  ${(top1.totalMs / 60_000L).coerceAtLeast(1)} min",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (data.topSongs.size > 1) {
            Spacer(Modifier.height(22.dp))
            StaggeredEntrance(visible = isVisible, delayMs = 340) {
                Text(
                    text = "TU TOP 5 CANCIONES",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(10.dp))
            data.topSongs.drop(1).forEachIndexed { i, song ->
                StaggeredEntrance(visible = isVisible, delayMs = 400 + i * 90) {
                    RankedItemCard(
                        rank = i + 2,
                        title = song.label,
                        subtitle = song.subtitle,
                        rightText = "${song.plays} ${if (song.plays == 1) "vez" else "veces"}",
                        coverModel = song.coverModel,
                        isCircle = false,
                        accent = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// SLIDE 4: ÁLBUMES ESCUCHADOS Y GÉNEROS CON BARRAS ANIMADAS
// -----------------------------------------------------------------------------
@Composable
private fun AlbumsAndGenresSlide(data: WrappedSummary, accent: Color, isVisible: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 50) {
            Column {
                Text(
                    text = "ÁLBUMES Y GÉNEROS",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Los discos y estilos que definieron tu sonido",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "TOP ÁLBUMES",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))

        if (data.topAlbums.isEmpty()) {
            Text(
                text = "Tus temas todavía no tienen metadatos de álbum.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp
            )
        } else {
            data.topAlbums.take(3).forEachIndexed { index, album ->
                StaggeredEntrance(visible = isVisible, delayMs = 160 + index * 100) {
                    RankedItemCard(
                        rank = index + 1,
                        title = album.label,
                        subtitle = album.subtitle,
                        rightText = "${album.plays}x",
                        coverModel = album.coverModel,
                        isCircle = false,
                        accent = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "TUS GÉNEROS FAVORITOS",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))

        if (data.topGenres.isEmpty()) {
            Text(
                text = "No se detectaron etiquetas de género en las canciones escuchadas.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp
            )
        } else {
            val totalGenrePlays = data.topGenres.sumOf { it.plays }.coerceAtLeast(1)
            data.topGenres.forEachIndexed { idx, genre ->
                val pct = ((genre.plays * 100f) / totalGenrePlays).toInt().coerceIn(1, 100)
                val targetFraction = (genre.plays.toFloat() / totalGenrePlays.toFloat()).coerceIn(0.06f, 1f)
                val animFraction by animateFloatAsState(
                    targetValue = if (isVisible) targetFraction else 0f,
                    animationSpec = tween(durationMillis = 700, delayMillis = 250 + idx * 90, easing = FastOutSlowInEasing),
                    label = "genreBar_$idx"
                )
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = genre.label,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${genre.plays}x ($pct%)",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// SLIDE 5: QUÉ ESCUCHASTE MÁS POR HORA CON BARRAS ANIMADAS
// -----------------------------------------------------------------------------
@Composable
private fun HourlyRhythmSlide(data: WrappedSummary, accent: Color, isVisible: Boolean) {
    val hourly = if (data.hourlyMs.size == 24) data.hourlyMs else List(24) { 0L }
    val maxMs = hourly.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 0
    val nextHour = (peakHour + 1) % 24

    val persona = when (peakHour) {
        in 0..5 -> "Búho de Madrugada"
        in 6..11 -> "Ritmo de Mañana"
        in 12..17 -> "Energía de Tarde"
        in 18..21 -> "Atardecer Musical"
        else -> "Noche de Auriculares"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 60) {
            Text(
                text = "TU RITMO POR HORA",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEntrance(visible = isVisible, delayMs = 150) {
            Text(
                text = persona,
                color = Color.White,
                fontSize = 30.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(8.dp))
        StaggeredEntrance(visible = isVisible, delayMs = 240, scaleEffect = true) {
            StatBadge(
                text = "Hora pico: ${String.format(Locale.getDefault(), "%02d:00 - %02d:00 hs", peakHour, nextHour)}",
                accent = accent
            )
        }

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    hourly.forEachIndexed { hour, ms ->
                        val targetRatio = if (ms > 0L) (ms.toFloat() / maxMs.toFloat()).coerceIn(0.08f, 1f) else 0.04f
                        val animRatio by animateFloatAsState(
                            targetValue = if (isVisible) targetRatio else 0.02f,
                            animationSpec = tween(
                                durationMillis = 650,
                                delayMillis = 120 + hour * 22,
                                easing = FastOutSlowInEasing
                            ),
                            label = "hourBar_$hour"
                        )
                        val isPeak = hour == peakHour && ms > 0L
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(animRatio)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (isPeak) accent
                                    else if (ms > 0L) accent.copy(alpha = 0.48f)
                                    else Color.White.copy(alpha = 0.12f)
                                )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("0h", "6h", "12h", "18h", "23h").forEach { label ->
                        Text(
                            text = label,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        val peakMinutes = (hourly[peakHour] / 60_000L).coerceAtLeast(1)
        StaggeredEntrance(visible = isVisible, delayMs = 450) {
            Text(
                text = "En esa franja acumulaste $peakMinutes min de escucha.",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// -----------------------------------------------------------------------------
// SLIDE 6: TARJETA RESUMEN COMPARTIBLE CON CANTIDAD DE REPRODUCCIONES
// -----------------------------------------------------------------------------
@Composable
private fun ShareCardSlide(
    data: WrappedSummary,
    rangeLabel: String,
    accent: Color,
    isVisible: Boolean,
    isSharing: Boolean,
    onShareClick: () -> Unit
) {
    val topArtist = data.topArtists.firstOrNull()
    val topSong = data.topSongs.firstOrNull()
    val topAlbum = data.topAlbums.firstOrNull()
    val topGenre = data.topGenres.firstOrNull()
    val totalMinutes = (data.totalMs / 60_000L).coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredEntrance(visible = isVisible, delayMs = 80, scaleEffect = true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1E1038), Color(0xFF3E1C75), Color(0xFF10132A))
                        )
                    )
                    .border(1.5.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LuneMoonLogo(size = 24.dp, color = accent)
                            Text(
                                text = "LUNE WRAPPED",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp
                            )
                        }
                        Text(
                            text = rangeLabel.uppercase(),
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CoverArtBox(
                            model = topArtist?.coverModel ?: topSong?.coverModel,
                            fallbackLetter = topArtist?.label?.firstOrNull()?.uppercase() ?: "L",
                            size = 86.dp,
                            isCircle = false,
                            accent = accent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MINUTOS ESCUCHADOS",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp
                            )
                            Text(
                                text = "$totalMinutes min",
                                color = accent,
                                fontSize = 36.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    SummaryLine(
                        label = "Top Artista",
                        value = topArtist?.label ?: "—",
                        countText = topArtist?.let { formatPlays(it.plays) },
                        accent = accent
                    )
                    SummaryLine(
                        label = "Top Canción",
                        value = topSong?.label ?: "—",
                        countText = topSong?.let { formatPlays(it.plays) },
                        accent = accent
                    )
                    if (topAlbum != null) {
                        SummaryLine(
                            label = "Top Álbum",
                            value = topAlbum.label,
                            countText = formatPlays(topAlbum.plays),
                            accent = accent
                        )
                    }
                    if (topGenre != null) {
                        SummaryLine(
                            label = "Top Género",
                            value = topGenre.label,
                            countText = formatPlays(topGenre.plays),
                            accent = accent
                        )
                    }

                    Text(
                        text = "Generado el ${formatTimestamp(data.generatedAtMs)} • Lune Music",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        StaggeredEntrance(visible = isVisible, delayMs = 260) {
            Button(
                onClick = onShareClick,
                enabled = !isSharing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF0A0A12)
                )
            ) {
                if (isSharing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF0A0A12),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Compartir mi Wrapped", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// COMPONENTES REUTILIZABLES
// -----------------------------------------------------------------------------
private fun formatPlays(plays: Int): String =
    if (plays == 1) "1 vez" else "$plays veces"

@Composable
private fun SummaryLine(label: String, value: String, countText: String?, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = label.uppercase(),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = value,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!countText.isNullOrBlank()) {
            Text(
                text = countText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun StatBadge(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RankedItemCard(
    rank: Int,
    title: String,
    subtitle: String,
    rightText: String,
    coverModel: Any?,
    isCircle: Boolean,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "#$rank",
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.width(26.dp)
        )
        CoverArtBox(
            model = coverModel,
            fallbackLetter = title.firstOrNull()?.uppercase() ?: "L",
            size = 44.dp,
            isCircle = isCircle,
            accent = accent
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = rightText,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun CoverArtBox(
    model: Any?,
    fallbackLetter: String,
    size: Dp,
    isCircle: Boolean,
    accent: Color
) {
    val bitmap = rememberArtBitmap(model)
    val shape = if (isCircle) CircleShape else RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.22f))
            .border(1.5.dp, accent.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = fallbackLetter,
                color = Color.White,
                fontSize = (size.value * 0.36f).sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun LuneMoonLogo(size: Dp, color: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(color = color, radius = r, center = center)
        drawCircle(
            color = Color(0xFF0E0B1E),
            radius = r * 0.78f,
            center = Offset(center.x + r * 0.38f, center.y - r * 0.18f)
        )
    }
}

@Composable
private fun EmptyWrappedState(rangeLabel: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LuneMoonLogo(size = 64.dp, color = accent)
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Sin escuchas en $rangeLabel",
            color = Color.White,
            fontSize = 22.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Probá eligiendo otro rango de fechas arriba o importá un backup desde el menú ⋮.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun rememberArtBitmap(model: Any?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(model) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(model) {
        if (model == null) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            loadArtBitmap(context, model, 512)
        }
    }
    return bitmap
}

private suspend fun loadArtBitmap(context: Context, model: Any?, sizePx: Int): Bitmap? {
    if (model == null) return null
    return try {
        val request = ImageRequest.Builder(context)
            .data(model)
            .size(sizePx, sizePx)
            .scale(coil.size.Scale.FILL)
            .precision(coil.size.Precision.INEXACT)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request)
        val drawable = (result as? SuccessResult)?.drawable ?: return null

        if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
            val source = drawable.bitmap
            if (source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
        } else {
            val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
            val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            bmp
        }
    } catch (_: Throwable) {
        null
    }
}

private fun formatTimestamp(ms: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}

// -----------------------------------------------------------------------------
// UTILIDADES DE RECORTE PROPORCIONAL (CENTER-CROP SIN DEFORMAR)
// -----------------------------------------------------------------------------
private fun drawBitmapCenterCrop(
    canvas: android.graphics.Canvas,
    bitmap: Bitmap,
    destRect: RectF,
    paint: Paint
) {
    val srcWidth = bitmap.width.toFloat()
    val srcHeight = bitmap.height.toFloat()
    val destWidth = destRect.width()
    val destHeight = destRect.height()
    if (srcWidth <= 0f || srcHeight <= 0f || destWidth <= 0f || destHeight <= 0f) return

    val srcRatio = srcWidth / srcHeight
    val destRatio = destWidth / destHeight

    val srcRect = if (srcRatio > destRatio) {
        val cropWidth = (srcHeight * destRatio).toInt().coerceIn(1, bitmap.width)
        val left = ((bitmap.width - cropWidth) / 2).coerceAtLeast(0)
        android.graphics.Rect(left, 0, left + cropWidth, bitmap.height)
    } else {
        val cropHeight = (srcWidth / destRatio).toInt().coerceIn(1, bitmap.height)
        val top = ((bitmap.height - cropHeight) / 2).coerceAtLeast(0)
        android.graphics.Rect(0, top, bitmap.width, top + cropHeight)
    }

    canvas.drawBitmap(bitmap, srcRect, destRect, paint)
}

private fun drawRoundedCoverCenterCrop(
    canvas: android.graphics.Canvas,
    bitmap: Bitmap,
    destRect: RectF,
    cornerRadius: Float,
    borderColor: Int? = null,
    borderWidth: Float = 6f
) {
    val clipPath = android.graphics.Path().apply {
        addRoundRect(destRect, cornerRadius, cornerRadius, android.graphics.Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(clipPath)
    drawBitmapCenterCrop(
        canvas = canvas,
        bitmap = bitmap,
        destRect = destRect,
        paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    )
    canvas.restore()

    if (borderColor != null && borderWidth > 0f) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = borderWidth
            color = borderColor
        }
        canvas.drawRoundRect(destRect, cornerRadius, cornerRadius, borderPaint)
    }
}

// -----------------------------------------------------------------------------
// GENERADOR DE IMAGEN PNG (1080x1920) Y COMPARTIR NATIVO
// -----------------------------------------------------------------------------
private suspend fun shareWrappedCard(
    context: Context,
    data: WrappedSummary,
    rangeLabel: String
) {
    val topCover = withContext(Dispatchers.IO) {
        val model = data.topArtists.firstOrNull()?.coverModel
            ?: data.topSongs.firstOrNull()?.coverModel
        loadArtBitmap(context, model, 600)
    }

    val imageUri = withContext(Dispatchers.IO) {
        try {
            val bitmap = renderWrappedPosterBitmap(data, rangeLabel, topCover)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val filename = "Lune_Wrapped_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lune Wrapped")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                bitmap.recycle()
                uri
            } else {
                bitmap.recycle()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    if (imageUri != null) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartir mi Lune Wrapped"))
    } else {
        val totalMin = (data.totalMs / 60_000L).coerceAtLeast(1)
        val text = buildString {
            appendLine("🌙 Mi Lune Wrapped ($rangeLabel)")
            appendLine("⏱️ $totalMin min escuchados (${data.totalPlays} reproducciones)")
            data.topArtists.firstOrNull()?.let { appendLine("🎤 Top Artista: ${it.label} (${formatPlays(it.plays)})") }
            data.topSongs.firstOrNull()?.let { appendLine("🎵 Top Canción: ${it.label} (${formatPlays(it.plays)})") }
            data.topAlbums.firstOrNull()?.let { appendLine("💿 Top Álbum: ${it.label} (${formatPlays(it.plays)})") }
            data.topGenres.firstOrNull()?.let { appendLine("🎧 Top Género: ${it.label} (${formatPlays(it.plays)})") }
        }
        val textIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(textIntent, "Compartir mi Lune Wrapped"))
        }.onFailure {
            Toast.makeText(context, "No se pudo abrir el menú de compartir", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun renderWrappedPosterBitmap(
    data: WrappedSummary,
    rangeLabel: String,
    coverBitmap: Bitmap?
): Bitmap {
    val w = 1080
    val h = 1920
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF1A0B2E.toInt(), 0xFF3E1C75.toInt(), 0xFF0A0A14.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val accentColor = 0xFFC084FC.toInt()
    val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E0E36.toInt() }
    canvas.drawCircle(116f, 130f, 34f, moonPaint)
    canvas.drawCircle(129f, 124f, 27f, cutoutPaint)

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 42f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        letterSpacing = 0.18f
    }
    canvas.drawText("LUNE WRAPPED", 172f, 145f, brandPaint)

    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 32f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText(rangeLabel.uppercase(), 86f, 215f, pillPaint)

    if (coverBitmap != null) {
        drawRoundedCoverCenterCrop(
            canvas = canvas,
            bitmap = coverBitmap,
            destRect = RectF(240f, 270f, 840f, 870f),
            cornerRadius = 56f,
            borderColor = accentColor,
            borderWidth = 6f
        )
    }

    val totalMin = (data.totalMs / 60_000L).coerceAtLeast(1)
    val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 150f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("$totalMin", w / 2f, 1045f, bigNumPaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 36f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        letterSpacing = 0.14f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("MINUTOS ESCUCHADOS", w / 2f, 1105f, subPaint)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
    canvas.drawRoundRect(RectF(80f, 1170f, w - 80f, 1740f), 44f, 44f, cardPaint)

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAAC084FC.toInt()
        textSize = 26f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        letterSpacing = 0.12f
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 42f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 32f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    var y = 1255f
    fun drawRow(label: String, value: String, plays: Int?) {
        val safeValue = if (value.length > 22) value.take(21) + "…" else value
        canvas.drawText(label, 130f, y, labelPaint)
        canvas.drawText(safeValue, 130f, y + 50f, valuePaint)
        if (plays != null) {
            canvas.drawText(formatPlays(plays), w - 130f, y + 48f, countPaint)
        }
        y += 126f
    }

    val topArtist = data.topArtists.firstOrNull()
    val topSong = data.topSongs.firstOrNull()
    val topAlbum = data.topAlbums.firstOrNull()
    val topGenre = data.topGenres.firstOrNull()

    drawRow("TOP ARTISTA", topArtist?.label ?: "—", topArtist?.plays)
    drawRow("TOP CANCIÓN", topSong?.label ?: "—", topSong?.plays)
    drawRow("TOP ÁLBUM", topAlbum?.label ?: "—", topAlbum?.plays)
    drawRow(
        "TOP GÉNERO",
        topGenre?.label ?: "${data.totalPlays} reproducciones",
        topGenre?.plays
    )

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt()
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(
        "Generado el ${formatTimestamp(data.generatedAtMs)} • Lune",
        w / 2f,
        1845f,
        footerPaint
    )

    return bmp
}
