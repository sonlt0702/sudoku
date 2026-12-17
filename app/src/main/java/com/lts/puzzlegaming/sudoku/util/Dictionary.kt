package com.lts.puzzlegaming.sudoku.util

import com.lts.puzzlegaming.sudoku.data.model.BoardTheme
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import com.lts.puzzlegaming.sudoku.data.model.GameRules
import com.lts.puzzlegaming.sudoku.data.model.MissionType
import com.lts.puzzlegaming.sudoku.data.model.SetupResult
import com.lts.puzzlegaming.sudoku.data.model.SmartHint
import com.lts.puzzlegaming.sudoku.logic.ChainLink
import com.lts.puzzlegaming.sudoku.logic.HintStep
import com.lts.puzzlegaming.sudoku.logic.House
import com.lts.puzzlegaming.sudoku.logic.HouseType
import com.lts.puzzlegaming.sudoku.logic.SudokuEngine
import com.lts.puzzlegaming.sudoku.logic.Strategies
import com.lts.puzzlegaming.sudoku.logic.StrategyLevel
import com.lts.puzzlegaming.sudoku.logic.Technique
import com.lts.puzzlegaming.sudoku.logic.Tutorial

// Tên cột trên bàn cờ: A–I
fun colName(index: Int): String = ('A' + index).toString()

// Chuỗi hiển thị 2 ngôn ngữ (Việt / Anh)
class Dictionary(private val vi: Boolean) {
    private fun t(vn: String, en: String) = if (vi) vn else en

    val appTitle = "SUDOKU"
    val best = t("Kỷ lục", "Best")
    val bestTime = t("Nhanh nhất", "Best time")
    val score = t("Điểm", "Score")
    val time = t("Thời gian", "Time")
    val wins = t("Thắng", "Wins")
    val selectDiff = t("Chọn độ khó", "Choose difficulty")
    val startBtn = t("▶  CHƠI", "▶  PLAY")
    val resumeBtn = t("▶  TIẾP TỤC", "▶  RESUME")
    val newGameBtn = t("Ván mới", "New game")
    val loading = t("Đang tạo đề...", "Creating puzzle...")
    val mistakes = t("Lỗi", "Mistakes")

    fun diff(d: Difficulty) = when (d) {
        Difficulty.EASY -> t("Dễ", "Easy")
        Difficulty.MEDIUM -> t("Vừa", "Medium")
        Difficulty.HARD -> t("Khó", "Hard")
        Difficulty.EXPERT -> t("Chuyên gia", "Expert")
        Difficulty.MASTER -> t("Bậc thầy", "Master")
    }

    fun diffDesc(d: Difficulty) = when (d) {
        Difficulty.EASY -> t("Nhiều số gợi ý, chỉ cần tìm ô còn 1 khả năng", "Lots of clues, only singles needed")
        Difficulty.MEDIUM -> t("Cần suy luận theo hàng, cột, khối", "Needs row/column/box deduction")
        Difficulty.HARD -> t("Cần loại trừ theo khối (pointing), nên dùng ghi chú", "Needs box/line eliminations, use notes")
        Difficulty.EXPERT -> t("Cần cặp/bộ ba ẩn, X-Wing, XY-Wing...", "Needs pairs/triples, X-Wing, XY-Wing...")
        Difficulty.MASTER -> t(
            "🔥 Ít số nhất có thể, các kỹ thuật thông thường đều bế tắc. Chỉ dành cho cao thủ!",
            "🔥 Minimal clues, standard techniques all get stuck. Masters only!"
        )
    }

    // Màn hình chính
    fun greeting(hour: Int) = when {
        hour < 12 -> t("Chào buổi sáng ☀", "Good morning ☀")
        hour < 14 -> t("Chào buổi trưa 🌤", "Good afternoon 🌤")
        hour < 18 -> t("Chào buổi chiều 🌇", "Good afternoon 🌇")
        else -> t("Chào buổi tối 🌙", "Good evening 🌙")
    }
    val streakLabel = t("Chuỗi ngày", "Day streak")
    val starsLabel = t("Sao", "Stars")
    val winsLabel = t("Ván thắng", "Wins")
    val continueTitle = t("Ván đang chơi", "Game in progress")
    fun progress(p: Int) = t("Hoàn thành $p%", "$p% complete")
    val newGameTitle = t("Ván mới", "New game")
    fun playWith(name: String) = t("▶  CHƠI  ·  $name", "▶  PLAY  ·  $name")
    fun diffShort(d: Difficulty) = when (d) {
        Difficulty.EASY -> t("Thư giãn", "Relaxed")
        Difficulty.MEDIUM -> t("Cân bằng", "Balanced")
        Difficulty.HARD -> t("Thử thách", "Challenging")
        Difficulty.EXPERT -> t("Cao thủ", "Pro")
        Difficulty.MASTER -> t("Huyền thoại", "Legendary")
    }
    val moreModes = t("Chế độ khác", "More modes")
    val dailyShort = t("Thử thách ngày", "Daily challenge")
    val dailyNotSolved = t("Chưa giải hôm nay", "Not solved yet")
    val customShortDesc = t("Nhập đề từ sách, báo... rồi giải", "Type in a puzzle from a book, paper...")
    fun monthLabel(month: Int) = if (vi) "THÁNG ${month + 1}" else
        listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")[month]

    // Bảng cài đặt
    val settings = t("Cài đặt", "Settings")
    val general = t("Chung", "General")
    val gameplay = t("Khi chơi", "Gameplay")
    val language = t("Ngôn ngữ", "Language")
    val sound = t("Âm thanh", "Sound")
    val vibration = t("Rung", "Vibration")
    val autoFill = t("Tự động điền", "Auto-fill")
    val autoFillDesc = t(
        "Tự điền khi chỉ còn ≤${GameRules.AUTO_FILL_MAX_CELLS} ô và ô nào cũng chỉ còn 1 khả năng",
        "Fill the last ≤${GameRules.AUTO_FILL_MAX_CELLS} cells when each has only one option"
    )
    val autoFilling = t("✨ Tự động điền", "✨ Auto-filling")

    fun streak(days: Int) = t("🔥 $days ngày liên tiếp", "🔥 $days-day streak")
    val dailyTitle = t("📅 Thử thách hôm nay", "📅 Daily challenge")
    val dailyDesc = t("Mọi người cùng giải một đề giống nhau", "Everyone solves the same puzzle")
    val dailyPlay = t("Chơi", "Play")
    fun dailySolved(time: String) = t("✅ Đã giải trong $time", "✅ Solved in $time")
    val customTitle = t("✍ Tự nhập đề", "✍ Enter your own puzzle")
    val customDesc = t("Có đề ở nơi khác? Nhập vào để kiểm tra rồi giải tại đây", "Got a puzzle elsewhere? Enter it, we check it, you solve it")
    val customPlay = t("Nhập", "Enter")
    val customMode = t("✍ Tự nhập", "✍ Custom")
    val missionsTitle = t("🎯 Nhiệm vụ hôm nay", "🎯 Today's missions")
    fun missionText(m: MissionType) = t(m.textVN, m.textEN)
    val themesTitle = t("🎨 Giao diện bàn cờ", "🎨 Board themes")
    fun themeName(theme: BoardTheme) = t(theme.nameVN, theme.nameEN)
    val settingsTitle = t("⚙ Tùy chọn", "⚙ Options")
    val autoRemoveNotes = t("Tự xóa ghi chú khi điền số", "Auto-remove notes")
    val highlightSame = t("Tô sáng các số giống nhau", "Highlight same numbers")

    // Công cụ
    val undo = t("Hoàn tác", "Undo")
    val erase = t("Xóa", "Erase")
    val notes = t("Ghi chú", "Notes")
    val fastNotes = t("Tự ghi chú", "Auto notes")
    val quickInput = t("Ghi nhanh", "Quick fill")
    val quickOff = t("Chọn số trước, chạm ô sau", "Pick a number, then tap cells")
    val quickPick = t("Chọn 1 số bên dưới, rồi chạm vào ô", "Pick a number below, then tap cells")
    fun quickTap(d: Int) = t("Chạm ô để điền số $d", "Tap a cell to place $d")
    fun quickTapNote(d: Int) = t("Chạm ô để ghi chú số $d", "Tap a cell to note $d")
    val notesFilled = t("✏ Đã điền ghi chú", "✏ Notes filled")
    val clearNotes = t("Xóa ghi chú", "Clear notes")
    val notesCleared = t("🧹 Đã xóa ghi chú", "🧹 Notes cleared")
    val hint = t("Gợi ý", "Hint")
    // Bảng lấy thêm gợi ý
    val hintShopTitle = t("Hết lượt gợi ý", "Out of hints")
    fun hintsNow(n: Int) = t("Đang có $n gợi ý", "You have $n hints")
    val hintShopDesc = t("Chọn cách để lấy thêm gợi ý", "Choose how to get more hints")
    val watchVideo = t("Xem video", "Watch a video")
    val watchVideoSub = t("+${GameRules.HINTS_PER_AD} gợi ý mỗi lần xem", "+${GameRules.HINTS_PER_AD} hints per video")
    val videoNotReady = t("Video chưa sẵn sàng, thử lại sau", "Video not ready, try again later")
    val exchangeStar = t("Đổi ${GameRules.STARS_PER_HINT} ⭐ → 1 gợi ý", "Trade ${GameRules.STARS_PER_HINT} ⭐ → 1 hint")
    fun starsOwned(n: Int) = t("Bạn đang có $n sao", "You have $n stars")
    val noStars = t("Chưa có sao — làm nhiệm vụ hằng ngày để kiếm", "No stars yet — complete daily missions")
    val useHintNow = t("💡  Dùng gợi ý ngay", "💡  Use a hint now")
    fun hintsGained(n: Int) = "+$n 💡"

    // Nhập đề
    val setupTitle = t("Bước 1: Nhập đề", "Step 1: Enter the puzzle")
    val setupGuide = t("Điền tất cả các số cho trước của đề, rồi bấm Xác nhận", "Fill in all the given numbers, then tap Confirm")
    fun clues(n: Int) = t("Đã nhập $n/81 số", "$n/81 numbers entered")
    val clearAll = t("Xóa hết", "Clear all")
    val confirm = t("✔  XÁC NHẬN ĐỀ", "✔  CONFIRM PUZZLE")
    val checking = t("Đang kiểm tra đề...", "Checking puzzle...")
    val setupSuccessTitle = t("✅ Đề hợp lệ!", "✅ Valid puzzle!")
    fun setupSuccessDesc(diff: String) = t(
        "Đề có đúng 1 lời giải.\nĐộ khó ước tính: $diff",
        "This puzzle has exactly one solution.\nEstimated difficulty: $diff"
    )
    val startSolving = t("▶  Bắt đầu giải", "▶  Start solving")
    val setupErrorTitle = t("❌ Đề không hợp lệ", "❌ Invalid puzzle")
    fun setupError(result: SetupResult, clues: Int) = when (result) {
        SetupResult.CONFLICT -> t(
            "Có số bị trùng trong cùng hàng, cột hoặc khối 3x3 (các ô tô đỏ).",
            "Some numbers repeat in a row, column or 3x3 box (marked red)."
        )
        SetupResult.TOO_FEW -> t(
            "Đề cần ít nhất ${SudokuEngine.MIN_CLUES} số cho trước mới có thể có lời giải duy nhất (hiện có $clues).",
            "A puzzle needs at least ${SudokuEngine.MIN_CLUES} givens to have a unique solution (you have $clues)."
        )
        SetupResult.NO_SOLUTION -> t(
            "Đề này không thể giải được. Hãy kiểm tra lại các số đã nhập.",
            "This puzzle cannot be solved. Please check the numbers you entered."
        )
        SetupResult.MULTIPLE_SOLUTIONS -> t(
            "Đề này có nhiều hơn 1 lời giải. Có thể bạn nhập thiếu số, hãy kiểm tra lại.",
            "This puzzle has more than one solution. You may have missed some numbers."
        )
        SetupResult.ALREADY_SOLVED -> t(
            "Bàn cờ đã kín số, không còn ô nào để giải.",
            "The board is already full, there is nothing left to solve."
        )
        SetupResult.SUCCESS -> ""
    }
    val fixBoard = t("Sửa lại", "Fix it")

    // Quét đề từ ảnh
    val scan = t("Quét đề", "Scan")
    val scanTitle = t("📷 Quét đề từ ảnh", "📷 Scan a puzzle")
    val scanCameraHint = t("Đặt bàn cờ vừa khít khung xanh, chụp thẳng và đủ sáng", "Fit the board inside the green frame, shoot straight with good light")
    val scanCropHint = t("Kéo và chụm 2 ngón để bàn cờ khớp khung xanh", "Drag and pinch so the board fits the green frame")
    val scanCapture = t("Chụp", "Capture")
    val scanFromGallery = t("Chọn ảnh từ thư viện", "Pick from gallery")
    val scanDo = t("Quét", "Scan")
    val scanReset = t("Đặt lại", "Reset")
    val scanWorking = t("Đang nhận diện các số...", "Reading the numbers...")
    val scanCapturing = t("Đang chụp...", "Capturing...")
    val scanCameraTimeout = t("Camera không phản hồi. Hãy thử lại hoặc chọn ảnh từ thư viện.", "The camera didn't respond. Try again or pick an image from the gallery.")
    val scanFailed = t("Không quét được, hãy thử lại.", "Couldn't scan, please try again.")
    val scanLoadFailed = t("Không mở được ảnh này.", "Couldn't open this image.")
    val scanNothing = t("Không tìm thấy số nào. Hãy căn bàn cờ vừa khung rồi thử lại.", "No numbers found. Fit the board to the frame and try again.")
    val scanAskingCamera = t("Đang xin quyền dùng camera...", "Asking for camera permission...")
    val scanNoCamera = t("Chưa có quyền dùng camera. Bạn vẫn có thể chọn ảnh từ thư viện.", "No camera permission. You can still pick an image from the gallery.")
    fun scanImported(n: Int) = t("📷 Đã nhận $n số — hãy kiểm tra lại", "📷 Read $n numbers — please check them")
    fun scanUnreadable(n: Int) = t("$n ô tô cam chưa đọc được, hãy điền giúp", "$n orange cells couldn't be read, please fill them")
    val reenter = t("Xóa hết & nhập lại", "Clear & re-enter")

    // ---------------- Gợi ý thông minh ----------------
    val smartHint = t("Gợi ý thông minh", "Smart hint")
    val hintDetail = t("🔍  Xem chi tiết", "🔍  Show details")
    val hintApply = t("✔  Áp dụng", "✔  Apply")
    val close2 = t("Đóng", "Close")
    val hintWrongTitle = t("Có ô điền sai", "A cell is wrong")
    val hintRevealTitle = t("Mở 1 ô", "Reveal a cell")

    fun techniqueName(tech: Technique) = when (tech) {
        Technique.NAKED_SINGLE -> t("Duy nhất (Naked Single)", "Naked Single")
        Technique.HIDDEN_SINGLE -> t("Ẩn đơn (Hidden Single)", "Hidden Single")
        Technique.LOCKED_CANDIDATES -> t("Khóa ứng viên (Locked Candidates)", "Locked Candidates")
        Technique.NAKED_PAIR -> t("Cặp lộ (Naked Pair)", "Naked Pair")
        Technique.HIDDEN_PAIR -> t("Cặp ẩn (Hidden Pair)", "Hidden Pair")
        Technique.NAKED_TRIPLE -> t("Bộ ba lộ (Naked Triple)", "Naked Triple")
        Technique.HIDDEN_TRIPLE -> t("Bộ ba ẩn (Hidden Triple)", "Hidden Triple")
        Technique.X_WING -> "X-Wing"
        Technique.XY_WING -> "XY-Wing"
        Technique.SWORDFISH -> "Swordfish"
        Technique.XYZ_WING -> "XYZ-Wing"
        Technique.FORCING_CONTRADICTION -> t("Chuỗi mâu thuẫn (Forcing Chain)", "Contradiction chain (Forcing Chain)")
        Technique.FORCING_CELL -> t("Chuỗi ép 2 nhánh (Cell Forcing)", "Cell forcing chain")
    }

    // Mô tả một mắt xích: "→ E3 = 2 (ô chỉ còn 1 số)" / "→ E7 = 9 (hàng 7: số 9 chỉ còn chỗ này)"
    private fun link(l: ChainLink) = "→ ${cell(l.cell)} = ${l.value} (" + (
        if (l.house == null) t("ô chỉ còn 1 số", "only option left")
        else t("${house(l.house)}: số ${l.value} chỉ còn chỗ này", "${house(l.house)}: only spot for ${l.value}")
        ) + ")"

    // Chuỗi dài thì rút gọn phần giữa
    private fun chainText(chain: List<ChainLink>): String {
        val shown = if (chain.size <= 7) chain.map { link(it) }
        else chain.take(4).map { link(it) } + t("→ … (${chain.size - 6} bước nữa)", "→ … (${chain.size - 6} more steps)") +
            chain.takeLast(2).map { link(it) }
        return shown.joinToString("\n")
    }

    private fun contradictionText(s: HintStep) = when {
        s.badCell >= 0 -> t("→ ô ${cell(s.badCell)} không còn số nào điền được!", "→ cell ${cell(s.badCell)} has no number left!")
        s.badHouse != null -> t("→ ${house(s.badHouse)} không còn chỗ cho số ${s.badDigit}!",
            "→ ${house(s.badHouse)} has no place left for ${s.badDigit}!")
        else -> ""
    }

    // Tên ô kiểu bàn cờ vua: chữ cột (A–I) + số hàng (1–9), vd. G3 = cột G, hàng 3 — khớp nhãn quanh bàn cờ
    fun cell(i: Int) = "${colName(i % 9)}${i / 9 + 1}"

    fun house(h: House) = when (h.type) {
        HouseType.ROW -> t("hàng ${h.index + 1}", "row ${h.index + 1}")
        HouseType.COL -> t("cột ${colName(h.index)}", "column ${colName(h.index)}")
        HouseType.BOX -> t("khối ${h.index + 1}", "box ${h.index + 1}")
    }

    private fun houses(list: List<House>) = list.joinToString(t(" và ", " and ")) { house(it) }
    private fun digits(mask: Int) = (1..9).filter { mask and (1 shl it) != 0 }.joinToString(", ")
    private fun cells(list: Collection<Int>) = list.sorted().joinToString(", ") { cell(it) }
    private fun targets(elim: Map<Int, Int>) =
        elim.keys.sorted().joinToString(", ") { "${cell(it)} (${digits(elim.getValue(it))})" }

    fun hintTitle(h: SmartHint) = when {
        h.wrongCell >= 0 -> hintWrongTitle
        h.step != null -> techniqueName(h.step.technique)
        else -> hintRevealTitle
    }

    // Nấc 1: chỉ hướng người chơi nhìn vào đâu, chưa nói đáp án
    fun hintFocus(h: SmartHint): String {
        val s = h.step
        return when {
            h.wrongCell >= 0 -> t("Trên bàn đang có ô điền sai. Hãy kiểm tra lại các số bạn đã điền.",
                "There is a wrong number on the board. Check the numbers you entered.")
            s == null -> t("Các kỹ thuật cơ bản đều chưa áp dụng được ở đây. Bạn có thể mở đáp án 1 ô.",
                "No basic technique applies right now. You can reveal one cell.")
            s.technique == Technique.NAKED_SINGLE ->
                t("Hãy nhìn kỹ ô ${cell(s.placeCell)}: xét hàng, cột và khối của nó.",
                    "Look closely at ${cell(s.placeCell)}: check its row, column and box.")
            s.technique == Technique.XY_WING || s.technique == Technique.XYZ_WING ->
                t("Hãy tìm ${techniqueName(s.technique)} quanh ô ${cell(s.patternCells[0])}.",
                    "Look for an ${techniqueName(s.technique)} around ${cell(s.patternCells[0])}.")
            s.technique == Technique.FORCING_CONTRADICTION ->
                t("Các kỹ thuật thông thường đã bế tắc. Thử giả sử ô ${cell(s.assumeCell)} là số ${s.assumeValues[0]} rồi lần theo các hệ quả bắt buộc — điều gì sẽ xảy ra?",
                    "Standard techniques are stuck. Assume ${cell(s.assumeCell)} is ${s.assumeValues[0]} and follow the forced consequences — what happens?")
            s.technique == Technique.FORCING_CELL ->
                t("Ô ${cell(s.assumeCell)} chỉ có thể là ${s.assumeValues.joinToString(" hoặc ")}. Thử lần theo từng khả năng — chúng có dẫn tới cùng một kết luận không?",
                    "${cell(s.assumeCell)} can only be ${s.assumeValues.joinToString(" or ")}. Follow each option — do they lead to the same conclusion?")
            else -> t("Hãy tập trung vào ${houses(s.houses)}.", "Focus on ${houses(s.houses)}.")
        }
    }

    // Nấc 2: giải thích đầy đủ vì sao suy ra / loại được số
    fun hintExplain(h: SmartHint): String {
        val s = h.step
        if (h.wrongCell >= 0) {
            return t("Ô ${cell(h.wrongCell)} đang điền sai. Bấm Áp dụng để xóa ô này rồi suy luận lại.",
                "${cell(h.wrongCell)} is wrong. Tap Apply to clear it and think again.")
        }
        if (s == null) {
            return t("Đề này cần chuỗi suy luận lồng nhiều tầng, vượt quá các kỹ thuật app giải thích được. " +
                "Bấm Áp dụng để mở đáp án ô ${cell(h.revealCell)}.",
                "This needs nested chains beyond what the app can explain. Tap Apply to reveal ${cell(h.revealCell)}.")
        }
        val d = digits(s.digits)
        val c = s.patternCells
        val elim = targets(s.eliminations)
        return when (s.technique) {
            Technique.NAKED_SINGLE -> t(
                "Mọi số khác đều đã có trong hàng, cột, khối của ô ${cell(s.placeCell)} (hoặc đã bị loại trong ghi chú), " +
                    "nên ô này chỉ còn đúng 1 khả năng.\n→ Điền ${s.placeValue} vào ${cell(s.placeCell)}.",
                "Every other digit is already in the row, column or box of ${cell(s.placeCell)} (or eliminated in notes), " +
                    "so only one option is left.\n→ Place ${s.placeValue} in ${cell(s.placeCell)}."
            )
            Technique.HIDDEN_SINGLE -> t(
                "Trong ${house(s.houses[0])}, số ${s.placeValue} chỉ còn đặt được ở một ô duy nhất.\n" +
                    "→ Điền ${s.placeValue} vào ${cell(s.placeCell)}.",
                "In ${house(s.houses[0])}, ${s.placeValue} fits in only one cell.\n→ Place ${s.placeValue} in ${cell(s.placeCell)}."
            )
            Technique.LOCKED_CANDIDATES -> {
                val main = s.houses[0]
                val cover = s.coverHouses[0]
                if (main.type == HouseType.BOX) t(
                    "Trong ${house(main)}, số $d chỉ nằm trên ${house(cover)} (${cells(c)}). " +
                        "Vậy số $d của ${house(cover)} chắc chắn thuộc ${house(main)}.\n→ Loại $d khỏi: $elim.",
                    "In ${house(main)}, $d only appears on ${house(cover)} (${cells(c)}). " +
                        "So the $d of ${house(cover)} must be inside ${house(main)}.\n→ Remove $d from: $elim."
                ) else t(
                    "Trong ${house(main)}, số $d chỉ nằm trong ${house(cover)} (${cells(c)}). " +
                        "Vậy số $d của ${house(cover)} chắc chắn nằm trên ${house(main)}.\n→ Loại $d khỏi: $elim.",
                    "In ${house(main)}, $d only appears inside ${house(cover)} (${cells(c)}). " +
                        "So the $d of ${house(cover)} must be on ${house(main)}.\n→ Remove $d from: $elim."
                )
            }
            Technique.NAKED_PAIR, Technique.NAKED_TRIPLE -> t(
                "Trong ${house(s.houses[0])}, ${c.size} ô ${cells(c)} chỉ chứa các số {$d}. " +
                    "Các số này buộc phải nằm trong ${c.size} ô đó.\n→ Loại khỏi các ô khác: $elim.",
                "In ${house(s.houses[0])}, the ${c.size} cells ${cells(c)} only hold {$d}. " +
                    "Those digits must go in these cells.\n→ Remove them elsewhere: $elim."
            )
            Technique.HIDDEN_PAIR, Technique.HIDDEN_TRIPLE -> t(
                "Trong ${house(s.houses[0])}, các số {$d} chỉ có thể nằm ở ${c.size} ô ${cells(c)}. " +
                    "Vậy ${c.size} ô này chỉ được chứa các số đó.\n→ Loại các số khác: $elim.",
                "In ${house(s.houses[0])}, the digits {$d} fit only in ${cells(c)}. " +
                    "So these cells can hold nothing else.\n→ Remove other digits: $elim."
            )
            Technique.X_WING, Technique.SWORDFISH -> t(
                "Với số $d: trong ${houses(s.houses)}, nó chỉ nằm ở ${houses(s.coverHouses)}. " +
                    "Dù đặt thế nào, mỗi ${house(s.coverHouses[0]).substringBefore(' ')} này đều đã có $d từ các " +
                    "${house(s.houses[0]).substringBefore(' ')} trên.\n→ Loại $d khỏi: $elim.",
                "For $d: in ${houses(s.houses)}, it only appears in ${houses(s.coverHouses)}. " +
                    "Either way, each of those ${house(s.coverHouses[0]).substringBefore(' ')}s gets its $d from the " +
                    "${house(s.houses[0]).substringBefore(' ')}s above.\n→ Remove $d from: $elim."
            )
            Technique.XYZ_WING -> {
                val (pivot, w1, w2) = c
                val z = digits(s.eliminations.values.first())
                t(
                    "Ô trục ${cell(pivot)} có {${digits(s.candidates[pivot])}}, hai gọng ${cell(w1)} {${digits(s.candidates[w1])}} " +
                        "và ${cell(w2)} {${digits(s.candidates[w2])}} đều nhìn thấy trục. Dù trục là số nào, một trong 3 ô chắc chắn là $z.\n" +
                        "→ Loại $z khỏi các ô nhìn thấy cả 3 ô: $elim.",
                    "Pivot ${cell(pivot)} has {${digits(s.candidates[pivot])}}, wings ${cell(w1)} {${digits(s.candidates[w1])}} and " +
                        "${cell(w2)} {${digits(s.candidates[w2])}} both see it. Whatever happens, one of the three is $z.\n" +
                        "→ Remove $z from cells seeing all three: $elim."
                )
            }
            Technique.FORCING_CONTRADICTION -> {
                val a = cell(s.assumeCell)
                val v = s.assumeValues[0]
                t("Giả sử $a = $v:\n", "Assume $a = $v:\n") + chainText(s.chains[0]) + "\n" + contradictionText(s) +
                    t("\nMâu thuẫn! Vậy $a không thể là $v.\n→ Loại $v khỏi $a.", "\nContradiction! So $a can't be $v.\n→ Remove $v from $a.")
            }
            Technique.FORCING_CELL -> {
                val a = cell(s.assumeCell)
                val b = cell(s.placeCell)
                val branches = s.assumeValues.zip(s.chains).joinToString("\n\n") { (v, ch) ->
                    t("Nếu $a = $v:\n", "If $a = $v:\n") + chainText(ch)
                }
                t("Ô $a chỉ có thể là ${s.assumeValues.joinToString(" hoặc ")}.\n\n", "$a can only be ${s.assumeValues.joinToString(" or ")}.\n\n") +
                    branches + t("\n\nKhả năng nào cũng dẫn tới $b = ${s.placeValue}.\n→ Điền ${s.placeValue} vào $b.",
                    "\n\nEvery option leads to $b = ${s.placeValue}.\n→ Place ${s.placeValue} in $b.")
            }
            Technique.XY_WING -> {
                val (pivot, w1, w2) = c
                val z = digits(s.eliminations.values.first())
                t(
                    "Ô trục ${cell(pivot)} có {${digits(s.candidates[pivot])}}, hai ô gọng ${cell(w1)} có " +
                        "{${digits(s.candidates[w1])}} và ${cell(w2)} có {${digits(s.candidates[w2])}}. " +
                        "Dù ô trục là số nào, một trong hai ô gọng chắc chắn là $z.\n" +
                        "→ Loại $z khỏi các ô nhìn thấy cả hai gọng: $elim.",
                    "Pivot ${cell(pivot)} has {${digits(s.candidates[pivot])}}, wings ${cell(w1)} " +
                        "{${digits(s.candidates[w1])}} and ${cell(w2)} {${digits(s.candidates[w2])}}. " +
                        "Whatever the pivot is, one wing must be $z.\n→ Remove $z from cells seeing both wings: $elim."
                )
            }
        }
    }

    // ---------------- Quy tắc ----------------
    val rules = t("Quy tắc", "Rules")
    val rulesTitle = t("Cách chơi Sudoku", "How to play Sudoku")
    // (biểu tượng, tiêu đề, nội dung)
    val rulesItems = listOf(
        Triple("🎯", t("Mục tiêu", "Goal"), t(
            "Điền số từ 1 đến 9 vào tất cả các ô trống của bàn cờ 9×9.",
            "Fill every empty cell of the 9×9 board with a number from 1 to 9."
        )),
        Triple("📏", t("Quy tắc duy nhất", "The only rule"), t(
            "Mỗi hàng, mỗi cột và mỗi khối 3×3 (viền đậm) phải có đủ các số 1–9, không số nào lặp lại.",
            "Every row, column and 3×3 box (thick borders) must contain 1–9 exactly once."
        )),
        Triple("👆", t("Cách điền", "Filling in"), t(
            "Chạm vào một ô trống rồi bấm số ở bàn phím. Hoặc bật 🎯 Ghi nhanh: chọn số trước, rồi chạm các ô muốn điền.",
            "Tap an empty cell, then a number. Or turn on 🎯 Quick fill: pick a number first, then tap cells."
        )),
        Triple("✏", t("Ghi chú", "Notes"), t(
            "Bật Ghi chú để ghi các số có thể vào ô (số nhỏ). ⚡ Tự ghi chú điền sẵn mọi khả năng cho bạn.",
            "Turn on Notes to pencil in possible numbers. ⚡ Auto notes fills in every option for you."
        )),
        Triple("❌", t("Lỗi", "Mistakes"), t(
            "Số điền sai hiện màu đỏ và bị tính 1 lỗi. Sai ${GameRules.MAX_MISTAKES} lần là thua ván. " +
                "Thắng mà không sai lần nào được thưởng ${GameRules.mistakeBonus(0)} điểm, " +
                "sai 1 lần ${GameRules.mistakeBonus(1)}, sai 2 lần ${GameRules.mistakeBonus(2)}.",
            "A wrong number turns red and counts as a mistake. ${GameRules.MAX_MISTAKES} mistakes and the game is over. " +
                "Win with no mistakes for a ${GameRules.mistakeBonus(0)} bonus, " +
                "${GameRules.mistakeBonus(1)} with 1 mistake, ${GameRules.mistakeBonus(2)} with 2."
        )),
        Triple("💡", t("Gợi ý", "Hints"), t(
            "Bí thì bấm Gợi ý: game chỉ ra kỹ thuật và ô cần nhìn, rồi giải thích vì sao.",
            "Stuck? Tap Hint: it shows the technique and where to look, then explains why."
        )),
        Triple("🧠", t("Mẹo cho người mới", "Beginner tips"), t(
            "Bắt đầu từ hàng, cột hoặc khối đã gần đầy. Tìm ô mà 8 số kia đều đã xuất hiện quanh nó — ô đó chỉ còn 1 khả năng.",
            "Start with rows, columns or boxes that are almost full. Look for a cell where the other 8 numbers already appear around it."
        ))
    )
    val rulesTutorialTip = t(
        "Mới chơi lần đầu? Thử \"Hướng dẫn cho người mới\" ở màn hình chính.",
        "First time? Try \"Beginner tutorial\" on the home screen."
    )
    val gotIt = t("Đã hiểu", "Got it")

    // ---------------- Học chiến lược ----------------
    val strategyTitle = t("Học chiến lược", "Learn strategies")
    val strategyDesc = t("${Strategies.ALL.size} kỹ thuật giải, từ sơ cấp đến bậc thầy", "${Strategies.ALL.size} solving techniques, beginner to master")
    val strategyIntro = t(
        "Người giải giỏi luôn dùng kỹ thuật dễ nhất trước. Hãy học lần lượt từ trên xuống — mỗi bài có một thế cờ thật để bạn tự tìm.",
        "Good solvers always try the easiest technique first. Learn them top to bottom — each lesson has a real position to practise on."
    )
    fun level(l: StrategyLevel) = when (l) {
        StrategyLevel.BEGINNER -> t("Sơ cấp", "Beginner")
        StrategyLevel.INTERMEDIATE -> t("Trung cấp", "Intermediate")
        StrategyLevel.ADVANCED -> t("Nâng cao", "Advanced")
        StrategyLevel.EXPERT -> t("Chuyên gia", "Expert")
        StrategyLevel.MASTER -> t("Bậc thầy", "Master")
    }
    fun levelUsedIn(l: StrategyLevel) = when (l) {
        StrategyLevel.BEGINNER -> t("Đủ để giải mọi đề Dễ", "Enough for every Easy puzzle")
        StrategyLevel.INTERMEDIATE -> t("Cần cho đề Vừa – Khó", "Needed for Medium – Hard")
        StrategyLevel.ADVANCED -> t("Cần cho đề Chuyên gia", "Needed for Expert")
        StrategyLevel.EXPERT -> t("Đề Chuyên gia khó nhất", "The hardest Expert puzzles")
        StrategyLevel.MASTER -> t("Chìa khóa cho đề Bậc thầy", "The key to Master puzzles")
    }
    val conceptLabel = t("Ý tưởng", "The idea")
    val spotLabel = t("Cách nhận biết", "How to spot it")
    val exampleLabel = t("Ví dụ", "Example")
    val tryFind = t("Thử tự tìm trước nhé:", "Try to find it yourself:")
    val showSolution = t("🔍  Xem lời giải", "🔍  Show solution")
    val hideSolution = t("Ẩn lời giải", "Hide solution")
    val prevLesson = t("‹ Bài trước", "‹ Previous")
    val nextLesson = t("Bài sau ›", "Next ›")
    val legendPattern = t("Ô căn cứ", "Key cells")
    val legendTarget = t("Ô điền được", "Cell to fill")
    val legendElim = t("Ô bị loại số", "Eliminated")
    val legendHouse = t("Nhóm cần nhìn", "Group to check")
    val legendCover = t("Nhóm bị ảnh hưởng", "Affected group")

    fun techniqueShort(tech: Technique) = when (tech) {
        Technique.NAKED_SINGLE -> t("Ô chỉ còn đúng 1 số có thể điền", "A cell with only one possible number")
        Technique.HIDDEN_SINGLE -> t("Số chỉ có 1 chỗ đặt trong nhóm", "A number with only one spot in a group")
        Technique.LOCKED_CANDIDATES -> t("Số bị \"khóa\" trên 1 hàng/cột trong khối", "A number locked to one line inside a box")
        Technique.NAKED_PAIR -> t("2 ô cùng chỉ còn đúng 2 số giống nhau", "Two cells sharing the same two candidates")
        Technique.HIDDEN_PAIR -> t("2 số chỉ đặt được ở đúng 2 ô", "Two numbers that fit in only two cells")
        Technique.NAKED_TRIPLE -> t("3 ô chỉ chứa 3 số", "Three cells holding only three numbers")
        Technique.HIDDEN_TRIPLE -> t("3 số chỉ nằm trong 3 ô", "Three numbers confined to three cells")
        Technique.X_WING -> t("Hình chữ nhật của 1 số trên 2 hàng", "A rectangle of one number across two rows")
        Technique.XY_WING -> t("Bộ ba ô 2 ứng viên: trục và 2 gọng", "Three bi-value cells: a pivot and two wings")
        Technique.SWORDFISH -> t("X-Wing mở rộng ra 3 hàng / 3 cột", "An X-Wing stretched to three rows / columns")
        Technique.XYZ_WING -> t("XY-Wing có ô trục 3 ứng viên", "An XY-Wing whose pivot has three candidates")
        Technique.FORCING_CONTRADICTION -> t("Giả sử một số → dẫn tới mâu thuẫn → loại số đó", "Assume a number → contradiction → remove it")
        Technique.FORCING_CELL -> t("Mọi khả năng của 1 ô cùng dẫn tới 1 kết luận", "Every option of a cell leads to the same result")
    }

    fun techniqueConcept(tech: Technique) = when (tech) {
        Technique.NAKED_SINGLE -> t(
            "Với một ô trống, hãy liệt kê các số đã xuất hiện trong hàng, cột và khối của nó. Nếu 8 số khác nhau đã có mặt, ô đó chỉ còn đúng 1 số — số còn thiếu.",
            "For an empty cell, list the numbers already in its row, column and box. If 8 different numbers are there, only the missing one can go in the cell."
        )
        Technique.HIDDEN_SINGLE -> t(
            "Đổi góc nhìn: thay vì hỏi \"ô này điền số gì\", hãy hỏi \"số 5 có thể nằm ở đâu trong hàng này\". Nếu chỉ còn 1 ô đặt được số đó, nó phải nằm ở ô ấy — kể cả khi ô đó còn nhiều ứng viên khác.",
            "Flip the question: instead of \"what goes in this cell?\", ask \"where can a 5 go in this row?\". If only one cell can take it, it must go there — even if that cell has other candidates."
        )
        Technique.LOCKED_CANDIDATES -> t(
            "Pointing: nếu trong một khối, số X chỉ có thể nằm trên cùng 1 hàng (hoặc cột), thì số X của hàng đó chắc chắn thuộc khối này → xóa X khỏi phần còn lại của hàng.\nClaiming: ngược lại, nếu trong một hàng số X chỉ nằm trong 1 khối, thì xóa X khỏi các ô khác của khối đó.",
            "Pointing: if within a box a number X can only sit on one row (or column), that row's X must be in this box → remove X from the rest of the row.\nClaiming: conversely, if in a row X only fits inside one box, remove X from the box's other cells."
        )
        Technique.NAKED_PAIR -> t(
            "Hai ô trong cùng một nhóm, cả hai chỉ còn đúng 2 ứng viên giống hệt nhau, ví dụ {3, 7}. Hai số này buộc phải chia nhau 2 ô đó (dù chưa biết ô nào số nào), nên mọi ô khác trong nhóm đều không thể là 3 hay 7.",
            "Two cells in one group both have exactly the same two candidates, e.g. {3, 7}. Those numbers must share these two cells (we don't know which is which), so no other cell in the group can be 3 or 7."
        )
        Technique.HIDDEN_PAIR -> t(
            "Trong một nhóm, có 2 số chỉ xuất hiện ở đúng 2 ô giống nhau. Hai ô đó buộc phải chứa 2 số này, nên mọi ứng viên khác trong 2 ô đó đều bị loại. Khó thấy vì 2 ô thường còn \"lẫn\" nhiều ứng viên khác.",
            "In a group, two numbers appear in exactly the same two cells. Those cells must hold those numbers, so all their other candidates go. Hard to see because the cells are cluttered with other candidates."
        )
        Technique.NAKED_TRIPLE -> t(
            "Giống Cặp lộ nhưng với 3 ô: tổng hợp ứng viên của 3 ô trong một nhóm chỉ gồm 3 số (mỗi ô không nhất thiết có đủ cả 3, ví dụ {1,2} {2,4} {1,4}). Ba số đó thuộc về 3 ô này → loại khỏi các ô khác trong nhóm.",
            "Like a naked pair with three cells: together, three cells in a group contain only three numbers (each cell needn't have all three, e.g. {1,2} {2,4} {1,4}). Those numbers belong to these cells → remove them elsewhere in the group."
        )
        Technique.HIDDEN_TRIPLE -> t(
            "Giống Cặp ẩn nhưng với 3 số: trong một nhóm, 3 số chỉ xuất hiện trong đúng 3 ô. Ba ô đó chỉ được giữ 3 số này, mọi ứng viên khác trong 3 ô bị loại.",
            "Like a hidden pair with three numbers: in a group, three numbers appear only in the same three cells. Those cells keep only these numbers; all their other candidates go."
        )
        Technique.X_WING -> t(
            "Chọn một số, ví dụ 4. Nếu ở 2 hàng khác nhau, số 4 chỉ có đúng 2 chỗ và các chỗ đó nằm trên cùng 2 cột, ta có hình chữ nhật. Dù số 4 nằm ở 2 góc chéo nào, mỗi cột đều đã có số 4 từ 2 hàng này → xóa 4 khỏi các ô khác của 2 cột đó. (Tương tự khi đổi vai hàng và cột.)",
            "Pick a number, say 4. If in two rows the 4 has exactly two spots and those spots share the same two columns, they form a rectangle. Whichever diagonal holds the 4s, each column gets its 4 from these rows → remove 4 from the rest of both columns. (Same with rows and columns swapped.)"
        )
        Technique.XY_WING -> t(
            "Cần 3 ô chỉ có 2 ứng viên: ô trục {A,B}, gọng 1 {A,C} và gọng 2 {B,C}, hai gọng đều \"nhìn thấy\" ô trục (cùng hàng, cột hoặc khối). Nếu trục là A thì gọng 1 là C; nếu trục là B thì gọng 2 là C. Đằng nào cũng có một gọng là C → ô nào nhìn thấy cả 2 gọng thì không thể là C.",
            "You need three cells with two candidates each: a pivot {A,B}, wing 1 {A,C} and wing 2 {B,C}, both wings seeing the pivot. If the pivot is A, wing 1 is C; if it is B, wing 2 is C. Either way one wing is C → any cell seeing both wings can't be C."
        )
        Technique.SWORDFISH -> t(
            "X-Wing mở rộng cho 3 hàng: chọn một số; ở 3 hàng, số đó chỉ có 2–3 chỗ, và tất cả các chỗ đó nằm gọn trong cùng 3 cột. Ba hàng phải đặt 3 số đó vào 3 cột này → xóa số đó khỏi các ô khác của 3 cột.",
            "An X-Wing across three rows: pick a number; in three rows it has only 2–3 spots, and all of them fall within the same three columns. The three rows must put their copies in those columns → remove the number from the rest of the three columns."
        )
        Technique.XYZ_WING -> t(
            "Giống XY-Wing nhưng ô trục có 3 ứng viên {A,B,C}; gọng 1 {A,C}, gọng 2 {B,C}, cả hai nhìn thấy trục. Trục là A thì gọng 1 là C, trục là B thì gọng 2 là C, còn trục là C thì chính nó là C. Vậy ô nào nhìn thấy cả trục lẫn 2 gọng thì không thể là C.",
            "Like an XY-Wing but the pivot has three candidates {A,B,C}; wing 1 {A,C}, wing 2 {B,C}, both seeing the pivot. Pivot A → wing 1 is C; pivot B → wing 2 is C; pivot C → itself. So a cell seeing the pivot and both wings can't be C."
        )
        Technique.FORCING_CONTRADICTION -> t(
            "Vũ khí cho đề Bậc thầy. Chọn một ô ít ứng viên, giả sử nó là số v, rồi chỉ điền những gì BẮT BUỘC (ô chỉ còn 1 số, số chỉ còn 1 chỗ). Nếu tới lúc có ô không còn số nào điền được, hoặc một nhóm không còn chỗ cho một số → giả sử ban đầu sai, ô đó không thể là v. Đây không phải đoán mò: đó là chứng minh bằng phản chứng.",
            "The tool for Master puzzles. Pick a cell with few candidates, assume it is v, then fill in only what is FORCED (cells with one option, numbers with one spot). If some cell ends up with no option, or a group has no room for a number, the assumption was wrong: the cell can't be v. It isn't guessing — it's proof by contradiction."
        )
        Technique.FORCING_CELL -> t(
            "Chọn ô chỉ có 2–3 khả năng. Lần lượt giả sử từng khả năng và lần theo các hệ quả bắt buộc. Nếu mọi nhánh đều cho cùng một kết quả (vd. ô B = 9), thì kết quả đó chắc chắn đúng — dù chưa biết ô ban đầu là số nào.",
            "Pick a cell with only 2–3 options. Assume each in turn and follow the forced consequences. If every branch gives the same result (e.g. B = 9), that result is certain — even though you don't know the first cell yet."
        )
    }

    fun techniqueSpot(tech: Technique) = when (tech) {
        Technique.NAKED_SINGLE -> t("Bật ⚡ Tự ghi chú và tìm ô chỉ còn 1 số nhỏ. Thường gặp ở hàng/cột/khối đã gần đầy.",
            "Turn on ⚡ Auto notes and look for a cell with a single small number. Common in nearly full groups.")
        Technique.HIDDEN_SINGLE -> t("Quét từng số 1→9: với mỗi khối, tìm xem số đó còn đặt được ở mấy ô. Dùng 🎯 Ghi nhanh để tô sáng mọi ô có số đó.",
            "Scan numbers 1→9: for each box, count where that number can still go. 🎯 Quick fill highlights every copy of the number.")
        Technique.LOCKED_CANDIDATES -> t("Trong một khối, xem một số nhỏ có xếp thẳng hàng trên 1 hàng/cột không.",
            "Inside a box, check whether a small number lines up on a single row or column.")
        Technique.NAKED_PAIR -> t("Tìm 2 ô chỉ có 2 số nhỏ giống hệt nhau trong cùng hàng, cột hoặc khối.",
            "Look for two cells with the exact same two small numbers in one row, column or box.")
        Technique.HIDDEN_PAIR -> t("Đếm: số nào chỉ xuất hiện 2 lần trong một nhóm? Nếu có 2 số như vậy ở cùng 2 ô — đó là cặp ẩn.",
            "Count: which numbers appear only twice in a group? Two such numbers in the same two cells form a hidden pair.")
        Technique.NAKED_TRIPLE -> t("Tìm 3 ô có ít ứng viên (2–3 số) mà gộp lại chỉ có 3 số khác nhau.",
            "Find three cells with few candidates (2–3) whose union is only three numbers.")
        Technique.HIDDEN_TRIPLE -> t("Tìm 3 số mà mỗi số chỉ còn 2–3 chỗ trong nhóm, và các chỗ đó trùng nhau trong 3 ô.",
            "Find three numbers that each have 2–3 spots in a group, all within the same three cells.")
        Technique.X_WING -> t("Chọn 1 số, tìm các hàng mà số đó chỉ có đúng 2 chỗ. Hai hàng như vậy có cùng cặp cột → X-Wing.",
            "Pick a number and find rows where it has exactly two spots. Two such rows on the same pair of columns → X-Wing.")
        Technique.XY_WING -> t("Bắt đầu từ một ô 2 ứng viên làm trục, tìm 2 ô 2 ứng viên quanh nó chia sẻ mỗi bên 1 số và cùng có chung số thứ ba.",
            "Start from a two-candidate cell as pivot; find two nearby two-candidate cells each sharing one of its numbers and a common third number.")
        Technique.SWORDFISH -> t("Như X-Wing nhưng xét 3 hàng: các vị trí của số đó trong 3 hàng chỉ dùng tổng cộng 3 cột.",
            "Like an X-Wing over three rows: the number's spots in those rows use only three columns in total.")
        Technique.XYZ_WING -> t("Tìm ô 3 ứng viên làm trục, cạnh đó 2 ô 2 ứng viên là \"tập con\" của trục và chung một số.",
            "Find a three-candidate pivot with two nearby two-candidate cells that are subsets of it and share one number.")
        Technique.FORCING_CONTRADICTION -> t("Bật ⚡ Tự ghi chú, chọn ô chỉ có 2 số, thử từng số trong đầu (hoặc ghi ra giấy) và lần theo các ô bị ép.",
            "Turn on ⚡ Auto notes, pick a two-candidate cell, try each number in your head (or on paper) and follow the forced cells.")
        Technique.FORCING_CELL -> t("Với ô 2 khả năng, đi hết cả 2 nhánh và so sánh: ô nào nhận cùng một số ở cả 2 nhánh?",
            "For a two-option cell, walk both branches and compare: which cell gets the same number in both?")
    }

    val beyondTitle = t("Khi mọi kỹ thuật đều bế tắc", "When every technique is stuck")
    val beyondText = t(
        "Chuỗi mâu thuẫn (cùng biến thể \"ép 2 nhánh\" mà 💡 Gợi ý dùng khi cần) giải được hầu hết đề Bậc thầy. Một số ít đề cực khó cần chuỗi lồng nhiều tầng — khi đó 💡 Gợi ý sẽ mở đáp án 1 ô.",
        "Contradiction chains (plus the two-branch variant 💡 Hint uses when needed) crack almost every Master puzzle. A few extreme ones need nested chains — then 💡 Hint reveals one cell."
    )

    // ---------------- Hướng dẫn cho người mới ----------------
    val tutorialTitle = t("Hướng dẫn cho người mới", "Beginner tutorial")
    val tutorialDesc = t("Học cách chơi qua ${Tutorial.STEPS} bước đơn giản", "Learn to play in ${Tutorial.STEPS} easy steps")
    val tutorialMode = t("🎓 Hướng dẫn", "🎓 Tutorial")
    fun tutorialStepOf(step: Int) = t("Bước ${step + 1}/${Tutorial.STEPS}", "Step ${step + 1}/${Tutorial.STEPS}")
    val tutorialIntro = t(
        "Mỗi hàng, cột và khối 3×3 phải có đủ số 1–9. Ta sẽ tìm những ô chỉ còn đúng 1 số có thể điền.",
        "Every row, column and 3×3 box needs 1–9. We'll find cells where only one number can go."
    )
    fun tutorialTapCell(cellName: String) = t(
        "Chạm vào ô $cellName đang nhấp nháy màu xanh.",
        "Tap cell $cellName, the one glowing green."
    )
    val tutorialPickNumber = t("Số nào còn thiếu? Bấm số đó ở bàn phím bên dưới.", "Which number is missing? Tap it on the keypad below.")
    fun tutorialReason(r: Tutorial.Reason): String {
        val present = digits(r.present)
        return when (r.kind) {
            Tutorial.Kind.ROW, Tutorial.Kind.COL, Tutorial.Kind.BOX -> {
                val h = house(r.houses[0])
                t("${h.replaceFirstChar { it.uppercase() }} đã có 8 số: $present. Chỉ còn thiếu đúng 1 số!",
                    "${h.replaceFirstChar { it.uppercase() }} already has 8 numbers: $present. Only one is missing!")
            }
            Tutorial.Kind.ALL -> t(
                "Không nhóm nào đủ 8 số, nên hãy gộp lại: các số đã có ở ${house(r.houses[0])}, " +
                    "${house(r.houses[1])} và ${house(r.houses[2])} là $present. Chỉ 1 số chưa xuất hiện!",
                "No single group has 8 numbers, so combine them: ${house(r.houses[0])}, ${house(r.houses[1])} " +
                    "and ${house(r.houses[2])} together contain $present. Only one number is left!"
            )
        }
    }
    fun tutorialWrong(v: Int, houses: List<House>) = t(
        "Chưa đúng: số $v đã có ở ${houses.joinToString(" và ") { house(it) }} (ô tô đỏ). Thử số khác nhé!",
        "Not quite: $v is already in ${houses.joinToString(" and ") { house(it) }} (red cells). Try another!"
    )
    val tutorialCorrect = t("✅ Chính xác!", "✅ Correct!")
    val tutorialDoneTitle = t("🎓 Bạn đã biết chơi Sudoku!", "🎓 You know how to play!")
    val tutorialDoneDesc = t(
        "Bạn vừa giải xong bàn cờ chỉ bằng cách tìm ô còn đúng 1 số. Đó là kỹ thuật quan trọng nhất. Thử một ván Dễ thật nhé!",
        "You solved the board just by finding cells with only one option — the most important technique. Try a real Easy game!"
    )
    val playEasy = t("▶ Chơi ván Dễ", "▶ Play Easy")

    // Tạm dừng
    val paused = t("Tạm dừng", "Paused")
    val resume = t("Tiếp tục", "Resume")

    // Hiệu ứng
    val newBestTime = t("THỜI GIAN MỚI NHANH NHẤT!", "NEW BEST TIME!")
    val missionDone = t("Nhiệm vụ hoàn thành", "Mission complete")
    val wrong = t("Sai rồi!", "Wrong!")

    // Kết thúc ván
    val winTitle = t("🎉 Xuất sắc!", "🎉 Excellent!")
    val gameOverTitle = t("Hết lượt sai!", "Out of mistakes!")
    fun gameOverDesc(max: Int) = t("Bạn đã sai $max lần.", "You made $max mistakes.")
    val secondChance = t("📺  Cơ hội thứ hai", "📺  Second chance")
    val playAgain = t("Ván mới", "New game")
    val home = t("Trang chủ", "Home")
    // Dòng thưởng theo số lượt sai còn lại (0 lỗi = không sai lần nào)
    fun mistakeBonus(mistakes: Int) =
        if (mistakes == 0) t("Không sai lần nào", "No mistakes")
        else t("Chỉ sai $mistakes lần", "Only $mistakes mistake" + if (mistakes > 1) "s" else "")
    val bestScore = t("Điểm cao nhất", "Best score")
    val newBestScore = t("KỶ LỤC ĐIỂM MỚI!", "NEW HIGH SCORE!")
    val timeBonus = t("Thưởng thời gian", "Time bonus")

    // ---------------- Bảng xếp hạng thế giới ----------------
    val leaderboardTitle = t("Bảng xếp hạng", "Leaderboard")
    val leaderboardDesc = t("So tài với người chơi toàn thế giới", "Compete with players worldwide")
    val todayTab = t("Hôm nay", "Today")
    val yourName = t("Tên của bạn", "Your name")
    val rename = t("Đổi tên", "Rename")
    val save = t("Lưu", "Save")
    val cancel = t("Hủy", "Cancel")
    val retry = t("Thử lại", "Retry")
    val you = t("Bạn", "You")
    fun yourRank(rank: Long) = t("Hạng của bạn: #$rank", "Your rank: #$rank")
    val notRankedClassic = t("Thắng một ván độ khó này để có tên trên bảng", "Win a game at this level to get on the board")
    val notRankedDaily = t("Giải Thử thách ngày hôm nay để có tên trên bảng", "Solve today's challenge to get on the board")
    val boardEmpty = t("Chưa có ai trên bảng. Hãy là người đầu tiên!", "No one here yet. Be the first!")
    val boardOffline = t("Không tải được bảng xếp hạng. Kiểm tra kết nối mạng.", "Couldn't load the leaderboard. Check your connection.")
    val boardDisabled = t("Bảng xếp hạng chưa sẵn sàng trong phiên bản này.", "The leaderboard isn't available in this version.")
    // Cập nhật trong app
    val updateAvailable = t("Có bản mới!", "New version!")
    val updateAvailableDesc = t("Tải ngầm, vẫn chơi được", "Keep playing while it downloads")
    fun updateDownloading(percent: Int) = t("Đang tải… $percent%", "Downloading… $percent%")
    val updateReady = t("Đã tải xong", "Update ready")
    val updateReadyDesc = t("Ván đang chơi được giữ nguyên", "Your game is saved")
    val update = t("Cập nhật", "Update")
    val restart = t("Khởi động lại", "Restart")
    val later = t("Để sau", "Later")
    val boardNote = t(
        "Chỉ tính ván chơi đề của app. Đề tự nhập, đề quét và hướng dẫn không được tính.",
        "Only the app's own puzzles count. Custom, scanned and tutorial games don't."
    )
}
