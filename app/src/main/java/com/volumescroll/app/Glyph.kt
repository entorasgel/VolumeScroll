package com.volumescroll.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

internal class Glyph(context: Context, private val kind: String, private val color: Int) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        canvas.save()
        canvas.translate((width-size)/2, (height-size)/2)
        canvas.scale(size/24f, size/24f)
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        fun line(vararg xy: Float) {
            val path = Path()
            path.moveTo(xy[0], xy[1])
            for (i in 2 until xy.size step 2) path.lineTo(xy[i], xy[i+1])
            canvas.drawPath(path,p)
        }
        fun circle(x: Float,y: Float,r: Float) = canvas.drawCircle(x,y,r,p)
        fun rect(l: Float,t: Float,r: Float,b: Float, radius: Float) = canvas.drawRoundRect(l,t,r,b,radius,radius,p)
        when(kind) {
            "brand" -> {
                p.strokeWidth=2.5f
                line(2f,10f,2f,14f); line(7f,6f,7f,18f); line(12f,2f,12f,22f)
                line(17f,6f,17f,18f); line(22f,10f,22f,14f)
            }
            "phone" -> rect(5f,2f,19f,22f,2f)
            "headphones" -> {
                canvas.drawArc(3f,3f,21f,21f,180f,180f,false,p)
                rect(3f,12f,8f,21f,2f); rect(16f,12f,21f,21f,2f)
            }
            "selected" -> {
                p.style=Paint.Style.FILL
                canvas.drawCircle(12f,12f,11f,p)
                p.style=Paint.Style.STROKE
                p.color=0xFF10221E.toInt()
                line(6f,12f,10f,16f,18f,8f)
            }
            "check" -> line(4f,12f,10f,18f,21f,6f)
            "circle" -> circle(12f,12f,9f)
            "home" -> {
                p.style=Paint.Style.FILL
                line(2f,11f,12f,2f,22f,11f,19f,11f,19f,22f,14f,22f,14f,15f,10f,15f,10f,22f,5f,22f,5f,11f,2f,11f)
            }
            "stats" -> { rect(3f,14f,6f,22f,0.5f); rect(10f,7f,13f,22f,0.5f); rect(17f,2f,20f,22f,0.5f) }
            "info" -> { circle(12f,12f,9f); line(12f,11f,12f,17f); circle(12f,7.5f,0.6f) }
            "settings" -> {
                circle(12f,12f,7f); circle(12f,12f,2.4f)
                for(i in 0 until 8) {
                    val a=i*Math.PI/4
                    line((12+7*Math.cos(a)).toFloat(),(12+7*Math.sin(a)).toFloat(),
                        (12+10*Math.cos(a)).toFloat(),(12+10*Math.sin(a)).toFloat())
                }
            }
            "sliders" -> {
                line(2f,5f,22f,5f); line(2f,12f,22f,12f); line(2f,19f,22f,19f)
                p.style=Paint.Style.FILL; canvas.drawCircle(8f,5f,2.8f,p); canvas.drawCircle(16f,12f,2.8f,p); canvas.drawCircle(10f,19f,2.8f,p)
            }
            "clock" -> { circle(12f,12f,9f); line(12f,6f,12f,12f,17f,15f) }
            "length" -> { line(14f,3f,21f,3f,21f,10f); line(21f,3f,14f,10f); line(10f,21f,3f,21f,3f,14f); line(3f,21f,10f,14f) }
            "reverse" -> { line(3f,8f,20f,8f,16f,4f); line(21f,16f,4f,16f,8f,20f) }
            "grid" -> {
                p.style=Paint.Style.FILL
                for(x in listOf(3f,13f)) for(y in listOf(3f,13f)) rect(x,y,x+8,y+8,1.5f)
            }
            "reset" -> { canvas.drawArc(3f,3f,21f,21f,35f,285f,false,p); line(14f,3f,20f,3f,20f,9f) }
            "chevron" -> line(8f,4f,16f,12f,8f,20f)
        }
        canvas.restore()
    }
}

