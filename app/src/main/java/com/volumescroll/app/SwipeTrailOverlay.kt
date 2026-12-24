package com.volumescroll.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout

/**
 * Lightweight, non-interactive visual feedback for a converted volume-key swipe.
 * TYPE_ACCESSIBILITY_OVERLAY is available to an enabled AccessibilityService and
 * does not require the user to grant the draw-over-other-apps permission.
 */
internal object SwipeTrailOverlay {
    private var root: View? = null
    private var animator: ValueAnimator? = null

    fun show(context: Context, up: Boolean) {
        val appContext = context.applicationContext
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        hide(appContext)

        val view = TrailView(appContext, up)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            windowAnimations = 0
        }

        try {
            wm.addView(view, params)
            root = view
            val motion = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 230L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    view.progress = it.animatedValue as Float
                    view.invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (root === view) hide(appContext)
                    }
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        if (root === view) hide(appContext)
                    }
                })
            }
            animator = motion
            motion.start()
        } catch (_: Exception) {
            root = null
            animator = null
        }
    }

    fun hide(context: Context) {
        val old = root
        root = null
        val running = animator
        animator = null
        running?.removeAllUpdateListeners()
        running?.cancel()
        if (old != null) {
            try {
                val wm = context.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.removeView(old)
            } catch (_: Exception) {
                // The system may already have removed the accessibility overlay.
            }
        }
    }

    private class TrailView(context: Context, private val up: Boolean) : View(context) {
        var progress: Float = 0f
        private val density = resources.displayMetrics.density
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x668BFFDB
            strokeWidth = 13f * density
            strokeCap = Paint.Cap.ROUND
            setShadowLayer(18f * density, 0f, 0f, 0xCC8BFFDB.toInt())
        }
        private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF0FFF9.toInt()
            strokeWidth = 3.5f * density
            strokeCap = Paint.Cap.ROUND
        }

        init {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val centerX = width * 0.5f
            val centerY = height * 0.5f
            val travel = 58f * density
            val halfLength = 34f * density
            val direction = if (up) -1f else 1f
            val y = centerY + direction * (progress - 0.5f) * travel
            val alpha = (255f * (1f - progress * 0.82f)).toInt().coerceIn(0, 255)
            glow.alpha = (alpha * 0.55f).toInt()
            core.alpha = alpha
            canvas.drawLine(centerX, y - halfLength, centerX, y + halfLength, glow)
            canvas.drawLine(centerX, y - halfLength, centerX, y + halfLength, core)
        }
    }
}
