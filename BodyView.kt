package com.collin.musclemap

import android.content.Context
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View

class Shape(val m: Muscle, val pts: FloatArray)

/** All shapes are the RIGHT half of the body in a 100 x 200 box; the left half is mirrored automatically. */
object Body {
    val BASE = listOf(
        floatArrayOf(50f, 22f, 54f, 22f, 55f, 28f, 50f, 28f),
        floatArrayOf(50f, 26f, 66f, 28f, 75f, 34f, 73f, 60f, 68f, 92f, 63f, 102f, 50f, 102f),
        floatArrayOf(75f, 33f, 84f, 39f, 89f, 70f, 93f, 98f, 94f, 106f, 88f, 106f, 83f, 76f, 75f, 52f),
        floatArrayOf(50f, 98f, 68f, 100f, 68f, 130f, 65f, 148f, 63f, 172f, 62f, 190f, 64f, 196f, 53f, 196f, 53f, 172f, 52f, 148f, 50f, 120f)
    )

    val FRONT = listOf(
        Shape(Muscle.CHEST, floatArrayOf(51f, 34f, 66f, 33f, 72f, 40f, 70f, 50f, 60f, 53f, 51f, 50f)),
        Shape(Muscle.SHOULDERS, floatArrayOf(68f, 30f, 76f, 33f, 80f, 42f, 76f, 50f, 72f, 44f, 70f, 36f)),
        Shape(Muscle.BICEPS, floatArrayOf(77f, 46f, 82f, 48f, 84f, 66f, 79f, 68f, 76f, 56f)),
        Shape(Muscle.FOREARMS, floatArrayOf(81f, 71f, 86f, 71f, 91f, 94f, 88f, 98f, 83f, 84f)),
        Shape(Muscle.ABS, floatArrayOf(51f, 54f, 58f, 55f, 58f, 88f, 51f, 92f)),
        Shape(Muscle.OBLIQUES, floatArrayOf(60f, 55f, 68f, 55f, 66f, 86f, 60f, 89f)),
        Shape(Muscle.QUADS, floatArrayOf(52f, 102f, 67f, 102f, 66f, 128f, 62f, 146f, 54f, 146f, 52f, 124f)),
        Shape(Muscle.CALVES, floatArrayOf(54f, 152f, 62f, 152f, 60f, 180f, 55f, 180f))
    )

    val BACK = listOf(
        Shape(Muscle.TRAPS, floatArrayOf(51f, 27f, 64f, 29f, 70f, 36f, 62f, 46f, 51f, 62f)),
        Shape(Muscle.SHOULDERS, floatArrayOf(68f, 30f, 76f, 33f, 80f, 42f, 76f, 50f, 72f, 44f, 70f, 36f)),
        Shape(Muscle.LATS, floatArrayOf(63f, 50f, 71f, 46f, 70f, 68f, 63f, 82f, 56f, 76f, 58f, 58f)),
        Shape(Muscle.TRICEPS, floatArrayOf(77f, 46f, 82f, 48f, 84f, 66f, 79f, 68f, 76f, 56f)),
        Shape(Muscle.FOREARMS, floatArrayOf(81f, 71f, 86f, 71f, 91f, 94f, 88f, 98f, 83f, 84f)),
        Shape(Muscle.LOWER_BACK, floatArrayOf(51f, 76f, 58f, 78f, 58f, 96f, 51f, 98f)),
        Shape(Muscle.GLUTES, floatArrayOf(51f, 100f, 67f, 100f, 68f, 116f, 60f, 122f, 51f, 118f)),
        Shape(Muscle.HAMSTRINGS, floatArrayOf(52f, 122f, 67f, 120f, 65f, 146f, 54f, 146f)),
        Shape(Muscle.CALVES, floatArrayOf(54f, 150f, 63f, 150f, 61f, 178f, 55f, 178f))
    )
}

class BodyView(ctx: Context) : View(ctx) {
    var showBack = false
        set(v) { field = v; invalidate() }
    var interactive = true
    var primary: Muscle? = null
        set(v) { field = v; invalidate() }
    var secondary: Set<Muscle> = emptySet()
        set(v) { field = v; invalidate() }
    var onTap: ((Muscle) -> Unit)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        pathEffect = CornerPathEffect(1.8f)
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.5f
        color = 0xFF0F1115.toInt()
        pathEffect = CornerPathEffect(1.8f)
    }
    private var s = 1f
    private var ox = 0f
    private var oy = 0f

    private fun muscles() = if (showBack) Body.BACK else Body.FRONT

    override fun onDraw(c: Canvas) {
        s = minOf(width / 100f, height / 200f)
        ox = (width - 100f * s) / 2f
        oy = (height - 200f * s) / 2f
        c.save()
        c.translate(ox, oy)
        c.scale(s, s)
        fill.color = 0xFF222733.toInt()
        c.drawCircle(50f, 13f, 9f, fill)
        for (p in Body.BASE) drawPoly(c, p)
        for (sh in muscles()) {
            fill.color = when {
                sh.m == primary -> 0xFFFF4D4D.toInt()
                sh.m in secondary -> 0xFFFFB020.toInt()
                else -> 0xFF384050.toInt()
            }
            drawPoly(c, sh.pts)
        }
        c.restore()
    }

    private fun drawPoly(c: Canvas, pts: FloatArray) {
        for (mirror in 0..1) {
            c.save()
            if (mirror == 1) c.scale(-1f, 1f, 50f, 0f)
            val p = Path()
            p.moveTo(pts[0], pts[1])
            var i = 2
            while (i < pts.size) {
                p.lineTo(pts[i], pts[i + 1])
                i += 2
            }
            p.close()
            c.drawPath(p, fill)
            c.drawPath(p, line)
            c.restore()
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        if (e.action == MotionEvent.ACTION_UP) {
            var x = (e.x - ox) / s
            val y = (e.y - oy) / s
            if (x < 50f) x = 100f - x
            val list = muscles()
            val hit = list.lastOrNull { inside(it.pts, x, y) }
                ?: list.minByOrNull { dist(it, x, y) }?.takeIf { dist(it, x, y) < 9f }
            hit?.let { onTap?.invoke(it.m) }
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun dist(sh: Shape, x: Float, y: Float): Float {
        var cx = 0f
        var cy = 0f
        val n = sh.pts.size / 2
        for (i in 0 until n) {
            cx += sh.pts[2 * i]
            cy += sh.pts[2 * i + 1]
        }
        cx /= n
        cy /= n
        val dx = cx - x
        val dy = cy - y
        return Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
    }

    private fun inside(p: FloatArray, x: Float, y: Float): Boolean {
        var c = false
        val n = p.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = p[2 * i]
            val yi = p[2 * i + 1]
            val xj = p[2 * j]
            val yj = p[2 * j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }
}
