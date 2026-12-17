package com.lts.puzzlegaming.sudoku.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GridDetectorTest {
    // Vẽ lưới 9x9 (gốc x0,y0, ô `step`) lên ảnh xám nền trắng; viền 3 ô dày hơn
    private fun drawGrid(size: Int, x0: Int, y0: Int, step: Int, outer: Boolean = true, background: Int = 245): IntArray {
        val g = IntArray(size * size) { background }
        for (k in 0..9) {
            if (!outer && (k == 0 || k == 9)) continue
            val t = if (k % 3 == 0) 5 else 2
            val pos = k * step
            for (d in 0 until t) {
                val x = x0 + pos + d
                val y = y0 + pos + d
                for (a in y0 until y0 + 9 * step) if (x in 0 until size && a in 0 until size) g[a * size + x] = 20
                for (a in x0 until x0 + 9 * step) if (y in 0 until size && a in 0 until size) g[y * size + a] = 20
            }
        }
        // Vài "chữ số" (khối tối nhỏ) để làm nhiễu
        for (r in 0 until 9 step 2) for (c in 0 until 9 step 3) {
            val cx = x0 + c * step + step / 2
            val cy = y0 + r * step + step / 2
            for (yy in cy - step / 4 until cy + step / 4) for (xx in cx - 4 until cx + 4) {
                if (xx in 0 until size && yy in 0 until size) g[yy * size + xx] = 30
            }
        }
        return g
    }

    @Test
    fun findsShiftedAndSmallerGrid() {
        // Bàn cờ nhỏ hơn khung và lệch: giống người dùng căn chưa khớp
        val g = drawGrid(900, x0 = 40, y0 = 15, step = 92)
        val grid = GridDetector.detect(g, 900)
        assertTrue(abs(grid.step - 92) < 2)
        assertTrue("x0=${grid.x0}", abs(grid.x0 - 40) < 4)
        assertTrue("y0=${grid.y0}", abs(grid.y0 - 15) < 4)
    }

    @Test
    fun worksWithoutOuterBorderOnDarkBackground() {
        // Ảnh chụp màn hình app: không có viền ngoài, ngoài bàn cờ là nền tối
        val size = 900
        val g = drawGrid(size, x0 = 30, y0 = 30, step = 93, outer = false)
        for (y in 0 until size) for (x in 0 until size) {
            if (x < 30 || y < 30 || x >= 30 + 9 * 93 || y >= 30 + 9 * 93) g[y * size + x] = 25
        }
        val grid = GridDetector.detect(g, size)
        assertTrue(abs(grid.step - 93) < 2)
        assertTrue("x0=${grid.x0}", abs(grid.x0 - 30) < 4)
    }

    @Test
    fun findsBoardFillingOnlySeventyPercentOfFrame() {
        val g = drawGrid(900, x0 = 120, y0 = 150, step = 70, outer = false)
        val grid = GridDetector.detect(g, 900)
        assertTrue("step=${grid.step}", abs(grid.step - 70) < 2)
        assertTrue("x0=${grid.x0}", abs(grid.x0 - 120) < 4)
        assertTrue("y0=${grid.y0}", abs(grid.y0 - 150) < 4)
    }

    @Test
    fun usesDarkBackgroundEdgeWhenThinLinesAreTooFaint() {
        // Ảnh chụp màn hình app thu nhỏ: chỉ thấy 2 đường chia khối dày, không viền, nền tối xung quanh
        val size = 900
        val x0 = 140
        val y0 = 170
        val step = 70
        val g = IntArray(size * size) { 245 }
        for (y in 0 until size) for (x in 0 until size) {
            if (x < x0 || y < y0 || x >= x0 + 9 * step || y >= y0 + 9 * step) g[y * size + x] = 30
        }
        for (k in listOf(3, 6)) for (d in 0 until 4) {
            for (a in 0 until 9 * step) {
                g[(y0 + a) * size + x0 + k * step + d] = 40
                g[(y0 + k * step + d) * size + x0 + a] = 40
            }
        }
        // Dòng chữ sáng trên nền tối phía trên bàn cờ (nhãn A–I) không được làm lệch
        for (x in x0 until x0 + 9 * step step 30) for (y in y0 - 40 until y0 - 20) g[y * size + x] = 200
        val grid = GridDetector.detect(g, size)
        assertTrue("step=${grid.step}", abs(grid.step - step) < 3)
        assertTrue("x0=${grid.x0}", abs(grid.x0 - x0) < 5)
        assertTrue("y0=${grid.y0}", abs(grid.y0 - y0) < 5)
    }

    @Test
    fun detectsWhiteOnBlackBoardAndFindsGridAfterInverting() {
        // Bàn cờ giao diện tối: nền đen, đường kẻ và chữ số trắng
        val size = 900
        val light = drawGrid(size, x0 = 40, y0 = 15, step = 92)
        val dark = IntArray(light.size) { 255 - light[it] }
        assertTrue(GridDetector.isDarkBackground(dark, size))
        // Đảo lại như PuzzleScanner làm → dò được lưới như ảnh nền sáng
        val inverted = IntArray(dark.size) { 255 - dark[it] }
        val grid = GridDetector.detect(inverted, size)
        assertTrue(abs(grid.step - 92) < 2)
        assertTrue("x0=${grid.x0}", abs(grid.x0 - 40) < 4)
    }

    @Test
    fun darkGrayBoardWithColoredDigitsIsDark() {
        // Nền xám đậm (không đen hẳn), chữ số sáng vừa
        val size = 600
        val g = IntArray(size * size) { 45 }
        for (y in 250 until 350) for (x in 280 until 320) g[y * size + x] = 190
        for (y in 100 until 140) for (x in 100 until 130) g[y * size + x] = 170
        assertTrue(GridDetector.isDarkBackground(g, size))
    }

    @Test
    fun lightBoardIsNotDarkEvenWithDarkSurroundings() {
        // Ảnh chụp màn hình: bàn cờ sáng ở giữa, nền tối xung quanh → không được đảo màu
        val size = 900
        val g = drawGrid(size, x0 = 30, y0 = 30, step = 93, outer = false)
        for (y in 0 until size) for (x in 0 until size) {
            if (x < 30 || y < 30 || x >= 30 + 9 * 93 || y >= 30 + 9 * 93) g[y * size + x] = 25
        }
        assertTrue(!GridDetector.isDarkBackground(g, size))
        assertTrue(!GridDetector.isDarkBackground(drawGrid(900, 40, 15, 92), 900))
    }

    @Test
    fun fallsBackToFullImageWhenNoGrid() {
        val grid = GridDetector.detect(IntArray(300 * 300) { 240 }, 300)
        assertEquals(0f, grid.x0)
        assertEquals(300 / 9f, grid.step)
    }
}
