package com.lts.puzzlegaming.sudoku.logic

// Các kỹ thuật giải kiểu "người", xếp theo cấp độ khó
enum class Technique(val level: Int, val weight: Int) {
    NAKED_SINGLE(1, 1),        // Ô chỉ còn 1 ứng viên
    HIDDEN_SINGLE(1, 2),       // Số chỉ đặt được ở 1 chỗ trong hàng / cột / khối
    LOCKED_CANDIDATES(2, 5),   // Pointing / Claiming
    NAKED_PAIR(3, 10),
    HIDDEN_PAIR(3, 12),
    NAKED_TRIPLE(3, 15),
    HIDDEN_TRIPLE(3, 18),
    X_WING(4, 20),
    XY_WING(4, 25),
    SWORDFISH(4, 30),
    XYZ_WING(4, 35),
    // Cấp 5: chuỗi suy luận dài — chỉ dùng cho gợi ý / bài học, không dùng khi chấm độ khó
    FORCING_CONTRADICTION(5, 60), // Giả sử A = v → … → mâu thuẫn → A ≠ v
    FORCING_CELL(5, 80)           // Mọi khả năng của ô A đều dẫn tới B = z → B = z
}

// Một mắt xích trong chuỗi suy luận: ô `cell` buộc phải là `value`; house = null nghĩa là ô chỉ còn 1 số
class ChainLink(val cell: Int, val value: Int, val house: House?)

/**
 * Kết quả chấm độ khó.
 * level: cấp kỹ thuật khó nhất phải dùng (1..4), hoặc STUCK nếu các kỹ thuật cơ bản không giải nổi
 * (phải dùng chuỗi suy luận dài → cực khó, là đề Bậc thầy).
 */
class Grade(val level: Int, val score: Int, val techniques: Set<Technique>) {
    val solvedLogically: Boolean get() = level < STUCK

    companion object {
        const val STUCK = 6
    }
}

enum class HouseType { ROW, COL, BOX }

// Một nhóm 9 ô: hàng, cột hoặc khối 3x3 (index 0..8)
class House(val type: HouseType, val index: Int) {
    val cells: IntArray = when (type) {
        HouseType.ROW -> SudokuEngine.rowCells(index)
        HouseType.COL -> SudokuEngine.colCells(index)
        HouseType.BOX -> SudokuEngine.boxCells(index)
    }
}

/**
 * Một bước suy luận kèm đủ thông tin để giải thích cho người chơi:
 * - Điền số: placeCell / placeValue
 * - Loại ứng viên: eliminations (ô → bitmask các số bị loại)
 * patternCells: các ô làm căn cứ; digits: các số liên quan; houses: nhóm chính;
 * coverHouses: nhóm bị ảnh hưởng (vd. hàng bị loại trong Pointing, các cột trong X-Wing);
 * candidates: ứng viên của mọi ô ngay trước bước này.
 */
class HintStep(
    val technique: Technique,
    val placeCell: Int = -1,
    val placeValue: Int = 0,
    val eliminations: Map<Int, Int> = emptyMap(),
    val patternCells: List<Int> = emptyList(),
    val digits: Int = 0,
    val houses: List<House> = emptyList(),
    val coverHouses: List<House> = emptyList(),
    val candidates: IntArray = IntArray(0),
    // Chuỗi suy luận (cấp 5): ô giả sử, các số giả sử (mỗi số một nhánh) và chuỗi của từng nhánh
    val assumeCell: Int = -1,
    val assumeValues: List<Int> = emptyList(),
    val chains: List<List<ChainLink>> = emptyList(),
    // Mâu thuẫn ở cuối chuỗi: ô không còn số nào, hoặc nhóm không còn chỗ cho một số
    val badCell: Int = -1,
    val badHouse: House? = null,
    val badDigit: Int = 0
) {
    val isPlacement: Boolean get() = placeCell >= 0
    val isChain: Boolean get() = technique.level >= 5
}

object SudokuGrader {
    private const val N = 9
    private const val CELLS = 81
    private const val ALL = 0x3FE

    private val allHouses: List<House> = (0 until N).flatMap {
        listOf(House(HouseType.ROW, it), House(HouseType.COL, it), House(HouseType.BOX, it))
    }

    /**
     * check: lời giải đúng (chỉ dùng trong test) → báo lỗi ngay nếu bộ chấm suy luận sai.
     * advanced = false: chỉ dùng kỹ thuật cơ bản (để chấm độ khó, nhanh); true: dùng cả chuỗi suy luận.
     */
    fun grade(givens: IntArray, check: IntArray? = null, advanced: Boolean = false): Grade =
        Solver(givens, check, advanced).grade()

    /**
     * Gợi ý thông minh: bước suy luận dễ nhất tiếp theo trên bàn cờ hiện tại.
     * Chỉ dùng các số đã điền đúng. Ghi chú của người chơi được tôn trọng (để các bước loại trừ
     * đã áp dụng không bị gợi ý lại), trừ ô có ghi chú sai (thiếu đáp án đúng) thì tính lại từ đầu.
     * Khi các kỹ thuật cơ bản bế tắc thì dùng chuỗi suy luận; trả về null nếu cả chuỗi cũng không ra.
     */
    fun nextStep(board: List<Int>, solution: List<Int>, notes: List<Int>): HintStep? {
        val values = IntArray(CELLS) { if (board[it] == solution[it]) board[it] else 0 }
        val solver = Solver(values, null, advanced = true)
        for (i in 0 until CELLS) {
            val n = notes[i]
            if (values[i] == 0 && n != 0 && n and (1 shl solution[i]) != 0) solver.cand[i] = solver.cand[i] and n
        }
        return solver.findStep()
    }

    private class Solver(givens: IntArray, private val check: IntArray?, private val advanced: Boolean = false) {
        val values = givens.copyOf()
        val cand = IntArray(CELLS)

        init {
            for (i in 0 until CELLS) {
                if (values[i] != 0) continue
                var mask = ALL
                for (p in SudokuEngine.peers(i)) if (values[p] != 0) mask = mask and (1 shl values[p]).inv()
                cand[i] = mask
            }
        }

        fun grade(): Grade {
            val used = mutableSetOf<Technique>()
            var score = 0
            while (values.any { it == 0 }) {
                val step = findStep() ?: return Grade(Grade.STUCK, score + 1000, used)
                apply(step)
                used += step.technique
                score += step.technique.weight
            }
            return Grade(used.maxOfOrNull { it.level } ?: 1, score, used)
        }

        // Thử kỹ thuật dễ nhất trước
        fun findStep(): HintStep? =
            nakedSingle() ?: hiddenSingle() ?: lockedCandidates() ?: nakedSubset(2) ?: hiddenSubset(2)
                ?: nakedSubset(3) ?: hiddenSubset(3) ?: fish(2) ?: xyWing() ?: fish(3) ?: xyzWing()
                ?: (if (advanced) forcingContradiction() ?: forcingCell() else null)

        fun apply(step: HintStep) {
            if (step.isPlacement) place(step.placeCell, step.placeValue)
            else step.eliminations.forEach { (i, mask) -> eliminate(i, mask) }
        }

        private fun place(i: Int, v: Int) {
            if (check != null) check(check[i] == v) { "Đặt sai $v vào ô $i" }
            values[i] = v
            cand[i] = 0
            val mask = (1 shl v).inv()
            for (p in SudokuEngine.peers(i)) cand[p] = cand[p] and mask
        }

        private fun eliminate(i: Int, mask: Int) {
            if (check != null) check(mask and (1 shl check[i]) == 0) { "Xóa nhầm ${check[i]} ở ô $i" }
            cand[i] = cand[i] and mask.inv()
        }

        private fun open(i: Int, bit: Int) = values[i] == 0 && cand[i] and bit != 0

        private fun step(
            technique: Technique,
            placeCell: Int = -1,
            placeValue: Int = 0,
            eliminations: Map<Int, Int> = emptyMap(),
            pattern: List<Int>,
            digits: Int,
            houses: List<House> = emptyList(),
            cover: List<House> = emptyList()
        ) = HintStep(technique, placeCell, placeValue, eliminations, pattern, digits, houses, cover, cand.copyOf())

        private fun nakedSingle(): HintStep? {
            for (i in 0 until CELLS) {
                if (values[i] == 0 && cand[i].countOneBits() == 1) {
                    return step(
                        Technique.NAKED_SINGLE,
                        placeCell = i,
                        placeValue = Integer.numberOfTrailingZeros(cand[i]),
                        pattern = listOf(i),
                        digits = cand[i],
                        houses = listOf(
                            House(HouseType.ROW, SudokuEngine.row(i)),
                            House(HouseType.COL, SudokuEngine.col(i)),
                            House(HouseType.BOX, SudokuEngine.box(i))
                        )
                    )
                }
            }
            return null
        }

        private fun hiddenSingle(): HintStep? {
            for (h in allHouses) {
                for (v in 1..N) {
                    val bit = 1 shl v
                    val cells = h.cells.filter { open(it, bit) }
                    if (cells.size == 1) {
                        return step(
                            Technique.HIDDEN_SINGLE, placeCell = cells[0], placeValue = v,
                            pattern = cells, digits = bit, houses = listOf(h)
                        )
                    }
                }
            }
            return null
        }

        // Pointing: số v trong khối chỉ nằm trên 1 hàng/cột → xóa v khỏi phần còn lại của hàng/cột đó.
        // Claiming: số v trong hàng/cột chỉ nằm trong 1 khối → xóa v khỏi phần còn lại của khối.
        private fun lockedCandidates(): HintStep? {
            for (v in 1..N) {
                val bit = 1 shl v
                for (b in 0 until N) {
                    val box = House(HouseType.BOX, b)
                    val cells = box.cells.filter { open(it, bit) }
                    if (cells.size < 2) continue
                    for (type in listOf(HouseType.ROW, HouseType.COL)) {
                        val lineOf = { i: Int -> if (type == HouseType.ROW) SudokuEngine.row(i) else SudokuEngine.col(i) }
                        if (cells.any { lineOf(it) != lineOf(cells[0]) }) continue
                        val line = House(type, lineOf(cells[0]))
                        val targets = line.cells.filter { SudokuEngine.box(it) != b && open(it, bit) }
                        if (targets.isNotEmpty()) {
                            return step(
                                Technique.LOCKED_CANDIDATES, eliminations = targets.associateWith { bit },
                                pattern = cells, digits = bit, houses = listOf(box), cover = listOf(line)
                            )
                        }
                    }
                }
                for (type in listOf(HouseType.ROW, HouseType.COL)) {
                    for (index in 0 until N) {
                        val line = House(type, index)
                        val cells = line.cells.filter { open(it, bit) }
                        if (cells.size < 2) continue
                        val b = SudokuEngine.box(cells[0])
                        if (cells.any { SudokuEngine.box(it) != b }) continue
                        val box = House(HouseType.BOX, b)
                        val targets = box.cells.filter { it !in line.cells && open(it, bit) }
                        if (targets.isNotEmpty()) {
                            return step(
                                Technique.LOCKED_CANDIDATES, eliminations = targets.associateWith { bit },
                                pattern = cells, digits = bit, houses = listOf(line), cover = listOf(box)
                            )
                        }
                    }
                }
            }
            return null
        }

        // n ô trong 1 nhóm chỉ chứa đúng n ứng viên → xóa các ứng viên đó khỏi các ô khác của nhóm
        private fun nakedSubset(n: Int): HintStep? {
            for (h in allHouses) {
                val empty = h.cells.filter { values[it] == 0 }
                if (empty.size <= n) continue
                val small = empty.filter { cand[it].countOneBits() in 2..n }
                for (combo in combinations(small, n)) {
                    val union = combo.fold(0) { acc, i -> acc or cand[i] }
                    if (union.countOneBits() != n) continue
                    val targets = empty.filter { it !in combo && cand[it] and union != 0 }
                    if (targets.isNotEmpty()) {
                        return step(
                            if (n == 2) Technique.NAKED_PAIR else Technique.NAKED_TRIPLE,
                            eliminations = targets.associateWith { cand[it] and union },
                            pattern = combo, digits = union, houses = listOf(h)
                        )
                    }
                }
            }
            return null
        }

        // n số trong 1 nhóm chỉ nằm trong đúng n ô → các ô đó chỉ còn n số này
        private fun hiddenSubset(n: Int): HintStep? {
            for (h in allHouses) {
                val empty = h.cells.filter { values[it] == 0 }
                if (empty.size <= n) continue
                val digits = (1..N).filter { v -> empty.count { cand[it] and (1 shl v) != 0 } in 2..n }
                for (combo in combinations(digits, n)) {
                    val mask = combo.fold(0) { acc, v -> acc or (1 shl v) }
                    val cells = empty.filter { cand[it] and mask != 0 }
                    if (cells.size != n) continue
                    val others = mask.inv() and ALL
                    val targets = cells.filter { cand[it] and others != 0 }
                    if (targets.isNotEmpty()) {
                        return step(
                            if (n == 2) Technique.HIDDEN_PAIR else Technique.HIDDEN_TRIPLE,
                            eliminations = targets.associateWith { cand[it] and others },
                            pattern = cells, digits = mask, houses = listOf(h)
                        )
                    }
                }
            }
            return null
        }

        // X-Wing (n = 2) / Swordfish (n = 3), xét theo hàng rồi theo cột
        private fun fish(n: Int): HintStep? {
            for (byRow in listOf(true, false)) {
                val baseType = if (byRow) HouseType.ROW else HouseType.COL
                val coverType = if (byRow) HouseType.COL else HouseType.ROW
                fun idx(line: Int, k: Int) = if (byRow) line * N + k else k * N + line
                for (v in 1..N) {
                    val bit = 1 shl v
                    val lines = (0 until N).mapNotNull { line ->
                        val positions = (0 until N).filter { k -> open(idx(line, k), bit) }
                        if (positions.size in 2..n) line to positions else null
                    }
                    for (combo in combinations(lines, n)) {
                        val cover = combo.flatMap { it.second }.toSortedSet()
                        if (cover.size != n) continue
                        val baseLines = combo.map { it.first }.toSet()
                        val targets = cover.flatMap { k ->
                            (0 until N).filter { it !in baseLines }.map { idx(it, k) }
                        }.filter { open(it, bit) }
                        if (targets.isNotEmpty()) {
                            return step(
                                if (n == 2) Technique.X_WING else Technique.SWORDFISH,
                                eliminations = targets.associateWith { bit },
                                pattern = combo.flatMap { (line, pos) -> pos.map { idx(line, it) } },
                                digits = bit,
                                houses = baseLines.sorted().map { House(baseType, it) },
                                cover = cover.map { House(coverType, it) }
                            )
                        }
                    }
                }
            }
            return null
        }

        // Ô trục {a,b}, 2 ô gọng {a,c} và {b,c} cùng "nhìn thấy" ô trục → ô nào nhìn thấy cả 2 gọng thì không thể là c
        private fun xyWing(): HintStep? {
            val bivalue = (0 until CELLS).filter { values[it] == 0 && cand[it].countOneBits() == 2 }
            for (pivot in bivalue) {
                val pivotPeers = SudokuEngine.peers(pivot).toSet()
                val wings = bivalue.filter { it in pivotPeers && (cand[it] and cand[pivot]).countOneBits() == 1 }
                for (x in wings.indices) for (y in x + 1 until wings.size) {
                    val w1 = wings[x]
                    val w2 = wings[y]
                    if (cand[w1] and cand[pivot] == cand[w2] and cand[pivot]) continue
                    val c = cand[w1] and cand[w2]
                    if (c.countOneBits() != 1 || c and cand[pivot] != 0) continue
                    val peers2 = SudokuEngine.peers(w2).toSet()
                    val targets = SudokuEngine.peers(w1).filter { it != pivot && it != w2 && it in peers2 && open(it, c) }
                    if (targets.isNotEmpty()) {
                        return step(
                            Technique.XY_WING, eliminations = targets.associateWith { c },
                            pattern = listOf(pivot, w1, w2), digits = cand[pivot] or c
                        )
                    }
                }
            }
            return null
        }

        // Ô trục {a,b,c}, 2 gọng {a,c} và {b,c} cùng nhìn thấy trục → ô nhìn thấy cả 3 ô không thể là c
        private fun xyzWing(): HintStep? {
            for (pivot in 0 until CELLS) {
                if (values[pivot] != 0 || cand[pivot].countOneBits() != 3) continue
                val pivotPeers = SudokuEngine.peers(pivot)
                val wings = pivotPeers.filter {
                    values[it] == 0 && cand[it].countOneBits() == 2 && cand[it] and cand[pivot] == cand[it]
                }
                for (x in wings.indices) for (y in x + 1 until wings.size) {
                    val w1 = wings[x]
                    val w2 = wings[y]
                    if (cand[w1] == cand[w2] || cand[w1] or cand[w2] != cand[pivot]) continue
                    val z = cand[w1] and cand[w2]
                    val p1 = SudokuEngine.peers(w1).toSet()
                    val p2 = SudokuEngine.peers(w2).toSet()
                    val targets = pivotPeers.filter { it != w1 && it != w2 && it in p1 && it in p2 && open(it, z) }
                    if (targets.isNotEmpty()) {
                        return step(
                            Technique.XYZ_WING, eliminations = targets.associateWith { z },
                            pattern = listOf(pivot, w1, w2), digits = cand[pivot]
                        )
                    }
                }
            }
            return null
        }

        // ---------------- Chuỗi suy luận ----------------

        /**
         * Giả sử ô i = v rồi lan truyền bằng "ô chỉ còn 1 số" và "số chỉ còn 1 chỗ".
         * Trả về chuỗi mắt xích + thông tin mâu thuẫn (nếu có). Hợp lệ vì chỉ suy ra những gì bắt buộc.
         */
        private class Propagation(
            val chain: List<ChainLink>,
            val placed: Map<Int, Int>,
            val badCell: Int,
            val badHouse: House?,
            val badDigit: Int
        ) {
            val contradiction: Boolean get() = badCell >= 0 || badHouse != null
        }

        private fun propagate(start: Int, v: Int): Propagation {
            val vs = values.copyOf()
            val cs = cand.copyOf()
            val chain = mutableListOf<ChainLink>()
            val placed = mutableMapOf<Int, Int>()
            fun put(i: Int, d: Int, house: House?) {
                vs[i] = d
                cs[i] = 0
                val mask = (1 shl d).inv()
                for (p in SudokuEngine.peers(i)) cs[p] = cs[p] and mask
                placed[i] = d
                if (house != null || i != start) chain += ChainLink(i, d, house)
            }
            put(start, v, null)
            chain.clear()
            while (true) {
                // Mâu thuẫn: ô trống hết ứng viên, hoặc nhóm không còn chỗ cho một số
                for (i in 0 until CELLS) {
                    if (vs[i] == 0 && cs[i] == 0) return Propagation(chain, placed, i, null, 0)
                }
                for (h in allHouses) {
                    var present = 0
                    var possible = 0
                    for (i in h.cells) {
                        if (vs[i] != 0) present = present or (1 shl vs[i]) else possible = possible or cs[i]
                    }
                    val missing = ALL and present.inv() and possible.inv()
                    if (missing != 0) return Propagation(chain, placed, -1, h, Integer.numberOfTrailingZeros(missing))
                }
                // Bước bắt buộc tiếp theo
                val naked = (0 until CELLS).firstOrNull { vs[it] == 0 && cs[it].countOneBits() == 1 }
                if (naked != null) {
                    put(naked, Integer.numberOfTrailingZeros(cs[naked]), null)
                    continue
                }
                var progressed = false
                loop@ for (h in allHouses) for (d in 1..N) {
                    val bit = 1 shl d
                    var pos = -1
                    var count = 0
                    for (i in h.cells) if (vs[i] == 0 && cs[i] and bit != 0) { pos = i; count++ }
                    if (count == 1) {
                        put(pos, d, h)
                        progressed = true
                        break@loop
                    }
                }
                if (!progressed) return Propagation(chain, placed, -1, null, 0)
            }
        }

        // Ưu tiên ô ít ứng viên (chuỗi thường ngắn và dễ hiểu hơn)
        private fun trialCells(maxCands: Int) =
            (0 until CELLS).filter { values[it] == 0 && cand[it].countOneBits() in 2..maxCands }
                .sortedBy { cand[it].countOneBits() }

        private fun digitsOf(mask: Int) = (1..N).filter { mask and (1 shl it) != 0 }

        // Giả sử A = v dẫn tới mâu thuẫn → loại v khỏi A. Chọn chuỗi ngắn nhất.
        private fun forcingContradiction(): HintStep? {
            var best: Pair<Pair<Int, Int>, Propagation>? = null
            for (i in trialCells(9)) for (v in digitsOf(cand[i])) {
                val p = propagate(i, v)
                if (!p.contradiction) continue
                if (best == null || p.chain.size < best.second.chain.size) best = (i to v) to p
                if (best.second.chain.size <= 2) break
            }
            val (iv, p) = best ?: return null
            val (i, v) = iv
            return HintStep(
                Technique.FORCING_CONTRADICTION,
                eliminations = mapOf(i to (1 shl v)),
                patternCells = p.chain.map { it.cell } + listOfNotNull(p.badCell.takeIf { it >= 0 }),
                digits = 1 shl v,
                houses = listOf(House(HouseType.BOX, SudokuEngine.box(i))),
                candidates = cand.copyOf(),
                assumeCell = i,
                assumeValues = listOf(v),
                chains = listOf(p.chain),
                badCell = p.badCell,
                badHouse = p.badHouse,
                badDigit = p.badDigit
            )
        }

        // Mọi khả năng của ô A đều dẫn tới cùng kết luận B = z → B = z. Chọn chuỗi ngắn nhất.
        private fun forcingCell(): HintStep? {
            var best: HintStep? = null
            var bestLen = Int.MAX_VALUE
            for (a in trialCells(3)) {
                val branches = digitsOf(cand[a]).map { it to propagate(a, it) }
                if (branches.any { it.second.contradiction }) continue
                val common = branches[0].second.placed.filter { (b, z) ->
                    b != a && branches.all { it.second.placed[b] == z }
                }
                for ((b, z) in common) {
                    // Cắt mỗi nhánh tới mắt xích đặt B
                    val chains = branches.map { (_, p) -> p.chain.take(p.chain.indexOfFirst { it.cell == b } + 1) }
                    val len = chains.sumOf { it.size }
                    if (len < bestLen) {
                        bestLen = len
                        best = HintStep(
                            Technique.FORCING_CELL,
                            placeCell = b,
                            placeValue = z,
                            patternCells = listOf(a) + chains.flatten().map { it.cell }.filter { it != b },
                            digits = cand[a],
                            houses = listOf(House(HouseType.BOX, SudokuEngine.box(a))),
                            candidates = cand.copyOf(),
                            assumeCell = a,
                            assumeValues = branches.map { it.first },
                            chains = chains
                        )
                    }
                }
            }
            return best
        }
    }

    private fun <T> combinations(items: List<T>, k: Int): Sequence<List<T>> = sequence {
        if (k == 0) {
            yield(emptyList())
            return@sequence
        }
        for (i in 0..items.size - k) {
            for (rest in combinations(items.subList(i + 1, items.size), k - 1)) yield(listOf(items[i]) + rest)
        }
    }
}
