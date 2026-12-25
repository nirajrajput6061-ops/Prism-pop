package com.example.ui.components

import android.util.Log
import android.view.ViewGroup
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BgRoyalBottom
import com.example.ui.theme.NunitoFontFamily
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.delay

private const val TAG = "PrismPopAds"

private enum class BannerLoadState {
    LOADING,
    LOADED,
    FAILED,
}

/**
 * Single shared responsive anchored adaptive Google AdMob Banner docked cleanly at the bottom
 * of Home, Blitz, Classic, and Surge screens. Hoisting it above screen transitions preserves
 * the same AdView instance across mode switches (zero duplicate ad requests, zero flicker,
 * smooth gameplay) and guarantees strict non-overlap with boards, buttons, HUD, and trays.
 */
@Composable
fun AppBannerAd(
    adUnitId: String,
    isSdkReady: Boolean,
    modifier: Modifier = Modifier,
    backgroundColor: Color = BgRoyalBottom,
) {
    val isInspectionMode = LocalInspectionMode.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor.copy(alpha = 0.94f))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .animateContentSize(animationSpec = tween(durationMillis = 220))
            .testTag("app_banner_ad_container"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.Center,
        ) {
            if (isInspectionMode) {
                BannerDockFrame(minHeightDp = 50) {
                    Text(
                        text = "AdMob Banner",
                        style = TextStyle(
                            fontFamily = NunitoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f),
                        ),
                    )
                }
                return@BoxWithConstraints
            }

            if (!isSdkReady || adUnitId.isBlank() || maxWidth.value <= 0f) {
                return@BoxWithConstraints
            }

            val availableWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current

            val adSize = remember(context, availableWidthDp) {
                runCatching {
                    AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, availableWidthDp)
                }.onFailure { error ->
                    Log.w(TAG, "Adaptive banner size failed for ${availableWidthDp}dp, falling back to BANNER", error)
                }.getOrElse {
                    AdSize.BANNER
                }
            }

            var loadState by remember(adUnitId, adSize) { mutableStateOf(BannerLoadState.LOADING) }
            var transientRetries by remember(adUnitId, adSize) { mutableIntStateOf(0) }
            var pendingRetry by remember(adUnitId, adSize) { mutableStateOf(false) }
            var hasRequestedInitial by remember(adUnitId, adSize) { mutableStateOf(false) }

            val adView = remember(context, adUnitId, adSize) {
                runCatching {
                    AdView(context).apply {
                        this.adUnitId = adUnitId
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                        setAdSize(adSize)
                        adListener = object : AdListener() {
                            override fun onAdLoaded() {
                                Log.d(
                                    TAG,
                                    "Banner loaded (unitId=$adUnitId, size=${adSize.width}x${adSize.height}dp, " +
                                        "adapter=${responseInfo?.mediationAdapterClassName})",
                                )
                                loadState = BannerLoadState.LOADED
                                pendingRetry = false
                                transientRetries = 0
                            }

                            override fun onAdFailedToLoad(adError: LoadAdError) {
                                Log.w(
                                    TAG,
                                    "Banner failed to load (unitId=$adUnitId, code=${adError.code}, " +
                                        "domain=${adError.domain}, message=${adError.message}, " +
                                        "responseInfo=${adError.responseInfo})",
                                )
                                loadState = BannerLoadState.FAILED
                                val isTransient = adError.code == AdRequest.ERROR_CODE_NETWORK_ERROR ||
                                    adError.code == AdRequest.ERROR_CODE_INTERNAL_ERROR
                                if (isTransient && transientRetries < 2) {
                                    pendingRetry = true
                                }
                            }

                            override fun onAdImpression() {
                                Log.d(TAG, "Banner impression recorded (unitId=$adUnitId)")
                            }
                        }
                    }
                }.onFailure { error ->
                    Log.e(TAG, "Failed to create AdView for unitId=$adUnitId", error)
                }.getOrNull()
            }

            if (adView == null) {
                return@BoxWithConstraints
            }

            // Issue the ad request cleanly on the main thread after composition attaches the view
            LaunchedEffect(adView) {
                if (!hasRequestedInitial) {
                    hasRequestedInitial = true
                    Log.d(
                        TAG,
                        "Requesting banner ad (unitId=$adUnitId, size=${adSize.width}x${adSize.height}dp, " +
                            "availableWidth=${availableWidthDp}dp)",
                    )
                    runCatching {
                        adView.loadAd(AdRequest.Builder().build())
                    }.onFailure { error ->
                        Log.e(TAG, "adView.loadAd threw exception", error)
                        loadState = BannerLoadState.FAILED
                    }
                }
            }

            // Gentle bounded retry only for transient network/internal errors
            LaunchedEffect(adView, pendingRetry, transientRetries) {
                if (pendingRetry && transientRetries < 2) {
                    delay(30_000L)
                    transientRetries += 1
                    pendingRetry = false
                    loadState = BannerLoadState.LOADING
                    Log.d(TAG, "Retrying banner ad after transient error (attempt=$transientRetries)")
                    runCatching { adView.loadAd(AdRequest.Builder().build()) }
                        .onFailure { error ->
                            Log.e(TAG, "Retry loadAd failed", error)
                            loadState = BannerLoadState.FAILED
                        }
                }
            }

            DisposableEffect(lifecycleOwner, adView) {
                var isDestroyed = false
                fun destroyOnce() {
                    if (!isDestroyed) {
                        isDestroyed = true
                        runCatching { adView.destroy() }
                    }
                }

                val observer = LifecycleEventObserver { _, event ->
                    if (isDestroyed) return@LifecycleEventObserver
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                        Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                        Lifecycle.Event.ON_DESTROY -> destroyOnce()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)

                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    destroyOnce()
                }
            }

            if (loadState != BannerLoadState.FAILED) {
                val reservedHeightDp = adSize.height.coerceAtLeast(50)
                BannerDockFrame(minHeightDp = reservedHeightDp) {
                    key(adView) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = reservedHeightDp.dp)
                                .testTag("app_banner_ad_view"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerDockFrame(
    minHeightDp: Int,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = Color.White.copy(alpha = 0.16f),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp)
                .heightIn(min = minHeightDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
