package com.pdfmaster.core.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Finds the outline of a sheet of paper in a small greyscale picture.
 *
 * Strong gradients vote for straight lines (Hough transform); the best pair of roughly vertical and roughly
 * horizontal lines whose sides are actually supported by edge pixels wins. Returns null when nothing is
 * convincing, so callers can fall back to the full frame instead of a wrong crop.
 */
object EdgeDetector {
    private const val ANGLES = 180
    private const val MAX_LINES = 60

    fun detect(gray: IntArray, w: Int, h: Int): Quad? {
        require(gray.size >= w * h)
        if (w < 40 || h < 40) return null
        val g = blur(blur(gray, w, h), w, h)
        val gx = IntArray(w * h)
        val gy = IntArray(w * h)
        val mag = IntArray(w * h)
        val hist = IntArray(4096)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val dx = g[i - w + 1] + 2 * g[i + 1] + g[i + w + 1] - g[i - w - 1] - 2 * g[i - 1] - g[i + w - 1]
            val dy = g[i + w - 1] + 2 * g[i + w] + g[i + w + 1] - g[i - w - 1] - 2 * g[i - w] - g[i - w + 1]
            gx[i] = dx
            gy[i] = dy
            mag[i] = abs(dx) + abs(dy)
            hist[min(4095, mag[i])]++
        }
        var acc = 0
        var t = 4095
        val want = w * h * 22 / 100
        while (t > 0 && acc < want) acc += hist[t--]
        val threshold = t.coerceAtLeast(40)
        val edge = BooleanArray(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (mag[i] < threshold) continue
            // Thin to one-pixel lines: keep only the strongest pixel across the edge.
            val (a, b) = if (abs(gx[i]) >= abs(gy[i])) mag[i - 1] to mag[i + 1] else mag[i - w] to mag[i + w]
            edge[i] = mag[i] >= a && mag[i] > b
        }
        val lines = houghLines(edge, gx, gy, w, h)
        val vertical = candidates(lines.filter { it.theta < PI / 6 || it.theta > PI * 5 / 6 }) { abs(it.rho) }
        val horizontal = candidates(lines.filter { it.theta in PI / 3..PI * 2 / 3 }) { it.rho }
        var best: List<PointPt>? = null
        var bestScore = 0.0
        for (i in vertical.indices) for (j in i + 1 until vertical.size) {
            for (k in horizontal.indices) for (l in k + 1 until horizontal.size) {
                val q = quad(vertical[i], vertical[j], horizontal[k], horizontal[l]) ?: continue
                if (q.any { it.x < -0.03 * w || it.x > 1.03 * w || it.y < -0.03 * h || it.y > 1.03 * h }) continue
                val area = area(q) / (w.toDouble() * h)
                if (area < 0.12) continue
                val weight = 0.45 + 0.55 * area
                if (weight <= bestScore) continue
                var total = 0.0
                for (side in 0..3) {
                    val s = support(edge, w, h, q[side], q[(side + 1) % 4])
                    if (s < 0.45) {
                        total = -1.0
                        break
                    }
                    total += s
                }
                if (total < 0) continue
                val score = total / 4 * weight
                if (score > bestScore) {
                    bestScore = score
                    best = q
                }
            }
        }
        return best?.let { q ->
            Quad.of(q.map { PointPt((it.x / w).coerceIn(0f, 1f), (it.y / h).coerceIn(0f, 1f)) })
        }
    }

    /**
     * Strongest lines plus the outermost ones. A page full of text yields many strong parallel lines inside the
     * sheet, and the paper's own edge would otherwise be crowded out.
     */
    private fun candidates(lines: List<Line>, position: (Line) -> Double): List<Line> {
        val byPosition = lines.sortedBy(position)
        return (lines.take(8) + byPosition.take(7) + byPosition.takeLast(7)).distinct()
    }

    private class Line(val rho: Double, val theta: Double)

    private fun houghLines(edge: BooleanArray, gx: IntArray, gy: IntArray, w: Int, h: Int): List<Line> {
        val diag = hypot(w.toDouble(), h.toDouble()).toInt() + 1
        val rhos = 2 * diag + 1
        val votes = IntArray(ANGLES * rhos)
        val cosT = DoubleArray(ANGLES) { cos(it * PI / ANGLES) }
        val sinT = DoubleArray(ANGLES) { sin(it * PI / ANGLES) }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (!edge[i]) continue
            // The gradient direction tells the line's normal, so only nearby angles need to be voted for.
            val a = Math.toDegrees(kotlin.math.atan2(gy[i].toDouble(), gx[i].toDouble())).toInt()
            for (d in -6..6) {
                val t = ((a + d) % ANGLES + ANGLES) % ANGLES
                votes[t * rhos + (x * cosT[t] + y * sinT[t]).toInt() + diag]++
            }
        }
        val out = ArrayList<Line>()
        val minVotes = min(w, h) / 9
        // Strongest cells first, equal ones in table order. Sorting once is much cheaper than searching the table for each line.
        var count = 0
        for (v in votes) if (v >= minVotes) count++
        val order = LongArray(count)
        var n = 0
        for (i in votes.indices) if (votes[i] >= minVotes) order[n++] = ((Int.MAX_VALUE - votes[i]).toLong() shl 32) or i.toLong()
        order.sort()
        for (key in order) {
            val bi = key.toInt()
            // Cells next to a line that was already taken are cleared below.
            if (votes[bi] == 0) continue
            val t = bi / rhos
            val r = bi % rhos
            out += Line((r - diag).toDouble(), t * PI / ANGLES)
            if (out.size == MAX_LINES) break
            for (dt in -4..4) for (dr in -6..6) {
                var tt = t + dt
                var rr = r + dr
                if (tt < 0 || tt >= ANGLES) {
                    tt = (tt + ANGLES) % ANGLES
                    rr = 2 * diag - rr
                }
                if (rr in 0 until rhos) votes[tt * rhos + rr] = 0
            }
        }
        return out
    }

    private fun intersect(a: Line, b: Line): PointPt? {
        val det = cos(a.theta) * sin(b.theta) - sin(a.theta) * cos(b.theta)
        if (abs(det) < 1e-6) return null
        return PointPt(
            ((a.rho * sin(b.theta) - b.rho * sin(a.theta)) / det).toFloat(),
            ((b.rho * cos(a.theta) - a.rho * cos(b.theta)) / det).toFloat(),
        )
    }

    private fun quad(v1: Line, v2: Line, h1: Line, h2: Line): List<PointPt>? {
        val p = listOf(intersect(v1, h1), intersect(v2, h1), intersect(v2, h2), intersect(v1, h2)).map { it ?: return null }
        return order(p)
    }

    /** Orders four corners as top-left, top-right, bottom-right, bottom-left. */
    fun order(p: List<PointPt>): List<PointPt> {
        val byY = p.sortedBy { it.y }
        val top = byY.take(2).sortedBy { it.x }
        val bottom = byY.drop(2).sortedBy { it.x }
        return listOf(top[0], top[1], bottom[1], bottom[0])
    }

    private fun area(q: List<PointPt>): Double {
        var s = 0.0
        for (i in 0..3) {
            val a = q[i]
            val b = q[(i + 1) % 4]
            s += a.x.toDouble() * b.y - b.x.toDouble() * a.y
        }
        return abs(s) / 2
    }

    private fun support(edge: BooleanArray, w: Int, h: Int, a: PointPt, b: PointPt): Double {
        val n = hypot(b.x - a.x, b.y - a.y).toInt().coerceAtLeast(1)
        var hit = 0
        for (i in 0..n) {
            val x = (a.x + (b.x - a.x) * i / n).toInt()
            val y = (a.y + (b.y - a.y) * i / n).toInt()
            search@ for (dy in -2..2) for (dx in -2..2) {
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until w && yy in 0 until h && edge[yy * w + xx]) {
                    hit++
                    break@search
                }
            }
        }
        return hit / (n + 1.0)
    }

    private fun blur(s: IntArray, w: Int, h: Int): IntArray {
        val o = s.copyOf(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            o[i] = (
                s[i - w - 1] + 2 * s[i - w] + s[i - w + 1] + 2 * s[i - 1] + 4 * s[i] + 2 * s[i + 1] +
                    s[i + w - 1] + 2 * s[i + w] + s[i + w + 1]
                ) / 16
        }
        return o
    }
}
