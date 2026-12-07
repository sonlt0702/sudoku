package com.lts.puzzlegaming.sudoku.tools

import org.junit.Assume
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tổng hợp các file âm thanh của game (WAV 16-bit mono 44.1kHz) vào app/src/main/res/raw.
 * Tự sinh bằng công thức nên không dính bản quyền. Chỉ chạy khi cần tạo lại:
 *   GEN_SOUNDS=1 ./gradlew testDebugUnitTest --tests "*SoundGenerator*"
 */
class SoundGenerator {
    private val rate = 44100
    private val out = File("src/main/res/raw")

    private fun buffer(seconds: Double) = DoubleArray((seconds * rate).toInt())

    // Tiếng piano: các họa âm (hơi lệch như dây đàn thật) tắt dần, họa âm cao tắt nhanh hơn
    private fun piano(buf: DoubleArray, freq: Double, start: Double, amp: Double, decay: Double = 3.2) {
        val partials = doubleArrayOf(1.0, 0.55, 0.28, 0.16, 0.09, 0.05, 0.03)
        val s0 = (start * rate).toInt()
        for (i in s0 until buf.size) {
            val t = (i - s0).toDouble() / rate
            val attack = (t / 0.004).coerceAtMost(1.0)
            var v = 0.0
            for ((k, a) in partials.withIndex()) {
                val n = k + 1
                val f = freq * n * (1 + 0.0004 * n * n)
                v += a * sin(2 * PI * f * t) * exp(-t * decay * n.toDouble().pow(0.7))
            }
            // Tiếng búa gõ dây rất ngắn
            if (t < 0.01) v += 0.15 * (Random.nextDouble() * 2 - 1) * exp(-t * 600)
            buf[i] += amp * attack * v
            if (t > 3.0) break
        }
    }

    // Tiếng chuông nhỏ lấp lánh: tần số chính + họa âm "không hài hòa" như chuông thật
    private fun bell(buf: DoubleArray, freq: Double, start: Double, amp: Double) {
        val s0 = (start * rate).toInt()
        for (i in s0 until minOf(buf.size, s0 + rate)) {
            val t = (i - s0).toDouble() / rate
            val v = sin(2 * PI * freq * t) * exp(-t * 6) + 0.4 * sin(2 * PI * freq * 2.76 * t) * exp(-t * 11)
            buf[i] += amp * (t / 0.002).coerceAtMost(1.0) * v
        }
    }

    // Tiếng vang nhẹ: vài đường trễ phản hồi
    private fun reverb(buf: DoubleArray, mix: Double): DoubleArray {
        val out = buf.copyOf()
        for ((ms, g) in listOf(37.0 to 0.5, 53.0 to 0.42, 71.0 to 0.35, 97.0 to 0.28)) {
            val d = (ms / 1000 * rate).toInt()
            val line = DoubleArray(buf.size)
            for (i in buf.indices) line[i] = buf[i] + (if (i >= d) line[i - d] * g else 0.0)
            for (i in buf.indices) out[i] += mix * line[i] / 4
        }
        return out
    }

    private fun midi(note: Int) = 440.0 * 2.0.pow((note - 69) / 12.0)

    private fun write(name: String, buf: DoubleArray, peak: Double) {
        // Chuẩn hóa âm lượng + làm mờ đuôi để không bị "bụp" khi kết thúc
        val max = buf.maxOf { abs(it) }.coerceAtLeast(1e-9)
        val fade = (0.03 * rate).toInt()
        val data = ByteArrayOutputStream()
        for ((i, x) in buf.withIndex()) {
            val tail = if (i > buf.size - fade) (buf.size - i).toDouble() / fade else 1.0
            val s = (x / max * peak * tail * 32767).toInt().coerceIn(-32768, 32767)
            data.write(s and 0xFF); data.write((s shr 8) and 0xFF)
        }
        val pcm = data.toByteArray()
        val f = ByteArrayOutputStream()
        fun str(s: String) = f.write(s.toByteArray())
        fun i32(v: Int) { for (k in 0..3) f.write((v shr (8 * k)) and 0xFF) }
        fun i16(v: Int) { f.write(v and 0xFF); f.write((v shr 8) and 0xFF) }
        str("RIFF"); i32(36 + pcm.size); str("WAVE")
        str("fmt "); i32(16); i16(1); i16(1); i32(rate); i32(rate * 2); i16(2); i16(16)
        str("data"); i32(pcm.size); f.write(pcm)
        out.mkdirs()
        File(out, "$name.wav").writeBytes(f.toByteArray())
    }

    @Test
    fun generate() {
        Assume.assumeTrue(System.getenv("GEN_SOUNDS") == "1")

        // 1. Nhấn phím: "tách" ngắn — tiếng gõ cao tắt rất nhanh + chút thân trầm
        run {
            val b = buffer(0.06)
            var prev = 0.0
            for (i in b.indices) {
                val t = i.toDouble() / rate
                val noise = Random.nextDouble() * 2 - 1
                val hp = noise - prev // lọc thông cao đơn giản → tiếng tách giòn
                prev = noise
                b[i] = 0.55 * hp * exp(-t * 700) +
                    0.5 * sin(2 * PI * 2100 * t) * exp(-t * 260) +
                    0.6 * sin(2 * PI * 190 * t) * exp(-t * 120)
            }
            write("key_tap", b, 0.55)
        }

        // 2. Báo sai: hai nốt trầm đi xuống, mềm
        run {
            val b = buffer(0.32)
            for ((k, f) in listOf(311.0, 233.0).withIndex()) {
                val s0 = (k * 0.11 * rate).toInt()
                for (i in s0 until b.size) {
                    val t = (i - s0).toDouble() / rate
                    val env = (t / 0.005).coerceAtMost(1.0) * exp(-t * 14)
                    b[i] += env * (sin(2 * PI * f * t) + 0.3 * sin(2 * PI * 3 * f * t))
                }
            }
            write("error", b, 0.5)
        }

        // 3. Lướt piano: ngũ cung Đô đi lên nhanh (C5 → C7)
        run {
            val b = buffer(1.5)
            val notes = listOf(72, 74, 76, 79, 81, 84, 86, 88, 91, 93, 96)
            notes.forEachIndexed { k, n -> piano(b, midi(n), 0.02 + k * 0.034, 0.5 + 0.03 * k, decay = 4.0) }
            write("piano_run", reverb(b, 0.35), 0.8)
        }

        // 4. Chúc mừng: "ta-da" G4 C5 E5 G5 → hợp âm Đô trưởng ngân dài + chuông lấp lánh
        run {
            val b = buffer(2.8)
            listOf(67, 72, 76).forEachIndexed { k, n -> piano(b, midi(n), 0.02 + k * 0.1, 0.7, decay = 5.0) }
            piano(b, midi(79), 0.32, 0.8, decay = 3.0)
            // Hợp âm rải nhanh từ thấp lên cao
            listOf(48, 60, 64, 67, 72, 76, 79, 84).forEachIndexed { k, n ->
                piano(b, midi(n), 0.62 + k * 0.022, if (n < 60) 0.9 else 0.6, decay = 1.3)
            }
            val rnd = Random(7)
            repeat(14) {
                val n = listOf(96, 100, 103, 108)[rnd.nextInt(4)]
                bell(b, midi(n), 0.75 + rnd.nextDouble() * 1.3, 0.12 + rnd.nextDouble() * 0.1)
            }
            write("win_fanfare", reverb(b, 0.45), 0.85)
        }
    }
}
