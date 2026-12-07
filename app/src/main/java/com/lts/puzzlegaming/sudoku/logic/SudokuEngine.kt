package com.lts.puzzlegaming.sudoku.logic

import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import kotlin.random.Random

// Một đề Sudoku: đề bài (0 = ô trống) và lời giải duy nhất
class Puzzle(val givens: IntArray, val solution: IntArray)

// Kết quả kiểm tra đề do người chơi tự nhập
sealed class CustomCheck {
    data class Valid(val solution: IntArray) : CustomCheck()
    data class Conflict(val cells: Set<Int>) : CustomCheck() // Có số trùng hàng / cột / khối
    data class TooFew(val clues: Int) : CustomCheck()        // Ít hơn 17 số thì không thể có lời giải duy nhất
    data object NoSolution : CustomCheck()
    data object MultipleSolutions : CustomCheck()
}

object SudokuEngine {
    const val SIZE = 9
    const val CELLS = 81
    private const val ALL = 0x3FE // Bit 1..9

    fun row(i: Int) = i / SIZE
    fun col(i: Int) = i % SIZE
    fun box(i: Int) = (row(i) / 3) * 3 + col(i) / 3

    // Các ô cùng hàng / cột / khối với ô i (không gồm chính nó)
    private val peerTable: Array<IntArray> = Array(CELLS) { i ->
        (0 until CELLS).filter { j ->
            j != i && (row(j) == row(i) || col(j) == col(i) || box(j) == box(i))
        }.toIntArray()
    }

    fun peers(i: Int): IntArray = peerTable[i]

    fun rowCells(r: Int) = IntArray(SIZE) { r * SIZE + it }
    fun colCells(c: Int) = IntArray(SIZE) { it * SIZE + c }
    fun boxCells(b: Int) = IntArray(SIZE) { k -> ((b / 3) * 3 + k / 3) * SIZE + (b % 3) * 3 + k % 3 }

    // Bitmask (bit 1..9) các số còn đặt được vào ô i theo các số đang có trên bàn
    fun candidates(board: List<Int>, i: Int): Int =
        ALL and peerTable[i].fold(0) { acc, p -> acc or (1 shl board[p]) }.inv()

    // Đặt được số v vào ô i mà không trùng hàng / cột / khối?
    fun isValid(board: IntArray, i: Int, v: Int): Boolean = peerTable[i].none { board[it] == v }

    /**
     * Sinh đề theo seed (cùng seed → cùng đề, dùng cho thử thách ngày).
     * 1. Tạo lưới đầy đủ ngẫu nhiên bằng quay lui.
     * 2. Đục lỗ từng cặp ô đối xứng tâm, chỉ giữ lại khi đề vẫn còn đúng 1 lời giải.
     */
    fun generate(difficulty: Difficulty, seed: Long): Puzzle {
        val rnd = Random(seed)
        // Sinh thử nhiều lần, lấy đề đầu tiên có cấp kỹ thuật đúng độ khó.
        // Không tìm được thì lấy đề gần nhất (cấp gần khoảng nhất, rồi điểm khó cao nhất).
        var best: Puzzle? = null
        var bestDistance = Int.MAX_VALUE
        var bestScore = -1
        repeat(difficulty.attempts) {
            val p = generateOnce(difficulty.clues, difficulty.symmetric, rnd)
            val g = SudokuGrader.grade(p.givens)
            val distance = when {
                g.level < difficulty.minLevel -> difficulty.minLevel - g.level
                g.level > difficulty.maxLevel -> g.level - difficulty.maxLevel
                else -> return p
            }
            if (distance < bestDistance || (distance == bestDistance && g.score > bestScore)) {
                best = p
                bestDistance = distance
                bestScore = g.score
            }
        }
        return best!!
    }

    // Một lần sinh đề: lưới đầy đủ ngẫu nhiên rồi đục lỗ tới khi còn targetClues số (hoặc không xóa thêm được)
    fun generateOnce(targetClues: Int, symmetric: Boolean, rnd: Random): Puzzle {
        val solution = Search(IntArray(CELLS), rnd).also { it.run(1) }.firstSolution!!
        val givens = solution.copyOf()
        var clues = CELLS
        val order = if (symmetric) (0..CELLS / 2).shuffled(rnd) else (0 until CELLS).shuffled(rnd)
        for (i in order) {
            if (clues <= targetClues) break
            val j = if (symmetric) CELLS - 1 - i else i
            val backupI = givens[i]
            val backupJ = givens[j]
            givens[i] = 0
            givens[j] = 0
            if (countSolutions(givens, 2) == 1) {
                clues -= if (i == j) 1 else 2
            } else {
                givens[i] = backupI
                givens[j] = backupJ
            }
        }
        return Puzzle(givens, solution)
    }

    // Đếm số lời giải, dừng sớm khi đạt limit
    fun countSolutions(grid: IntArray, limit: Int = 2): Int = Search(grid, null).run(limit)

    fun solve(grid: IntArray): IntArray? = Search(grid, null).let { if (it.run(1) == 1) it.firstSolution else null }

    /**
     * Thứ tự tự động điền các ô cuối: chỉ khi còn ≤ maxCells ô chưa đúng VÀ có thể điền hết
     * bằng cách lặp lại "ô chỉ còn 1 khả năng" (tính từ các số đã đúng, bỏ qua số điền sai).
     * Trả về null nếu chưa đủ điều kiện.
     */
    fun autoFillOrder(board: List<Int>, solution: List<Int>, maxCells: Int): List<Int>? {
        val g = IntArray(CELLS) { if (board[it] == solution[it]) board[it] else 0 }
        val remaining = (0 until CELLS).filter { g[it] == 0 }.toMutableList()
        if (remaining.isEmpty() || remaining.size > maxCells) return null
        val order = mutableListOf<Int>()
        while (remaining.isNotEmpty()) {
            val next = remaining.firstOrNull { i ->
                val used = peerTable[i].fold(0) { acc, p -> acc or (1 shl g[p]) }
                (ALL and used.inv()).countOneBits() == 1
            } ?: return null
            g[next] = solution[next]
            remaining.remove(next)
            order += next
        }
        return order
    }

    // Các ô có số bị trùng với một ô khác cùng hàng / cột / khối
    fun conflicts(board: List<Int>): Set<Int> =
        board.indices.filter { i -> board[i] != 0 && peerTable[i].any { board[it] == board[i] } }.toSet()

    /**
     * Đề hợp lệ khi: không có số trùng, đủ ít nhất 17 số,
     * giải được và chỉ có đúng 1 lời giải.
     */
    fun checkCustom(givens: List<Int>): CustomCheck {
        val conflicts = conflicts(givens)
        if (conflicts.isNotEmpty()) return CustomCheck.Conflict(conflicts)
        val clues = givens.count { it != 0 }
        if (clues < MIN_CLUES) return CustomCheck.TooFew(clues)
        val search = Search(givens.toIntArray(), null)
        return when (search.run(2)) {
            0 -> CustomCheck.NoSolution
            1 -> CustomCheck.Valid(search.firstSolution!!)
            else -> CustomCheck.MultipleSolutions
        }
    }

    // Phân loại độ khó của đề tự nhập theo kỹ thuật cần dùng
    fun difficultyOf(givens: IntArray): Difficulty {
        val clues = givens.count { it != 0 }
        return when (SudokuGrader.grade(givens).level) {
            1 -> if (clues >= 36) Difficulty.EASY else Difficulty.MEDIUM
            2 -> Difficulty.HARD
            3, 4 -> Difficulty.EXPERT
            else -> Difficulty.MASTER
        }
    }

    const val MIN_CLUES = 17

    // Quay lui với bitmask + chọn ô ít ứng viên nhất (MRV)
    private class Search(grid: IntArray, private val rnd: Random?) {
        private val g = grid.copyOf()
        private val rows = IntArray(SIZE)
        private val cols = IntArray(SIZE)
        private val boxes = IntArray(SIZE)
        private var valid = true
        private var count = 0
        private var limit = 1
        var firstSolution: IntArray? = null

        init {
            for (i in 0 until CELLS) {
                val v = g[i]
                if (v == 0) continue
                val bit = 1 shl v
                if ((rows[row(i)] or cols[col(i)] or boxes[box(i)]) and bit != 0) valid = false
                toggle(i, bit)
            }
        }

        private fun toggle(i: Int, bit: Int) {
            rows[row(i)] = rows[row(i)] xor bit
            cols[col(i)] = cols[col(i)] xor bit
            boxes[box(i)] = boxes[box(i)] xor bit
        }

        fun run(limit: Int): Int {
            if (!valid) return 0
            this.limit = limit
            dfs()
            return count
        }

        private fun dfs() {
            var best = -1
            var bestMask = 0
            var bestCount = 10
            for (i in 0 until CELLS) {
                if (g[i] != 0) continue
                val mask = ALL and (rows[row(i)] or cols[col(i)] or boxes[box(i)]).inv()
                val n = mask.countOneBits()
                if (n < bestCount) {
                    best = i
                    bestMask = mask
                    bestCount = n
                    if (n <= 1) break
                }
            }
            if (best == -1) {
                count++
                if (firstSolution == null) firstSolution = g.copyOf()
                return
            }
            if (bestCount == 0) return

            val values = (1..SIZE).filter { bestMask and (1 shl it) != 0 }
            for (v in if (rnd != null) values.shuffled(rnd) else values) {
                val bit = 1 shl v
                g[best] = v
                toggle(best, bit)
                dfs()
                toggle(best, bit)
                g[best] = 0
                if (count >= limit) return
            }
        }
    }
}
