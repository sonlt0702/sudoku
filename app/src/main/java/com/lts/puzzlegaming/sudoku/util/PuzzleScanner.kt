package com.lts.puzzlegaming.sudoku.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import com.lts.puzzlegaming.sudoku.logic.GridDetector
import com.lts.puzzlegaming.sudoku.logic.GridReader
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

// Kết quả quét: 81 số (0 = trống) + các ô có chữ nhưng không đọc ra được (để người chơi tự điền)
class ScanResult(val digits: List<Int>, val unreadable: Set<Int>)

/**
 * Nhận diện đề Sudoku từ ảnh bàn cờ đã cắt vuông, chạy hoàn toàn trên máy (ML Kit):
 * 1. Dò lưới thật trong ảnh (người dùng chỉ căn gần đúng)
 * 2. Xác định ô nào có mực (có số)
 * 3. Cắt ruột từng ô ghép lên nền trắng (bỏ đường kẻ) rồi nhận diện
 * 4. Ô có mực mà chưa đọc được → ghép sát nhau thành "dòng chữ" và nhận diện lần nữa
 */
object PuzzleScanner {
    private const val WORK_SIZE = 1350    // Phóng ảnh bàn cờ về cỡ này: mỗi ô 150px
    private const val TILE = 150          // Cỡ mỗi ô trong ảnh ghép đưa vào ML Kit
    private const val CELL_INSET = 0.17f  // Bỏ phần sát mép ô (đường kẻ) khi cắt ruột ô
    private const val INK_INSET = 0.24f   // Vùng giữa ô dùng để đoán ô có số hay không
    private const val INK_MIN = 0.02f     // Tỷ lệ điểm tối tối thiểu để coi là có số

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun recognize(board: Bitmap): ScanResult {
        val prepared = withContext(Dispatchers.Default) { prepare(board) }
        val inked = prepared.inked

        // Lần 1: cả bàn cờ, mỗi ô một ô ghép rộng rãi
        val all = (0 until 81).toList()
        val first = readCells(prepared, all, cols = 9, pad = 0.22f)
        val digits = IntArray(81) { i -> if (i in inked) first[i] ?: 0 else 0 }

        // Lần 2: chỉ các ô có mực bị sót — cắt sát từng chữ số, xếp thành dãy như "2 8 3 4"
        // (ML Kit đọc dãy số trên một dòng tốt hơn nhiều so với số đứng lẻ loi)
        val missing = inked.filter { digits[it] == 0 }
        if (missing.isNotEmpty()) {
            val second = readStrip(prepared, missing)
            missing.forEach { i -> second[i]?.let { digits[i] = it } }
        }
        val unreadable = inked.filter { digits[it] == 0 }.toSet()
        return ScanResult(digits.toList(), unreadable)
    }

    private class Prepared(
        val img: Bitmap,
        val gray: IntArray,
        val grid: GridDetector.Grid,
        val inked: List<Int>,
        val ink: Map<Int, Rect> // Khung bao phần mực của từng ô có số
    )

    private const val STRIP_H = 110      // Chiều cao mỗi chữ số trong dãy
    private const val STRIP_GAP = 46     // Khoảng cách giữa 2 chữ số (như dấu cách)
    private const val STRIP_PER_LINE = 10

    private suspend fun readStrip(p: Prepared, cells: List<Int>): Map<Int, Int> {
        val lines = cells.chunked(STRIP_PER_LINE)
        val lineH = STRIP_H * 2
        // Vị trí ngang của từng chữ số trên dòng của nó
        val slots = mutableListOf<Triple<Int, Int, IntRange>>() // (ô, dòng, khoảng x)
        val composite = withContext(Dispatchers.Default) {
            var width = 0
            val placements = lines.mapIndexed { li, line ->
                var x = STRIP_GAP
                line.mapNotNull { i ->
                    val src = p.ink[i] ?: return@mapNotNull null
                    val w = (src.width() * STRIP_H / src.height().toFloat()).roundToInt().coerceIn(STRIP_H / 4, STRIP_H)
                    val dst = Rect(x, li * lineH + STRIP_H / 2, x + w, li * lineH + STRIP_H / 2 + STRIP_H)
                    slots += Triple(i, li, (x - STRIP_GAP / 2)..(x + w + STRIP_GAP / 2))
                    x += w + STRIP_GAP
                    src to dst
                }.also { width = max(width, x) }
            }
            val out = Bitmap.createBitmap(max(width, 1), lineH * lines.size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            placements.flatten().forEach { (src, dst) -> canvas.drawBitmap(p.img, src, dst, paint) }
            out
        }
        val glyphs = ocr(composite)
        val best = mutableMapOf<Int, GridReader.Glyph>()
        val result = mutableMapOf<Int, Int>()
        for (g in glyphs) {
            val v = GridReader.digitOf(g.text) ?: continue
            if (g.height < STRIP_H * 0.5f) continue
            val line = (g.cy / lineH).toInt()
            val slot = slots.firstOrNull { it.second == line && g.cx.roundToInt() in it.third } ?: continue
            val prev = best[slot.first]
            if (prev == null || g.height > prev.height) {
                best[slot.first] = g
                result[slot.first] = v
            }
        }
        return result
    }

    private suspend fun ocr(img: Bitmap): List<GridReader.Glyph> {
        val text = suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(img, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        // Dùng từng ký tự (symbol): các số liền nhau hay bị gộp thành một "từ" như "53"
        return text.textBlocks.flatMap { b -> b.lines }.flatMap { l -> l.elements }.flatMap { e -> e.symbols }
            .mapNotNull { s ->
                val box = s.boundingBox ?: return@mapNotNull null
                GridReader.Glyph(s.text, box.left.toFloat(), box.top.toFloat(), box.right.toFloat(), box.bottom.toFloat())
            }
    }

    private fun prepare(board: Bitmap): Prepared {
        var img = Bitmap.createScaledBitmap(board, WORK_SIZE, WORK_SIZE, true)
        val px = IntArray(WORK_SIZE * WORK_SIZE)
        img.getPixels(px, 0, WORK_SIZE, 0, 0, WORK_SIZE, WORK_SIZE)
        val gray = IntArray(px.size) {
            val c = px[it]
            (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        // Nền tối chữ sáng: đảo thành chữ tối nền sáng, vì mọi bước sau (dò lưới, tìm mực,
        // ghép ô lên nền trắng cho ML Kit) đều giả định như vậy — nếu không, chữ trắng ghép lên nền trắng sẽ biến mất
        if (GridDetector.isDarkBackground(gray, WORK_SIZE)) {
            img = invertWithContrast(px, gray)
        }
        val grid = GridDetector.detect(gray, WORK_SIZE)

        // Ô có mực: đủ nhiều điểm tối hơn hẳn nền của chính ô đó
        val ink = mutableMapOf<Int, Rect>()
        val inked = (0 until 81).filter { i ->
            val r = cellRect(grid, i, INK_INSET)
            if (!r.intersect(0, 0, WORK_SIZE, WORK_SIZE) || r.width() < 4 || r.height() < 4) return@filter false
            val values = IntArray(r.width() * r.height())
            var k = 0
            for (y in r.top until r.bottom) for (x in r.left until r.right) values[k++] = gray[y * WORK_SIZE + x]
            val sorted = values.copyOf().also { it.sort() }
            val background = sorted[(sorted.size * 0.75f).toInt()]
            val cut = background * 0.6f
            val dark = values.count { it < cut }
            val has = dark.toFloat() / values.size > INK_MIN
            // Vùng tìm khung mực chừa mép ô để không dính đường kẻ
            if (has) inkBox(gray, cellRect(grid, i, 0.15f), cut)?.let { ink[i] = it }
            has
        }
        return Prepared(img, gray, grid, inked, ink)
    }

    /**
     * Đảo màu ảnh xám (sửa tại chỗ [gray]) và kéo giãn tương phản: nền tối thường là xám đậm chứ không đen hẳn,
     * đảo xong thành xám nhạt → kéo phân vị 2%..98% về 0..255 để nền gần trắng, chữ gần đen.
     * Trả về ảnh xám tương ứng để ghép cho ML Kit (chữ màu trên nền tối cũng thành chữ đen).
     */
    private fun invertWithContrast(px: IntArray, gray: IntArray): Bitmap {
        for (k in gray.indices) gray[k] = 255 - gray[k]
        val sorted = gray.copyOf().also { it.sort() }
        val lo = sorted[(sorted.size * 0.02f).toInt()]
        val hi = sorted[(sorted.size * 0.98f).toInt()]
        if (hi - lo >= 32) {
            val range = (hi - lo).toFloat()
            for (k in gray.indices) gray[k] = ((gray[k] - lo) * 255f / range).roundToInt().coerceIn(0, 255)
        }
        for (k in px.indices) {
            val v = gray[k]
            px[k] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(px, WORK_SIZE, WORK_SIZE, Bitmap.Config.ARGB_8888)
    }

    // Khung bao sát phần mực trong vùng r (bỏ hàng / cột chỉ có vài điểm lẻ), có thêm lề nhỏ
    private fun inkBox(gray: IntArray, area: Rect, cut: Float): Rect? {
        val r = Rect(area)
        if (!r.intersect(0, 0, WORK_SIZE, WORK_SIZE)) return null
        var l = Int.MAX_VALUE
        var t = Int.MAX_VALUE
        var rt = -1
        var b = -1
        for (y in r.top until r.bottom) {
            var n = 0
            for (x in r.left until r.right) if (gray[y * WORK_SIZE + x] < cut) n++
            if (n >= 2) { t = minOf(t, y); b = maxOf(b, y) }
        }
        for (x in r.left until r.right) {
            var n = 0
            for (y in r.top until r.bottom) if (gray[y * WORK_SIZE + x] < cut) n++
            if (n >= 2) { l = minOf(l, x); rt = maxOf(rt, x) }
        }
        if (rt < l || b < t) return null
        val m = maxOf(3, (b - t) / 10)
        return Rect(l - m, t - m, rt + m + 1, b + m + 1).also { it.intersect(0, 0, WORK_SIZE, WORK_SIZE) }
    }

    private fun cellRect(grid: GridDetector.Grid, i: Int, inset: Float): Rect {
        val r = i / 9
        val c = i % 9
        return Rect(
            (grid.x0 + (c + inset) * grid.step).roundToInt(),
            (grid.y0 + (r + inset) * grid.step).roundToInt(),
            (grid.x0 + (c + 1 - inset) * grid.step).roundToInt(),
            (grid.y0 + (r + 1 - inset) * grid.step).roundToInt()
        )
    }

    /**
     * Ghép ruột các ô [cells] lên nền trắng theo [cols] cột (lề trắng quanh mỗi ô = pad),
     * nhận diện một lần và trả về số đọc được cho từng ô.
     */
    private suspend fun readCells(p: Prepared, cells: List<Int>, cols: Int, pad: Float): Map<Int, Int> {
        val rows = ceil(cells.size / cols.toFloat()).toInt()
        val composite = withContext(Dispatchers.Default) {
            val out = Bitmap.createBitmap(TILE * cols, TILE * rows, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val padPx = (TILE * pad).roundToInt()
            cells.forEachIndexed { slot, i ->
                val sc = slot % cols
                val sr = slot / cols
                val box = Rect(sc * TILE + padPx, sr * TILE + padPx, (sc + 1) * TILE - padPx, (sr + 1) * TILE - padPx)
                // Ưu tiên khung bao sát phần mực: bám đúng chữ số dù lưới dò lệch (ảnh nghiêng)
                val ink = p.ink[i]
                if (ink != null) {
                    val h = box.height()
                    val w = (ink.width() * h / ink.height().toFloat()).roundToInt().coerceIn(h / 4, box.width())
                    val dst = Rect(box.centerX() - w / 2, box.top, box.centerX() - w / 2 + w, box.bottom)
                    canvas.drawBitmap(p.img, ink, dst, paint)
                } else {
                    val src = cellRect(p.grid, i, CELL_INSET)
                    if (!src.intersect(0, 0, WORK_SIZE, WORK_SIZE) || src.width() < 4 || src.height() < 4) return@forEachIndexed
                    canvas.drawBitmap(p.img, src, box, paint)
                }
            }
            out
        }
        val slots = GridReader.readSlots(ocr(composite), TILE.toFloat(), cols, rows)
        return cells.withIndex().mapNotNull { (slot, i) -> slots[slot].takeIf { it != 0 }?.let { i to it } }.toMap()
    }

    // Đọc ảnh từ thư viện, thu nhỏ để không tốn bộ nhớ và xoay đúng chiều theo EXIF
    suspend fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        // Chỉ đọc kích thước (decodeStream luôn trả null ở chế độ này, kết quả nằm trong outWidth/outHeight)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val bmp = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext null
        val rotation = resolver.openInputStream(uri)?.use {
            when (androidx.exifinterface.media.ExifInterface(it).getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            )) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        rotate(bmp, rotation)
    }

    fun rotate(bmp: Bitmap, degrees: Int): Bitmap {
        if (degrees % 360 == 0) return bmp
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    /**
     * Cắt vùng (tọa độ pixel của ảnh) giữ nguyên tỷ lệ: phần khung nằm ngoài ảnh được tô đen
     * (đúng như người dùng thấy). Nếu chỉ kẹp vùng cắt vào trong ảnh thì ảnh vuông sẽ thành
     * chữ nhật rồi bị kéo méo khi phóng về hình vuông → các ô lệch dần.
     */
    fun crop(bmp: Bitmap, rect: RectF): Bitmap {
        val w = rect.width().roundToInt().coerceAtLeast(1)
        val h = rect.height().roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.BLACK)
        val left = rect.left.roundToInt()
        val top = rect.top.roundToInt()
        val src = Rect(left, top, left + w, top + h)
        val dst = Rect(0, 0, w, h)
        // Thu phần nằm ngoài ảnh ở cả 2 vùng nguồn / đích
        if (src.left < 0) { dst.left -= src.left; src.left = 0 }
        if (src.top < 0) { dst.top -= src.top; src.top = 0 }
        if (src.right > bmp.width) { dst.right -= src.right - bmp.width; src.right = bmp.width }
        if (src.bottom > bmp.height) { dst.bottom -= src.bottom - bmp.height; src.bottom = bmp.height }
        if (src.width() > 0 && src.height() > 0) canvas.drawBitmap(bmp, src, dst, null)
        return out
    }
}
