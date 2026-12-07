package com.lts.puzzlegaming.sudoku.logic

enum class StrategyLevel { BEGINNER, INTERMEDIATE, ADVANCED, EXPERT, MASTER }

/**
 * Một bài học kỹ thuật: thế cờ ví dụ (chỉ có số, ghi chú = toàn bộ ứng viên) mà ở đó
 * bước suy luận tiếp theo đúng là kỹ thuật này. SudokuEngineTest kiểm tra điều đó cho mọi bài.
 */
class Strategy(val technique: Technique, val level: StrategyLevel, private val example: String) {
    val board: List<Int> by lazy { example.map { it.digitToInt() } }
    val solution: List<Int> by lazy { SudokuEngine.solve(board.toIntArray())!!.toList() }
    val candidates: List<Int> by lazy {
        board.indices.map { if (board[it] == 0) SudokuEngine.candidates(board, it) else 0 }
    }
    val step: HintStep by lazy { SudokuGrader.nextStep(board, solution, List(81) { 0 })!! }
}

object Strategies {
    // Ví dụ được tìm bằng cách sinh đề rồi chạy bộ gợi ý tới đúng bước dùng kỹ thuật cần dạy
    val ALL: List<Strategy> = listOf(
        Strategy(Technique.NAKED_SINGLE, StrategyLevel.BEGINNER,
            "079080200800003100050900000000006700000048029000300041601000800097000500004020000"),
        Strategy(Technique.HIDDEN_SINGLE, StrategyLevel.BEGINNER,
            "079080200800003100050900400000006700000048329000300641601000800097000500004020900"),
        Strategy(Technique.LOCKED_CANDIDATES, StrategyLevel.INTERMEDIATE,
            "079080206802003190050902400000206700000048329028300641631000872297831564584627913"),
        Strategy(Technique.NAKED_PAIR, StrategyLevel.ADVANCED,
            "325400080189000340674000052760050094450007020290104500037041260546023010012000400"),
        Strategy(Technique.HIDDEN_PAIR, StrategyLevel.ADVANCED,
            "060854123315279040824613000070102005001506700500987001003098010100065380000321000"),
        Strategy(Technique.NAKED_TRIPLE, StrategyLevel.ADVANCED,
            "615048000384079000729065804247913586836457090591826007902034008103082000478091003"),
        Strategy(Technique.HIDDEN_TRIPLE, StrategyLevel.ADVANCED,
            "741295683083761040650483107014806000860009401530140068405008300306000804128004070"),
        Strategy(Technique.X_WING, StrategyLevel.EXPERT,
            "400208900083000240602043080230807400740002008068030002310720854804310020020080000"),
        Strategy(Technique.XY_WING, StrategyLevel.EXPERT,
            "602009803007000620843526917081045296020600170060200300138904062400802031200100489"),
        Strategy(Technique.SWORDFISH, StrategyLevel.EXPERT,
            "350004627602070905090256130186732459275009863934568712503607200020085306869020570"),
        Strategy(Technique.XYZ_WING, StrategyLevel.EXPERT,
            "000132040010607300000085601021354006004769100607821400000003017740018063103276804"),
        Strategy(Technique.FORCING_CONTRADICTION, StrategyLevel.MASTER,
            "436987521002156043105243609821534006040869152569721004018472065200615408654398217")
    )

    // Kỹ thuật dự phòng, hiếm khi là bước dễ nhất nên không có bài học riêng
    val NO_LESSON = setOf(Technique.FORCING_CELL)
}
