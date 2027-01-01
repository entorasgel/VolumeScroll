package com.volumescroll.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

internal class PillSwitch(context: Context, checked: Boolean, private val active: Int, private val inactive: Int) : View(context) {
    var checked: Boolean = checked
        set(value) { field = value; invalidate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val radius = height / 2f
        paint.color = if (checked) active else inactive
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
        paint.color = 0xFFF9FAFA.toInt()
        canvas.drawCircle(if (checked) width-radius else radius, radius, radius*0.79f, paint)
    }
}

