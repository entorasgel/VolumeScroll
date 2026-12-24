package com.volumescroll.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.accessibilityservice.AccessibilityService
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator

/** Directional swipe feedback rendered as an accessibility overlay. */
internal object SwipeTrailOverlay {
    private const val TAG = "VolumeScrollTrail"
    private var overlayView: ArrowView? = null
    private var windowManager: WindowManager? = null
    private var animator: ValueAnimator? = null

    fun show(service: AccessibilityService, up: Boolean) {
        hide()
        val wm = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
        val view = ArrowView(service, up)
        val density = service.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            (112f * density).toInt(),
            (160f * density).toInt(),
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

    private class ArrowView(context: AccessibilityService, private val up: Boolean) : View(context) {
        var progress: Float = 0f
        private val density = resources.displayMetrics.density
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8BFFDB.toInt()
            strokeWidth = 13f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            setShadowLayer(18f * density, 0f, 0f, 0xFF8BFFDB.toInt())
        }
        private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            strokeWidth = 4f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
        }
        init {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width * 0.5f
            val cy = height * 0.5f
            val travel = 54f * density
            val direction = if (up) -1f else 1f
            val tipY = cy + direction * ((progress - 0.5f) * travel)
            val shaftLength = 54f * density
            val headLength = 20f * density
            val headHalfWidth = 17f * density
            val tailY = tipY - direction * shaftLength
            val baseY = tipY - direction * headLength
            val alpha = (255f * (1f - progress * 0.72f)).toInt().coerceIn(0, 255)
            glow.alpha = (alpha * 0.72f).toInt()
            core.alpha = alpha
            val arrow = Path().apply {
                moveTo(cx, tailY)
                lineTo(cx, tipY)
                moveTo(cx - headHalfWidth, baseY)
                lineTo(cx, tipY)
                lineTo(cx + headHalfWidth, baseY)
            }
            canvas.drawPath(arrow, glow)
            canvas.drawPath(arrow, core)
        }
    }
}
