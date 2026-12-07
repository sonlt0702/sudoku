package com.lts.puzzlegaming.sudoku.logic

import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuEngineTest {

    private fun assertValidSolution(grid: IntArray) {
        val units = (0 until 9).flatMap {
            listOf(SudokuEngine.rowCells(it), SudokuEngine.colCells(it), SudokuEngine.boxCells(it))
        }
        units.forEach { unit -> assertEquals((1..9).toSet(), unit.map { grid[it] }.toSet()) }
    }

    @Test
    fun generatedPuzzleHasUniqueSolutionMatchingGivens() {
        Difficulty.values().forEach { d ->
            val p = SudokuEngine.generate(d, seed = 42L + d.ordinal)
            assertValidSolution(p.solution)
            assertEquals(1, SudokuEngine.countSolutions(p.givens))
            for (i in 0 until 81) {
                if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
            }
            val level = SudokuGrader.grade(p.givens, p.solution).level
            assertTrue("$d ra đề cấp $level", level in d.minLevel..d.maxLevel)
        }
    }

    @Test
    fun graderRatesClassicPuzzleAsSinglesOnly() {
        assertEquals(1, SudokuGrader.grade(known.toIntArray()).level)
    }

    @Test
    fun graderGetsStuckOnAiEscargot() {
        val escargot = ("100007090030020008009600500005300900010080002" +
            "600004000300000010040000007007000300").map { it.digitToInt() }.toIntArray()
        val solution = SudokuEngine.solve(escargot)!!
        assertEquals(Grade.STUCK, SudokuGrader.grade(escargot, solution).level)
        assertEquals(Difficulty.MASTER, SudokuEngine.difficultyOf(escargot))
    }

    @Test
    fun graderNeverEliminatesTheTrueAnswer() {
        // grade(..., check) ném lỗi ngay nếu suy luận sai
        val rnd = kotlin.random.Random(7)
        repeat(200) {
            val p = SudokuEngine.generateOnce(17, symmetric = false, rnd = rnd)
            SudokuGrader.grade(p.givens, p.solution)
        }
    }

    @Test
    fun sameSeedGivesSamePuzzle() {
        val a = SudokuEngine.generate(Difficulty.MEDIUM, 20261027L)
        val b = SudokuEngine.generate(Difficulty.MEDIUM, 20261027L)
        assertArrayEquals(a.givens, b.givens)
        assertArrayEquals(a.solution, b.solution)
    }

    @Test
    fun solvesKnownPuzzle() {
        val puzzle = ("530070000600195000098000060800060003400803001" +
            "700020006060000280000419005000080079").map { it.digitToInt() }.toIntArray()
        val solution = SudokuEngine.solve(puzzle)
        assertNotNull(solution)
        assertValidSolution(solution!!)
        assertEquals(1, SudokuEngine.countSolutions(puzzle))
    }

    @Test
    fun conflictingGridHasNoSolution() {
        val grid = IntArray(81).apply { this[0] = 5; this[1] = 5 }
        assertEquals(0, SudokuEngine.countSolutions(grid))
        assertTrue(!SudokuEngine.isValid(IntArray(81).apply { this[0] = 5 }, 80 - 8 * 9, 5))
    }

    private val known = ("530070000600195000098000060800060003400803001" +
        "700020006060000280000419005000080079").map { it.digitToInt() }

    @Test
    fun customValidPuzzleIsAccepted() {
        val check = SudokuEngine.checkCustom(known)
        assertTrue(check is CustomCheck.Valid)
        assertValidSolution((check as CustomCheck.Valid).solution)
    }

    @Test
    fun customConflictIsReportedWithCells() {
        val board = known.toMutableList().apply { this[2] = 5 } // Trùng số 5 ở ô 0 cùng hàng
        val check = SudokuEngine.checkCustom(board)
        assertTrue(check is CustomCheck.Conflict)
        assertTrue((check as CustomCheck.Conflict).cells.containsAll(listOf(0, 2)))
    }

    @Test
    fun customTooFewClues() {
        val board = List(81) { if (it < 9) it + 1 else 0 }
        assertEquals(CustomCheck.TooFew(9), SudokuEngine.checkCustom(board))
    }

    @Test
    fun customMultipleSolutions() {
        // Chỉ giữ 2 hàng đầu của một lời giải (18 số): đủ số lượng nhưng có rất nhiều cách điền
        val solution = SudokuEngine.solve(known.toIntArray())!!
        val board = List(81) { if (it < 18) solution[it] else 0 }
        assertEquals(CustomCheck.MultipleSolutions, SudokuEngine.checkCustom(board))
    }

    @Test
    fun customNoSolution() {
        // Đề có lời giải duy nhất: điền vào ô trống một số sai nhưng không trùng trực tiếp → hết lời giải
        val solution = SudokuEngine.solve(known.toIntArray())!!
        val board = known.toMutableList()
        val (cell, wrong) = board.indices.filter { board[it] == 0 }.firstNotNullOf { i ->
            (1..9).firstOrNull { v -> v != solution[i] && SudokuEngine.isValid(board.toIntArray(), i, v) }?.let { i to it }
        }
        board[cell] = wrong
        assertEquals(CustomCheck.NoSolution, SudokuEngine.checkCustom(board))
    }

    @Test
    fun autoFillFillsLastObviousCells() {
        val solution = SudokuEngine.solve(known.toIntArray())!!.toList()
        val board = solution.toMutableList()
        val removed = listOf(0, 10, 20, 30, 40, 50, 60, 70)
        removed.forEach { board[it] = 0 }
        board[80] = if (solution[80] == 1) 2 else 1 // Số điền sai cũng được tự sửa
        val order = SudokuEngine.autoFillOrder(board, solution, 10)
        assertNotNull(order)
        assertEquals((removed + 80).toSet(), order!!.toSet())
    }

    @Test
    fun autoFillWaitsWhenTooManyCellsLeft() {
        val solution = SudokuEngine.solve(known.toIntArray())!!.toList()
        val board = solution.mapIndexed { i, v -> if (i < 11) 0 else v }
        assertEquals(null, SudokuEngine.autoFillOrder(board, solution, 10))
    }

    @Test
    fun autoFillSkipsCellsThatAreNotObvious() {
        // Hình chữ nhật "a b / b a" trong 2 khối: mỗi ô còn 2 khả năng → không ô nào hiển nhiên
        val rnd = kotlin.random.Random(3)
        var tested = false
        while (!tested) {
            val solution = SudokuEngine.generateOnce(81, symmetric = true, rnd = rnd).solution.toList()
            loop@ for (r1 in 0 until 9) for (r2 in r1 + 1 until 9) {
                if (r1 / 3 != r2 / 3) continue
                for (c1 in 0 until 9) for (c2 in c1 + 1 until 9) {
                    if (c1 / 3 == c2 / 3) continue
                    val a = solution[r1 * 9 + c1]
                    val b = solution[r1 * 9 + c2]
                    if (solution[r2 * 9 + c1] == b && solution[r2 * 9 + c2] == a) {
                        val board = solution.toMutableList()
                        listOf(r1 * 9 + c1, r1 * 9 + c2, r2 * 9 + c1, r2 * 9 + c2).forEach { board[it] = 0 }
                        assertEquals(null, SudokuEngine.autoFillOrder(board, solution, 10))
                        tested = true
                        break@loop
                    }
                }
            }
        }
    }

    @Test
    fun candidatesExcludeRowColumnAndBox() {
        // Ô (0,2) của đề chuẩn: hàng có 5,3,7 · cột có 8 · khối có 6,9,8 → còn 1,2,4
        val mask = SudokuEngine.candidates(known, 2)
        assertEquals(setOf(1, 2, 4), (1..9).filter { mask and (1 shl it) != 0 }.toSet())
        // Mọi ô trống: ứng viên luôn chứa đáp án đúng
        val solution = SudokuEngine.solve(known.toIntArray())!!
        for (i in 0 until 81) {
            if (known[i] == 0) assertTrue(SudokuEngine.candidates(known, i) and (1 shl solution[i]) != 0)
        }
    }

    @Test
    fun smartHintFindsCorrectFirstPlacement() {
        val solution = SudokuEngine.solve(known.toIntArray())!!.toList()
        val step = SudokuGrader.nextStep(known, solution, List(81) { 0 })
        assertNotNull(step)
        assertTrue(step!!.isPlacement)
        assertEquals(solution[step.placeCell], step.placeValue)
    }

    @Test
    fun followingSmartHintsSolvesPuzzlesWithoutMistakes() {
        // Mô phỏng người chơi bấm gợi ý rồi Áp dụng liên tục (giống GameViewModel.applyHint)
        val rnd = kotlin.random.Random(11)
        val seen = mutableSetOf<Technique>()
        repeat(40) {
            val p = SudokuEngine.generateOnce(22, symmetric = false, rnd = rnd)
            val solution = p.solution.toList()
            val board = p.givens.toMutableList()
            val notes = MutableList(81) { 0 }
            var guard = 0
            while (board != solution && guard++ < 500) {
                val step = SudokuGrader.nextStep(board, solution, notes) ?: break
                seen += step.technique
                if (step.isPlacement) {
                    assertEquals(solution[step.placeCell], step.placeValue)
                    board[step.placeCell] = step.placeValue
                    notes[step.placeCell] = 0
                } else {
                    assertTrue(step.eliminations.isNotEmpty())
                    for ((i, mask) in step.eliminations) {
                        assertTrue("Loại nhầm đáp án ô $i", mask and (1 shl solution[i]) == 0)
                    }
                    for (i in (step.patternCells + step.eliminations.keys).distinct()) {
                        if (board[i] == 0) notes[i] = step.candidates[i] and (step.eliminations[i] ?: 0).inv()
                    }
                }
            }
            assertTrue("Gợi ý bị lặp vô hạn", guard < 500)
        }
        // Phải dùng tới ít nhất vài kỹ thuật ngoài "đơn"
        assertTrue(seen.toString(), seen.any { it.level >= 2 })
    }

    @Test
    fun tutorialEveryStepIsASingleExplainedByItsReason() {
        assertValidSolution(Tutorial.SOLUTION.toIntArray())
        assertEquals(1, SudokuEngine.countSolutions(Tutorial.GIVENS.toIntArray()))
        val board = Tutorial.GIVENS.toMutableList()
        val kinds = mutableListOf<Tutorial.Kind>()
        for ((step, cell) in Tutorial.ORDER.withIndex()) {
            assertEquals(step, Tutorial.stepOf(board))
            // Ô cần điền chỉ còn đúng 1 khả năng, và đó là đáp án
            val cand = SudokuEngine.candidates(board, cell)
            assertEquals(1 shl Tutorial.SOLUTION[cell], cand)
            // Lý do đưa ra phải tự nó loại được 8 số còn lại
            val reason = Tutorial.reason(board, cell)
            assertEquals(0x3FE and (1 shl Tutorial.SOLUTION[cell]).inv(), reason.present)
            kinds += reason.kind
            // Mọi số sai đều chỉ ra được nhóm đang chứa nó
            for (v in 1..9) if (v != Tutorial.SOLUTION[cell]) {
                assertTrue(Tutorial.housesContaining(board, cell, v).isNotEmpty())
            }
            board[cell] = Tutorial.SOLUTION[cell]
        }
        assertEquals(-1, Tutorial.stepOf(board))
        // 4 bước đầu dạy đủ 4 kiểu: hàng, cột, khối, gộp cả ba
        assertEquals(
            listOf(Tutorial.Kind.ROW, Tutorial.Kind.COL, Tutorial.Kind.BOX, Tutorial.Kind.ALL),
            kinds.take(4)
        )
    }

    @Test
    fun everyStrategyExampleTeachesItsOwnTechnique() {
        assertEquals(Technique.values().toSet() - Strategies.NO_LESSON, Strategies.ALL.map { it.technique }.toSet())
        for (s in Strategies.ALL) {
            assertEquals(1, SudokuEngine.countSolutions(s.board.toIntArray()))
            assertEquals(s.technique.name, s.technique, s.step.technique)
            // Bước ví dụ phải đúng: điền đúng số / không loại nhầm đáp án
            if (s.step.isPlacement) {
                assertEquals(s.solution[s.step.placeCell], s.step.placeValue)
            } else {
                assertTrue(s.step.eliminations.isNotEmpty())
                for ((i, mask) in s.step.eliminations) assertTrue(mask and (1 shl s.solution[i]) == 0)
            }
        }
    }

    @Test
    fun smartHintsSolveMasterPuzzlesWithChainsAndNoMistakes() {
        // Đề Bậc thầy: kỹ thuật cơ bản bế tắc → gợi ý phải dùng chuỗi suy luận, và luôn đúng
        val usedChains = mutableSetOf<Technique>()
        for (seed in listOf(11L, 22L, 33L, 44L, 55L)) {
            val p = SudokuEngine.generate(Difficulty.MASTER, seed)
            assertEquals(Grade.STUCK, SudokuGrader.grade(p.givens).level)
            val sol = p.solution.toList()
            val board = p.givens.toMutableList()
            val notes = MutableList(81) { 0 }
            var guard = 0
            while (board != sol) {
                assertTrue("Lặp vô hạn", guard++ < 400)
                val s = SudokuGrader.nextStep(board, sol, notes)
                assertNotNull("Gợi ý bế tắc ở đề seed $seed", s)
                if (s!!.isChain) usedChains += s.technique
                if (s.isPlacement) {
                    assertEquals(sol[s.placeCell], s.placeValue)
                    board[s.placeCell] = s.placeValue
                    notes[s.placeCell] = 0
                } else {
                    for ((i, m) in s.eliminations) assertTrue("Loại nhầm ở ${s.technique}", m and (1 shl sol[i]) == 0)
                    for (i in 0 until 81) if (board[i] == 0) {
                        val c = if (notes[i] != 0) notes[i] else s.candidates[i]
                        notes[i] = c and (s.eliminations[i] ?: 0).inv()
                    }
                }
            }
        }
        assertTrue(usedChains.isNotEmpty())
    }

    @Test
    fun peersAreTwentyCells() {
        for (i in 0 until 81) assertEquals(20, SudokuEngine.peers(i).size)
    }
}
