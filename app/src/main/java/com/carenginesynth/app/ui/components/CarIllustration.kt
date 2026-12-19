package com.carenginesynth.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.carenginesynth.app.audio.EngineProfile
import com.carenginesynth.app.telemetry.CarBodyStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Maps each synthesized [EngineProfile] to its motorsport side-profile [CarBodyStyle].
 */
fun EngineProfile.toBodyStyle(): CarBodyStyle = when (this) {
    EngineProfile.SHELBY_GT500,
    EngineProfile.HELLCAT_V8 -> CarBodyStyle.MUSCLE_COUPE
    EngineProfile.HURACAN_V10 -> CarBodyStyle.SUPERCAR
    EngineProfile.GTR_R35,
    EngineProfile.SUPRA_2JZ -> CarBodyStyle.JDM_COUPE
    EngineProfile.WRX_BOXER,
    EngineProfile.CIVIC_TYPE_R -> CarBodyStyle.SEDAN
    EngineProfile.TAYCAN_EV -> CarBodyStyle.EV_FASTBACK
}

private data class CarGeometry(
    val bodyPoints: List<Pair<Float, Float>>,
    val glassPoints: List<Pair<Float, Float>>,
    val pillarX: Float?,
    val rearWheel: Offset,
    val frontWheel: Offset,
    val wheelRadius: Float,
    val headlightPos: Offset,
    val taillightPos: Offset,
    val exhaustPos: Offset,
    val groundY: Float,
    val hasWing: Boolean = false,
    val wingPoints: List<Pair<Float, Float>> = emptyList(),
    val sideIntake: List<Pair<Float, Float>> = emptyList(),
    val cargoBedCutout: List<Pair<Float, Float>> = emptyList()
)

// Normalized coordinate space: 320w x 130h (car faces RIGHT -> front is right, rear is left)
private fun geometryFor(style: CarBodyStyle): CarGeometry = when (style) {
    CarBodyStyle.MUSCLE_COUPE -> CarGeometry(
        bodyPoints = listOf(
            34f to 88f, 32f to 70f, 38f to 58f, 68f to 54f, 108f to 36f,
            162f to 36f, 206f to 54f, 274f to 58f, 288f to 67f, 290f to 84f,
            282f to 92f, 40f to 92f
        ),
        glassPoints = listOf(
            82f to 55f, 114f to 41f, 159f to 41f, 196f to 55f
        ),
        pillarX = 144f,
        rearWheel = Offset(86f, 92f),
        frontWheel = Offset(234f, 92f),
        wheelRadius = 21.5f,
        headlightPos = Offset(285f, 67f),
        taillightPos = Offset(34f, 66f),
        exhaustPos = Offset(32f, 89f),
        groundY = 114f,
        hasWing = true,
        wingPoints = listOf(30f to 58f, 44f to 57f, 42f to 52f, 28f to 53f)
    )

    CarBodyStyle.SUPERCAR -> CarGeometry(
        bodyPoints = listOf(
            30f to 88f, 34f to 66f, 56f to 58f, 108f to 39f, 160f to 38f,
            218f to 56f, 286f to 69f, 296f to 80f, 290f to 92f, 36f to 92f
        ),
        glassPoints = listOf(
            98f to 54f, 118f to 43f, 158f to 43f, 205f to 56f
        ),
        pillarX = 152f,
        rearWheel = Offset(86f, 92f),
        frontWheel = Offset(236f, 92f),
        wheelRadius = 21f,
        headlightPos = Offset(287f, 74f),
        taillightPos = Offset(34f, 68f),
        exhaustPos = Offset(30f, 87f),
        groundY = 114f,
        hasWing = true,
        wingPoints = listOf(28f to 56f, 52f to 58f, 50f to 53f, 26f to 51f),
        sideIntake = listOf(122f to 78f, 146f to 63f, 150f to 80f)
    )

    CarBodyStyle.JDM_COUPE -> CarGeometry(
        bodyPoints = listOf(
            34f to 88f, 36f to 66f, 58f to 57f, 104f to 37f, 160f to 37f,
            204f to 55f, 272f to 60f, 289f to 70f, 288f to 88f, 278f to 92f, 42f to 92f
        ),
        glassPoints = listOf(
            78f to 55f, 110f to 42f, 158f to 42f, 194f to 55f
        ),
        pillarX = 142f,
        rearWheel = Offset(88f, 92f),
        frontWheel = Offset(234f, 92f),
        wheelRadius = 21f,
        headlightPos = Offset(284f, 70f),
        taillightPos = Offset(36f, 67f),
        exhaustPos = Offset(33f, 89f),
        groundY = 114f,
        hasWing = true,
        wingPoints = listOf(28f to 45f, 56f to 47f, 55f to 42f, 26f to 40f)
    )

    CarBodyStyle.SEDAN -> CarGeometry(
        bodyPoints = listOf(
            34f to 88f, 34f to 66f, 42f to 58f, 76f to 56f, 106f to 35f,
            174f to 35f, 212f to 55f, 272f to 59f, 288f to 69f, 288f to 88f,
            280f to 92f, 42f to 92f
        ),
        glassPoints = listOf(
            86f to 54f, 112f to 40f, 171f to 40f, 202f to 54f
        ),
        pillarX = 148f,
        rearWheel = Offset(88f, 92f),
        frontWheel = Offset(234f, 92f),
        wheelRadius = 20.5f,
        headlightPos = Offset(283f, 69f),
        taillightPos = Offset(36f, 66f),
        exhaustPos = Offset(33f, 89f),
        groundY = 114f,
        hasWing = true,
        wingPoints = listOf(34f to 56f, 52f to 57f, 50f to 53f, 33f to 52f)
    )

    CarBodyStyle.HATCHBACK -> CarGeometry(
        bodyPoints = listOf(
            52f to 88f, 50f to 64f, 60f to 36f, 168f to 34f, 208f to 55f,
            262f to 60f, 276f to 70f, 276f to 88f, 268f to 92f, 58f to 92f
        ),
        glassPoints = listOf(
            66f to 54f, 72f to 40f, 165f to 39f, 198f to 54f
        ),
        pillarX = 136f,
        rearWheel = Offset(94f, 92f),
        frontWheel = Offset(228f, 92f),
        wheelRadius = 20f,
        headlightPos = Offset(271f, 70f),
        taillightPos = Offset(52f, 62f),
        exhaustPos = Offset(50f, 89f),
        groundY = 114f,
        hasWing = true,
        wingPoints = listOf(52f to 36f, 66f to 36f, 64f to 32f, 48f to 33f)
    )

    CarBodyStyle.PICKUP -> CarGeometry(
        bodyPoints = listOf(
            26f to 84f, 26f to 56f, 116f to 56f, 124f to 30f, 188f to 30f,
            218f to 53f, 282f to 56f, 294f to 66f, 294f to 84f, 286f to 88f, 34f to 88f
        ),
        glassPoints = listOf(
            128f to 52f, 132f to 35f, 184f to 35f, 208f to 52f
        ),
        pillarX = 162f,
        rearWheel = Offset(82f, 90f),
        frontWheel = Offset(240f, 90f),
        wheelRadius = 23f,
        headlightPos = Offset(289f, 66f),
        taillightPos = Offset(28f, 64f),
        exhaustPos = Offset(26f, 86f),
        groundY = 114f,
        cargoBedCutout = listOf(30f to 56f, 114f to 56f, 114f to 51f, 30f to 51f)
    )

    CarBodyStyle.SUV -> CarGeometry(
        bodyPoints = listOf(
            36f to 86f, 36f to 56f, 48f to 30f, 182f to 29f, 218f to 52f,
            278f to 56f, 290f to 66f, 290f to 86f, 282f to 89f, 44f to 89f
        ),
        glassPoints = listOf(
            56f to 51f, 62f to 35f, 178f to 34f, 208f to 51f
        ),
        pillarX = 138f,
        rearWheel = Offset(86f, 90f),
        frontWheel = Offset(236f, 90f),
        wheelRadius = 22.5f,
        headlightPos = Offset(285f, 66f),
        taillightPos = Offset(38f, 62f),
        exhaustPos = Offset(35f, 87f),
        groundY = 114f
    )

    CarBodyStyle.EV_FASTBACK -> CarGeometry(
        bodyPoints = listOf(
            32f to 88f, 34f to 69f, 62f to 54f, 116f to 36f, 172f to 36f,
            222f to 55f, 282f to 64f, 294f to 76f, 288f to 92f, 38f to 92f
        ),
        glassPoints = listOf(
            76f to 54f, 118f to 41f, 170f to 41f, 212f to 55f
        ),
        pillarX = 148f,
        rearWheel = Offset(86f, 92f),
        frontWheel = Offset(236f, 92f),
        wheelRadius = 21.5f,
        headlightPos = Offset(286f, 70f),
        taillightPos = Offset(36f, 69f),
        exhaustPos = Offset(32f, 89f),
        groundY = 114f
    )
}

/**
 * Full-detail animated motorsport side-profile vehicle view.
 *
 * - Draws recognizable silhouettes for all 8 [CarBodyStyle] variants
 * - Smooth rotating 5-spoke alloy wheels driven by [wheelAngleDeg]
 * - Glowing LED headlight beam and red taillight when [isRunning]
 * - Orange-blue exhaust flame/backfire burst when [exhaustPop] is true
 */
@Composable
fun CarModelView(
    bodyStyle: CarBodyStyle,
    accentColor: Color,
    isRunning: Boolean,
    speedKmh: Float,
    throttle: Float,
    exhaustPop: Boolean,
    wheelAngleDeg: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(136.dp)
    ) {
        val virtualW = 320f
        val virtualH = 130f
        val scale = minOf(size.width / virtualW, size.height / virtualH)
        val offsetX = (size.width - virtualW * scale) * 0.5f
        val offsetY = (size.height - virtualH * scale) * 0.5f

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawCarStage(
                style = bodyStyle,
                accentColor = accentColor,
                isRunning = isRunning,
                speedKmh = speedKmh,
                throttle = throttle,
                exhaustPop = exhaustPop,
                wheelAngleDeg = wheelAngleDeg,
                isMini = false
            )
        }
    }
}

/**
 * Compact side-profile vehicle silhouette thumbnail for Engine Profile cards and My Car search rows.
 */
@Composable
fun CarMiniThumbnail(
    bodyStyle: CarBodyStyle,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.size(width = 76.dp, height = 34.dp)
    ) {
        val virtualW = 320f
        val virtualH = 130f
        val scale = minOf(size.width / virtualW, size.height / virtualH)
        val offsetX = (size.width - virtualW * scale) * 0.5f
        val offsetY = (size.height - virtualH * scale) * 0.5f

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawCarStage(
                style = bodyStyle,
                accentColor = accentColor,
                isRunning = true,
                speedKmh = 0f,
                throttle = 0f,
                exhaustPop = false,
                wheelAngleDeg = 18f,
                isMini = true
            )
        }
    }
}

private fun DrawScope.drawCarStage(
    style: CarBodyStyle,
    accentColor: Color,
    isRunning: Boolean,
    speedKmh: Float,
    throttle: Float,
    exhaustPop: Boolean,
    wheelAngleDeg: Float,
    isMini: Boolean
) {
    val g = geometryFor(style)

    // 1. Road ground line, ambient shadow & subtle speed motion streaks (full view only)
    if (!isMini) {
        // Road base
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF283548),
                    accentColor.copy(alpha = if (isRunning) 0.45f else 0.16f),
                    Color(0xFF283548),
                    Color.Transparent
                ),
                startX = 8f,
                endX = 312f
            ),
            start = Offset(8f, g.groundY),
            end = Offset(312f, g.groundY),
            strokeWidth = 2f
        )

        // Underbody shadow + subtle neon underglow when running
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.72f),
                    if (isRunning) accentColor.copy(alpha = 0.14f + throttle * 0.14f) else Color.Transparent,
                    Color.Transparent
                ),
                center = Offset(162f, g.groundY - 2f),
                radius = 128f
            ),
            topLeft = Offset(34f, g.groundY - 12f),
            size = Size(256f, 20f)
        )

        // Speed wind streaks when moving
        if (isRunning && speedKmh > 12f) {
            val streakAlpha = ((speedKmh - 12f) / 140f).coerceIn(0.08f, 0.45f)
            val phase = (wheelAngleDeg * 0.7f) % 60f
            for (i in 0..2) {
                val y = 32f + i * 24f
                val startX = 12f + ((i * 23f - phase + 60f) % 42f)
                drawLine(
                    color = accentColor.copy(alpha = streakAlpha),
                    start = Offset(startX, y),
                    end = Offset(startX + 18f + speedKmh * 0.08f, y),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 2. Exhaust flame / backfire burst behind tailpipe (when exhaustPop is true)
    if (!isMini && exhaustPop && isRunning && style != CarBodyStyle.EV_FASTBACK) {
        val ex = g.exhaustPos
        // Outer orange-red flame cone
        val outerFlame = Path().apply {
            moveTo(ex.x + 2f, ex.y - 3f)
            lineTo(ex.x - 28f, ex.y - 8f)
            lineTo(ex.x - 20f, ex.y - 2f)
            lineTo(ex.x - 36f, ex.y + 1f)
            lineTo(ex.x - 19f, ex.y + 5f)
            lineTo(ex.x - 26f, ex.y + 9f)
            lineTo(ex.x + 2f, ex.y + 4f)
            close()
        }
        drawPath(
            path = outerFlame,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFFFF3B1F), Color(0xFFFF9500), Color(0xFFFFE066)),
                startX = ex.x - 36f,
                endX = ex.x + 2f
            )
        )
        // Hot blue-white inner core
        val innerFlame = Path().apply {
            moveTo(ex.x + 1f, ex.y - 2f)
            lineTo(ex.x - 17f, ex.y)
            lineTo(ex.x + 1f, ex.y + 2.5f)
            close()
        }
        drawPath(
            path = innerFlame,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF38BDF8), Color(0xFFE0F7FA)),
                startX = ex.x - 17f,
                endX = ex.x + 1f
            )
        )
        // Ambient flame glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x88FF6B00), Color.Transparent),
                center = Offset(ex.x - 12f, ex.y),
                radius = 22f
            ),
            radius = 22f,
            center = Offset(ex.x - 12f, ex.y)
        )
    }

    // 3. Headlight LED beam (when running, full view)
    if (!isMini && isRunning) {
        val hl = g.headlightPos
        val beamPath = Path().apply {
            moveTo(hl.x, hl.y - 3f)
            lineTo(318f, hl.y - 16f)
            lineTo(318f, g.groundY - 1f)
            lineTo(hl.x, hl.y + 5f)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0x99E0F7FA),
                    Color(0x3338BDF8),
                    Color.Transparent
                ),
                startX = hl.x,
                endX = 318f
            )
        )
    }

    // 4. Rear wing / spoiler (behind/on top of body)
    if (g.hasWing && g.wingPoints.size >= 3) {
        val wingPath = pointsToPath(g.wingPoints)
        // Wing strut for tall JDM GT wing
        if (style == CarBodyStyle.JDM_COUPE) {
            drawLine(
                color = Color(0xFF1F2937),
                start = Offset(44f, 58f),
                end = Offset(42f, 45f),
                strokeWidth = 3.2f
            )
        }
        drawPath(path = wingPath, color = accentColor.copy(alpha = 0.92f))
        drawPath(
            path = wingPath,
            color = Color.White.copy(alpha = 0.35f),
            style = Stroke(width = 1f)
        )
    }

    // 5. Pickup cargo bed rail detail
    if (g.cargoBedCutout.size >= 3) {
        drawPath(
            path = pointsToPath(g.cargoBedCutout),
            color = Color(0xFF1E293B)
        )
    }

    // 6. Main car body silhouette with metallic motorsport gradient
    val bodyPath = pointsToPath(g.bodyPoints)
    val bodyTopColor = blendWithWhite(accentColor, 0.22f)
    val bodyMidColor = accentColor
    val bodyLowColor = blendWithBlack(accentColor, 0.45f)

    drawPath(
        path = bodyPath,
        brush = Brush.verticalGradient(
            colors = listOf(bodyTopColor, bodyMidColor, bodyLowColor),
            startY = 28f,
            endY = 95f
        )
    )

    // Lower dark carbon rocker skirt / diffuser strip
    drawLine(
        color = Color(0xFF0E1525),
        start = Offset(g.rearWheel.x + g.wheelRadius + 3f, g.groundY - 22f),
        end = Offset(g.frontWheel.x - g.wheelRadius - 3f, g.groundY - 22f),
        strokeWidth = 4.2f,
        cap = StrokeCap.Round
    )

    // Subtle body beltline / metallic crease highlight
    val beltStart = g.rearWheel.x - 32f
    val beltEnd = g.frontWheel.x + 36f
    val beltY = if (style == CarBodyStyle.PICKUP || style == CarBodyStyle.SUV) 62f else 66f
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.12f)
            ),
            startX = beltStart,
            endX = beltEnd
        ),
        start = Offset(beltStart, beltY),
        end = Offset(beltEnd, beltY + 1.5f),
        strokeWidth = if (isMini) 2.2f else 1.6f
    )

    // Side air intake scoop (Supercar)
    if (g.sideIntake.size >= 3) {
        drawPath(
            path = pointsToPath(g.sideIntake),
            color = Color(0xFF0A0F1A)
        )
    }

    // Body crisp outline
    drawPath(
        path = bodyPath,
        color = Color.White.copy(alpha = if (isMini) 0.30f else 0.24f),
        style = Stroke(width = if (isMini) 2.4f else 1.5f, join = StrokeJoin.Round)
    )

    // 7. Tinted cabin glass + reflection + B-pillar
    val glassPath = pointsToPath(g.glassPoints)
    drawPath(
        path = glassPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1F324D), Color(0xFF0B1322)),
            startY = 34f,
            endY = 58f
        )
    )
    drawPath(
        path = glassPath,
        color = Color(0xFF7DD3FC).copy(alpha = 0.28f),
        style = Stroke(width = if (isMini) 1.6f else 1.1f, join = StrokeJoin.Round)
    )
    // B-pillar
    g.pillarX?.let { px ->
        val topY = g.glassPoints.minOf { it.second }
        val bottomY = g.glassPoints.maxOf { it.second }
        drawLine(
            color = Color(0xFF0A0F1A),
            start = Offset(px, topY),
            end = Offset(px - 3f, bottomY),
            strokeWidth = if (isMini) 3.4f else 2.6f
        )
    }

    // 8. Headlight & Taillight housings + glow
    val hl = g.headlightPos
    val tl = g.taillightPos
    if (isRunning) {
        // Glowing LED headlight
        drawRoundRect(
            color = Color(0xFFE0F7FA),
            topLeft = Offset(hl.x - 10f, hl.y - 2.6f),
            size = Size(12f, 5.2f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        if (!isMini) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x99E0F7FA), Color.Transparent),
                    center = hl,
                    radius = 12f
                ),
                radius = 12f,
                center = hl
            )
        }
        // Glowing Red LED taillight
        drawRoundRect(
            color = Color(0xFFFF2E3B),
            topLeft = Offset(tl.x - 1f, tl.y - 2.6f),
            size = Size(10f, 5.4f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        if (!isMini) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xAAFF2E3B), Color.Transparent),
                    center = Offset(tl.x + 2f, tl.y),
                    radius = 13f
                ),
                radius = 13f,
                center = Offset(tl.x + 2f, tl.y)
            )
        }
    } else {
        // Off-state smoked lenses
        drawRoundRect(
            color = Color(0xFF475569),
            topLeft = Offset(hl.x - 10f, hl.y - 2.5f),
            size = Size(12f, 5f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawRoundRect(
            color = Color(0xFF6B1D26),
            topLeft = Offset(tl.x - 1f, tl.y - 2.5f),
            size = Size(10f, 5f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }

    // 9. Wheel arches (dark recessed cutouts) + Rotating 5-spoke alloy wheels
    drawWheelAssembly(
        center = g.rearWheel,
        radius = g.wheelRadius,
        angleDeg = wheelAngleDeg,
        accentColor = accentColor,
        isMini = isMini
    )
    drawWheelAssembly(
        center = g.frontWheel,
        radius = g.wheelRadius,
        angleDeg = wheelAngleDeg,
        accentColor = accentColor,
        isMini = isMini
    )
}

private fun DrawScope.drawWheelAssembly(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    accentColor: Color,
    isMini: Boolean
) {
    // Dark wheel well arch cutout
    drawCircle(
        color = Color(0xFF070B14),
        radius = radius + 3.2f,
        center = center
    )

    // Tire outer rubber
    drawCircle(
        color = Color(0xFF141B29),
        radius = radius,
        center = center
    )
    drawCircle(
        color = Color(0xFF283449),
        radius = radius - 1.2f,
        center = center,
        style = Stroke(width = if (isMini) 2.2f else 1.5f)
    )

    // Alloy rim barrel
    val rimR = radius * 0.68f
    drawCircle(
        color = Color(0xFF0D1422),
        radius = rimR,
        center = center
    )

    // Brake disc & accent caliper (visible behind spokes in full view)
    if (!isMini) {
        drawCircle(
            color = Color(0xFF475569).copy(alpha = 0.55f),
            radius = rimR * 0.68f,
            center = center
        )
        // Performance brake caliper
        drawArc(
            color = accentColor,
            startAngle = -35f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(center.x - rimR * 0.72f, center.y - rimR * 0.72f),
            size = Size(rimR * 1.44f, rimR * 1.44f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
    }

    // Rotating 5-spoke alloy spokes
    val spokeCount = 5
    val radOffset = angleDeg * (PI / 180.0)
    for (i in 0 until spokeCount) {
        val theta = radOffset + i * (2.0 * PI / spokeCount)
        val endX = center.x + (rimR * 0.94f) * cos(theta).toFloat()
        val endY = center.y + (rimR * 0.94f) * sin(theta).toFloat()
        drawLine(
            color = Color(0xFFD5E1F2),
            start = center,
            end = Offset(endX, endY),
            strokeWidth = if (isMini) 2.6f else 2.2f,
            cap = StrokeCap.Round
        )
    }

    // Outer alloy rim lip
    drawCircle(
        color = Color(0xFFCBD5E1),
        radius = rimR,
        center = center,
        style = Stroke(width = if (isMini) 2.4f else 1.8f)
    )

    // Center hub cap with accent dot
    drawCircle(
        color = Color(0xFF1E293B),
        radius = rimR * 0.28f,
        center = center
    )
    drawCircle(
        color = accentColor,
        radius = rimR * 0.14f,
        center = center
    )
}

private fun pointsToPath(points: List<Pair<Float, Float>>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].first, points[0].second)
    for (i in 1 until points.size) {
        lineTo(points[i].first, points[i].second)
    }
    close()
}

private fun blendWithWhite(color: Color, factor: Float): Color = Color(
    red = color.red + (1f - color.red) * factor,
    green = color.green + (1f - color.green) * factor,
    blue = color.blue + (1f - color.blue) * factor,
    alpha = color.alpha
)

private fun blendWithBlack(color: Color, factor: Float): Color = Color(
    red = color.red * (1f - factor),
    green = color.green * (1f - factor),
    blue = color.blue * (1f - factor),
    alpha = color.alpha
)
