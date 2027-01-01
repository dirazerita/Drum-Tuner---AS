package com.jodmdia.drumtuner.core.ads

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import kotlinx.coroutines.launch

/** Distance between an ad and anything that can be tapped. */
private val AD_GAP = 16.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BannerSlot(unitId: String, placement: AdPlacement, allowed: Boolean, analytics: Analytics, modifier: Modifier) {
    if (WindowInsets.isImeVisible) return
    val context = LocalContext.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = AD_GAP), Alignment.Center) {
        val width = maxWidth.value.toInt()
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
        // The height is fixed before any ad loads, so nothing around it ever moves.
        Box(Modifier.fillMaxWidth().height(size.height.dp), Alignment.Center) {
            if (allowed) {
                val view = remember(size) { AdView(context) }
                DisposableEffect(view) {
                    val request = BannerAdRequest.Builder(unitId, size)
                        .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build())
                        .build()
                    view.loadAd(
                        request,
                        object : AdLoadCallback<BannerAd> {
                            override fun onAdLoaded(ad: BannerAd) {
                                ad.adEventCallback = object : BannerAdEventCallback {
                                    override fun onAdImpression() = analytics.log(AnalyticsEvent.AdImpression(placement))
                                }
                            }

                            override fun onAdFailedToLoad(adError: LoadAdError) = Unit
                        },
                    )
                    onDispose { view.destroy() }
                }
                AndroidView({ view })
            }
        }
    }
}

@Composable
internal fun NativeSlot(unitId: String, placement: AdPlacement, allowed: Boolean, analytics: Analytics, modifier: Modifier) {
    var ad by remember { mutableStateOf<NativeAd?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(allowed) {
        var disposed = false
        if (allowed && ad == null) {
            val request = NativeAdRequest.Builder(unitId, listOf(NativeAd.NativeAdType.NATIVE))
                .setVideoOptions(VideoOptions.Builder().setStartMuted(true).build())
                .build()
            NativeAdLoader.load(
                request,
                object : NativeAdLoaderCallback {
                    override fun onNativeAdLoaded(nativeAd: NativeAd) {
                        nativeAd.adEventCallback = object : NativeAdEventCallback {
                            override fun onAdImpression() = analytics.log(AnalyticsEvent.AdImpression(placement))
                        }
                        scope.launch { if (disposed) nativeAd.destroy() else ad = nativeAd }
                    }
                },
            )
        }
        onDispose {
            disposed = true
            ad?.destroy()
            ad = null
        }
    }
    val loaded = ad ?: return
    val colors = MaterialTheme.colorScheme
    val palette = NativePalette(
        background = colors.surfaceContainerLowest.toArgb(),
        outline = colors.outline.toArgb(),
        text = colors.onSurface.toArgb(),
        detail = colors.onSurfaceVariant.toArgb(),
        button = colors.secondaryContainer.toArgb(),
        buttonText = colors.onSecondaryContainer.toArgb(),
    )
    AndroidView(
        factory = { NativeCard(it) },
        modifier = modifier.fillMaxWidth().padding(vertical = AD_GAP),
        update = { it.show(loaded, palette) },
        onRelease = { it.view.destroy() },
    )
}

private data class NativePalette(
    val background: Int,
    val outline: Int,
    val text: Int,
    val detail: Int,
    val button: Int,
    val buttonText: Int,
)

/** A compact ad row with an outline and an "Ad" label, so it never passes for a lesson. */
private class NativeCard(context: Context) : LinearLayout(context) {
    val view = NativeAdView(context)
    private val density = resources.displayMetrics.density
    private val label = text(12f, bold = true).apply { setText(R.string.ad_label) }
    private val headline = text(16f, bold = true, lines = 2)
    private val body = text(14f, lines = 2)
    private val action = text(14f, bold = true).apply { gravity = Gravity.CENTER }
    private val icon = ImageView(context)
    private var shown: NativeAd? = null

    init {
        val column = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(label, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(headline)
            addView(body)
        }
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(icon, LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
            addView(column, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(action, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(12) })
        }
        action.setPadding(dp(14), dp(8), dp(14), dp(8))
        action.minHeight = dp(48)
        action.maxWidth = dp(130)
        label.setPadding(dp(6), dp(1), dp(6), dp(1))
        view.addView(row)
        addView(view, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun show(ad: NativeAd, palette: NativePalette) {
        view.background = shape(palette.background, palette.outline)
        label.background = shape(0, palette.detail, radius = 4)
        label.setTextColor(palette.detail)
        headline.setTextColor(palette.text)
        body.setTextColor(palette.detail)
        action.setTextColor(palette.buttonText)
        action.background = shape(palette.button, 0)
        if (shown === ad) return
        shown = ad
        headline.text = ad.headline
        body.setTextOrHide(ad.body)
        action.setTextOrHide(ad.callToAction)
        val drawable = ad.icon?.drawable
        icon.setImageDrawable(drawable)
        icon.visibility = if (drawable == null) View.GONE else View.VISIBLE
        view.headlineView = headline
        view.bodyView = body
        view.callToActionView = action
        view.iconView = icon
        view.registerNativeAd(ad, null)
    }

    private fun TextView.setTextOrHide(value: String?) {
        text = value
        visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun text(size: Float, bold: Boolean = false, lines: Int = 1) = TextView(context).apply {
        textSize = size
        maxLines = lines
        ellipsize = TextUtils.TruncateAt.END
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun shape(fill: Int, stroke: Int, radius: Int = 14) = GradientDrawable().apply {
        cornerRadius = radius * density
        setColor(fill)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * density).toInt()
}
