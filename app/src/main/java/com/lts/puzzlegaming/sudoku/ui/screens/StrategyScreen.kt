package com.lts.puzzlegaming.sudoku.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lts.puzzlegaming.sudoku.data.model.BoardThemes
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.data.model.Settings
import com.lts.puzzlegaming.sudoku.data.model.SmartHint
import com.lts.puzzlegaming.sudoku.logic.Strategies
import com.lts.puzzlegaming.sudoku.logic.Strategy
import com.lts.puzzlegaming.sudoku.logic.StrategyLevel
import com.lts.puzzlegaming.sudoku.ui.components.BoardLabelsFrame
import com.lts.puzzlegaming.sudoku.ui.components.SudokuBoard
import com.lts.puzzlegaming.sudoku.util.Dictionary

private val Surface = Color.White.copy(alpha = 0.06f)
private val Muted = Color.White.copy(alpha = 0.65f)

private fun levelColor(l: StrategyLevel) = when (l) {
    StrategyLevel.BEGINNER -> Color(0xFF43C59E)
    StrategyLevel.INTERMEDIATE -> Color(0xFF4F8EF7)
    StrategyLevel.ADVANCED -> Color(0xFFFFA94D)
    StrategyLevel.EXPERT -> Color(0xFFF06595)
    StrategyLevel.MASTER -> Color(0xFFB04BFF)
}

// Màn "Học chiến lược": danh sách kỹ thuật theo cấp độ → bài học chi tiết có thế cờ ví dụ
@Composable
fun StrategyScreen(settings: Settings, onBack: () -> Unit) {
    val dict = remember(settings.isVietnamese) { Dictionary(settings.isVietnamese) }
    var lesson by rememberSaveable { mutableIntStateOf(-1) } // -1 = danh sách

    BackHandler { if (lesson >= 0) lesson = -1 else onBack() }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable { if (lesson >= 0) lesson = -1 else onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("‹", color = Color.White, fontSize = 26.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                if (lesson >= 0) dict.techniqueName(Strategies.ALL[lesson].technique) else "🧠 ${dict.strategyTitle}",
                // Tên kỹ thuật có cả tiếng Việt + tiếng Anh nên khá dài → cho xuống 2 dòng
                color = Color.White, fontSize = if (lesson >= 0) 17.sp else 20.sp, fontWeight = FontWeight.Black,
                maxLines = 2, lineHeight = 21.sp,
                modifier = Modifier.weight(1f)
            )
            if (lesson >= 0) {
                Text("${lesson + 1}/${Strategies.ALL.size}", color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (lesson < 0) {
            StrategyList(dict) { lesson = it }
        } else {
            StrategyLesson(
                index = lesson,
                settings = settings,
                dict = dict,
                onPrev = { lesson-- },
                onNext = { lesson++ }
            )
        }
    }
}

@Composable
private fun StrategyList(dict: Dictionary, onOpen: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(dict.strategyIntro, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(10.dp))
        StrategyLevel.values().forEach { level ->
            val color = levelColor(level)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dict.level(level).uppercase(),
                    color = color, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp
                )
                Spacer(Modifier.width(8.dp))
                Text("· ${dict.levelUsedIn(level)}", color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            Strategies.ALL.withIndex().filter { it.value.level == level }.forEach { (i, s) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Surface)
                        .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .clickable { onOpen(i) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${i + 1}", color = color, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(dict.techniqueName(s.technique), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(dict.techniqueShort(s.technique), color = Muted, fontSize = 12.sp)
                    }
                    Text("›", color = Color.White.copy(alpha = 0.6f), fontSize = 24.sp)
                }
            }
        }
        // Phần cuối: vượt quá các kỹ thuật cơ bản
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFB04BFF).copy(alpha = 0.12f))
                .border(1.dp, Color(0xFFB04BFF).copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("🔥 ${dict.beyondTitle}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(dict.beyondText, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StrategyLesson(index: Int, settings: Settings, dict: Dictionary, onPrev: () -> Unit, onNext: () -> Unit) {
    val s: Strategy = Strategies.ALL[index]
    val theme = BoardThemes[settings.themeIndex.coerceIn(BoardThemes.indices)]
    var revealed by remember(index) { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(index) { scroll.scrollTo(0) }

    // Bàn cờ ví dụ: ghi chú = toàn bộ ứng viên; lời giải dùng lại cách tô của Gợi ý thông minh
    val focusHint = remember(index) { SmartHint(step = s.step) }
    val boardState = remember(index, revealed) {
        GameState(
            givens = s.board,
            solution = s.solution,
            board = s.board,
            notes = s.candidates,
            smartHint = if (revealed) SmartHint(step = s.step, detailed = true) else focusHint
        )
    }
    val color = levelColor(s.level)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Text(
            "${dict.level(s.level)} · ${dict.techniqueShort(s.technique)}",
            color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Section(dict.conceptLabel, dict.techniqueConcept(s.technique))
        Spacer(Modifier.height(10.dp))
        Section(dict.spotLabel, dict.techniqueSpot(s.technique))
        Spacer(Modifier.height(16.dp))

        Text(dict.exampleLabel.uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            BoardLabelsFrame(boardState, Modifier.fillMaxSize()) {
                SudokuBoard(
                    state = boardState,
                    theme = theme,
                    highlightSame = false,
                    onCellClick = {},
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (revealed) Legend(dict, s.step.isPlacement, hasCover = s.step.coverHouses.isNotEmpty())

        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF232849))
                .border(1.dp, (if (revealed) Color(0xFF69F0AE) else Color(0xFFFFD54F)).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            if (!revealed) {
                Text(dict.tryFind, color = Color(0xFFFFD54F), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(dict.hintFocus(focusHint), color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
            } else {
                Text(dict.hintExplain(SmartHint(step = s.step, detailed = true)), color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
            }
            Spacer(Modifier.height(12.dp))
            if (revealed) {
                OutlinedButton(
                    onClick = { revealed = false },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.hideSolution, color = Color.White)
                }
            } else {
                Button(
                    onClick = { revealed = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D5AFE)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.showSolution, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onPrev,
                enabled = index > 0,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(dict.prevLesson, color = Color.White.copy(alpha = if (index > 0) 1f else 0.4f))
            }
            Button(
                onClick = onNext,
                enabled = index < Strategies.ALL.size - 1,
                modifier = Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(dict.nextLesson, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .padding(14.dp)
    ) {
        Text(title, color = Color(0xFFFFD54F), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, lineHeight = 20.sp)
    }
}

// Chú thích màu (khớp màu tô gợi ý trong SudokuBoard)
@Composable
private fun Legend(dict: Dictionary, placement: Boolean, hasCover: Boolean) {
    val items = buildList {
        add(Color(0xFFFFEB3B) to dict.legendHouse)
        if (hasCover) add(Color(0xFFFF9800) to dict.legendCover)
        add(Color(0xFF42A5F5) to dict.legendPattern)
        if (placement) add(Color(0xFF66BB6A) to dict.legendTarget) else add(Color(0xFFEF5350) to dict.legendElim)
    }
    // 2 cột để vừa màn hình hẹp khi có 4 mục
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                pair.forEach { (c, label) -> LegendItem(c, label, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LegendItem(c: Color, label: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(c.copy(alpha = 0.6f)))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Muted, fontSize = 12.sp)
    }
}
