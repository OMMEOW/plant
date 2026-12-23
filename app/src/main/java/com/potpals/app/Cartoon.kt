package com.potpals.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Turns a photo of leaves into a flat, inked cutout that matches the drawn plants.
 * Everything runs on the phone. It works on plain ARGB pixels so it can be tested without Android.
 *
 * It finds the plant by looking for green, and for anything unlike the colours around the edge of
 * the picture. A plain wall works well; a busy or leafy background does not.
 */
object Cartoon {
    /** Returns null when no clear plant can be found. Transparent pixels surround the cutout. */
    fun draw(src: IntArray, w: Int, h: Int): IntArray? {
        val soft = paint(src, w, h, 3)
        val mask = findPlant(soft, w, h) ?: return null
        return ink(soft, mask, w, h)
    }

    class Cut(val pixels: IntArray, val width: Int, val height: Int)

    /** Crops to the plant, keeping the spot where it meets the pot in the middle. */
    fun trim(px: IntArray, w: Int, h: Int): Cut {
        val solid = px.indices.filter { px[it] ushr 24 > 20 }
        val top = solid.first() / w; val bottom = solid.last() / w
        val base = solid.filter { it / w > bottom - max(6, (bottom - top) / 10) }.map { it % w }.average().toInt()
        val reach = max(base - solid.minOf { it % w }, solid.maxOf { it % w } - base) + 1
        val width = reach * 2; val height = bottom - top + 1
        return Cut(IntArray(width * height) {
            val x = it % width + base - reach
            if (x in 0 until w) px[(it / width + top) * w + x] else 0
        }, width, height)
    }

    private fun r(c: Int) = c shr 16 and 255
    private fun g(c: Int) = c shr 8 and 255
    private fun b(c: Int) = c and 255
    private fun luma(c: Int) = 0.299f * r(c) + 0.587f * g(c) + 0.114f * b(c)

    /** Kuwahara filter: each pixel takes the calmest neighbouring corner, giving brush-like patches. */
    private fun paint(src: IntArray, w: Int, h: Int, rad: Int): IntArray {
        val lum = FloatArray(w * h) { luma(src[it]) }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var best = Float.MAX_VALUE
            for (q in 0 until 4) {
                val x0 = max(0, if (q and 1 == 0) x - rad else x)
                val x1 = min(w - 1, if (q and 1 == 0) x else x + rad)
                val y0 = max(0, if (q and 2 == 0) y - rad else y)
                val y1 = min(h - 1, if (q and 2 == 0) y else y + rad)
                var n = 0; var sr = 0; var sg = 0; var sb = 0; var s = 0f; var s2 = 0f
                for (yy in y0..y1) for (i in yy * w + x0..yy * w + x1) {
                    val c = src[i]; val l = lum[i]
                    n++; sr += r(c); sg += g(c); sb += b(c); s += l; s2 += l * l
                }
                val variance = s2 / n - (s / n) * (s / n)
                if (variance < best) {
                    best = variance
                    out[y * w + x] = (255 shl 24) or (sr / n shl 16) or (sg / n shl 8) or (sb / n)
                }
            }
        }
        return out
    }

    /** Brightness counts for less than hue, so soft shadows on a wall stay part of the wall. */
    private fun feature(c: Int, lumaWeight: Float) = floatArrayOf(
        luma(c) * lumaWeight, (b(c) - luma(c)) * 0.9f, (r(c) - luma(c)) * 1.1f)

    private fun distance(a: FloatArray, b: FloatArray): Float {
        val x = a[0] - b[0]; val y = a[1] - b[1]; val z = a[2] - b[2]
        return sqrt(x * x + y * y + z * z)
    }

    private fun cluster(points: List<FloatArray>, k: Int): List<FloatArray> {
        val centres = MutableList(k) { points[(points.size - 1) * it / max(1, k - 1)].copyOf() }
        repeat(8) {
            val sums = Array(k) { FloatArray(4) }
            for (p in points) {
                val s = sums[centres.indices.minBy { distance(p, centres[it]) }]
                s[0] += p[0]; s[1] += p[1]; s[2] += p[2]; s[3] += 1f
            }
            for (i in 0 until k) if (sums[i][3] > 0) centres[i] = FloatArray(3) { sums[i][it] / sums[i][3] }
        }
        return centres
    }

    private fun isGreen(c: Int) = g(c) - max(r(c) * 0.98f, b(c).toFloat()) > max(7f, g(c) * 0.075f) && g(c) > 35

    /** Strong pinks, reds and purples are petals or coloured leaves far more often than walls. */
    private fun isPetal(c: Int): Boolean {
        val top = max(r(c), b(c)); val low = g(c)
        return top > 115 && low < top * 0.56f && r(c) > 100 && b(c) > low * 0.55f
    }

    private fun findPlant(px: IntArray, w: Int, h: Int): BooleanArray? {
        // The rim of the picture, apart from the bottom where the stems leave it, is mostly background.
        val rim = ArrayList<FloatArray>()
        val band = max(2, w / 40)
        for (y in 0 until h * 3 / 4 step 2) for (x in 0 until w step 2)
            if ((y < band || x < band || x >= w - band) && !isGreen(px[y * w + x]) && !isPetal(px[y * w + x])) rim += feature(px[y * w + x], 0.4f)
        val back = if (rim.size > 40) cluster(rim.sortedBy { it[0] }, 5) else emptyList()
        val raw = BooleanArray(w * h) { i ->
            isGreen(px[i]) || isPetal(px[i]) || (back.isNotEmpty() && feature(px[i], 0.4f).let { f -> back.minOf { distance(it, f) } } > 34f)
        }
        // Blurring then cutting at half rounds the edge and drops specks.
        val smooth = soften(raw, w, h, 3)
        // Leaves cut off by the frame still need room for an outline; the bottom hides behind the pot.
        val margin = LINE.toInt() + 1
        val round = w * DOME
        for (i in smooth.indices) {
            val side = min(i % w, w - 1 - i % w) - margin
            val top = i / w - margin
            val dx = round - side; val dy = round - top
            if (side < 0 || top < 0 || (dx > 0 && dy > 0 && dx * dx + dy * dy > round * round)) smooth[i] = false
        }
        val kept = keepBig(smooth, w, h) ?: return null
        val share = kept.count { it } / (w * h).toFloat()
        return if (share in 0.03f..0.93f) kept else null
    }

    private fun soften(m: BooleanArray, w: Int, h: Int, rad: Int): BooleanArray {
        val sum = IntArray((w + 1) * (h + 1))
        for (y in 0 until h) for (x in 0 until w)
            sum[(y + 1) * (w + 1) + x + 1] = (if (m[y * w + x]) 1 else 0) + sum[y * (w + 1) + x + 1] + sum[(y + 1) * (w + 1) + x] - sum[y * (w + 1) + x]
        return BooleanArray(w * h) {
            val x = it % w; val y = it / w
            val x0 = max(0, x - rad); val x1 = min(w, x + rad + 1); val y0 = max(0, y - rad); val y1 = min(h, y + rad + 1)
            2 * (sum[y1 * (w + 1) + x1] - sum[y0 * (w + 1) + x1] - sum[y1 * (w + 1) + x0] + sum[y0 * (w + 1) + x0]) > (x1 - x0) * (y1 - y0)
        }
    }

    /** Labels connected areas where [m] equals [value]; returns labels and the size of each. */
    private fun areas(m: BooleanArray, w: Int, h: Int, value: Boolean): Pair<IntArray, List<Int>> {
        val label = IntArray(w * h) { -1 }
        val sizes = ArrayList<Int>()
        val queue = IntArray(w * h)
        for (start in m.indices) if (m[start] == value && label[start] < 0) {
            val id = sizes.size
            var head = 0; var tail = 0
            queue[tail++] = start; label[start] = id
            while (head < tail) {
                val i = queue[head++]; val x = i % w
                fun visit(j: Int) { if (m[j] == value && label[j] < 0) { label[j] = id; queue[tail++] = j } }
                if (x > 0) visit(i - 1)
                if (x < w - 1) visit(i + 1)
                if (i >= w) visit(i - w)
                if (i < w * (h - 1)) visit(i + w)
            }
            sizes += tail
        }
        return label to sizes
    }

    private fun keepBig(m: BooleanArray, w: Int, h: Int): BooleanArray? {
        val (label, sizes) = areas(m, w, h, true)
        val largest = sizes.maxOrNull() ?: return null
        val kept = BooleanArray(w * h) { label[it] >= 0 && sizes[label[it]] >= largest * 0.12f }
        val (gap, gapSizes) = areas(kept, w, h, false)
        for (i in kept.indices) if (gap[i] >= 0 && gapSizes[gap[i]] < w * h * 0.0025f) kept[i] = true
        return kept
    }

    private const val INK = 0x3A2F55

    private fun ink(px: IntArray, mask: BooleanArray, w: Int, h: Int): IntArray {
        val inside = mask.indices.filter { mask[it] }
        val sample = inside.filterIndexed { i, _ -> i % max(1, inside.size / 4000) == 0 }.map { feature(px[it], 1f) }.sortedBy { it[0] }
        val centres = cluster(sample, 5)
        var label = IntArray(w * h) { i -> if (!mask[i]) -1 else feature(px[i], 1f).let { f -> centres.indices.minBy { distance(centres[it], f) } } }
        repeat(2) { label = majority(label, w, h, centres.size) }

        val order = centres.indices.sortedBy { centres[it][0] }
        val rank = IntArray(centres.size).also { r -> order.forEachIndexed { i, c -> r[c] = i } }
        val sums = Array(centres.size) { FloatArray(4) }
        for (i in inside) sums[label[i]].let { it[0] += r(px[i]); it[1] += g(px[i]); it[2] += b(px[i]); it[3] += 1f }
        val flat = IntArray(centres.size) { k ->
            val s = sums[k]; val n = max(1f, s[3])
            pastel(s[0] / n, s[1] / n, s[2] / n, rank[k] / (centres.size - 1f))
        }

        val edge = distanceOutside(mask, w, h)
        return IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            if (mask[i]) {
                val crease = x > 0 && y > 0 && listOf(i - 1, i - w).any { label[it] >= 0 && abs(rank[label[it]] - rank[label[i]]) >= 2 }
                val base = flat[label[i]]
                (255 shl 24) or if (crease) mix(base, INK, 0.45f) else base
            } else {
                val a = (LINE + 0.5f - edge[i]).coerceIn(0f, 1f)
                ((a * 255).toInt() shl 24) or INK
            }
        }
    }

    private const val LINE = 6f

    /** Corner radius of the photo window, as a share of its width. A dome crops leaves more kindly than a square. */
    const val DOME = 0.4f

    private fun majority(label: IntArray, w: Int, h: Int, k: Int): IntArray {
        val votes = IntArray(k)
        return IntArray(w * h) { i ->
            if (label[i] < 0) return@IntArray -1
            votes.fill(0)
            val x = i % w; val y = i / w
            for (yy in max(0, y - 3)..min(h - 1, y + 3)) for (xx in max(0, x - 3)..min(w - 1, x + 3)) {
                val l = label[yy * w + xx]
                if (l >= 0) votes[l]++
            }
            votes.indices.maxBy { votes[it] }
        }
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun m(x: Int, y: Int) = (x + (y - x) * t).toInt()
        return (m(r(a), r(b)) shl 16) or (m(g(a), g(b)) shl 8) or m(b(a), b(b))
    }

    /** Keeps the hue, but moves it to the app's light, soft range. [light] is 0 for the darkest patch. */
    private fun pastel(r: Float, g: Float, b: Float, light: Float): Int {
        val top = max(r, max(g, b)); val low = min(r, min(g, b)); val span = top - low
        val sat = if (top <= 0f) 0f else span / top
        var hue = when {
            span < 1f -> 0f
            top == r -> 60f * (((g - b) / span + 6f) % 6f)
            top == g -> 60f * ((b - r) / span + 2f)
            else -> 60f * ((r - g) / span + 4f)
        }
        if (hue in 55f..175f) hue += (122f - hue) * 0.5f
        val s = if (sat < 0.1f) sat else (sat * 0.8f).coerceIn(0.26f, if (hue in 55f..175f) 0.4f else 0.5f)
        val v = (if (hue in 55f..175f) 0.72f else 0.82f) + (if (hue in 55f..175f) 0.2f else 0.16f) * light
        fun ch(n: Float): Int { val k = (n + hue / 60f) % 6f; return ((v - v * s * max(0f, min(k, min(4f - k, 1f)))) * 255).toInt() }
        return (ch(5f) shl 16) or (ch(3f) shl 8) or ch(1f)
    }

    /** Roughly how far each outside pixel is from the plant, for an outline of even width. */
    private fun distanceOutside(mask: BooleanArray, w: Int, h: Int): FloatArray {
        val d = FloatArray(w * h) { if (mask[it]) 0f else 1e6f }
        fun relax(i: Int, x: Int, y: Int, step: Float) { if (x in 0 until w && y in 0 until h) d[i] = min(d[i], d[y * w + x] + step) }
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; relax(i, x - 1, y, 1f); relax(i, x, y - 1, 1f); relax(i, x - 1, y - 1, 1.414f); relax(i, x + 1, y - 1, 1.414f) }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) { val i = y * w + x; relax(i, x + 1, y, 1f); relax(i, x, y + 1, 1f); relax(i, x + 1, y + 1, 1.414f); relax(i, x - 1, y + 1, 1.414f) }
        return d
    }
}
