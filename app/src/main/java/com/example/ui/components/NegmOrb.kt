package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import com.example.model.AssistantVisualState
import com.example.ui.theme.NegmCrimson
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmIceBlue
import com.example.ui.theme.NegmNavy
import com.example.ui.theme.NegmSapphire
import com.example.ui.theme.NegmViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NegmOrb(
    state: AssistantVisualState,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 200.dp,
) {
    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            AssistantVisualState.STANDBY -> NegmSapphire
            AssistantVisualState.LISTENING -> NegmCyan
            AssistantVisualState.PROCESSING -> NegmViolet
            AssistantVisualState.SPEAKING -> NegmIceBlue
            AssistantVisualState.EXECUTING -> NegmEmerald
            AssistantVisualState.ERROR -> NegmCrimson
        },
        animationSpec = tween(380),
        label = "orb_primary",
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            AssistantVisualState.STANDBY -> Color(0xFF14428A)
            AssistantVisualState.LISTENING -> NegmSapphire
            AssistantVisualState.PROCESSING -> NegmCyan
            AssistantVisualState.SPEAKING -> NegmSapphire
            AssistantVisualState.EXECUTING -> NegmCyan
            AssistantVisualState.ERROR -> Color(0xFF8B1E32)
        },
        animationSpec = tween(380),
        label = "orb_secondary",
    )

    val infinite = rememberInfiniteTransition(label = "orb_motion")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantVisualState.PROCESSING, AssistantVisualState.EXECUTING -> 2100
                    AssistantVisualState.SPEAKING -> 4200
                    AssistantVisualState.LISTENING -> 5000
                    else -> 11000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_spin",
    )

    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantVisualState.LISTENING, AssistantVisualState.SPEAKING -> 700
                    AssistantVisualState.PROCESSING -> 1000
                    else -> 2400
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )

    val smoothedLevel by animateFloatAsState(
        targetValue = when (state) {
            AssistantVisualState.LISTENING -> audioLevel.coerceIn(0.12f, 1f)
            AssistantVisualState.SPEAKING -> 0.52f
            AssistantVisualState.EXECUTING -> 0.4f
            AssistantVisualState.PROCESSING -> 0.3f
            else -> 0.05f
        },
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.65f),
        label = "orb_audio",
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .testTag("negm_voice_orb")
            .semantics {
                contentDescription = "زر الصوت التفاعلي لـ NEGM AI - الحالة: ${state.labelAr}"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = primaryColor),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val baseRadius = (minOf(w, h) / 2f) * 0.72f
            val liveRadius = baseRadius * (pulse + smoothedLevel * 0.14f)

            // Outer ambient halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.32f + smoothedLevel * 0.25f),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = minOf(w, h) / 2f,
                ),
                radius = minOf(w, h) / 2f,
                center = Offset(cx, cy),
            )

            // Rotating harmonic acoustic arcs
            rotate(degrees = spinAngle, pivot = Offset(cx, cy)) {
                val arcRadius = baseRadius * 1.18f
                val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.85f),
                            NegmIceBlue.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                    ),
                    startAngle = 0f,
                    sweepAngle = 125f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = secondaryColor.copy(alpha = 0.65f),
                    startAngle = 180f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Counter-rotating radial equalizer ticks when active
            if (state == AssistantVisualState.LISTENING || state == AssistantVisualState.SPEAKING) {
                val count = 28
                val innerR = baseRadius * 1.03f
                for (i in 0 until count) {
                    val angleDeg = i * (360f / count) - spinAngle * 0.4f
                    val rad = angleDeg * (PI / 180.0)
                    val wave = ((sin((i * 0.9) + (spinAngle * 0.08)) + 1.0) / 2.0).toFloat()
                    val tickLen = (6.dp.toPx() + wave * 18.dp.toPx() * smoothedLevel)
                    val sx = cx + innerR * cos(rad).toFloat()
                    val sy = cy + innerR * sin(rad).toFloat()
                    val ex = cx + (innerR + tickLen) * cos(rad).toFloat()
                    val ey = cy + (innerR + tickLen) * sin(rad).toFloat()
                    drawLine(
                        color = primaryColor.copy(alpha = 0.4f + wave * 0.55f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Core spherical body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.45f),
                        NegmNavy.copy(alpha = 0.95f),
                        Color(0xFF040A18),
                    ),
                    center = Offset(cx - liveRadius * 0.22f, cy - liveRadius * 0.26f),
                    radius = liveRadius * 1.25f,
                ),
                radius = liveRadius * 0.88f,
                center = Offset(cx, cy),
            )

            // Crisp luminous rim
            drawCircle(
                color = primaryColor.copy(alpha = 0.82f),
                radius = liveRadius * 0.88f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        val centerIcon = when (state) {
            AssistantVisualState.STANDBY -> Icons.Rounded.Mic
            AssistantVisualState.LISTENING -> Icons.Rounded.GraphicEq
            AssistantVisualState.PROCESSING -> Icons.Rounded.AutoAwesome
            AssistantVisualState.SPEAKING -> Icons.Rounded.GraphicEq
            AssistantVisualState.EXECUTING -> Icons.Rounded.Bolt
            AssistantVisualState.ERROR -> Icons.Rounded.ErrorOutline
        }
        Icon(
            imageVector = centerIcon,
            contentDescription = null,
            tint = primaryColor,
            modifier = Modifier.size(orbSize * 0.22f),
        )
    }
}
