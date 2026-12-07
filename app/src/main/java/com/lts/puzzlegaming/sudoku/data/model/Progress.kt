package com.lts.puzzlegaming.sudoku.data.model

enum class MissionType(
    val target: Int,
    val textVN: String,
    val textEN: String
) {
    WIN_GAMES(2, "Thắng 2 ván", "Win 2 games"),
    WIN_HARD(1, "Thắng 1 ván Khó trở lên", "Win 1 Hard+ game"),
    NO_MISTAKE(1, "Thắng 1 ván không sai lần nào", "Win 1 game with no mistakes"),
    NO_HINT(1, "Thắng 1 ván không dùng gợi ý", "Win 1 game without hints"),
    FAST_WIN(1, "Thắng 1 ván dưới 10 phút", "Win 1 game in under 10 min"),
    FILL_CELLS(120, "Điền đúng 120 ô", "Fill 120 cells correctly"),
    COMPLETE_UNITS(30, "Hoàn thành 30 hàng/cột/khối", "Complete 30 rows/cols/boxes"),
    DAILY(1, "Giải thử thách hôm nay", "Solve today's challenge");

    companion object {
        const val STARS_PER_MISSION = 2
        const val FAST_WIN_SECONDS = 600L
    }
}

data class MissionProgress(val type: MissionType, val progress: Int) {
    val done: Boolean get() = progress >= type.target
}

class BoardTheme(
    val nameVN: String,
    val nameEN: String,
    val starsRequired: Int,
    val backgroundTop: Long,
    val backgroundBottom: Long,
    val board: Long,       // Nền bàn cờ
    val line: Long,        // Đường kẻ đậm (khối 3x3)
    val given: Long,       // Màu số cho sẵn
    val input: Long,       // Màu số người chơi điền
    val accent: Long,      // Ô đang chọn
    val related: Long,     // Hàng / cột / khối liên quan
    val same: Long         // Ô có cùng số với ô đang chọn
)

val BoardThemes = listOf(
    BoardTheme(
        "Cổ điển", "Classic", 0,
        0xFF1B2140, 0xFF0F1226,
        board = 0xFFFDFDFE, line = 0xFF2B3467, given = 0xFF1E2140, input = 0xFF3D5AFE,
        accent = 0xFFBBDEFB, related = 0xFFE8EEF9, same = 0xFFC5CAE9
    ),
    BoardTheme(
        "Đêm", "Night", 6,
        0xFF101418, 0xFF05070A,
        board = 0xFF1E242C, line = 0xFF7C8B9C, given = 0xFFE6EDF3, input = 0xFF4FC3F7,
        accent = 0xFF2E4A66, related = 0xFF262E38, same = 0xFF35506B
    ),
    BoardTheme(
        "Giấy cũ", "Paper", 15,
        0xFF3E2F23, 0xFF22180F,
        board = 0xFFFAF3E3, line = 0xFF6D4C41, given = 0xFF3E2723, input = 0xFFD84315,
        accent = 0xFFFFE0B2, related = 0xFFF3E6CB, same = 0xFFFFCC80
    )
)
