package com.volumescroll.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.accessibilityservice.AccessibilityService
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator

/**
 * Short visual feedback rendered as an accessibility overlay.
 * Use the AccessibilityService context (not applicationContext) for window creation.
 */
internal object SwipeTrailOverlay {
    private const val TAG = "VolumeScrollTrail"
    private var overlayView: TrailView? = null
    private var windowManager: WindowManager? = null
    private var animator: ValueAnimator? = null

    fun show(service: AccessibilityService, up: Boolean) {
        hide()

        val wm = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
        val view = TrailView(service, up)
        val density = service.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            (112f * density).toInt(),
            (144f * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            windowAnimations = 0
            alpha = 1f
        }

        try {
            wm.addView(view, params)
            windowManager = wm
            overlayView = view

            val motion = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 420L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    view.progress = it.animatedValue as Float
                    view.invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (overlayView === view) hide()
                    }
                    override fun onAnimationCancel(animation: Animator) {
                        if (overlayView === view) hide()
                    }
                })
            }
            animator = motion
            motion.start()
        } catch (e: Exception) {
            Log.e(TAG, "Could not show accessibility overlay", e)
            overlayView = null
            windowManager = null
            animator = null
        }
    }

    fun hide() {
        val oldView = overlayView
        val oldManager = windowManager
        val oldAnimator = animator
        overlayView = null
        windowManager = null
        animator = null

        oldAnimator?.removeAllUpdateListeners()
        oldAnimator?.cancel()
        if (oldView != null && oldManager != null) {
            try {
                oldManager.removeView(oldView)
            } catch (e: Exception) {
                Log.w(TAG, "Overlay was already removed", e)
            }
        }
    }

    private class TrailView(context: AccessibilityService, private val up: Boolean) : View(context) {
        var progress: Float = 0f
        private val density = resources.displayMetrics.density
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8BFFDB.toInt()
            strokeWidth = 15f * density
            strokeCap = Paint.Cap.ROUND
            setShadowLayer(18f * density, 0f, 0f, 0xFF8BFFDB.toInt())
        }
        private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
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
            val travel = 42f * density
            val halfLength = 30f * density
            val direction = if (up) -1f else 1f
            val y = centerY + direction * (progress - 0.5f) * travel
            val alpha = (255f * (1f - progress)).toInt().coerceIn(0, 255)
            glow.alpha = (alpha * 0.72f).toInt()
            core.alpha = alpha
            canvas.drawLine(centerX, y - halfLength, centerX, y + halfLength, glow)
            canvas.drawLine(centerX, y - halfLength, centerX, y + halfLength, core)
        }
    }
}
