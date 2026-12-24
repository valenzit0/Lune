package com.demonlab.lune.ui.sharecard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.demonlab.lune.R

@Composable
fun ShareCardPreview(
    state: ShareCardState,
    modifier: Modifier = Modifier
) {
    val isLight = state.theme == ShareCardTheme.LIGHT_PAPER
    val primaryText = if (isLight) Color(0xFF141316) else Color.White
    val secondaryText = if (isLight) Color(0xFF4A4850) else Color.White.copy(alpha = 0.78f)
    val accentBg = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
    val borderCol = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)

    val bgBrush = when (state.theme) {
        ShareCardTheme.COVER_GRADIENT -> Brush.verticalGradient(
            listOf(Color(0xFF1D1B26), Color(0xFF0E0D13))
        )
        ShareCardTheme.DARK_AMOLED -> Brush.verticalGradient(
            listOf(Color(0xFF0A0A0D), Color(0xFF000000))
        )
        ShareCardTheme.LIGHT_PAPER -> Brush.verticalGradient(
            listOf(Color(0xFFF6F3EC), Color(0xFFEAE4D8))
        )
        ShareCardTheme.VAPOR_NOIR -> Brush.linearGradient(
            listOf(Color(0xFF16132B), Color(0xFF2B193D), Color(0xFF0D0C14))
        )
    }

    Box(
        modifier = modifier
            .aspectRatio(state.aspectRatio.ratio)
            .clip(RoundedCornerShape(24.dp))
            .background(bgBrush)
    ) {
        // Fondo desenfocado con la carátula en modo COVER_GRADIENT
        if (state.theme == ShareCardTheme.COVER_GRADIENT) {
            AsyncImage(
                model = state.song.coverUrl ?: state.song.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(36.dp)
                    .alpha(0.55f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Encabezado superior (tier o watermark)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tier = state.audioTierBadge()
                if (state.showTechSpecs && tier != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (tier == "HI-RES") Color(0xFFFFB300).copy(alpha = 0.22f) else accentBg,
                        border = BorderStroke(
                            0.8.dp,
                            if (tier == "HI-RES") Color(0xFFFFD54F) else borderCol
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (tier == "HI-RES") Color(0xFFFFD54F) else primaryText,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tier,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (tier == "HI-RES") Color(0xFFFFD54F) else primaryText
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (state.showWatermark) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = secondaryText,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "LUNE",
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryText
                        )
                    }
                }
            }

            // Cuerpo según plantilla
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (state.template) {
                    ShareCardTemplate.MINIMAL_POSTER -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AsyncImage(
                                model = state.song.coverUrl ?: state.song.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth(if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.56f else 0.78f)
                                    .aspectRatio(1f)
                                    .shadow(14.dp, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.DarkGray)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = state.song.title,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = state.song.artist,
                                color = secondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    ShareCardTemplate.LYRIC_QUOTE -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatQuote,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.lyricQuote.ifBlank { "“${state.song.title}”" },
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                lineHeight = 23.sp,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accentBg)
                                    .border(0.8.dp, borderCol, RoundedCornerShape(14.dp))
                                    .padding(8.dp)
                            ) {
                                AsyncImage(
                                    model = state.song.coverUrl ?: state.song.uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.DarkGray)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.song.title,
                                        color = primaryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = state.song.artist,
                                        color = secondaryText,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    ShareCardTemplate.VINYL_CARD -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.56f else 0.74f)
                                    .aspectRatio(1f)
                                    .shadow(16.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(Color(0xFF121214))
                                    .border(2.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize(0.82f)
                                        .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                                )
                                AsyncImage(
                                    model = state.song.coverUrl ?: state.song.uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize(0.56f)
                                        .clip(CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0E0E10))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = state.song.title,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${state.song.artist} • ${state.song.album}",
                                color = secondaryText,
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    ShareCardTemplate.AUDIOPHILE_SPEC -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AsyncImage(
                                model = state.song.coverUrl ?: state.song.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth(if (state.aspectRatio == ShareCardAspectRatio.SQUARE_1_1) 0.45f else 0.65f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.DarkGray)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = state.song.title,
                                color = primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.song.artist,
                                color = secondaryText,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accentBg,
                                border = BorderStroke(0.8.dp, borderCol)
                            ) {
                                Text(
                                    text = state.buildTechSpecsLabel(),
                                    color = primaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pie técnico opcional
            if (state.showTechSpecs && state.template != ShareCardTemplate.AUDIOPHILE_SPEC) {
                Text(
                    text = state.buildTechSpecsLabel(),
                    color = secondaryText,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
