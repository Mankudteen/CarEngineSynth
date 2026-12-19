package com.carenginesynth.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carenginesynth.app.audio.EngineProfile
import com.carenginesynth.app.telemetry.TransmissionMode
import com.carenginesynth.app.ui.theme.MotorsportAmber
import com.carenginesynth.app.ui.theme.MotorsportBorder
import com.carenginesynth.app.ui.theme.MotorsportCard
import com.carenginesynth.app.ui.theme.MotorsportCyan
import com.carenginesynth.app.ui.theme.MotorsportRed
import com.carenginesynth.app.ui.theme.MotorsportSurface
import com.carenginesynth.app.ui.theme.MotorsportTextMuted
import com.carenginesynth.app.ui.theme.MotorsportTextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TachometerGauge(
    rpm: Float,
    speedKmh: Float,
    gear: Int,
    throttle: Float,
    longitudinalG: Float,
    boostPsi: Float,
    profile: EngineProfile,
    transmissionMode: TransmissionMode,
    isRunning: Boolean,
    shiftCutActive: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = Color(profile.accentHex)
    val rpmFraction = (rpm / profile.maxRpm).coerceIn(0f, 1f)
    val redlineStartFraction = (profile.redlineRpm / profile.maxRpm).coerceIn(0.65f, 0.95f)
    val startAngle = 150f
    val sweepTotal = 240f
    val gearText = if (gear <= 0) "N" else gear.toString()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.18f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val diameter = minOf(size.width, size.height)
            val strokeW = diameter * 0.068f
            val topLeft = Offset(
                (size.width - diameter) / 2f + strokeW / 2f,
                (size.height - diameter) / 2f + strokeW / 2f
            )
            val arcSize = Size(diameter - strokeW, diameter - strokeW)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (diameter - strokeW) / 2f

            // Background track
            drawArc(
                color = MotorsportCard,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Redline zone background indicator
            val redlineAngleStart = startAngle + sweepTotal * redlineStartFraction
            val redlineSweep = sweepTotal * (1f - redlineStartFraction)
            drawArc(
                color = MotorsportRed.copy(alpha = if (isRunning) 0.45f else 0.18f),
                startAngle = redlineAngleStart,
                sweepAngle = redlineSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active RPM arc
            val activeSweep = sweepTotal * rpmFraction
            val activeBrush = Brush.sweepGradient(
                0f to accent,
                0.7f to accent,
                0.9f to MotorsportAmber,
                1f to MotorsportRed,
                center = center
            )
            if (activeSweep > 1f) {
                drawArc(
                    brush = if (rpm >= profile.redlineRpm * 0.94f || shiftCutActive) {
                        Brush.linearGradient(listOf(MotorsportRed, MotorsportAmber))
                    } else {
                        activeBrush
                    },
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    alpha = if (isRunning) 1f else 0.35f,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            // Major tick marks (1k RPM intervals)
            val numMajorTicks = (profile.maxRpm / 1000f).toInt().coerceAtLeast(6)
            for (i in 0..numMajorTicks) {
                val frac = (i * 1000f / profile.maxRpm).coerceIn(0f, 1f)
                val angleDeg = startAngle + sweepTotal * frac
                val rad = angleDeg * (PI / 180.0)
                val isRed = i * 1000f >= profile.redlineRpm
                val innerR = radius - strokeW * 0.95f
                val outerR = radius - strokeW * 0.56f
                drawLine(
                    color = if (isRed) MotorsportRed else MotorsportBorder.copy(alpha = 0.95f),
                    start = Offset(
                        center.x + (cos(rad) * innerR).toFloat(),
                        center.y + (sin(rad) * innerR).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(rad) * outerR).toFloat(),
                        center.y + (sin(rad) * outerR).toFloat()
                    ),
                    strokeWidth = if (isRed) 5f else 3.5f,
                    cap = StrokeCap.Round
                )
            }

            // Needle dot / pointer
            val needleRad = (startAngle + activeSweep) * (PI / 180.0)
            val tipR = radius - strokeW * 0.1f
            val tailR = radius - strokeW * 1.15f
            val needleColor = when {
                !isRunning -> MotorsportTextMuted
                rpm >= profile.redlineRpm * 0.93f -> MotorsportRed
                else -> Color.White
            }
            drawLine(
                color = needleColor,
                start = Offset(
                    center.x + (cos(needleRad) * tailR).toFloat(),
                    center.y + (sin(needleRad) * tailR).toFloat()
                ),
                end = Offset(
                    center.x + (cos(needleRad) * tipR).toFloat(),
                    center.y + (sin(needleRad) * tipR).toFloat()
                ),
                strokeWidth = 6.5f,
                cap = StrokeCap.Round
            )
        }

        // Center digital cluster
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            val modeBadgeColor = if (transmissionMode == TransmissionMode.AUTO_AT) MotorsportCyan else MotorsportAmber
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (shiftCutActive) "SHIFT" else if (isRunning) "GEAR" else "READY",
                    color = if (shiftCutActive) MotorsportRed else MotorsportTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Surface(
                    color = modeBadgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, modeBadgeColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = transmissionMode.shortBadge,
                        color = modeBadgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = gearText,
                color = if (rpm >= profile.redlineRpm * 0.94f && isRunning) MotorsportRed else MotorsportTextPrimary,
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                lineHeight = 58.sp
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = speedKmh.roundToInt().toString(),
                    color = accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "km/h",
                    color = MotorsportTextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${rpm.roundToInt()} RPM",
                color = MotorsportTextPrimary.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Mini G-force / Throttle / Boost row
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricMini("THR", "${(throttle * 100).roundToInt()}%", MotorsportAmber)
                MetricMini("G", String.format("%+.2f", longitudinalG), accent)
                if (profile.turboDefaultGain > 0.05f) {
                    MetricMini("PSI", String.format("%.1f", boostPsi), MotorsportRed)
                }
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = MotorsportTextMuted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(
            text = value,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
