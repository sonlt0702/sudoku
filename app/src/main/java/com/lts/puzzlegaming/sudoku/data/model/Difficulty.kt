package com.lts.puzzlegaming.sudoku.data.model

/**
 * Độ khó được quyết định chủ yếu bởi KỸ THUẬT cần dùng để giải (xem SudokuGrader),
 * số ô cho sẵn chỉ là mục tiêu phụ.
 */
enum class Difficulty(
    val clues: Int,         // Số ô cho sẵn mục tiêu (càng ít càng khó)
    val cellPoints: Int,    // Điểm cho mỗi ô điền đúng
    val minLevel: Int,      // Cấp kỹ thuật khó nhất phải dùng (1..4, Grade.STUCK = 6: kỹ thuật cơ bản bế tắc)
    val maxLevel: Int,
    val symmetric: Boolean, // Đục lỗ đối xứng tâm (đẹp mắt nhưng không xuống được dưới ~27 số)
    val attempts: Int       // Số lần sinh thử tối đa để tìm đề đúng cấp độ
) {
    EASY(38, 50, 1, 1, true, 10),
    MEDIUM(30, 80, 1, 2, true, 10),
    HARD(26, 120, 2, 2, true, 100),
    EXPERT(22, 160, 3, 4, false, 80),
    MASTER(17, 250, 6, 6, false, 60)
}

enum class GameMode { CLASSIC, DAILY, CUSTOM, TUTORIAL }

enum class Screen { HOME, GAME, STRATEGY, LEADERBOARD }

object GameRules {
    const val MAX_MISTAKES = 3
    const val START_HINTS = 3
    const val HINTS_PER_AD = 3            // Gợi ý nhận được sau mỗi video có thưởng
    const val STARS_PER_HINT = 1          // Số sao đổi được 1 gợi ý
    const val UNIT_BONUS = 100L           // Hoàn thành 1 hàng / cột / khối
    // Thưởng khi thắng theo số lượt sai còn lại: còn đủ 3 lượt (không sai) 6000, còn 2 lượt 3000, còn 1 lượt 1000
    fun mistakeBonus(mistakes: Int): Long = when (MAX_MISTAKES - mistakes) {
        3 -> 6000L
        2 -> 3000L
        1 -> 1000L
        else -> 0L
    }
    const val TIME_BONUS_SECONDS = 1200L  // Thưởng thời gian: (20 phút - thời gian chơi) x hệ số
    const val TIME_BONUS_PER_SECOND = 2L
    const val MAX_UNDO = 50
    const val AUTO_FILL_MAX_CELLS = 10    // Tự điền khi chỉ còn tối đa ngần này ô và đều hiển nhiên
    const val AUTO_FILL_START_MS = 600L   // Chờ trước khi bắt đầu tự điền
    const val AUTO_FILL_FOCUS_MS = 300L   // Chọn sáng ô sắp điền
    const val AUTO_FILL_STEP_MS = 450L    // Nghỉ sau khi điền, trước khi sang ô kế tiếp
    val DAILY_DIFFICULTY = Difficulty.MEDIUM
}
