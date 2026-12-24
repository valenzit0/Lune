package com.demonlab.lune.ui.sharecard

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.demonlab.lune.tools.Song
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCardEditorSheet(
    song: Song,
    initialTemplate: ShareCardTemplate = ShareCardTemplate.MINIMAL_POSTER,
    initialLyricQuote: String = "",
    runtimeSampleRate: Int? = null,
    runtimeBitDepth: Int? = null,
    runtimeBitrate: Int? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cardState by remember(song.id) {
        mutableStateOf(
            ShareCardState(
                song = song,
                template = initialTemplate,
                lyricQuote = initialLyricQuote,
                runtimeSampleRate = runtimeSampleRate,
                runtimeBitDepth = runtimeBitDepth,
                runtimeBitrate = runtimeBitrate
            )
        )
    }
    var isExporting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Crear tarjeta para compartir",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Vista previa
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentAlignment = Alignment.Center
            ) {
                ShareCardPreview(
                    state = cardState,
                    modifier = Modifier.fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Selector de plantilla
            Text(
                text = "Plantilla",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShareCardTemplate.entries.forEach { tpl ->
                    FilterChip(
                        selected = cardState.template == tpl,
                        onClick = { cardState = cardState.copy(template = tpl) },
                        label = { Text(tpl.displayName) }
                    )
                }
            }

            // Campo de texto si eligió plantilla de letra
            if (cardState.template == ShareCardTemplate.LYRIC_QUOTE) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = cardState.lyricQuote,
                    onValueChange = { cardState = cardState.copy(lyricQuote = it) },
                    label = { Text("Fragmento de letra") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de formato
            Text(
                text = "Formato",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShareCardAspectRatio.entries.forEach { ar ->
                    FilterChip(
                        selected = cardState.aspectRatio == ar,
                        onClick = { cardState = cardState.copy(aspectRatio = ar) },
                        label = { Text(ar.displayName) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de tema
            Text(
                text = "Estilo",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShareCardTheme.entries.forEach { th ->
                    FilterChip(
                        selected = cardState.theme == th,
                        onClick = { cardState = cardState.copy(theme = th) },
                        label = { Text(th.displayName) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Opciones rápidas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mostrar ficha de audio", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = cardState.showTechSpecs,
                    onCheckedChange = { cardState = cardState.copy(showTechSpecs = it) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Marca de agua Lune", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = cardState.showWatermark,
                    onCheckedChange = { cardState = cardState.copy(showWatermark = it) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botones de exportación
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isExporting) return@OutlinedButton
                        scope.launch {
                            isExporting = true
                            val ok = ShareCardExporter.saveCardToGallery(context, cardState)
                            isExporting = false
                            Toast.makeText(
                                context,
                                if (ok) "Guardado en Galería (Pictures/Lune)" else "No se pudo guardar",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    enabled = !isExporting,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar")
                }

                Button(
                    onClick = {
                        if (isExporting) return@Button
                        scope.launch {
                            isExporting = true
                            ShareCardExporter.shareCardImage(context, cardState)
                            isExporting = false
                        }
                    },
                    enabled = !isExporting,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartir")
                    }
                }
            }
        }
    }
}
