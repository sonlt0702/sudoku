package com.lts.puzzlegaming.sudoku.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.compositeOver
import com.lts.puzzlegaming.sudoku.data.model.SmartHint
import com.lts.puzzlegaming.sudoku.logic.HouseType
import com.lts.puzzlegaming.sudoku.logic.Technique
import com.lts.puzzlegaming.sudoku.logic.Tutorial
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import com.lts.puzzlegaming.sudoku.util.colName
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lts.puzzlegaming.sudoku.data.model.BoardTheme
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.logic.SudokuEngine

private val WrongColor = Color(0xFFE53935)
private val WrongBackground = Color(0xFFFFCDD2)
private val FlashColor = Color(0xFFFFE082)
private val ScannedColor = Color(0xFF29B6F6)
private val UnreadableColor = Color(0xFFFF9800)

// Màu tô của gợi ý thông minh (pha lên nền bàn cờ để hợp cả giao diện sáng lẫn tối)
private val HintHouse = Color(0xFFFFEB3B)    // Nhóm chính cần nhìn
private val HintCover = Color(0xFFFF9800)    // Nhóm bị ảnh hưởng
private val HintPattern = Color(0xFF42A5F5)  // Các ô làm căn cứ
private val HintTarget = Color(0xFF66BB6A)   // Ô được điền
private val HintElim = Color(0xFFEF5350)     // Ô bị loại ứng viên
private val HintGhost = Color(0xFF2E7D32)

// Những gì cần tô trên bàn cờ cho một gợi ý (nấc 1 chỉ tô nhóm chính, nấc 2 tô đầy đủ)
private class HintVisual(
    val house: Set<Int> = emptySet(),
    val cover: Set<Int> = emptySet(),
    val pattern: Set<Int> = emptySet(),
    val target: Int = -1,
    val targetIsWrong: Boolean = false,
    val ghostValue: Int = 0,               // Số sẽ điền, hiện mờ trong ô đích
    val eliminated: Map<Int, Int> = emptyMap(),
    val notes: Map<Int, Int> = emptyMap(), // Ứng viên hiển thị thay cho ghi chú ở các ô liên quan
    val emphasis: Int = 0,                 // Các số liên quan, in đậm trong ghi chú
    val ghosts: Map<Int, Int> = emptyMap(), // Chuỗi suy luận: số bị ép ở từng ô, hiện mờ
    val bad: Int = -1                       // Ô mâu thuẫn ở cuối chuỗi
) {
    companion object {
        fun of(h: SmartHint, state: GameState): HintVisual {
            val s = h.step
            return when {
                h.wrongCell >= 0 -> HintVisual(target = h.wrongCell, targetIsWrong = true)
                s == null -> HintVisual(
                    target = h.revealCell,
                    ghostValue = if (h.detailed) state.solution[h.revealCell] else 0
                )
                // Chuỗi: nấc 1 chỉ tô ô giả sử
                s.isChain && !h.detailed -> HintVisual(pattern = setOf(s.assumeCell))
                s.technique == Technique.FORCING_CONTRADICTION -> HintVisual(
                    house = s.badHouse?.cells?.toSet() ?: emptySet(),
                    pattern = s.chains[0].map { it.cell }.toSet(),
                    eliminated = s.eliminations,
                    notes = mapOf(s.assumeCell to s.candidates[s.assumeCell]),
                    emphasis = s.digits,
                    ghosts = s.chains[0].associate { it.cell to it.value },
                    bad = s.badCell
                )
                s.technique == Technique.FORCING_CELL -> HintVisual(
                    pattern = s.patternCells.toSet(),
                    target = s.placeCell,
                    ghostValue = s.placeValue,
                    notes = s.patternCells.filter { state.board[it] == 0 }.associateWith { s.candidates[it] },
                    emphasis = s.digits
                )
                !h.detailed -> HintVisual(house = s.houses.flatMap { it.cells.toList() }.toSet())
                else -> HintVisual(
                    house = s.houses.flatMap { it.cells.toList() }.toSet(),
                    cover = s.coverHouses.flatMap { it.cells.toList() }.toSet(),
                    pattern = s.patternCells.toSet(),
                    target = s.placeCell,
                    ghostValue = s.placeValue,
                    eliminated = s.eliminations,
                    notes = (s.patternCells + s.eliminations.keys)
                        .filter { state.board[it] == 0 && it != s.placeCell }
                        .associateWith { s.candidates[it] },
                    emphasis = s.digits
                )
            }
        }
    }
}

private val LabelGutter = 14.dp
private val LabelColor = Color.White.copy(alpha = 0.45f)
private val LabelActive = Color(0xFFFFD54F)

/**
 * Khung nhãn quanh bàn cờ: chữ cột A–I phía trên, số hàng 1–9 bên trái (tên ô trong gợi ý: G3 = cột G, hàng 3).
 * Nhãn sáng lên theo hàng/cột đang được gợi ý nhắc tới, nếu không thì theo ô đang chọn.
 * Bên trong vẫn là ô vuông vì khung ngoài vuông và bớt đi cùng một khoảng ở cả 2 chiều.
 */
@Composable
fun BoardLabelsFrame(state: GameState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val (rows, cols) = activeLines(state)
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(LabelGutter)) {
            Spacer(Modifier.width(LabelGutter))
            for (c in 0 until 9) LineLabel(colName(c), c in cols, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.width(LabelGutter).fillMaxHeight()) {
                for (r in 0 until 9) LineLabel((r + 1).toString(), r in rows, Modifier.weight(1f).fillMaxWidth())
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    }
}

// Hàng / cột cần làm sáng nhãn
private fun activeLines(state: GameState): Pair<Set<Int>, Set<Int>> {
    val tut = state.tutorialCell
    if (tut >= 0 && state.smartHint == null) return setOf(SudokuEngine.row(tut)) to setOf(SudokuEngine.col(tut))
    val hint = state.smartHint
    val step = hint?.step
    if (hint != null) {
        val cell = when {
            hint.wrongCell >= 0 -> hint.wrongCell
            step == null -> hint.revealCell
            hint.detailed && step.isPlacement -> step.placeCell
            else -> -1
        }
        if (cell >= 0) return setOf(SudokuEngine.row(cell)) to setOf(SudokuEngine.col(cell))
        val houses = if (hint.detailed) step!!.houses + step.coverHouses else step!!.houses
        return houses.filter { it.type == HouseType.ROW }.map { it.index }.toSet() to
            houses.filter { it.type == HouseType.COL }.map { it.index }.toSet()
    }
    val sel = state.selected
    if (sel < 0 || !state.hasBoard) return emptySet<Int>() to emptySet()
    return setOf(SudokuEngine.row(sel)) to setOf(SudokuEngine.col(sel))
}

@Composable
private fun LineLabel(label: String, active: Boolean, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            label,
            style = cellTextStyle(11.sp),
            fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
            color = if (active) LabelActive else LabelColor
        )
    }
}

@Composable
fun SudokuBoard(
    state: GameState,
    theme: BoardTheme,
    highlightSame: Boolean,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(theme.board))
    ) {
        val cellSize = maxWidth / 9
        val sel = state.selected
        val selValue = if (sel >= 0) state.board[sel] else 0
        // Số được tô sáng khắp bàn: số đang chọn ở chế độ Ghi nhanh, nếu không thì số trong ô đang chọn
        val focusDigit = if (state.quickDigit > 0) state.quickDigit else selValue
        val showSame = highlightSame || state.quickDigit > 0
        val boardColor = Color(theme.board)
        val hint = state.smartHint
        val hv = remember(hint) { hint?.let { HintVisual.of(it, state) } }
        fun tint(c: Color, alpha: Float) = c.copy(alpha = alpha).compositeOver(boardColor)

        // Hướng dẫn: ô cần điền nhấp nháy xanh; khi đã chọn thì tô các nhóm làm căn cứ,
        // chọn sai số thì tô đỏ những ô đang chứa số đó
        val tutCell = if (hv == null) state.tutorialCell else -1
        val tutSelected = tutCell >= 0 && sel == tutCell
        val tutHouse = if (tutSelected) {
            Tutorial.reason(state.board, tutCell).houses.flatMap { it.cells.toList() }.toSet()
        } else emptySet()
        val tutWrong = if (tutSelected && state.tutorialWrong > 0) {
            Tutorial.housesContaining(state.board, tutCell, state.tutorialWrong)
                .flatMap { h -> h.cells.filter { state.board[it] == state.tutorialWrong } }.toSet()
        } else emptySet()
        val pulse by rememberInfiniteTransition(label = "tutorial").animateFloat(
            0.3f, 0.75f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "tutorialPulse"
        )

        Column {
            for (r in 0 until 9) {
                Row {
                    for (c in 0 until 9) {
                        val i = r * 9 + c
                        val related = sel >= 0 && i != sel && (
                            SudokuEngine.row(i) == SudokuEngine.row(sel) ||
                                SudokuEngine.col(i) == SudokuEngine.col(sel) ||
                                SudokuEngine.box(i) == SudokuEngine.box(sel)
                            )
                        val background = if (tutCell >= 0) when {
                            i == tutCell -> tint(HintTarget, if (tutSelected) 0.75f else pulse)
                            i in tutWrong -> WrongBackground
                            i in tutHouse -> tint(HintHouse, 0.35f)
                            else -> boardColor
                        } else if (hv != null) when {
                            // Đang xem gợi ý: chỉ tô theo gợi ý, bỏ qua ô đang chọn
                            i == hv.target && hv.targetIsWrong -> WrongBackground
                            i == hv.bad -> WrongBackground
                            i == hv.target -> tint(HintTarget, 0.55f)
                            i in hv.eliminated -> tint(HintElim, 0.30f)
                            i in hv.pattern -> tint(HintPattern, 0.40f)
                            i in hv.cover -> tint(HintCover, 0.22f)
                            i in hv.house -> tint(HintHouse, 0.35f)
                            else -> boardColor
                        } else when {
                            i in state.flashCells -> FlashColor
                            i == sel -> Color(theme.accent)
                            // Lúc nhập đề: tô đỏ mọi ô bị trùng
                            state.isSetup && i in state.setupConflicts -> WrongBackground
                            // Ô vừa quét từ ảnh: tô xanh nhạt để người chơi soát lại
                            state.isSetup && i in state.scannedCells -> tint(ScannedColor, 0.28f)
                            state.isSetup && i in state.scanUnreadable -> tint(UnreadableColor, 0.45f)
                            // Ô sai nằm cùng hàng/cột/khối với ô đang chọn có cùng số → báo trùng
                            related && selValue != 0 && state.board[i] == selValue && state.isWrong(sel) -> WrongBackground
                            showSame && focusDigit != 0 && state.board[i] == focusDigit -> Color(theme.same)
                            related -> Color(theme.related)
                            else -> Color(theme.board)
                        }
                        Cell(
                            state = state,
                            index = i,
                            size = cellSize,
                            background = background,
                            theme = theme,
                            noteHighlight = if (showSame && hv == null) focusDigit else 0,
                            hint = hv,
                            onClick = { onCellClick(i) }
                        )
                    }
                }
            }
        }
        GridLines(theme)
    }
}

@Composable
private fun Cell(
    state: GameState,
    index: Int,
    size: Dp,
    background: Color,
    theme: BoardTheme,
    noteHighlight: Int,
    hint: HintVisual?,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(background, tween(180), label = "cellBg")
    val value = state.board[index]
    val fontSize = with(LocalDensity.current) { (size * 0.62f).toSp() }
    Box(
        modifier = Modifier
            .size(size)
            .background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (value != 0) {
            Text(
                text = value.toString(),
                style = cellTextStyle(fontSize),
                fontWeight = if (state.isGiven(index) || state.isSetup) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    state.isGiven(index) -> Color(theme.given)
                    state.isWrong(index) -> WrongColor
                    state.isSetup -> Color(theme.given) // Số đang nhập chính là số cho trước của đề
                    else -> Color(theme.input)
                }
            )
        } else if (hint != null && index == hint.target && hint.ghostValue != 0) {
            // Số gợi ý sẽ điền: hiện mờ màu xanh
            Text(
                text = hint.ghostValue.toString(),
                style = cellTextStyle(fontSize),
                fontWeight = FontWeight.Bold,
                color = HintGhost.copy(alpha = 0.75f)
            )
        } else if (hint != null && index in hint.ghosts) {
            // Số bị ép trong chuỗi giả sử: hiện mờ màu xanh dương
            Text(
                text = hint.ghosts.getValue(index).toString(),
                style = cellTextStyle(fontSize),
                fontWeight = FontWeight.Bold,
                color = HintPattern.copy(alpha = 0.8f)
            )
        } else if (hint != null && index in hint.notes) {
            Notes(hint.notes.getValue(index), size, theme, 0, hint.eliminated[index] ?: 0, hint.emphasis)
        } else if (state.notes[index] != 0) {
            Notes(state.notes[index], size, theme, noteHighlight)
        }
    }
}

/**
 * Kiểu chữ cho số trong ô. Phải tự đặt lineHeight = fontSize: nếu không, Text kế thừa
 * lineHeight 24sp của bodyLarge (Material3) → dòng chữ cao hơn ô ghi chú và số bị cắt mất nét dưới.
 * Bỏ thêm khoảng đệm font để số nằm chính giữa ô.
 */
private fun cellTextStyle(fontSize: TextUnit) = TextStyle(
    fontSize = fontSize,
    lineHeight = fontSize,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)

// Ghi chú: lưới 3x3 số nhỏ trong ô. eliminated: số bị gợi ý loại (đỏ, gạch ngang); emphasis: số liên quan (đậm)
@Composable
private fun Notes(mask: Int, size: Dp, theme: BoardTheme, highlight: Int, eliminated: Int = 0, emphasis: Int = 0) {
    val fontSize = with(LocalDensity.current) { (size * 0.24f).toSp() }
    Column(Modifier.fillMaxSize()) {
        for (r in 0 until 3) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until 3) {
                    val v = r * 3 + c + 1
                    val bit = 1 shl v
                    // Số bút chì trùng số đang chọn: tô nền đặc cho dễ thấy (chỉ đổi màu chữ thì số nhỏ khó nhìn)
                    val isMarked = mask and bit != 0 && v == highlight && eliminated and bit == 0
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(1.dp)
                            .then(
                                if (isMarked) Modifier.clip(RoundedCornerShape(3.dp)).background(Color(theme.input))
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (mask and bit != 0) {
                            val isEliminated = eliminated and bit != 0
                            val isStrong = v == highlight || emphasis and bit != 0
                            Text(
                                v.toString(),
                                style = cellTextStyle(fontSize).copy(
                                    textDecoration = if (isEliminated) TextDecoration.LineThrough else null
                                ),
                                fontWeight = if (isEliminated || isStrong) FontWeight.Black else FontWeight.Normal,
                                color = when {
                                    isEliminated -> WrongColor
                                    isMarked -> Color.White
                                    isStrong -> Color(theme.input)
                                    else -> Color(theme.given).copy(alpha = 0.65f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridLines(theme: BoardTheme) {
    val line = Color(theme.line)
    Canvas(Modifier.fillMaxSize()) {
        val step = size.width / 9f
        val thin = 1.dp.toPx()
        val thick = 2.5.dp.toPx()
        for (k in 1 until 9) {
            val isThick = k % 3 == 0
            val w = if (isThick) thick else thin
            val color = if (isThick) line else line.copy(alpha = 0.25f)
            val p = step * k
            drawLine(color, Offset(p, 0f), Offset(p, size.height), w)
            drawLine(color, Offset(0f, p), Offset(size.width, p), w)
        }
    }
}
