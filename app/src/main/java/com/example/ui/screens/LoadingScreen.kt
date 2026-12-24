package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.CrystalColor
import com.example.ui.components.FloatingBackgroundBlocks
import com.example.ui.components.PrismPopLogo
import com.example.ui.components.drawCrystalBlock
import com.example.ui.theme.BgRoyalBottom
import com.example.ui.theme.BgRoyalTop
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PrismCyanPop
import com.example.ui.theme.PrismGold

@Composable
fun LoadingScreen(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val blockColors = remember {
        listOf(
            CrystalColor.AMBER,
            CrystalColor.EMERALD,
            CrystalColor.RUBY,
            CrystalColor.AMETHYST,
            CrystalColor.CYAN,
        )
    }
    val facetPath = remember { Path() }
    val transition = rememberInfiniteTransition(label = "loading_bounce")
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "loading_progress_smooth",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgRoyalTop, BgRoyalBottom))),
    ) {
        FloatingBackgroundBlocks()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PrismPopLogo()

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                blockColors.forEachIndexed { idx, crystalColor ->
                    val bounceState = transition.animateFloat(
                        initialValue = 0f,
                        targetValue = -14f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = 520,
                                delayMillis = idx * 90,
                                easing = FastOutSlowInEasing,
                            ),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "lb_$idx",
                    )
                    val scaleState = transition.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.09f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = 520,
                                delayMillis = idx * 90,
                                easing = FastOutSlowInEasing,
                            ),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "lbs_$idx",
                    )
                    Canvas(
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                translationY = with(density) { bounceState.value.dp.toPx() }
                                scaleX = scaleState.value
                                scaleY = scaleState.value
                            },
                    ) {
                        drawCrystalBlock(
                            color = crystalColor,
                            topLeft = Offset.Zero,
                            blockSize = size.minDimension,
                            reusableFacetPath = facetPath,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Glowing progress track — scales fill bar on GPU without relayout
            Box(
                modifier = Modifier
                    .width(260.dp)
                    .height(18.dp)
                    .shadow(8.dp, RoundedCornerShape(99.dp))
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xA609193E))
                    .border(2.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(99.dp))
                    .padding(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = smoothProgress
                        }
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(PrismGold, CrystalColor.EMERALD.base, PrismCyanPop),
                            ),
                        ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val percent = (progress * 100f).toInt().coerceIn(0, 100)
            Text(
                text = "${stringResource(R.string.loading_blocks)} $percent%",
                style = TextStyle(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White.copy(alpha = 0.82f),
                ),
            )
        }
    }
}
