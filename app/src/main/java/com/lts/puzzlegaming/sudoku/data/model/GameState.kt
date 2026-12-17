package com.lts.puzzlegaming.sudoku.data.model

import com.lts.puzzlegaming.sudoku.logic.HintStep
import com.lts.puzzlegaming.sudoku.logic.SudokuEngine
import com.lts.puzzlegaming.sudoku.logic.Tutorial

data class GameState(
    val currentScreen: Screen = Screen.HOME,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val mode: GameMode = GameMode.CLASSIC,
    val dailyDate: String = "", // yyyyMMdd của thử thách ngày (chỉ dùng khi mode = DAILY)
    val seed: Long = 0L,

    val givens: List<Int> = emptyList(),   // 81 ô, 0 = ô trống người chơi được điền
    val solution: List<Int> = emptyList(),
    val board: List<Int> = emptyList(),    // Giá trị hiện tại (gồm cả số cho sẵn)
    val notes: List<Int> = emptyList(),    // Bitmask ghi chú cho từng ô (bit 1..9)

    val selected: Int = -1,
    val notesMode: Boolean = false,
    val quickDigit: Int = 0,          // Số đang chọn ở chế độ Ghi nhanh (0 = chưa chọn)
    val tutorialWrong: Int = 0,       // Hướng dẫn: số sai người chơi vừa chọn (để giải thích vì sao sai)
    val autoNotesOn: Boolean = false, // Nút "Tự ghi chú": true = đã điền đủ, lần bấm sau sẽ xóa hết ghi chú

    val mistakes: Int = 0,
    val hintsLeft: Int = GameRules.START_HINTS,
    val hintsUsed: Int = 0,
    val elapsedSec: Long = 0,
    val score: Long = 0,
    val bestScore: Long = 0,
    val bestTime: Long = 0,                // Thời gian nhanh nhất của độ khó này lúc bắt đầu ván (0 = chưa có)

    // Kết quả khi thắng
    val newBestTime: Boolean = false,
    val newBestScore: Boolean = false,
    val timeBonus: Long = 0,
    val noMistakeBonus: Long = 0,

    val flashCells: Set<Int> = emptySet(), // Các ô đang lóe sáng vì vừa hoàn thành hàng / cột / khối
    val canUndo: Boolean = false,
    val reviveUsed: Boolean = false,

    // Tự nhập đề: bước 1 người chơi điền các số cho trước, xác nhận hợp lệ mới bắt đầu giải
    val isSetup: Boolean = false,
    val setupResult: SetupResult? = null, // Hộp thoại kết quả kiểm tra đề
    val setupConflicts: Set<Int> = emptySet(),
    val scannedCells: Set<Int> = emptySet(), // Ô điền từ ảnh quét, tô màu để người chơi soát lại
    val scanUnreadable: Set<Int> = emptySet(), // Ô ảnh có số nhưng không đọc ra được → người chơi tự điền

    val isLoading: Boolean = false,
    val isAutoFilling: Boolean = false, // Đang tự điền các ô cuối → khóa thao tác
    val smartHint: SmartHint? = null,   // Gợi ý thông minh đang hiển thị (khóa thao tác tới khi đóng / áp dụng)
    val isPaused: Boolean = false,
    val isWon: Boolean = false,
    val isGameOver: Boolean = false
) {
    val hasBoard: Boolean get() = board.size == SudokuEngine.CELLS
    val inProgress: Boolean get() = hasBoard && !isWon && !isGameOver
    val isFinished: Boolean get() = isWon || isGameOver
    val isTutorial: Boolean get() = mode == GameMode.TUTORIAL
    // Bước hướng dẫn hiện tại (-1 nếu không phải hướng dẫn hoặc đã xong)
    val tutorialStep: Int get() = if (isTutorial && hasBoard) Tutorial.stepOf(board) else -1
    val tutorialCell: Int get() = tutorialStep.let { if (it >= 0) Tutorial.ORDER[it] else -1 }

    fun isGiven(i: Int) = givens[i] != 0
    // Lúc nhập đề chưa có lời giải → chỉ báo đỏ các ô bị trùng
    fun isWrong(i: Int) = if (isSetup) i in setupConflicts else board[i] != 0 && board[i] != solution[i]

    // Số lần mỗi chữ số đã được điền đúng (để làm mờ phím số đã đủ 9)
    fun placedCount(v: Int): Int =
        if (isSetup) board.count { it == v } else board.indices.count { board[it] == v && solution[it] == v }
}

/**
 * Gợi ý thông minh, hiển thị 2 nấc: chỉ vùng cần nhìn → (bấm Xem chi tiết) lời giải thích đầy đủ.
 * Đúng một trong ba trường hợp:
 * - wrongCell ≥ 0: có ô đang điền sai, chỉ ra ô đó trước
 * - step != null: bước suy luận tiếp theo (điền số hoặc loại ứng viên)
 * - revealCell ≥ 0: kỹ thuật cơ bản đều bế tắc → mở đáp án 1 ô
 */
data class SmartHint(
    val step: HintStep? = null,
    val wrongCell: Int = -1,
    val revealCell: Int = -1,
    val detailed: Boolean = false
)

enum class SetupResult { SUCCESS, CONFLICT, TOO_FEW, NO_SOLUTION, MULTIPLE_SOLUTIONS, ALREADY_SOLVED }

data class Settings(
    val isSoundEnabled: Boolean = true,
    val isHapticEnabled: Boolean = true,
    val isVietnamese: Boolean = true,
    val themeIndex: Int = 0,
    val autoRemoveNotes: Boolean = true,
    val highlightSame: Boolean = true,
    val autoFill: Boolean = true,
    val quickInput: Boolean = false // Ghi nhanh: chọn số trước, chạm ô nào điền ngay ô đó
)

// Ảnh chụp bàn cờ cho nút Hoàn tác (không hoàn tác số lỗi; hoàn tác cả điểm để không "cày" điểm lại)
data class BoardSnapshot(
    val board: List<Int>,
    val notes: List<Int>,
    val selected: Int,
    val score: Long,
    val autoNotesOn: Boolean
)

fun formatTime(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
