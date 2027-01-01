package com.jodmdia.numberfillin.ads

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import com.jodmdia.numberfillin.ui.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val BANNER_HEIGHT = 60

/** Keeps the height of the banner from the first frame, so the page never jumps when the ad arrives. */
@Composable
internal fun BannerArea(unitId: String, ready: Boolean, modifier: Modifier, onImpression: () -> Unit) {
    val context = LocalContext.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.BottomCenter) {
        val width = maxWidth.value.toInt()
        // The "large" anchored size would take too much room from the number list on a phone.
        val size = remember(width) { AdSize.getInlineAdaptiveBannerAdSize(width, BANNER_HEIGHT) }
        Box(Modifier.fillMaxWidth().height(BANNER_HEIGHT.dp), contentAlignment = Alignment.Center) {
            if (ready) {
                val view = remember(size) { AdView(context) }
                AndroidView(factory = { view })
                LaunchedEffect(view) {
                    view.loadAd(
                        BannerAdRequest.Builder(unitId, size).build(),
                        object : AdLoadCallback<BannerAd> {
                            override fun onAdLoaded(ad: BannerAd) {
                                ad.adEventCallback = object : BannerAdEventCallback {
                                    override fun onAdImpression() = onImpression()
                                }
                            }

                            override fun onAdFailedToLoad(adError: LoadAdError) = Unit
                        },
                    )
                }
                DisposableEffect(view) { onDispose { view.destroy() } }
            }
        }
    }
}

/** A framed row that says "Ad" first and looks different from the puzzle rows around it. */
@Composable
internal fun NativeAdRow(unitId: String, modifier: Modifier, onImpression: () -> Unit) {
    var loaded by remember { mutableStateOf<NativeAd?>(null) }
    var gone by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(unitId) {
        NativeAdLoader.load(
            NativeAdRequest.Builder(unitId, listOf(NativeAd.NativeAdType.NATIVE)).build(),
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    nativeAd.adEventCallback = object : NativeAdEventCallback {
                        override fun onAdImpression() = onImpression()
                    }
                    scope.launch(Dispatchers.Main) { if (gone) nativeAd.destroy() else loaded = nativeAd }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) = Unit
            },
        )
    }
    DisposableEffect(Unit) {
        onDispose {
            gone = true
            loaded?.destroy()
        }
    }
    val ad = loaded ?: return
    val colors = Page.colors
    Box(modifier.fillMaxWidth().padding(vertical = 16.dp).border(1.dp, colors.accent)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { context -> NativeAdLayout(context, colors.ink.toArgb(), colors.softInk.toArgb(), colors.accent.toArgb(), colors.onAccent.toArgb()) },
            update = { it.bind(ad) },
        )
    }
}

/** Plain views, because the SDK has to know the real view of every part of the ad. */
private class NativeAdLayout(context: Context, ink: Int, soft: Int, accent: Int, onAccent: Int) : ViewGroup(context) {
    private val root = NativeAdView(context)
    private val headline = text(18f, ink, bold = true, lines = 2)
    private val body = text(15f, soft, lines = 2)
    private val advertiser = text(14f, soft, lines = 1)
    private val action = text(16f, onAccent, bold = true, lines = 1)
    private val media = MediaView(context)
    private var bound: NativeAd? = null

    init {
        val label = text(14f, onAccent, bold = true, lines = 1).apply {
            setText(R.string.ad_label)
            setBackgroundColor(accent)
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        action.setBackgroundColor(accent)
        action.gravity = Gravity.CENTER
        action.minHeight = dp(48)
        action.setPadding(dp(16), dp(8), dp(16), dp(8))
        val words = column().apply {
            addView(label, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            addView(headline, lined())
            addView(advertiser, lined())
            addView(body, lined())
        }
        val top = LinearLayout(context).apply {
            addView(media, LinearLayout.LayoutParams(dp(120), dp(120)).apply { marginEnd = dp(12) })
            addView(words, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        val page = column().apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(top, lined())
            addView(action, lined().apply { topMargin = dp(12) })
        }
        root.addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        root.headlineView = headline
        root.bodyView = body
        root.advertiserView = advertiser
        root.callToActionView = action
        addView(root)
    }

    fun bind(ad: NativeAd) {
        if (bound === ad) return
        bound = ad
        headline.show(ad.headline)
        body.show(ad.body)
        advertiser.show(ad.advertiser ?: ad.store)
        action.show(ad.callToAction)
        root.registerNativeAd(ad, media)
    }

    private fun TextView.show(value: String?) {
        text = value
        visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun lined() = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)

    private fun text(size: Float, color: Int, bold: Boolean = false, lines: Int) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        maxLines = lines
        ellipsize = TextUtils.TruncateAt.END
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        root.measure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(root.measuredWidth, root.measuredHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    }
}
