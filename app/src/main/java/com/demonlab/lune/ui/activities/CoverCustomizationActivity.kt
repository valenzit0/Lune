package com.demonlab.lune.ui.activities

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.demonlab.lune.ui.utils.formatDuration
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

class CoverCustomizationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, PlayerCustomizationActivity::class.java))
        finish()
    }
}

@Composable
fun VinylRecordCover(
    painter: Painter,
    rotation: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .rotate(rotation)
            .clip(CircleShape)
            .background(Color(0xFF101010)),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize(0.9f).border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape))
        Box(modifier = Modifier.fillMaxSize(0.8f).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape))
        Box(modifier = Modifier.fillMaxSize(0.7f).border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape))
        Box(modifier = Modifier.fillMaxSize(0.6f).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape))

        Surface(
            shape = CircleShape,
            modifier = Modifier.fillMaxSize(0.55f),
            border = BorderStroke(2.dp, Color(0xFF202020))
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(0xFF101010))
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
        )
    }
}

/**
 * 1. Vinilo físico interactivo:
 * - Aceleración de motor al reproducir y frenado por inercia al pausar.
 * - Drag circular sobre el disco para adelantar/retroceder con háptica granular e inercia al soltar.
 * - Brillo anisotrópico fijo (no rota con los surcos) y aguja animada opcional.
 */
@Composable
fun InteractiveVinylCover(
    isPlaying: Boolean,
    progress: Float,
    durationMs: Long,
    onScrubProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
    spinEnabled: Boolean = true,
    scrubEnabled: Boolean = true,
    showTonearm: Boolean = true,
    compact: Boolean = false,
    artwork: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var angleDeg by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) } // grados / segundo
    var isDragging by remember { mutableStateOf(false) }
    var coastTrigger by remember { mutableIntStateOf(0) }
    var center by remember { mutableStateOf(Offset.Zero) }
    var scrubPreviewProgress by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

    val latestProgress by rememberUpdatedState(progress.coerceIn(0f, 1f))
    val latestDurationMs by rememberUpdatedState(durationMs.coerceAtLeast(15_000L))
    val latestOnScrub by rememberUpdatedState(onScrubProgress)

    val targetVelocity = if (isPlaying && spinEnabled) 64f else 0f

    // Motor físico de rotación e inercia (se suspende por completo cuando está quieto o pausado en background)
    LaunchedEffect(isPlaying, spinEnabled, isDragging, isResumed, coastTrigger) {
        if (!isResumed || isDragging) return@LaunchedEffect
        val needsMotor = isPlaying && spinEnabled
        if (!needsMotor && abs(angularVelocity) < 0.5f) {
            angularVelocity = 0f
            return@LaunchedEffect
        }

        var lastNanos = withFrameNanos { it }
        while (isActive && isResumed && !isDragging) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now

            if (needsMotor) {
                // Torque suave de plato giradiscos hasta velocidad nominal
                val alpha = 1f - exp(-4.8f * dt)
                angularVelocity += (targetVelocity - angularVelocity) * alpha
            } else {
                // Frenado exponencial con inercia física al pausar o tras soltar un giro manual
                angularVelocity *= exp(-2.9f * dt)
                if (abs(angularVelocity) < 0.5f) {
                    angularVelocity = 0f
                    break
                }
            }

            val next = angleDeg + angularVelocity * dt
            angleDeg = if (abs(next) > 360_000f) next % 360f else next
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 21f else 5f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "VinylTonearmAngle"
    )

    val dragGestureModifier = if (scrubEnabled && !compact) {
        Modifier.pointerInput(scrubEnabled) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startDist = hypot(down.position.x - center.x, down.position.y - center.y)
                val minActiveRadius = (minOf(center.x, center.y) * 0.16f).coerceAtLeast(16f)
                if (startDist < minActiveRadius) return@awaitEachGesture

                var prevAngle = atan2(down.position.y - center.y, down.position.x - center.x)
                var prevTimeMs = down.uptimeMillis
                var estimatedVel = 0f
                var hapticAccum = 0f
                var totalMovePx = 0f
                var engaged = false
                var workingProgress = latestProgress
                val msPerTurn = 12_000f // 360° de drag = 12 s de canción

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    val currDist = hypot(change.position.x - center.x, change.position.y - center.y)
                    val dx = change.position.x - change.previousPosition.x
                    val dy = change.position.y - change.previousPosition.y
                    totalMovePx += hypot(dx, dy)

                    if (!engaged && totalMovePx > touchSlop) {
                        engaged = true
                        isDragging = true
                        workingProgress = latestProgress
                        scrubPreviewProgress = workingProgress
                    }

                    if (engaged && currDist >= minActiveRadius * 0.7f) {
                        change.consume()
                        val currAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                        var deltaRad = currAngle - prevAngle
                        if (deltaRad > PI.toFloat()) deltaRad -= (2f * PI.toFloat())
                        if (deltaRad < -PI.toFloat()) deltaRad += (2f * PI.toFloat())

                        val deltaDeg = Math.toDegrees(deltaRad.toDouble()).toFloat()
                        val dtMs = (change.uptimeMillis - prevTimeMs).coerceAtLeast(1L)

                        if (abs(deltaDeg) > 0.04f) {
                            angleDeg += deltaDeg
                            val instVel = (deltaDeg / dtMs) * 1000f
                            estimatedVel = estimatedVel * 0.65f + instVel * 0.35f

                            val deltaProgress = (deltaDeg / 360f) * (msPerTurn / latestDurationMs.toFloat())
                            workingProgress = (workingProgress + deltaProgress).coerceIn(0f, 1f)
                            scrubPreviewProgress = workingProgress
                            latestOnScrub(workingProgress)

                            hapticAccum += deltaDeg
                            if (abs(hapticAccum) >= 20f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hapticAccum %= 20f
                            }
                        }
                        prevAngle = currAngle
                        prevTimeMs = change.uptimeMillis
                    } else if (!engaged) {
                        prevAngle = atan2(change.position.y - center.y, change.position.x - center.x)
                        prevTimeMs = change.uptimeMillis
                    }
                }

                if (engaged) {
                    isDragging = false
                    angularVelocity = estimatedVel.coerceIn(-900f, 900f)
                    coastTrigger++
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .onSizeChanged { sz ->
                center = Offset(sz.width / 2f, sz.height / 2f)
            }
            .then(dragGestureModifier),
        contentAlignment = Alignment.Center
    ) {
        // Capa rotatoria: cuerpo del vinilo + surcos + etiqueta central
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(elevation = if (compact) 4.dp else 12.dp, shape = CircleShape)
                .clip(CircleShape)
                .graphicsLayer { rotationZ = angleDeg },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1D1D20),
                            Color(0xFF0C0C0E),
                            Color(0xFF151518),
                            Color(0xFF070709)
                        ),
                        center = c,
                        radius = radius
                    ),
                    radius = radius,
                    center = c
                )

                // Surcos concéntricos realistas
                val grooveCount = if (compact) 8 else 26
                val innerR = radius * 0.50f
                val outerR = radius * 0.96f
                val step = (outerR - innerR) / grooveCount
                for (i in 0..grooveCount) {
                    val r = innerR + i * step
                    val isTrackGap = !compact && i > 0 && i % 7 == 0
                    drawCircle(
                        color = Color.White.copy(alpha = if (isTrackGap) 0.13f else 0.055f),
                        radius = r,
                        center = c,
                        style = Stroke(width = if (isTrackGap) 1.5f else 0.85f)
                    )
                }

                // Borde biselado exterior
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = radius - 1f,
                    center = c,
                    style = Stroke(width = 1.8f)
                )
            }

            // Etiqueta central con la carátula
            Box(
                modifier = Modifier
                    .fillMaxSize(0.49f)
                    .clip(CircleShape)
                    .border(if (compact) 1.dp else 2.dp, Color(0xFF232327), CircleShape)
            ) {
                artwork()
            }

            // Aro de papel interior + eje central (spindle)
            Box(
                modifier = Modifier
                    .fillMaxSize(if (compact) 0.14f else 0.095f)
                    .clip(CircleShape)
                    .background(Color(0xFF0E0E10))
                    .border(
                        width = if (compact) 0.8.dp else 1.5.dp,
                        color = Color.White.copy(alpha = 0.30f),
                        shape = CircleShape
                    )
            )
        }

        // Brillo especular anisotrópico FIJO (no rota con el disco, simula luz cenital sobre los surcos)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
        ) {
            val radius = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                    center = c,
                    radius = radius
                ),
                startAngle = -58f,
                sweepAngle = 36f,
                useCenter = true,
                topLeft = Offset.Zero,
                size = size
            )
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.13f), Color.Transparent),
                    center = c,
                    radius = radius
                ),
                startAngle = 122f,
                sweepAngle = 36f,
                useCenter = true,
                topLeft = Offset.Zero,
                size = size
            )
        }

        // Brazo de tocadiscos (tonearm) sutil en la esquina superior derecha
        if (showTonearm && !compact) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pivot = Offset(size.width * 0.90f, size.height * 0.11f)
                val baseRadius = size.minDimension * 0.055f

                // Base metálica del pivote
                drawCircle(
                    color = Color(0xFF252529),
                    radius = baseRadius * 1.25f,
                    center = pivot
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFDCDCE0), Color(0xFF6E6E76)),
                        start = Offset(pivot.x - baseRadius, pivot.y - baseRadius),
                        end = Offset(pivot.x + baseRadius, pivot.y + baseRadius)
                    ),
                    radius = baseRadius * 0.85f,
                    center = pivot
                )

                rotate(degrees = tonearmAngle, pivot = pivot) {
                    val armLength = size.minDimension * 0.44f
                    val elbow = Offset(pivot.x, pivot.y + armLength * 0.78f)
                    val tip = Offset(pivot.x - size.minDimension * 0.09f, pivot.y + armLength)

                    // Sombra del brazo
                    drawLine(
                        color = Color.Black.copy(alpha = 0.35f),
                        start = pivot + Offset(3f, 4f),
                        end = elbow + Offset(3f, 4f),
                        strokeWidth = size.minDimension * 0.020f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.Black.copy(alpha = 0.35f),
                        start = elbow + Offset(3f, 4f),
                        end = tip + Offset(3f, 4f),
                        strokeWidth = size.minDimension * 0.020f,
                        cap = StrokeCap.Round
                    )

                    // Tubo metálico del brazo
                    drawLine(
                        color = Color(0xFFD2D2D8),
                        start = pivot,
                        end = elbow,
                        strokeWidth = size.minDimension * 0.018f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFD2D2D8),
                        start = elbow,
                        end = tip,
                        strokeWidth = size.minDimension * 0.018f,
                        cap = StrokeCap.Round
                    )

                    // Cabezal (cartridge)
                    drawLine(
                        color = Color(0xFF1A1A1E),
                        start = elbow + (tip - elbow) * 0.72f,
                        end = tip,
                        strokeWidth = size.minDimension * 0.042f,
                        cap = StrokeCap.Butt
                    )
                }
            }
        }

        // Indicador flotante de tiempo mientras el usuario arrastra el vinilo
        AnimatedVisibility(
            visible = isDragging && !compact,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = formatDuration((latestDurationMs * scrubPreviewProgress).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * 2. Estuche CD / Jewel Case con Sensor.TYPE_ROTATION_VECTOR en baja frecuencia (SENSOR_DELAY_UI):
 * - Se pausa automáticamente al pasar a background (LocalLifecycleOwner).
 * - Calibración adaptativa al ángulo de agarre del usuario para que funcione sentado o acostado.
 * - Efecto parallax leve sobre la portada + reflejo especular diagonal dinámico sobre el acrílico.
 */
@Composable
fun JewelCaseCover(
    modifier: Modifier = Modifier,
    gyroEnabled: Boolean = true,
    compact: Boolean = false,
    artwork: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    var tiltX by remember { mutableFloatStateOf(0f) } // -1f..1f (roll)
    var tiltY by remember { mutableFloatStateOf(0f) } // -1f..1f (pitch)

    DisposableEffect(context, lifecycleOwner, gyroEnabled, compact) {
        if (!gyroEnabled || compact) {
            tiltX = 0f
            tiltY = 0f
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (sensorManager == null || rotationSensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasBaseline = false
        var basePitch = 0f
        var baseRoll = 0f
        var smoothX = 0f
        var smoothY = 0f
        var isRegistered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                try {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                } catch (_: Throwable) {
                    return
                }

                val pitch = orientation[1]
                val roll = orientation[2]

                if (!hasBaseline) {
                    basePitch = pitch
                    baseRoll = roll
                    hasBaseline = true
                    return
                }

                // Re-centrado muy lento del ángulo de reposo para adaptarse a cambios de postura
                basePitch += (pitch - basePitch) * 0.012f
                baseRoll += (roll - baseRoll) * 0.012f

                val maxAngleRad = 0.42f // ~24° de inclinación = máximo efecto
                val rawX = ((roll - baseRoll) / maxAngleRad).coerceIn(-1f, 1f)
                val rawY = ((pitch - basePitch) / maxAngleRad).coerceIn(-1f, 1f)

                // Filtro pasa-bajos para movimiento sedoso sin vibraciones
                smoothX += (rawX - smoothX) * 0.16f
                smoothY += (rawY - smoothY) * 0.16f

                tiltX = smoothX
                tiltY = smoothY
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!isRegistered) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                isRegistered = true
            }
        }

        fun unregister() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                isRegistered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    val caseShape = RoundedCornerShape(if (compact) 6.dp else 10.dp)
    val parallaxMaxPx = with(density) { (if (compact) 0.dp else 7.dp).toPx() }

    Box(
        modifier = modifier
            .aspectRatio(1.06f)
            .graphicsLayer {
                if (!compact && gyroEnabled) {
                    rotationY = tiltX * 5.5f
                    rotationX = -tiltY * 5.5f
                    cameraDistance = 14f * density.density
                }
            }
            .shadow(elevation = if (compact) 4.dp else 14.dp, shape = caseShape)
            .clip(caseShape)
            .background(Color(0xFF141518))
            .border(
                width = if (compact) 1.dp else 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.50f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.32f)
                    )
                ),
                shape = caseShape
            )
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Lomo acanalado translúcido izquierdo del estuche CD
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.115f)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF1E2025),
                                Color(0xFF0E1013),
                                Color(0xFF282B31)
                            )
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ridgeCount = if (compact) 4 else 10
                    val spacing = size.width / ridgeCount
                    for (i in 1 until ridgeCount) {
                        val x = i * spacing
                        drawLine(
                            color = Color.White.copy(alpha = if (i % 2 == 0) 0.18f else 0.06f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = if (compact) 1f else 1.4f
                        )
                    }
                    // Línea de bisagra interior
                    drawLine(
                        color = Color.White.copy(alpha = 0.35f),
                        start = Offset(size.width - 1f, 0f),
                        end = Offset(size.width - 1f, size.height),
                        strokeWidth = if (compact) 1.2f else 2f
                    )
                }
            }

            // Área de carátula con efecto parallax sutil dentro del estuche
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = if (compact) 6.dp else 10.dp, bottomEnd = if (compact) 6.dp else 10.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (!compact && gyroEnabled) {
                                scaleX = 1.07f
                                scaleY = 1.07f
                                translationX = tiltX * parallaxMaxPx
                                translationY = tiltY * parallaxMaxPx
                            }
                        }
                ) {
                    artwork()
                }
            }
        }

        // Tapa acrílica superior: pestañas moldeadas de booklet + reflejo especular reactivo al giroscopio
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Reflejo especular principal que se desplaza al inclinar el teléfono
            val shiftX = tiltX * w * 0.42f
            val shiftY = tiltY * h * 0.42f
            drawRect(
                brush = Brush.linearGradient(
                    0.00f to Color.Transparent,
                    0.34f to Color.White.copy(alpha = 0.03f),
                    0.46f to Color.White.copy(alpha = 0.24f),
                    0.50f to Color.White.copy(alpha = 0.34f),
                    0.55f to Color.White.copy(alpha = 0.14f),
                    0.68f to Color.Transparent,
                    1.00f to Color.Transparent,
                    start = Offset(-w * 0.25f + shiftX, -h * 0.25f + shiftY),
                    end = Offset(w * 1.15f + shiftX, h * 1.15f + shiftY)
                )
            )

            // 2. Segundo brillo cruzado muy sutil para sensación de acrílico pulido
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.14f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // 3. Pestañas plásticas superiores e inferiores que sostienen el booklet
            if (!compact) {
                val tabWidth = w * 0.065f
                val tabHeight = h * 0.022f
                val tabPositionsX = listOf(w * 0.32f, w * 0.76f)
                tabPositionsX.forEach { tx ->
                    // Arriba
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.32f),
                        topLeft = Offset(tx, h * 0.014f),
                        size = Size(tabWidth, tabHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Abajo
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.26f),
                        topLeft = Offset(tx, h - tabHeight - h * 0.014f),
                        size = Size(tabWidth, tabHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}

/**
 * 3. Casete retro interactivo:
 * - Carretes ligados matemáticamente al progreso real (el volumen de cinta pasa del carrete izquierdo al derecho
 *   y la velocidad angular cambia según el radio real de cinta enrollada).
 * - Etiqueta de papel rayado con el título y artista renderizados con la fuente activa de FontCustomizationActivity.
 */
@Composable
fun RetroCassetteCover(
    title: String,
    artist: String,
    progress: Float,
    durationMs: Long,
    labelFontFamily: FontFamily,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFE07A5F),
    compact: Boolean = false,
    artwork: @Composable () -> Unit
) {
    // Interpolación suave entre ticks de progreso para giro continuo sedoso
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 200, easing = LinearEasing),
        label = "CassetteTapeProgress"
    )

    // Física real de cinta magnética:
    // A velocidad lineal constante, el radio varía como sqrt(rMin^2 + (rMax^2 - rMin^2) * fill)
    // y el ángulo acumulado es proporcional al cambio de radio.
    val rMinNorm = 0.44f
    val rMaxNorm = 1.00f
    val rMinSq = rMinNorm * rMinNorm
    val rMaxSq = rMaxNorm * rMaxNorm

    val leftTapeNorm = sqrt(rMinSq + (rMaxSq - rMinSq) * (1f - smoothProgress))
    val rightTapeNorm = sqrt(rMinSq + (rMaxSq - rMinSq) * smoothProgress)

    val totalTurns = ((durationMs.coerceAtLeast(30_000L) / 1000f) * 0.42f).coerceIn(24f, 120f)
    val leftAngleDeg = -totalTurns * 360f * ((rMaxNorm - leftTapeNorm) / (rMaxNorm - rMinNorm))
    val rightAngleDeg = -totalTurns * 360f * ((rightTapeNorm - rMinNorm) / (rMaxNorm - rMinNorm))

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (compact) 1.46f else 1.56f)
                .shadow(elevation = if (compact) 4.dp else 14.dp, shape = RoundedCornerShape(if (compact) 7.dp else 16.dp))
                .clip(RoundedCornerShape(if (compact) 7.dp else 16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF2B2C30),
                            Color(0xFF1D1E22),
                            Color(0xFF16171B)
                        )
                    )
                )
                .border(
                    width = if (compact) 1.dp else 1.5.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(if (compact) 7.dp else 16.dp)
                )
        ) {
            val w = maxWidth
            val h = maxHeight

            // Carcasa plástica + tornillos de las 4 esquinas + bahía inferior del cabezal magnético
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height

                // Bisel interno de carcasa
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.06f),
                    topLeft = Offset(cw * 0.025f, ch * 0.04f),
                    size = Size(cw * 0.95f, ch * 0.92f),
                    cornerRadius = CornerRadius(cw * 0.03f, cw * 0.03f),
                    style = Stroke(width = if (compact) 1f else 1.5f)
                )

                // Tornillos en las 4 esquinas
                if (!compact) {
                    val screwR = cw * 0.017f
                    val screwOffsets = listOf(
                        Offset(cw * 0.055f, ch * 0.085f),
                        Offset(cw * 0.945f, ch * 0.085f),
                        Offset(cw * 0.055f, ch * 0.915f),
                        Offset(cw * 0.945f, ch * 0.915f)
                    )
                    screwOffsets.forEach { pos ->
                        drawCircle(color = Color(0xFF0E0F12), radius = screwR * 1.15f, center = pos)
                        drawCircle(color = Color(0xFF565963), radius = screwR, center = pos)
                        drawLine(
                            color = Color(0xFF1C1D21),
                            start = Offset(pos.x - screwR * 0.6f, pos.y),
                            end = Offset(pos.x + screwR * 0.6f, pos.y),
                            strokeWidth = 1.4f
                        )
                    }
                }

                // Trapecio inferior (bahía del cabezal magnético)
                val bayPath = Path().apply {
                    moveTo(cw * 0.18f, ch)
                    lineTo(cw * 0.23f, ch * 0.80f)
                    lineTo(cw * 0.77f, ch * 0.80f)
                    lineTo(cw * 0.82f, ch)
                    close()
                }
                drawPath(path = bayPath, color = Color(0xFF121317))
                drawPath(
                    path = bayPath,
                    color = Color.White.copy(alpha = 0.12f),
                    style = Stroke(width = if (compact) 1f else 1.4f)
                )

                // Orificios de guía de capstan
                val pinR = cw * 0.019f
                drawCircle(color = Color(0xFF060608), radius = pinR, center = Offset(cw * 0.30f, ch * 0.90f))
                drawCircle(color = Color(0xFF060608), radius = pinR, center = Offset(cw * 0.70f, ch * 0.90f))
                if (!compact) {
                    drawCircle(color = Color(0xFF060608), radius = pinR * 0.75f, center = Offset(cw * 0.38f, ch * 0.87f))
                    drawCircle(color = Color(0xFF060608), radius = pinR * 0.75f, center = Offset(cw * 0.62f, ch * 0.87f))
                }
            }

            // Etiqueta de papel clásica con fuente personalizada + ventana central de carretes
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = w * 0.085f,
                        end = w * 0.085f,
                        top = h * 0.09f,
                        bottom = h * 0.23f
                    )
                    .clip(RoundedCornerShape(if (compact) 4.dp else 10.dp))
                    .background(Color(0xFFF4EFE4))
                    .border(
                        width = if (compact) 0.5.dp else 1.dp,
                        color = Color.Black.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(if (compact) 4.dp else 10.dp)
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Franja superior de la etiqueta (mini carátula + título manuscrito en la fuente del usuario)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                        .background(Color(0xFFF6F1E7))
                ) {
                    // Líneas rayadas de cuaderno en la etiqueta
                    if (!compact) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = Color(0xFF3E5C76).copy(alpha = 0.16f)
                            drawLine(lineColor, Offset(0f, size.height * 0.52f), Offset(size.width, size.height * 0.52f), 1.2f)
                            drawLine(lineColor, Offset(0f, size.height * 0.86f), Offset(size.width, size.height * 0.86f), 1.2f)
                            // Franja de color decorativa superior
                            drawRect(
                                color = accentColor.copy(alpha = 0.85f),
                                topLeft = Offset.Zero,
                                size = Size(size.width, size.height * 0.11f)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(accentColor)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = if (compact) 4.dp else 10.dp,
                                end = if (compact) 4.dp else 10.dp,
                                top = if (compact) 3.dp else 8.dp,
                                bottom = if (compact) 1.dp else 3.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
                    ) {
                        // Mini portada incrustada como sello en la etiqueta
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.84f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(if (compact) 2.dp else 5.dp))
                                .border(0.8.dp, Color.Black.copy(alpha = 0.18f), RoundedCornerShape(if (compact) 2.dp else 5.dp))
                        ) {
                            artwork()
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = title.ifBlank { "Untitled Mixtape" },
                                fontFamily = labelFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                fontSize = if (compact) 6.sp else 13.5.sp,
                                lineHeight = if (compact) 7.sp else 15.sp,
                                color = Color(0xFF1D1B20),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!compact) {
                                Text(
                                    text = artist.ifBlank { "Lune Audio" },
                                    fontFamily = labelFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    color = Color(0xFF47434E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!compact) {
                            Surface(
                                color = Color(0xFF1D1B20),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "A",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    color = Color(0xFFF6F1E7),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Franja inferior de la etiqueta: ventana transparente con los 2 carretes y cinta magnética real
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.54f)
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = if (compact) 2.dp else 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(if (compact) 4.dp else 8.dp))
                            .background(Color(0xFF161518))
                    ) {
                        val vw = size.width
                        val vh = size.height

                        val leftCenter = Offset(vw * 0.24f, vh * 0.50f)
                        val rightCenter = Offset(vw * 0.76f, vh * 0.50f)
                        val maxTapeRadius = minOf(vh * 0.86f, vw * 0.28f)
                        val hubRadius = vh * 0.34f

                        // 1. Paquetes de cinta magnética (izquierdo se vacía, derecho se llena con progress)
                        val leftOuterR = hubRadius + (maxTapeRadius - hubRadius) * ((leftTapeNorm - rMinNorm) / (rMaxNorm - rMinNorm)).coerceIn(0f, 1f)
                        val rightOuterR = hubRadius + (maxTapeRadius - hubRadius) * ((rightTapeNorm - rMinNorm) / (rMaxNorm - rMinNorm)).coerceIn(0f, 1f)

                        // Cinta enrollada izquierda
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF3E2723), Color(0xFF21130F), Color(0xFF120A08)),
                                center = leftCenter,
                                radius = leftOuterR.coerceAtLeast(hubRadius)
                            ),
                            radius = leftOuterR,
                            center = leftCenter
                        )
                        // Cinta enrollada derecha
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF3E2723), Color(0xFF21130F), Color(0xFF120A08)),
                                center = rightCenter,
                                radius = rightOuterR.coerceAtLeast(hubRadius)
                            ),
                            radius = rightOuterR,
                            center = rightCenter
                        )

                        // 2. Carretes dentados blancos (rotación exacta ligada al progreso)
                        fun drawSpool(centerPos: Offset, rotationDeg: Float) {
                            drawCircle(
                                color = Color(0xFFE9E6DF),
                                radius = hubRadius,
                                center = centerPos
                            )
                            drawCircle(
                                color = Color(0xFF1A191D),
                                radius = hubRadius * 0.62f,
                                center = centerPos
                            )
                            // 6 dientes internos que hacen claramente visible la rotación
                            val teethCount = 6
                            for (i in 0 until teethCount) {
                                val theta = Math.toRadians((rotationDeg + i * (360f / teethCount)).toDouble())
                                val start = Offset(
                                    centerPos.x + (hubRadius * 0.44f * cos(theta)).toFloat(),
                                    centerPos.y + (hubRadius * 0.44f * sin(theta)).toFloat()
                                )
                                val end = Offset(
                                    centerPos.x + (hubRadius * 0.72f * cos(theta)).toFloat(),
                                    centerPos.y + (hubRadius * 0.72f * sin(theta)).toFloat()
                                )
                                drawLine(
                                    color = Color(0xFFF3F0EA),
                                    start = start,
                                    end = end,
                                    strokeWidth = (hubRadius * 0.22f).coerceAtLeast(1.5f),
                                    cap = StrokeCap.Round
                                )
                            }
                            // Eje central hueco
                            drawCircle(
                                color = Color(0xFF0A0A0C),
                                radius = hubRadius * 0.34f,
                                center = centerPos
                            )
                        }

                        drawSpool(leftCenter, leftAngleDeg)
                        drawSpool(rightCenter, rightAngleDeg)

                        // 3. Ventanilla central con marcas de cinta (100 - 50 - 0) y reflejo de acrílico
                        if (!compact) {
                            val tickY = vh * 0.50f
                            val startX = vw * 0.38f
                            val endX = vw * 0.62f
                            for (i in 0..6) {
                                val tx = startX + (endX - startX) * (i / 6f)
                                val th = if (i % 3 == 0) vh * 0.22f else vh * 0.12f
                                drawLine(
                                    color = Color.White.copy(alpha = 0.28f),
                                    start = Offset(tx, tickY - th / 2f),
                                    end = Offset(tx, tickY + th / 2f),
                                    strokeWidth = 1.4f
                                )
                            }
                        }

                        // Brillo sutil del vidrio ahumado de la ventana
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.06f)
                                ),
                                start = Offset.Zero,
                                end = Offset(vw, vh)
                            )
                        )
                    }
                }
            }
        }
    }
}
