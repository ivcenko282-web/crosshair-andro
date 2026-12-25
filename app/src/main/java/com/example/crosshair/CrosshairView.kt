package com.example.crosshair

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/** Рисует прицел. Обычно прозрачен и не реагирует на касания; в режиме перемещения двигается пальцем. */
class CrosshairView(context: Context) : View(context) {

    companion object {
        val COLORS = intArrayOf(
            0xFF33FF55.toInt(), // зелёный
            0xFFFF2A2A.toInt(), // красный
            0xFFFFFFFF.toInt(), // белый
            0xFFFFE600.toInt(), // жёлтый
            0xFF00D5FF.toInt(), // голубой
            0xFFFF4FD8.toInt()  // розовый
        )
        private const val OUTLINE = 0xFF101010.toInt()
    }

    private val dp = context.resources.displayMetrics.density
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 16 * dp
        isFakeBoldText = true
    }

    var size = 12          // длина луча, dp
    var thickness = 2      // толщина, dp
    var gap = 5            // отступ от центра, dp
    var color = COLORS[0]
    var dot = true
    var outline = true
    var visible = true

    var moveMode = false
        set(value) {
            field = value
            invalidate()
        }

    private var cx = -1f
    private var cy = -1f

    fun load(p: SharedPreferences) {
        size = p.getInt("size", 12)
        thickness = p.getInt("thickness", 2)
        gap = p.getInt("gap", 5)
        color = COLORS[p.getInt("color", 0).coerceIn(0, COLORS.size - 1)]
        dot = p.getBoolean("dot", true)
        outline = p.getBoolean("outline", true)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (moveMode) {
            canvas.drawColor(0x66000000)
            canvas.drawText("Тягни прицел пальцем. «Готово» - в сповіщенні", 16 * dp, 60 * dp, hintPaint)
        }
        if (!visible) return

        if (cx < 0f) {
            cx = width / 2f
            cy = height / 2f
        }

        val s = size * dp
        val t = thickness * dp
        val g = gap * dp
        val r = t / 2 + dp

        val arms = arrayOf(
            floatArrayOf(cx - g - s, cy, cx - g, cy),
            floatArrayOf(cx + g, cy, cx + g + s, cy),
            floatArrayOf(cx, cy - g - s, cx, cy - g),
            floatArrayOf(cx, cy + g, cx, cy + g + s)
        )

        if (outline) {
            linePaint.color = OUTLINE
            linePaint.strokeWidth = t + 2 * dp
            for (a in arms) canvas.drawLine(a[0], a[1], a[2], a[3], linePaint)
            if (dot) {
                fillPaint.color = OUTLINE
                canvas.drawCircle(cx, cy, r + dp, fillPaint)
            }
        }

        linePaint.color = color
        linePaint.strokeWidth = t
        for (a in arms) canvas.drawLine(a[0], a[1], a[2], a[3], linePaint)
        if (dot) {
            fillPaint.color = color
            canvas.drawCircle(cx, cy, r, fillPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!moveMode) return false
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            cx = event.x
            cy = event.y
            invalidate()
        }
        return true
    }
}
