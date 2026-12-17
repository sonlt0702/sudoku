package com.lts.puzzlegaming.sudoku.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lts.puzzlegaming.sudoku.data.model.BoardTheme
import com.lts.puzzlegaming.sudoku.data.model.BoardThemes
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import com.lts.puzzlegaming.sudoku.data.model.GameMode
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.data.model.MissionProgress
import com.lts.puzzlegaming.sudoku.data.model.MissionType
import com.lts.puzzlegaming.sudoku.data.model.Settings
import com.lts.puzzlegaming.sudoku.data.model.formatTime
import com.lts.puzzlegaming.sudoku.ui.components.AdBanner
import com.lts.puzzlegaming.sudoku.ui.viewmodel.GameViewModel
import com.lts.puzzlegaming.sudoku.ui.viewmodel.HomeInfo
import com.lts.puzzlegaming.sudoku.util.AppUpdater
import com.lts.puzzlegaming.sudoku.util.Dictionary
import com.lts.puzzlegaming.sudoku.util.UpdateState
import java.util.Calendar

private val Surface = Color.White.copy(alpha = 0.06f)
private val SurfaceBorder = Color.White.copy(alpha = 0.08f)
private val Muted = Color.White.copy(alpha = 0.6f)

// Mỗi độ khó một dải màu riêng
private fun diffBrush(d: Difficulty): List<Color> = when (d) {
    Difficulty.EASY -> listOf(Color(0xFF43C59E), Color(0xFF237A5F))
    Difficulty.MEDIUM -> listOf(Color(0xFF4F8EF7), Color(0xFF2B4FB8))
    Difficulty.HARD -> listOf(Color(0xFFFFA94D), Color(0xFFD9480F))
    Difficulty.EXPERT -> listOf(Color(0xFFF06595), Color(0xFFA61E4D))
    Difficulty.MASTER -> listOf(Color(0xFFB04BFF), Color(0xFFFF5F1F))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: GameViewModel, settings: Settings) {
    val state by viewModel.uiState.collectAsState()
    val home by viewModel.home.collectAsState()
    val dict = remember(settings.isVietnamese) { Dictionary(settings.isVietnamese) }
    val theme = BoardThemes[settings.themeIndex.coerceIn(BoardThemes.indices)]
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val now = remember { Calendar.getInstance() }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Box(modifier = Modifier.weight(1f)) {
            GridBackdrop(theme)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp)
            ) {
                Header(dict, now.get(Calendar.HOUR_OF_DAY)) { showSettings = true }
                Spacer(Modifier.height(18.dp))
                StatsRow(home, dict)
                Spacer(Modifier.height(18.dp))

                if (state.inProgress && !state.isLoading) {
                    ContinueCard(state, theme, dict) { viewModel.resumeGame() }
                    Spacer(Modifier.height(22.dp))
                }

                SectionTitle(dict.newGameTitle)
                DifficultyCarousel(home, dict) { viewModel.selectDifficulty(it) }
                Spacer(Modifier.height(10.dp))
                Text(
                    dict.diffDesc(home.selectedDifficulty),
                    color = Muted, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                PlayButton(home.selectedDifficulty, dict.playWith(dict.diff(home.selectedDifficulty))) {
                    viewModel.startGame()
                }

                Spacer(Modifier.height(24.dp))
                SectionTitle(dict.moreModes)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DailyTile(home, dict, now) { viewModel.startDailyChallenge() }
                    CustomTile(dict) { viewModel.startCustomGame() }
                }
                Spacer(Modifier.height(12.dp))
                TutorialTile(dict) { viewModel.startTutorial() }
                Spacer(Modifier.height(12.dp))
                StrategyTile(dict) { viewModel.openStrategies() }
                Spacer(Modifier.height(12.dp))
                LeaderboardTile(dict) { viewModel.openLeaderboard() }

                Spacer(Modifier.height(24.dp))
                SectionTitle(dict.missionsTitle)
                MissionsCard(home.missions, dict)
                Spacer(Modifier.height(16.dp))
            }
        }
        // Có bản mới trên Play: thẻ cố định ngay trên banner, không bị cuộn mất
        UpdateCard(AppUpdater.state, dict)
        // Banner chỉ đặt ở màn hình chính, không chiếm chỗ bàn chơi
        AdBanner()
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF1B2040),
            contentColor = Color.White
        ) {
            SettingsSheet(viewModel, settings, home, dict)
        }
    }
}

// ---------------- Nền & đầu trang ----------------

// Lưới Sudoku mờ nghiêng nhẹ ở góc trên + quầng sáng theo màu giao diện
@Composable
private fun GridBackdrop(theme: BoardTheme) {
    val glow = Color(theme.accent)
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(
            Brush.radialGradient(listOf(glow.copy(alpha = 0.22f), Color.Transparent), Offset(size.width * 0.85f, 0f), size.width * 0.9f),
            radius = size.width * 0.9f,
            center = Offset(size.width * 0.85f, 0f)
        )
        val cell = size.width * 0.075f
        val originX = size.width - cell * 8.2f
        val originY = -cell * 1.5f
        for (k in 0..9) {
            val alpha = if (k % 3 == 0) 0.05f else 0.02f
            val w = if (k % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
            drawLine(Color.White.copy(alpha = alpha), Offset(originX + k * cell, originY), Offset(originX + k * cell, originY + 9 * cell), w)
            drawLine(Color.White.copy(alpha = alpha), Offset(originX, originY + k * cell), Offset(originX + 9 * cell, originY + k * cell), w)
        }
    }
}

@Composable
private fun Header(dict: Dictionary, hour: Int, onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(dict.greeting(hour), color = Muted, fontSize = 14.sp)
            Text(
                dict.appTitle,
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif,
                letterSpacing = 4.sp
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Surface)
                .border(1.dp, SurfaceBorder, CircleShape)
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center
        ) {
            Text("⚙", fontSize = 22.sp, color = Color.White)
        }
    }
}

@Composable
private fun StatsRow(home: HomeInfo, dict: Dictionary) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatPill("🔥", home.streak.toString(), dict.streakLabel, Color(0xFFFF8A4C))
        StatPill("⭐", home.stars.toString(), dict.starsLabel, Color(0xFFFFC94D))
        StatPill("🏆", home.wins.values.sum().toString(), dict.winsLabel, Color(0xFF69DB7C))
    }
}

@Composable
private fun RowScope.StatPill(icon: String, value: String, label: String, color: Color) {
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.width(6.dp))
        Column {
            Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
            Text(label, color = color, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
    )
}

// ---------------- Ván đang chơi ----------------

@Composable
private fun ContinueCard(state: GameState, theme: BoardTheme, dict: Dictionary, onResume: () -> Unit) {
    val open = state.givens.indices.filter { state.givens[it] == 0 }
    val percent = when {
        state.isSetup -> state.board.count { it != 0 } * 100 / 81
        open.isEmpty() -> 100
        else -> open.count { state.board[it] == state.solution[it] } * 100 / open.size
    }
    val modeLabel = when (state.mode) {
        GameMode.DAILY -> "📅 " + dict.dailyShort
        GameMode.CUSTOM -> dict.customMode
        GameMode.CLASSIC -> dict.diff(state.difficulty)
        GameMode.TUTORIAL -> dict.tutorialMode
    }
    val accent = diffBrush(state.difficulty)
    val pulse by rememberInfiniteTransition(label = "resume").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "resumePulse"
    )

    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(accent[0].copy(alpha = 0.35f), accent[1].copy(alpha = 0.15f))))
            .border(1.dp, accent[0].copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            .clickable(onClick = onResume)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniBoardPreview(state, theme)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(dict.continueTitle, color = Muted, fontSize = 12.sp)
            Text(modeLabel, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.isSetup) dict.clues(state.board.count { it != 0 })
                else "⏱ ${formatTime(state.elapsedSec)}  ·  ${dict.mistakes} ${state.mistakes}/3",
                color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            ProgressBar(percent / 100f, accent[0])
            Spacer(Modifier.height(3.dp))
            Text(dict.progress(percent), color = accent[0], fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = accent[1], fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
    }
}

// Ảnh thu nhỏ bàn cờ đang chơi: ô cho sẵn & ô đã điền là các ô vuông nhỏ
@Composable
private fun MiniBoardPreview(state: GameState, theme: BoardTheme) {
    val given = Color(theme.given)
    val input = Color(theme.input)
    val line = Color(theme.line)
    Canvas(
        Modifier
            .size(86.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(theme.board))
    ) {
        val step = size.width / 9f
        val pad = step * 0.18f
        for (i in 0 until 81) {
            if (state.board[i] == 0) continue
            val color = if (state.isSetup || state.givens[i] != 0) given.copy(alpha = 0.8f) else input.copy(alpha = 0.85f)
            drawRoundRect(
                color,
                topLeft = Offset((i % 9) * step + pad, (i / 9) * step + pad),
                size = Size(step - 2 * pad, step - 2 * pad),
                cornerRadius = CornerRadius(step * 0.15f)
            )
        }
        for (k in 1 until 9) {
            val isThick = k % 3 == 0
            val c = if (isThick) line else line.copy(alpha = 0.15f)
            val w = if (isThick) 1.5.dp.toPx() else 0.5.dp.toPx()
            drawLine(c, Offset(k * step, 0f), Offset(k * step, size.height), w)
            drawLine(c, Offset(0f, k * step), Offset(size.width, k * step), w)
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.12f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
    }
}

// ---------------- Chọn độ khó ----------------

@Composable
private fun DifficultyCarousel(home: HomeInfo, dict: Dictionary, onSelect: (Difficulty) -> Unit) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (home.selectedDifficulty.ordinal - 1).coerceAtLeast(0))
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(Difficulty.values().toList()) { _, d ->
            DifficultyCard(d, d == home.selectedDifficulty, home, dict) { onSelect(d) }
        }
    }
}

@Composable
private fun DifficultyCard(d: Difficulty, selected: Boolean, home: HomeInfo, dict: Dictionary, onClick: () -> Unit) {
    val colors = diffBrush(d)
    val scale by animateFloatAsState(if (selected) 1f else 0.92f, tween(220), label = "diffScale")
    val bestTime = home.bestTimes[d] ?: 0L
    Column(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (selected) 1f else 0.75f }
            .width(136.dp)
            .height(176.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(colors))
            .border(
                if (selected) 3.dp else 0.dp,
                if (selected) Color.White else Color.Transparent,
                RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        // Chấm cấp độ 1..5
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in 0 until Difficulty.values().size) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (k <= d.ordinal) 0.95f else 0.3f))
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (d == Difficulty.MASTER) Text("🔥", fontSize = 22.sp)
        Text(dict.diff(d), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Text(dict.diffShort(d), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        // Điểm cao nhất của độ khó này (lưu trên máy)
        val bestScore = home.bestScores[d] ?: 0L
        Text(
            "⭐ ${if (bestScore > 0) bestScore.toString() else "--"}",
            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (bestTime > 0) "⏱ ${formatTime(bestTime)}" else "⏱ --:--",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Text("🏆 ${home.wins[d] ?: 0}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlayButton(d: Difficulty, text: String, onClick: () -> Unit) {
    val colors = diffBrush(d)
    val shine by rememberInfiniteTransition(label = "play").animateFloat(
        0.85f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "playShine"
    )
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(colors.map { it.copy(alpha = shine) }))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

// ---------------- Chế độ khác ----------------

// Ô thử thách ngày kiểu tờ lịch
@Composable
private fun RowScope.DailyTile(home: HomeInfo, dict: Dictionary, now: Calendar, onClick: () -> Unit) {
    val solved = home.dailyTime > 0
    Column(
        modifier = Modifier
            .weight(1f)
            .height(168.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Surface)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .width(78.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                dict.monthLabel(now.get(Calendar.MONTH)),
                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(Color(0xFFE5484D)).padding(vertical = 3.dp)
            )
            Text(
                now.get(Calendar.DAY_OF_MONTH).toString(),
                color = Color(0xFF1B2040), fontSize = 32.sp, fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif
            )
        }
        Spacer(Modifier.weight(1f))
        Text(dict.dailyShort, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            if (solved) "✅ ${formatTime(home.dailyTime)}" else dict.dailyNotSolved,
            color = if (solved) Color(0xFF69DB7C) else Muted, fontSize = 12.sp
        )
    }
}

@Composable
private fun RowScope.CustomTile(dict: Dictionary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .height(168.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Surface)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = 78.dp, height = 62.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF20C997), Color(0xFF0B7285)))),
            contentAlignment = Alignment.Center
        ) {
            Text("✍", fontSize = 30.sp, color = Color.White)
        }
        Spacer(Modifier.weight(1f))
        Text(dict.customMode.removePrefix("✍ "), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(dict.customShortDesc, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

// Thẻ "Hướng dẫn cho người mới" (ngang cả màn hình)
@Composable
private fun TutorialTile(dict: Dictionary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF69DB7C).copy(alpha = 0.22f), Color(0xFF4F8EF7).copy(alpha = 0.12f))))
            .border(1.dp, Color(0xFF69DB7C).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF69DB7C), Color(0xFF2B8A3E)))),
            contentAlignment = Alignment.Center
        ) {
            Text("🎓", fontSize = 26.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(dict.tutorialTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(dict.tutorialDesc, color = Muted, fontSize = 12.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.7f), fontSize = 28.sp, fontWeight = FontWeight.Light)
    }
}

// Thẻ "Học chiến lược"
@Composable
private fun StrategyTile(dict: Dictionary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFB04BFF).copy(alpha = 0.22f), Color(0xFFF06595).copy(alpha = 0.12f))))
            .border(1.dp, Color(0xFFB04BFF).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFB04BFF), Color(0xFF5F3DC4)))),
            contentAlignment = Alignment.Center
        ) {
            Text("🧠", fontSize = 26.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(dict.strategyTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(dict.strategyDesc, color = Muted, fontSize = 12.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.7f), fontSize = 28.sp, fontWeight = FontWeight.Light)
    }
}

@Composable
private fun LeaderboardTile(dict: Dictionary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFC94D).copy(alpha = 0.22f), Color(0xFF26C6DA).copy(alpha = 0.12f))))
            .border(1.dp, Color(0xFFFFC94D).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFC94D), Color(0xFFE8890C)))),
            contentAlignment = Alignment.Center
        ) {
            Text("🌍", fontSize = 26.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(dict.leaderboardTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(dict.leaderboardDesc, color = Muted, fontSize = 12.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.7f), fontSize = 28.sp, fontWeight = FontWeight.Light)
    }
}

// ---------------- Cập nhật trong app ----------------

@Composable
private fun UpdateCard(state: UpdateState, dict: Dictionary) {
    if (state == UpdateState.None) return
    val accent = Color(0xFF4CAF50)
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1E3A2B))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (state == UpdateState.Ready) "✅" else "🚀", fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when (state) {
                    UpdateState.Ready -> dict.updateReady
                    is UpdateState.Downloading -> dict.updateDownloading(state.percent)
                    else -> dict.updateAvailable
                },
                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            Text(
                if (state == UpdateState.Ready) dict.updateReadyDesc else dict.updateAvailableDesc,
                color = Muted, fontSize = 12.sp
            )
        }
        when (state) {
            UpdateState.Available -> {
                Text(
                    dict.later, color = Muted, fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { AppUpdater.dismiss() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                )
                UpdateButton(dict.update, accent) { AppUpdater.start() }
            }
            UpdateState.Ready -> UpdateButton(dict.restart, accent) { AppUpdater.install() }
            else -> {}
        }
    }
}

@Composable
private fun UpdateButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

// ---------------- Nhiệm vụ ----------------

@Composable
private fun MissionsCard(missions: List<MissionProgress>, dict: Dictionary) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Surface)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        missions.forEach { m ->
            val fraction = m.progress.coerceAtMost(m.type.target) / m.type.target.toFloat()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                ProgressRing(fraction, m.done)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(dict.missionText(m.type), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "${m.progress.coerceAtMost(m.type.target)}/${m.type.target}",
                        color = Muted, fontSize = 11.sp
                    )
                }
                Text(
                    "+${MissionType.STARS_PER_MISSION}⭐",
                    color = if (m.done) Color(0xFFFFC94D) else Color.White.copy(alpha = 0.35f),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProgressRing(fraction: Float, done: Boolean) {
    val color = if (done) Color(0xFF69DB7C) else Color(0xFF4F8EF7)
    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(if (done) "✓" else "${(fraction * 100).toInt()}", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------- Bảng cài đặt ----------------

@Composable
private fun SettingsSheet(viewModel: GameViewModel, settings: Settings, home: HomeInfo, dict: Dictionary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(dict.settings, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(16.dp))

        SheetLabel(dict.general)
        SheetGroup {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🌐  ${dict.language}", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Segmented(listOf("Tiếng Việt", "English"), if (settings.isVietnamese) 0 else 1) { idx ->
                    if ((idx == 0) != settings.isVietnamese) viewModel.toggleLanguage()
                }
            }
            SwitchRow("🔊  ${dict.sound}", null, settings.isSoundEnabled) { viewModel.toggleSound() }
            SwitchRow("📳  ${dict.vibration}", null, settings.isHapticEnabled) { viewModel.toggleHaptic() }
        }

        Spacer(Modifier.height(18.dp))
        SheetLabel(dict.gameplay)
        SheetGroup {
            SwitchRow("✨  ${dict.autoFill}", dict.autoFillDesc, settings.autoFill) { viewModel.toggleAutoFill() }
            SwitchRow("✏  ${dict.autoRemoveNotes}", null, settings.autoRemoveNotes) { viewModel.toggleAutoRemoveNotes() }
            SwitchRow("🔦  ${dict.highlightSame}", null, settings.highlightSame) { viewModel.toggleHighlightSame() }
        }

        Spacer(Modifier.height(18.dp))
        SheetLabel(dict.themesTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BoardThemes.forEachIndexed { i, t ->
                val unlocked = home.starsEarned >= t.starsRequired
                val selected = settings.themeIndex == i
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(Color(t.backgroundTop), Color(t.backgroundBottom))))
                        .border(
                            2.dp, if (selected) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = unlocked) { viewModel.selectTheme(i) }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ThemeSwatch(t)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (unlocked) dict.themeName(t) else "🔒 ${t.starsRequired}⭐",
                        color = Color.White.copy(alpha = if (unlocked) 1f else 0.6f),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text.uppercase(), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SheetGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
    ) { content() }
}

@Composable
private fun SwitchRow(title: String, desc: String?, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp)
            if (desc != null) Text(desc, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF4F8EF7))
        )
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(3.dp)
    ) {
        options.forEachIndexed { i, label ->
            Text(
                label,
                color = if (i == selected) Color(0xFF1B2040) else Color.White,
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (i == selected) Color.White else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

// Mẫu bàn cờ 3x3 thu nhỏ để xem trước giao diện
@Composable
private fun ThemeSwatch(t: BoardTheme) {
    Column(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(t.line))
            .padding(1.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        for (r in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                for (c in 0 until 3) {
                    val k = r * 3 + c
                    Box(
                        Modifier
                            .size(16.dp)
                            .background(Color(if (k == 4) t.accent else t.board)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (k % 2 == 0) {
                            Text((k + 1).toString(), fontSize = 9.sp, lineHeight = 9.sp, color = Color(if (k == 4) t.input else t.given))
                        }
                    }
                }
            }
        }
    }
}
