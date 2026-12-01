package com.trysomethingdifferent.app

import android.animation.ValueAnimator
import android.graphics.drawable.Animatable
import android.os.Build
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.core.animation.doOnEnd
import androidx.core.view.doOnPreDraw

private var launchedInProcess = false

internal fun ComponentActivity.animateLaunch(newActivity: Boolean, state: StateFlow<AppState>) {
    val play = newActivity && !launchedInProcess && ValueAnimator.areAnimatorsEnabled()
    launchedInProcess = true
    if (!play) return
    val content = findViewById<ViewGroup>(android.R.id.content)
    fun reveal(surface: View, mark: View?, remove: () -> Unit) {
        lifecycleScope.launch {
            // On a cold Room open, reveal the first usable page as soon as it is ready.
            // A slow or failed load can still reach the app's progress and retry UI.
            withTimeoutOrNull(2200L) { state.first { !it.loading || it.error != null } }
            content.doOnPreDraw { fadeLaunch(surface, mark, remove) }
            content.postInvalidateOnAnimation()
        }
    }
    if (Build.VERSION.SDK_INT >= 31) {
        splashScreen.setOnExitAnimationListener { splash -> reveal(splash, splash.iconView, splash::remove) }
    } else {
        val mark = ImageView(this).apply { setImageResource(R.drawable.launch_spark) }
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(getColor(R.color.launch_paper))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            val side = mark.drawable.intrinsicWidth
            addView(mark, FrameLayout.LayoutParams(side, side, Gravity.CENTER))
        }
        content.addView(overlay, ViewGroup.LayoutParams(-1, -1))
        overlay.doOnPreDraw {
            (mark.drawable as? Animatable)?.start()
            reveal(overlay, mark) { content.removeView(overlay) }
        }
    }
}

private fun fadeLaunch(surface: View, mark: View?, remove: () -> Unit) {
    val easing = PathInterpolator(0.25f, 0f, 0.28f, 1f)
    mark?.animate()?.scaleX(1.09f)?.scaleY(1.09f)?.translationY(-8f * surface.resources.displayMetrics.density)
        ?.setDuration(340)?.setInterpolator(easing)?.start()
    // The platform splash forwards setAlpha() to the icon's separate SurfaceView.
    ValueAnimator.ofFloat(1f, 0f).apply {
        duration = 340
        interpolator = easing
        addUpdateListener {
            val opacity = it.animatedValue as Float
            surface.alpha = opacity
            // Some releases multiply the icon's previous alpha when forwarding the window alpha.
            if (mark is SurfaceView) mark.alpha = opacity
        }
        doOnEnd { remove() }
        start()
    }
}
