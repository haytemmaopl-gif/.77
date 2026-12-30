package com.hamza.musaidi

import android.graphics.PointF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object Shapes {
    private fun p(x: Double, y: Double) = PointF(x.toFloat(), y.toFloat())

    private fun oval(cx: Double, cy: Double, rx: Double, ry: Double) =
        (0..36).map { val a = it * PI / 18; p(cx + rx * cos(a), cy + ry * sin(a)) }

    private fun line(vararg v: Double) = v.toList().chunked(2).map { p(it[0], it[1]) }

    private fun unit(name: String): List<List<PointF>> = when (name) {
        "rabbit" -> listOf(
            oval(.5, .48, .17, .15), oval(.42, .18, .055, .17), oval(.58, .18, .055, .17),
            oval(.5, .77, .22, .16), oval(.44, .45, .015, .02), oval(.56, .45, .015, .02),
            oval(.5, .52, .025, .018), line(.46, .54, .24, .50), line(.46, .56, .25, .60),
            line(.54, .54, .76, .50), line(.54, .56, .75, .60), oval(.75, .80, .06, .06))
        "car" -> listOf(
            line(.05, .65, .08, .50, .25, .47, .38, .30, .68, .30, .80, .47, .95, .52, .95, .65, .05, .65),
            line(.50, .30, .50, .47, .25, .47, .80, .47),
            oval(.27, .66, .10, .10), oval(.75, .66, .10, .10))
        "heart" -> listOf((0..60).map {
            val t = it * 2 * PI / 60
            val x = 16 * sin(t).pow(3)
            val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
            p(.5 + x / 36, .46 - y / 36)
        })
        "star" -> listOf((0..10).map {
            val a = -PI / 2 + it * PI / 5
            val r = if (it % 2 == 0) .48 else .20
            p(.5 + r * cos(a), .5 + r * sin(a))
        })
        else -> emptyList()
    }

    fun strokes(name: String, width: Int, height: Int): List<List<PointF>> {
        val side = min(width, height) * 0.7f
        val left = (width - side) / 2
        val top = (height - side) / 2
        return unit(name).map { s -> s.map { PointF(left + it.x * side, top + it.y * side) } }
    }
}