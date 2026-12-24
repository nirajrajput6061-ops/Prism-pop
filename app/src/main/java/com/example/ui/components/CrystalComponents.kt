package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CrystalColor
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.LogoI
import com.example.ui.theme.LogoM
import com.example.ui.theme.LogoP
import com.example.ui.theme.LogoR
import com.example.ui.theme.LogoS
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PrismBadgeRed
import com.example.ui.theme.PrismCyanPop
import com.example.ui.theme.PrismCyanPopShadow
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismGoldLight

private data class FloatingSpec(
    val xFraction: Float,
    val sizeFraction: Float,
    val speed: Float,
    val startOffset: Float,
    val spinDir: Float,
    val alpha: Float,
)

@Composable
fun FloatingBackgroundBlocks(modifier: Modifier = Modifier) {
    val specs = remember {
        listOf(
            FloatingSpec(0.08f, 0.11f, 0.055f, 0.10f, 1f, 0.06f),
            FloatingSpec(0.22f, 0.07f, 0.078f, 0.55f, -1f, 0.05f),
            FloatingSpec(0.38f, 0.14f, 0.042f, 0.30f, 1f, 0.045f),
            FloatingSpec(0.56f, 0.08f, 0.068f, 0.78f, -1f, 0.055f),
            FloatingSpec(0.74f, 0.12f, 0.050f, 0.22f, 1f, 0.055f),
            FloatingSpec(0.88f, 0.09f, 0.064f, 0.64f, -1f, 0.05f),
            FloatingSpec(0.16f, 0.06f, 0.086f, 0.88f, 1f, 0.04f),
            FloatingSpec(0.65f, 0.10f, 0.048f, 0.44f, -1f, 0.05f),
        )
    }
    val transition = rememberInfiniteTransition(label = "bg_floats")
    val progressState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bg_float_progress",
    )

    val starPath = remember { Path() }
    val stars = remember {
        listOf(
            Triple(0.14f, 0.18f, 0.0f),
            Triple(0.84f, 0.16f, 0.22f),
            Triple(0.28f, 0.44f, 0.48f),
            Triple(0.76f, 0.46f, 0.65f),
            Triple(0.12f, 0.72f, 0.80f),
            Triple(0.88f, 0.74f, 0.34f),
        )
    }

    // Reading progress inside draw lambda avoids recomposing the entire screen every frame
    Canvas(modifier = modifier.fillMaxSize()) {
        val progress = progressState.value
        val w = size.width
        val h = size.height
        for (i in specs.indices) {
            val spec = specs[i]
            val phase = (progress * (spec.speed / 0.055f) + spec.startOffset) % 1f
            val y = h * 1.12f - phase * (h * 1.28f)
            val x = w * spec.xFraction
            val boxSize = w * spec.sizeFraction
            val alphaWave = when {
                phase < 0.12f -> phase / 0.12f
                phase > 0.88f -> (1f - phase) / 0.12f
                else -> 1f
            }
            val angle = phase * 95f * spec.spinDir
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = Color.White.copy(alpha = spec.alpha * alphaWave),
                    topLeft = Offset(x - boxSize / 2f, y - boxSize / 2f),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(boxSize * 0.22f, boxSize * 0.22f),
                )
            }
        }
        // Subtle twinkling 4-point diamond stars for extra depth
        for (i in stars.indices) {
            val (fx, fy, offset) = stars[i]
            val twinkle = ((kotlin.math.sin((progress * 6f + offset) * 6.28318f) + 1f) * 0.5f)
            val alpha = 0.08f + twinkle * 0.34f
            val r = (w * 0.014f) * (0.75f + twinkle * 0.55f)
            val cx = w * fx
            val cy = h * fy
            starPath.reset()
            starPath.moveTo(cx, cy - r)
            starPath.lineTo(cx + r * 0.28f, cy - r * 0.28f)
            starPath.lineTo(cx + r, cy)
            starPath.lineTo(cx + r * 0.28f, cy + r * 0.28f)
            starPath.lineTo(cx, cy + r)
            starPath.lineTo(cx - r * 0.28f, cy + r * 0.28f)
            starPath.lineTo(cx - r, cy)
            starPath.lineTo(cx - r * 0.28f, cy - r * 0.28f)
            starPath.close()
            drawPath(starPath, Color.White.copy(alpha = alpha))
        }
    }
}

/**
 * Zero-allocation glossy 3D faceted crystal cube renderer.
 * Avoids per-block Brush/Path allocations inside 60–120Hz Canvas draw loops while preserving
 * rich 3D bevel, inner facet, specular gloss band, rim outline, and corner sparkle.
 */
fun DrawScope.drawCrystalBlock(
    color: CrystalColor,
    topLeft: Offset,
    blockSize: Float,
    alpha: Float = 1f,
    dimmed: Boolean = false,
    reusableFacetPath: Path? = null,
    haloAlpha: Float = 0f,
) {
    val gap = (blockSize * 0.055f).coerceAtLeast(1.2f)
    val x = topLeft.x + gap
    val y = topLeft.y + gap
    val s = (blockSize - gap * 2f).coerceAtLeast(4f)
    val r = s * 0.20f
    val corner = CornerRadius(r, r)
    val effAlpha = if (dimmed) alpha * 0.36f else alpha

    // Optional soft outer chromatic halo (used on dragged pieces & highlights)
    if (haloAlpha > 0.01f) {
        drawRoundRect(
            color = color.glow.copy(alpha = haloAlpha * effAlpha),
            topLeft = Offset(x - s * 0.07f, y - s * 0.05f),
            size = Size(s * 1.14f, s * 1.14f),
            cornerRadius = CornerRadius(r * 1.3f, r * 1.3f),
        )
    }

    // Ground contact shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.30f * effAlpha),
        topLeft = Offset(x, y + s * 0.085f),
        size = Size(s, s),
        cornerRadius = corner,
    )

    // Outer dark bevel base (forms bottom 3D lip)
    drawRoundRect(
        color = color.dark.copy(alpha = effAlpha),
        topLeft = Offset(x, y),
        size = Size(s, s),
        cornerRadius = corner,
    )

    val lip = s * 0.09f
    val bodyH = s - lip

    // Main saturated body
    drawRoundRect(
        color = color.base.copy(alpha = effAlpha),
        topLeft = Offset(x + s * 0.02f, y + s * 0.015f),
        size = Size(s * 0.96f, bodyH),
        cornerRadius = CornerRadius(r * 0.92f, r * 0.92f),
    )

    // Upper luminous crown band
    drawRoundRect(
        color = color.light.copy(alpha = 0.66f * effAlpha),
        topLeft = Offset(x + s * 0.03f, y + s * 0.02f),
        size = Size(s * 0.94f, bodyH * 0.44f),
        cornerRadius = CornerRadius(r * 0.86f, r * 0.86f),
    )

    // Inner raised crystal facet
    val pad = s * 0.16f
    drawRoundRect(
        color = color.base.copy(alpha = 0.82f * effAlpha),
        topLeft = Offset(x + pad, y + pad * 0.92f),
        size = Size(s - pad * 2f, s - pad * 2f - lip * 0.35f),
        cornerRadius = CornerRadius(r * 0.56f, r * 0.56f),
    )

    // Lower inner shade for jewel depth
    drawRoundRect(
        color = color.dark.copy(alpha = 0.28f * effAlpha),
        topLeft = Offset(x + pad, y + s * 0.53f),
        size = Size(s - pad * 2f, s * 0.28f),
        cornerRadius = CornerRadius(r * 0.42f, r * 0.42f),
    )

    // Left diagonal bevel facet
    val facet = reusableFacetPath ?: Path()
    facet.reset()
    facet.moveTo(x + r * 0.5f, y + r * 0.4f)
    facet.lineTo(x + pad, y + pad * 0.92f)
    facet.lineTo(x + pad, y + s - pad - lip * 0.4f)
    facet.lineTo(x + s * 0.04f, y + s - lip * 1.1f)
    facet.close()
    drawPath(facet, Color.White.copy(alpha = 0.20f * effAlpha))

    // Right subtle dark cut facet for crisp diamond symmetry
    facet.reset()
    facet.moveTo(x + s - r * 0.5f, y + r * 0.4f)
    facet.lineTo(x + s - pad, y + pad * 0.92f)
    facet.lineTo(x + s - pad, y + s - pad - lip * 0.4f)
    facet.lineTo(x + s - s * 0.04f, y + s - lip * 1.1f)
    facet.close()
    drawPath(facet, color.dark.copy(alpha = 0.16f * effAlpha))

    // Top glossy specular highlight band
    drawRoundRect(
        color = Color.White.copy(alpha = 0.48f * effAlpha),
        topLeft = Offset(x + s * 0.12f, y + s * 0.055f),
        size = Size(s * 0.76f, s * 0.19f),
        cornerRadius = CornerRadius(r * 0.68f, r * 0.68f),
    )

    // Subtle bottom inner rim bounce light
    drawRoundRect(
        color = color.light.copy(alpha = 0.28f * effAlpha),
        topLeft = Offset(x + s * 0.18f, y + bodyH - s * 0.10f),
        size = Size(s * 0.64f, s * 0.055f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f),
    )

    // Crisp rim outline
    drawRoundRect(
        color = Color.White.copy(alpha = 0.34f * effAlpha),
        topLeft = Offset(x + 0.5f, y + 0.5f),
        size = Size(s - 1f, s - 1f),
        cornerRadius = corner,
        style = Stroke(width = 1.3f),
    )

    // Crisp upper-left diamond sparkle glint
    val sx = x + s * 0.21f
    val sy = y + s * 0.18f
    val sr = (s * 0.068f).coerceAtLeast(1.8f)
    facet.reset()
    facet.moveTo(sx, sy - sr)
    facet.lineTo(sx + sr * 0.32f, sy - sr * 0.32f)
    facet.lineTo(sx + sr, sy)
    facet.lineTo(sx + sr * 0.32f, sy + sr * 0.32f)
    facet.lineTo(sx, sy + sr)
    facet.lineTo(sx - sr * 0.32f, sy + sr * 0.32f)
    facet.lineTo(sx - sr, sy)
    facet.lineTo(sx - sr * 0.32f, sy - sr * 0.32f)
    facet.close()
    drawPath(facet, Color.White.copy(alpha = 0.86f * effAlpha))
}

@Composable
fun CrownIcon(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.12f, h * 0.78f)
                lineTo(w * 0.08f, h * 0.30f)
                lineTo(w * 0.33f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.18f)
                lineTo(w * 0.67f, h * 0.52f)
                lineTo(w * 0.92f, h * 0.30f)
                lineTo(w * 0.88f, h * 0.78f)
                close()
            }
            val brush = Brush.verticalGradient(listOf(PrismGoldLight, PrismGold, Color(0xFFE09100)))
            val stroke = Stroke(width = w * 0.045f, join = StrokeJoin.Round)
            onDrawBehind {
                drawPath(path = path, brush = brush)
                drawPath(path = path, color = Color(0xFFFFF3BF), style = stroke)
                drawRoundRect(
                    color = Color(0xFFD98200),
                    topLeft = Offset(w * 0.12f, h * 0.76f),
                    size = Size(w * 0.76f, h * 0.12f),
                    cornerRadius = CornerRadius(h * 0.05f, h * 0.05f),
                )
            }
        },
    )
}

@Composable
fun PrismPopLogo(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    val density = LocalDensity.current
    val transition = rememberInfiniteTransition(label = "logo_gem")
    val bobYState = transition.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gem_bob_y",
    )
    val bobRotState = transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gem_bob_rot",
    )

    Column(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Bobbing golden diamond gem crest — pure GPU transform, cached Paths
        Spacer(
            modifier = Modifier
                .size(width = 58.dp, height = 42.dp)
                .graphicsLayer {
                    translationY = with(density) { (bobYState.value + 8f).dp.toPx() }
                    rotationZ = bobRotState.value
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val gemPath = Path().apply {
                        moveTo(w * 0.18f, h * 0.34f)
                        lineTo(w * 0.34f, h * 0.08f)
                        lineTo(w * 0.66f, h * 0.08f)
                        lineTo(w * 0.82f, h * 0.34f)
                        lineTo(w * 0.50f, h * 0.94f)
                        close()
                    }
                    val lower = Path().apply {
                        moveTo(w * 0.18f, h * 0.34f)
                        lineTo(w * 0.82f, h * 0.34f)
                        lineTo(w * 0.50f, h * 0.94f)
                        close()
                    }
                    val topFacet = Path().apply {
                        moveTo(w * 0.34f, h * 0.08f)
                        lineTo(w * 0.50f, h * 0.34f)
                        lineTo(w * 0.66f, h * 0.08f)
                        close()
                    }
                    val stroke = Stroke(width = 3.2f, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawPath(path = gemPath, color = Color(0xFFFFD43B))
                        drawPath(path = lower, color = Color(0xB3F59F00))
                        drawPath(path = topFacet, color = Color(0xB8FFF9DB))
                        drawPath(path = gemPath, color = Color(0xFFFFF3BF), style = stroke)
                        drawCircle(
                            color = Color.White,
                            radius = w * 0.048f,
                            center = Offset(w * 0.48f, h * 0.34f),
                        )
                    }
                },
        )

        // Playful tilted colorful PRISM letters
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LogoLetter("P", LogoP, -6f, 0f)
            LogoLetter("R", LogoR, 3f, 3f)
            LogoLetter("I", LogoI, -2f, -2f)
            LogoLetter("S", LogoS, 5f, 2f)
            LogoLetter("M", LogoM, -4f, 0f)
        }

        // Bold italic POP!
        Text(
            text = "POP!",
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 42.sp,
                letterSpacing = 5.sp,
                color = PrismCyanPop,
                shadow = Shadow(
                    color = PrismCyanPopShadow,
                    offset = Offset(0f, 8f),
                    blurRadius = 2f,
                ),
            ),
            modifier = Modifier.offset(y = (-8).dp),
        )

        Text(
            text = "CRYSTAL PUZZLE",
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                letterSpacing = 4.sp,
                color = Color.White.copy(alpha = 0.76f),
            ),
            modifier = Modifier.offset(y = (-6).dp),
        )
    }
}

@Composable
private fun LogoLetter(
    char: String,
    color: Color,
    rotation: Float,
    yOffsetDp: Float,
) {
    Box(
        modifier = Modifier
            .offset(y = yOffsetDp.dp)
            .graphicsLayer { rotationZ = rotation },
    ) {
        Text(
            text = char,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 58.sp,
                color = Color(0xFF0A245C),
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.42f),
                    offset = Offset(0f, 10f),
                    blurRadius = 8f,
                ),
            ),
            modifier = Modifier.offset(y = 4.dp),
        )
        Text(
            text = char,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 58.sp,
                color = color,
                shadow = Shadow(
                    color = Color.White.copy(alpha = 0.35f),
                    offset = Offset(0f, -2f),
                    blurRadius = 2f,
                ),
            ),
        )
    }
}

@Composable
fun GlossyModeButton(
    text: String,
    topColor: Color,
    bottomColor: Color,
    lipColor: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    height: Dp = 64.dp,
    testTag: String? = null,
) {
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffsetState = animateDpAsState(
        targetValue = if (pressed) 4.dp else 0.dp,
        animationSpec = spring(stiffness = 700f),
        label = "btn_press",
    )
    val pressScaleState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 700f),
        label = "btn_scale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 6.dp)
            .graphicsLayer {
                scaleX = pressScaleState.value
                scaleY = pressScaleState.value
            },
    ) {
        // Extruded bottom 3D shadow lip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .align(Alignment.BottomCenter)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(18.dp), ambientColor = Color.Black)
                .clip(RoundedCornerShape(18.dp))
                .background(lipColor),
        )

        // Interactive glossy face using GPU translationY (no relayout on press)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    translationY = with(density) { pressOffsetState.value.toPx() }
                }
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.38f),
                    shape = RoundedCornerShape(18.dp),
                )
                .let { if (testTag != null) it.testTag(testTag) else it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = Color.White.copy(alpha = 0.35f)),
                    role = Role.Button,
                    onClick = onClick,
                )
                .drawBehind {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(6.dp.toPx(), 4.dp.toPx()),
                        size = Size(size.width - 12.dp.toPx(), size.height * 0.42f),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                icon()
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        letterSpacing = 0.4.sp,
                        color = Color.White,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.28f),
                            offset = Offset(0f, 3f),
                            blurRadius = 3f,
                        ),
                    ),
                )
            }
        }

        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .shadow(6.dp, RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .background(PrismBadgeRed)
                    .border(2.dp, Color.White, RoundedCornerShape(99.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    text = badge,
                    style = TextStyle(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp,
                        color = Color.White,
                    ),
                )
            }
        }
    }
}

@Composable
fun GlossyModalButton(
    text: String,
    topColor: Color,
    bottomColor: Color,
    lipColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isGhost: Boolean = false,
    testTag: String? = null,
) {
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffsetState = animateDpAsState(
        targetValue = if (pressed) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 700f),
        label = "modal_btn_press",
    )
    val pressScaleState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 700f),
        label = "modal_btn_scale",
    )

    if (isGhost) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer {
                    scaleX = pressScaleState.value
                    scaleY = pressScaleState.value
                }
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .let { if (testTag != null) it.testTag(testTag) else it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = Color.White.copy(alpha = 0.3f)),
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = Color.White,
                ),
            )
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = pressScaleState.value
                scaleY = pressScaleState.value
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(14.dp))
                .background(lipColor),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer {
                    translationY = with(density) { pressOffsetState.value.toPx() }
                }
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                .let { if (testTag != null) it.testTag(testTag) else it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = Color.White.copy(alpha = 0.35f)),
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color.White,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.25f),
                        offset = Offset(0f, 2f),
                        blurRadius = 2f,
                    ),
                ),
            )
        }
    }
}
