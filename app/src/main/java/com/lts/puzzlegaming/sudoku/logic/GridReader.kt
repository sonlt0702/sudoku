package com.lts.puzzlegaming.sudoku.logic

/**
 * Chuyển các ký tự nhận diện được trên ảnh bàn cờ (đã cắt vuông) thành 81 ô.
 * Không phụ thuộc Android để unit test được; ML Kit chỉ cung cấp danh sách ký tự + khung.
 */
object GridReader {

    // Một ký tự nhận diện được, tọa độ tính bằng pixel trong ảnh bàn cờ vuông cạnh `size`
    class Glyph(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
        val cx get() = (left + right) / 2
        val cy get() = (top + bottom) / 2
    }

    // Ký tự hay bị nhận nhầm với chữ số
    private val lookAlike = mapOf(
        'S' to 5, 's' to 5, 'B' to 8, 'Z' to 2, 'z' to 2, 'g' to 9, 'q' to 9, 'T' to 7, 'G' to 6, 'b' to 6
    )

    fun digitOf(text: String): Int? {
        if (text.length != 1) return null
        val c = text[0]
        if (c in '1'..'9') return c - '0'
        return lookAlike[c]
    }

    /**
     * Trả về 81 giá trị (0 = ô trống). Bỏ qua:
     * - ký tự quá nhỏ so với ô (số ghi chú), quá lớn (đường kẻ bị đọc nhầm thành "1")
     * - ký tự không nằm gọn giữa một ô (thường là mảnh đường kẻ)
     * Nhiều ký tự rơi vào cùng ô thì giữ ký tự cao nhất.
     */
    fun read(glyphs: List<Glyph>, size: Float): List<Int> = readSlots(glyphs, size / 9f, 9, 9)

    // Tổng quát: ảnh ghép gồm rows x cols ô vuông cạnh `cell` (dùng cho lần quét lại các ô bị sót)
    fun readSlots(glyphs: List<Glyph>, cell: Float, cols: Int, rows: Int): List<Int> {
        val best = arrayOfNulls<Glyph>(cols * rows)
        val values = IntArray(cols * rows)
        for (g in glyphs) {
            val v = digitOf(g.text) ?: continue
            if (g.height < cell * MIN_HEIGHT || g.height > cell * MAX_HEIGHT || g.width > cell * MAX_WIDTH) continue
            val c = (g.cx / cell).toInt()
            val r = (g.cy / cell).toInt()
            if (r !in 0 until rows || c !in 0 until cols) continue
            // Tâm ký tự phải nằm trong vùng giữa của ô
            val fx = g.cx / cell - c
            val fy = g.cy / cell - r
            if (fx < EDGE || fx > 1 - EDGE || fy < EDGE || fy > 1 - EDGE) continue
            val i = r * cols + c
            val prev = best[i]
            if (prev == null || g.height > prev.height) {
                best[i] = g
                values[i] = v
            }
        }
        return values.toList()
    }

    const val MIN_HEIGHT = 0.3f  // Số ghi chú thường cao ~0.2 ô
    const val MAX_HEIGHT = 1.0f
    const val MAX_WIDTH = 0.9f
    const val EDGE = 0.24f // Ruột ô nằm ở 0.18..0.82 của mỗi ô ghép; mảnh đường kẻ còn sót nằm sát biên đó
}
