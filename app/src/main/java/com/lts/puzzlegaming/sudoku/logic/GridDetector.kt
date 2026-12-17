package com.lts.puzzlegaming.sudoku.logic

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dò vị trí lưới 9x9 trong ảnh xám vuông cạnh `size` (người dùng chỉ căn gần đúng):
 * tìm các hàng / cột có nhiều điểm tối (đường kẻ), rồi chọn cấp số cộng 10 đường khớp nhất.
 * Thuần Kotlin để unit test được.
 */
object GridDetector {

    class Grid(val x0: Float, val y0: Float, val step: Float, val matchesX: Int, val matchesY: Int)

    /**
     * Bàn cờ nền tối, chữ / đường kẻ sáng (vd. giao diện tối của app khác)?
     * Cả bộ dò lưới lẫn ML Kit đều giả định chữ tối trên nền sáng → khi đúng thì phải đảo màu ảnh trước.
     * Chỉ xét vùng giữa khung (bàn cờ luôn chiếm phần này) để phần nền ngoài bàn cờ không làm sai:
     * nền (trung vị) tối VÀ phần "mực" lệch về phía sáng nhiều hơn phía tối.
     */
    fun isDarkBackground(gray: IntArray, size: Int): Boolean {
        val from = size * 15 / 100
        val to = size - from
        val n = to - from
        if (n <= 0) return false
        val values = IntArray(n * n)
        var k = 0
        for (y in from until to) for (x in from until to) values[k++] = gray[y * size + x]
        values.sort()
        val median = values[values.size / 2]
        // Phân vị 1% / 99%: chữ số thường chỉ chiếm vài % diện tích bàn cờ
        val darkTail = values[(values.size * 0.01f).toInt()]
        val brightTail = values[(values.size * 0.99f).toInt()]
        return median < 128 && brightTail - median > median - darkTail
    }

    // gray: độ sáng 0..255, row-major, size*size
    fun detect(gray: IntArray, size: Int): Grid {
        // Ngưỡng tối tính theo nền sáng của bàn cờ (phân vị 90%), không theo trung vị:
        // ảnh chụp màn hình có thể có hơn nửa diện tích là nền tối
        val bright = gray.copyOf().also { it.sort() }[(gray.size * 0.9f).toInt()]
        val dark = minOf(215, (bright * 0.85f).roundToInt())
        val (y0, stepY, my) = fit(profile(gray, size, dark, horizontal = true), size)
        val (x0, stepX, mx) = fit(profile(gray, size, dark, horizontal = false), size)
        // Ô vuông: lấy bước trung bình của 2 chiều nếu cả 2 đều dò được
        val step = when {
            mx >= MIN_MATCHES && my >= MIN_MATCHES -> (stepX + stepY) / 2
            mx >= MIN_MATCHES -> stepX
            my >= MIN_MATCHES -> stepY
            else -> size / 9f
        }
        return Grid(
            if (mx >= MIN_MATCHES) x0 else 0f,
            if (my >= MIN_MATCHES) y0 else 0f,
            step, mx, my
        )
    }

    /**
     * Tỷ lệ điểm tối theo từng hàng (horizontal = true) hoặc từng cột, chỉ xét nửa giữa ảnh
     * để đường kẻ hơi nghiêng vẫn tạo đỉnh rõ.
     */
    private fun profile(gray: IntArray, size: Int, dark: Int, horizontal: Boolean): FloatArray {
        val from = size / 4
        val to = size * 3 / 4
        val p = FloatArray(size)
        for (a in 0 until size) {
            var n = 0
            for (b in from until to) {
                val v = if (horizontal) gray[a * size + b] else gray[b * size + a]
                if (v < dark) n++
            }
            p[a] = n.toFloat() / (to - from)
        }
        // Làm mượt nhẹ
        val w = maxOf(1, size / 300)
        return FloatArray(size) { i ->
            var s = 0f
            var c = 0
            for (k in i - w..i + w) if (k in 0 until size) { s += p[k]; c++ }
            s / c
        }
    }

    // Trả về (gốc, bước, số đường khớp)
    private fun fit(p: FloatArray, size: Int): Triple<Float, Float, Int> {
        val maxV = p.maxOrNull() ?: 0f
        val threshold = maxOf(0.12f, maxV * 0.3f)
        // Các đỉnh (đường kẻ) — gộp các đỉnh sát nhau, nhớ độ dày (đường chia khối 3x3 dày hơn)
        val peaks = mutableListOf<Float>()
        val widths = mutableListOf<Float>()
        var i = 0
        while (i < size) {
            if (p[i] >= threshold) {
                var j = i
                var best = i
                while (j < size && p[j] >= threshold) {
                    if (p[j] > p[best]) best = j
                    j++
                }
                if (j - i < size / 25) {
                    peaks += best.toFloat()
                    // Độ dày ~ tổng độ đậm của đỉnh (tính cả đường mờ / mảnh)
                    var mass = 0f
                    for (k in i until j) mass += p[k]
                    widths += mass
                } else {
                    // Vùng tối dày = nền tối ngoài bàn cờ (vd. ảnh chụp màn hình app không có viền ngoài):
                    // chỗ nền tối chuyển sang bàn cờ sáng chính là viền bàn cờ → coi như một đường dày
                    if (i > 0) { peaks += i.toFloat(); widths += EDGE_MASS }
                    if (j < size) { peaks += (j - 1).toFloat(); widths += EDGE_MASS }
                }
                i = j
            } else i++
        }
        var bestO = 0f
        var bestStep = size / 9f
        var bestMatches = 0
        var bestThick = -Float.MAX_VALUE
        var bestErr = Float.MAX_VALUE
        val minStep = size / 13f // Bàn cờ chỉ chiếm ~70% khung (phóng chưa đủ to) vẫn dò được
        val maxStep = size / 7.5f
        for (a in peaks.indices) for (b in a + 1 until peaks.size) {
            for (n in 1..9) {
                val step = (peaks[b] - peaks[a]) / n
                if (step < minStep || step > maxStep) continue
                for (m in 0..(9 - n)) {
                    val o = peaks[a] - m * step
                    if (o < -step * 0.6f || o + 9 * step > size + step * 0.6f) continue
                    var matches = 0
                    var err = 0f
                    var thickSum = 0f
                    var thickN = 0
                    var thinSum = 0f
                    var thinN = 0
                    for (k in 0..9) {
                        val target = o + k * step
                        val idx = peaks.indices.minByOrNull { abs(peaks[it] - target) } ?: continue
                        val d = abs(peaks[idx] - target)
                        if (d < step * 0.12f) {
                            matches++
                            err += d
                            if (k % 3 == 0) { thickSum += widths[idx]; thickN++ } else { thinSum += widths[idx]; thinN++ }
                        }
                    }
                    // Lưới đúng: các đường ở vị trí 0, 3, 6, 9 dày hơn các đường còn lại
                    val thick = (if (thickN > 0) thickSum / thickN else 0f) - (if (thinN > 0) thinSum / thinN else 0f)
                    val better = matches > bestMatches ||
                        (matches == bestMatches && thick > bestThick + 0.01f) ||
                        (matches == bestMatches && abs(thick - bestThick) <= 0.01f && err < bestErr)
                    if (better) {
                        bestMatches = matches
                        bestThick = thick
                        bestErr = err
                        bestO = o
                        bestStep = step
                    }
                }
            }
        }
        return Triple(bestO, bestStep, bestMatches)
    }

    // 4 đường (vd. 2 viền + 2 đường chia khối) đã đủ xác định lưới khi các đường mảnh quá mờ
    const val MIN_MATCHES = 4
    private const val EDGE_MASS = 6f // Viền bàn cờ suy ra từ nền tối: coi như đường dày
}
