package com.lts.puzzlegaming.sudoku.tools

import org.junit.Assume
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Vẽ ảnh cho Google Play vào store/: icon 512x512 (giống icon app) và ảnh nổi bật 1024x500.
 *   GEN_STORE=1 ./gradlew testDebugUnitTest --tests "*StoreGraphicsGenerator*" --rerun-tasks
 */
class StoreGraphicsGenerator {
    private val store = File("../store")

    private fun Graphics2D.smooth() {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    }

    // Nền đen bóng: quầng sáng giữa + vệt bóng lóa phía trên
    private fun Graphics2D.glossyBlack(w: Int, h: Int) {
        paint = RadialGradientPaint(
            w / 2f, h * 0.45f, maxOf(w, h) * 0.75f,
            floatArrayOf(0f, 0.55f, 1f),
            arrayOf(Color(0x2C, 0x2C, 0x33), Color(0x11, 0x11, 0x15), Color.BLACK)
        )
        fillRect(0, 0, w, h)
        paint = GradientPaint(0f, 0f, Color(255, 255, 255, 46), 0f, h * 0.45f, Color(255, 255, 255, 0))
        fillRect(0, 0, w, (h * 0.45f).toInt())
    }

    // Khối Sudoku 3x3 giữ 5 số (giống icon app): góc trái trên (x,y), cạnh s
    private fun Graphics2D.sudokuBlock(x: Float, y: Float, s: Float) {
        val r = s * 0.09f
        color = Color(0, 0, 0, 110)
        fill(RoundRectangle2D.Float(x + s * 0.04f, y + s * 0.07f, s, s, r * 2, r * 2))
        paint = GradientPaint(0f, y, Color(0x2A, 0x2A, 0x31), 0f, y + s, Color(0x16, 0x16, 0x1B))
        fill(RoundRectangle2D.Float(x, y, s, s, r * 2, r * 2))
        val c = s / 3
        // Ô giữa vàng
        paint = GradientPaint(0f, y + c, Color(0xFF, 0xE0, 0x82), 0f, y + 2 * c, Color(0xFF, 0xB3, 0x00))
        fillRect((x + c).toInt() + 1, (y + c).toInt() + 1, c.toInt(), c.toInt())
        // Lưới
        color = Color(255, 255, 255, 90)
        stroke = BasicStroke(maxOf(1f, s * 0.012f))
        for (k in 1..2) {
            drawLine((x + k * c).toInt(), y.toInt(), (x + k * c).toInt(), (y + s).toInt())
            drawLine(x.toInt(), (y + k * c).toInt(), (x + s).toInt(), (y + k * c).toInt())
        }
        // Viền sáng
        paint = GradientPaint(0f, y, Color(255, 255, 255, 230), 0f, y + s, Color(255, 255, 255, 100))
        stroke = BasicStroke(s * 0.022f)
        draw(RoundRectangle2D.Float(x, y, s, s, r * 2, r * 2))
        // Số
        font = Font("SansSerif", Font.BOLD, (c * 0.62f).toInt())
        val fm = fontMetrics
        fun digit(d: String, cx: Int, cy: Int, col: Color) {
            color = col
            drawString(d, x + cx * c + (c - fm.stringWidth(d)) / 2, y + cy * c + (c + fm.ascent - fm.descent) / 2)
        }
        val white = Color.WHITE
        digit("5", 0, 0, white); digit("8", 2, 0, white)
        digit("7", 1, 1, Color(0x16, 0x16, 0x1B))
        digit("2", 0, 2, white); digit("9", 2, 2, white)
        // Ánh bóng chéo
        paint = GradientPaint(0f, y, Color(255, 255, 255, 36), 0f, y + s * 0.4f, Color(255, 255, 255, 0))
        fill(RoundRectangle2D.Float(x, y, s, s * 0.38f, r * 2, r * 2))
    }

    @Test
    fun generate() {
        Assume.assumeTrue(System.getenv("GEN_STORE") == "1")
        store.mkdirs()

        // Icon 512x512 (Play tự bo góc, không cần trong suốt)
        val icon = BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB)
        icon.createGraphics().apply {
            smooth()
            glossyBlack(512, 512)
            sudokuBlock(124f, 116f, 264f)
            dispose()
        }
        ImageIO.write(icon, "png", File(store, "icon_512.png"))

        // Ảnh nổi bật 1024x500: chữ bên trái, ảnh màn hình trong khung điện thoại bên phải
        val fg = BufferedImage(1024, 500, BufferedImage.TYPE_INT_RGB)
        fg.createGraphics().apply {
            smooth()
            paint = GradientPaint(0f, 0f, Color(0x1B, 0x21, 0x40), 1024f, 500f, Color(0x0A, 0x0B, 0x16))
            fillRect(0, 0, 1024, 500)
            // Lưới Sudoku mờ trang trí
            color = Color(255, 255, 255, 14)
            stroke = BasicStroke(2f)
            for (k in 0..9) {
                drawLine(560 + k * 52, -40, 560 + k * 52, 540)
                drawLine(560, -40 + k * 64, 1080, -40 + k * 64)
            }
            sudokuBlock(64f, 70f, 110f)
            color = Color.WHITE
            font = Font("Serif", Font.BOLD, 84)
            drawString("SUDOKU", 60, 280)
            color = Color(0xFF, 0xD5, 0x4F)
            font = Font("SansSerif", Font.BOLD, 30)
            drawString("Learn. Think. Solve.", 64, 330)
            color = Color(255, 255, 255, 200)
            font = Font("SansSerif", Font.PLAIN, 24)
            drawString("Smart hints  •  12 strategies  •  Scan puzzles", 64, 390)
            // Điện thoại
            val shot = ImageIO.read(File(store, "screenshots/en/02_smart_hint.png"))
            val ph = 560
            val pw = ph * shot.width / shot.height
            val px = 700
            val py = 40
            rotate(Math.toRadians(-6.0), px + pw / 2.0, py + ph / 2.0)
            color = Color(0, 0, 0, 120)
            fill(RoundRectangle2D.Float(px + 10f, py + 14f, pw + 20f, ph + 20f, 48f, 48f))
            color = Color(0x0E, 0x0E, 0x12)
            fill(RoundRectangle2D.Float(px - 10f, py - 10f, pw + 20f, ph + 20f, 48f, 48f))
            val clip = RoundRectangle2D.Float(px.toFloat(), py.toFloat(), pw.toFloat(), ph.toFloat(), 36f, 36f)
            this.clip = clip
            drawImage(shot, px, py, pw, ph, null)
            dispose()
        }
        ImageIO.write(fg, "png", File(store, "feature_graphic_1024x500.png"))
    }
}
