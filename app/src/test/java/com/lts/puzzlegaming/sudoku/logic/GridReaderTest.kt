package com.lts.puzzlegaming.sudoku.logic

import com.lts.puzzlegaming.sudoku.logic.GridReader.Glyph
import org.junit.Assert.assertEquals
import org.junit.Test

class GridReaderTest {
    private val size = 900f // ô = 100px

    // Ký tự cao h (tính theo ô) đặt ở giữa ô (r, c), có thể lệch tâm
    private fun glyph(text: String, r: Int, c: Int, h: Float = 0.6f, w: Float = 0.4f, dx: Float = 0f, dy: Float = 0f): Glyph {
        val cx = (c + 0.5f + dx) * 100
        val cy = (r + 0.5f + dy) * 100
        return Glyph(text, cx - w * 50, cy - h * 50, cx + w * 50, cy + h * 50)
    }

    @Test
    fun mapsDigitsToTheirCells() {
        val board = GridReader.read(listOf(glyph("5", 0, 0), glyph("3", 0, 1), glyph("9", 8, 8)), size)
        assertEquals(5, board[0])
        assertEquals(3, board[1])
        assertEquals(9, board[80])
        assertEquals(78, board.count { it == 0 })
    }

    @Test
    fun ignoresNotesLinesAndOffCenterGlyphs() {
        val board = GridReader.read(
            listOf(
                glyph("4", 1, 1, h = 0.2f, w = 0.15f), // số ghi chú nhỏ
                glyph("1", 2, 2, h = 3f, w = 0.1f),     // đường kẻ dọc đọc nhầm thành 1
                glyph("7", 3, 3, dx = 0.45f),           // nằm sát mép ô → mảnh đường kẻ
                glyph("x", 4, 4),                       // không phải số
                glyph("12", 5, 5)                       // nhiều ký tự gộp
            ),
            size
        )
        assertEquals(List(81) { 0 }, board)
    }

    @Test
    fun fixesLookAlikeLettersAndKeepsTallestGlyph() {
        val board = GridReader.read(
            listOf(glyph("S", 0, 0), glyph("B", 0, 1), glyph("2", 0, 2, h = 0.35f), glyph("7", 0, 2, h = 0.7f)),
            size
        )
        assertEquals(listOf(5, 8, 7), board.take(3))
    }
}
