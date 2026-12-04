package com.whitelabel.core.ads.google

import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.google.android.gms.ads.nativead.NativeAdView
import com.whitelabel.core.ads.google.compose.NativeAdTouchFrame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Only the registered asset views open a native ad. Google's SDK also puts a click listener on the
 * `NativeAdView` itself, so a tap on blank space inside the card counted as a click (QA on Upkeep;
 * reproduced with Google's test native ad). [NativeAdTouchFrame] drops a gesture that starts on
 * none of the asset views. Here the SDK's listeners are stand-ins: a loaded `NativeAd` needs the
 * network. The points are the template's, in dp, on a 370×184 card.
 */
@RunWith(AndroidJUnit4::class)
class NativeAdTouchFrameTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val clicks = mutableListOf<String>()

    @Before fun setUp() {
        rule.setContent {
            AndroidView(factory = { context -> card(context) }, modifier = Modifier.size(370.dp, 184.dp))
        }
        rule.waitForIdle()
    }

    private fun card(context: android.content.Context): View {
        val density = context.resources.displayMetrics.density
        fun px(dp: Int) = (dp * density).toInt()
        fun box(name: String, x: Int, y: Int, width: Int, height: Int) = View(context).apply {
            tag = name
            layoutParams = FrameLayout.LayoutParams(px(width), px(height)).apply { leftMargin = px(x); topMargin = px(y) }
        }
        val adView = NativeAdView(context)
        // The template's own content (a ComposeView in the app): no click handling of its own.
        val content = FrameLayout(context)
        val headline = box("headline", 152, 48, 131, 18)
        val body = box("body", 152, 70, 45, 15)
        val icon = box("icon", 152, 128, 40, 40)
        val cta = box("cta", 200, 128, 88, 40)
        listOf(headline, body, icon, cta).forEach(content::addView)
        adView.addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        adView.headlineView = headline
        adView.bodyView = body
        adView.iconView = icon
        adView.callToActionView = cta
        // What the SDK does once the ad is set: a click listener on every asset view and on the ad view itself.
        listOf(headline, body, icon, cta).forEach { view -> view.setOnClickListener { clicks += view.tag as String } }
        adView.setOnClickListener { clicks += "card" }
        // A view the SDK adds with its own touches (AdChoices, top-right).
        val adChoices = box("adChoices", 346, 0, 24, 24)
        adChoices.setOnClickListener { clicks += "adChoices" }
        adView.addView(adChoices)
        return NativeAdTouchFrame(context, adView)
    }

    private fun tap(x: Int, y: Int) {
        rule.onRoot().performTouchInput { click(Offset(x.dp.toPx(), y.dp.toPx())) }
        rule.waitForIdle()
    }

    @Test fun blankSpaceInsideTheCardOpensNothing() {
        tap(250, 110) // between the text and the CTA
        tap(330, 56) // right of a short headline
        tap(340, 150) // right of the CTA
        tap(8, 176) // the padding
        tap(60, 20) // beside the chip
        assertThat(clicks).isEqualTo(emptyList<String>())
    }

    @Test fun theAssetViewsStillOpenTheAd() {
        tap(170, 56)
        tap(170, 77)
        tap(172, 148)
        tap(244, 148)
        assertThat(clicks).isEqualTo(listOf("headline", "body", "icon", "cta"))
    }

    @Test fun aViewTheSdkAddsKeepsItsTouches() {
        tap(358, 12)
        assertThat(clicks).isEqualTo(listOf("adChoices"))
    }
}
