package com.lts.puzzlegaming.sudoku.logic

/**
 * Ván hướng dẫn cho người mới: một lời giải cố định, đục ít ô, và thứ tự điền sao cho
 * ở mỗi bước ô cần điền luôn "chỉ còn đúng 1 số" — giải thích được bằng hàng, cột, khối
 * hoặc gộp cả ba. (SudokuEngineTest kiểm tra điều này cho mọi bước.)
 */
object Tutorial {
    val SOLUTION: List<Int> = (
        "534678912" + "672195348" + "198342567" +
            "859761423" + "426853791" + "713924856" +
            "961537284" + "287419635" + "345286179"
        ).map { it.digitToInt() }

    private fun cell(r: Int, c: Int) = r * 9 + c

    // Thứ tự các ô người chơi sẽ điền
    val ORDER: List<Int> = listOf(
        cell(0, 2), // Hàng 1 chỉ thiếu 1 ô
        cell(5, 2), // Cột C chỉ thiếu 1 ô
        cell(2, 0), // Khối 1 chỉ thiếu 1 ô
        cell(4, 4), // Gộp hàng + cột + khối
        cell(3, 3),
        cell(7, 4),
        cell(4, 1),
        cell(7, 0),
        cell(2, 5),
        cell(5, 6)
    )

    val GIVENS: List<Int> = SOLUTION.mapIndexed { i, v -> if (i in ORDER) 0 else v }

    val STEPS: Int get() = ORDER.size

    // Bước hiện tại = ô đầu tiên trong thứ tự chưa được điền (-1 = xong)
    fun stepOf(board: List<Int>): Int = ORDER.indexOfFirst { board[it] == 0 }

    enum class Kind { ROW, COL, BOX, ALL }

    /**
     * Lý do ô [cell] chỉ còn đúng 1 số:
     * - ROW / COL / BOX: nhóm đó đã có đủ 8 số, chỉ còn thiếu 1
     * - ALL: phải gộp số đã có ở hàng + cột + khối mới loại hết 8 số còn lại
     * houses: các nhóm cần nhìn; present: các số đã có trong những nhóm đó (bitmask bit 1..9)
     */
    class Reason(val kind: Kind, val houses: List<House>, val present: Int)

    fun reason(board: List<Int>, cell: Int): Reason {
        val row = House(HouseType.ROW, SudokuEngine.row(cell))
        val col = House(HouseType.COL, SudokuEngine.col(cell))
        val box = House(HouseType.BOX, SudokuEngine.box(cell))
        fun mask(h: House) = h.cells.fold(0) { acc, i -> if (board[i] != 0) acc or (1 shl board[i]) else acc }
        fun full(h: House) = h.cells.count { board[it] == 0 } == 1
        return when {
            full(row) -> Reason(Kind.ROW, listOf(row), mask(row))
            full(col) -> Reason(Kind.COL, listOf(col), mask(col))
            full(box) -> Reason(Kind.BOX, listOf(box), mask(box))
            else -> Reason(Kind.ALL, listOf(row, col, box), mask(row) or mask(col) or mask(box))
        }
    }

    // Các nhóm (của ô [cell]) đang chứa số [digit] — dùng để giải thích khi người chơi chọn sai
    fun housesContaining(board: List<Int>, cell: Int, digit: Int): List<House> =
        listOf(
            House(HouseType.ROW, SudokuEngine.row(cell)),
            House(HouseType.COL, SudokuEngine.col(cell)),
            House(HouseType.BOX, SudokuEngine.box(cell))
        ).filter { h -> h.cells.any { board[it] == digit } }
}
