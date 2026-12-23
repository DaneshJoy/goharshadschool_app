package ir.goharshadedu.school.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import ir.goharshadedu.school.R

class SplashScreenController(root: View) {

    private val overlay: View = root.findViewById(R.id.splashOverlay)
    private val logoCard: View = root.findViewById(R.id.splashLogoCard)
    private val title: TextView = root.findViewById(R.id.splashTitle)
    private val divider: View = root.findViewById(R.id.splashDivider)
    private val loading: View = root.findViewById(R.id.splashLoading)
    private val loadingText: TextView = root.findViewById(R.id.splashLoadingText)

    private val animatedViews = listOf(logoCard, title, divider, loading, loadingText)
    private val handler = Handler(Looper.getMainLooper())

    private var loadingPulse: ObjectAnimator? = null
    private var pendingHide: Runnable? = null
    private var shownAt = 0L
    private var dismissed = false
    private var released = false

    val isDismissed: Boolean
        get() = dismissed

    init {
        title.typeface = AppFonts.extrabold(title.context)
        loadingText.typeface = AppFonts.regular(loadingText.context)
    }

    fun show() {
        if (released) return
        dismissed = false
        shownAt = SystemClock.uptimeMillis()
        cancelAnimations()
        overlay.alpha = 1f
        overlay.visibility = View.VISIBLE
        overlay.isClickable = true

        logoCard.alpha = 0f
        logoCard.scaleX = 0.84f
        logoCard.scaleY = 0.84f
        logoCard.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(560L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        listOf(
            title to 180L,
            divider to 230L,
        ).forEach { (view, delay) ->
            view.alpha = 0f
            view.translationY = 14f
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(420L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        loading.alpha = 0f
        loading.animate()
            .alpha(1f)
            .setStartDelay(360L)
            .setDuration(400L)
            .start()

        loadingText.alpha = 1f
        loadingPulse = ObjectAnimator.ofFloat(loadingText, View.ALPHA, 0.45f, 1f).apply {
            duration = 700L
            startDelay = 360L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    fun hide(immediate: Boolean = false) {
        if (dismissed) return
        dismissed = true
        pendingHide?.let { handler.removeCallbacks(it) }
        pendingHide = null

        val remaining = if (immediate) {
            0L
        } else {
            (MIN_VISIBLE_DURATION_MS - (SystemClock.uptimeMillis() - shownAt))
                .coerceAtLeast(0L)
        }

        if (remaining == 0L) {
            fadeOut(if (immediate) 0L else FADE_OUT_DURATION_MS)
        } else {
            val runnable = Runnable { fadeOut(FADE_OUT_DURATION_MS) }
            pendingHide = runnable
            handler.postDelayed(runnable, remaining)
        }
    }

    fun release() {
        released = true
        pendingHide?.let { handler.removeCallbacks(it) }
        pendingHide = null
        cancelAnimations()
        overlay.animate().cancel()
    }

    private fun fadeOut(duration: Long) {
        if (released) return
        cancelAnimations()
        overlay.animate().cancel()
        overlay.isClickable = false
        if (duration <= 0L) {
            overlay.visibility = View.GONE
            overlay.alpha = 1f
            return
        }
        overlay.animate()
            .alpha(0f)
            .setDuration(duration)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                overlay.visibility = View.GONE
                overlay.alpha = 1f
            }
            .start()
    }

    private fun cancelAnimations() {
        animatedViews.forEach { it.animate().cancel() }
        loadingPulse?.cancel()
        loadingPulse = null
    }

    private companion object {
        const val MIN_VISIBLE_DURATION_MS = 650L
        const val FADE_OUT_DURATION_MS = 320L
    }
}
