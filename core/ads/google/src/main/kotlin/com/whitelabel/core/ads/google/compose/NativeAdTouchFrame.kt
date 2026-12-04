package com.whitelabel.core.ads.google.compose

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * The template's [NativeAdView], [adView], in a frame that lets only its asset views open the ad.
 * Google's SDK puts a click listener on the `NativeAdView` itself as well as on the asset views, so
 * a tap on blank space inside the card (beside a short headline, between the text and the CTA)
 * counted as a click. `NativeAdView` is final, so the frame above it drops every gesture that starts
 * on none of the registered asset views and on no view that handles clicks itself (the SDK's
 * AdChoices, the media's controls). The dropped gesture goes to what lies under the card: the list
 * still scrolls.
 */
@SuppressLint("ViewConstructor")
internal class NativeAdTouchFrame(context: Context, val adView: NativeAdView) : FrameLayout(context) {
    private var dropping = false

    init {
        addView(adView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) dropping = !takesTouch(event.x.toInt(), event.y.toInt())
        return if (dropping) false else super.dispatchTouchEvent(event)
    }

    /** Whether ([x], [y]), in this frame, lies on a shown asset view or a shown view that handles clicks itself. */
    private fun takesTouch(x: Int, y: Int): Boolean {
        val assets = with(adView) {
            listOfNotNull(headlineView, bodyView, advertiserView, iconView, callToActionView, mediaView, imageView, priceView, storeView, starRatingView, adChoicesView)
        }
        return (assets + clickableDescendants(adView)).any { view ->
            view.isShown && isInside(view) && Rect(0, 0, view.width, view.height).also { offsetDescendantRectToMyCoords(view, it) }.contains(x, y)
        }
    }

    /** Whether [view] is still in this frame (a registered view can outlive its place in the template). */
    private fun isInside(view: View): Boolean = generateSequence(view.parent) { it.parent }.any { it === this }

    private fun clickableDescendants(group: ViewGroup): List<View> = (0 until group.childCount).flatMap { index ->
        val child = group.getChildAt(index)
        listOfNotNull(child.takeIf { it.isClickable }) + ((child as? ViewGroup)?.let(::clickableDescendants) ?: emptyList())
    }
}
