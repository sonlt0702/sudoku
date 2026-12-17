package com.lts.puzzlegaming.sudoku.ui.screens

import android.app.Activity
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lts.puzzlegaming.sudoku.data.model.BoardTheme
import com.lts.puzzlegaming.sudoku.data.model.BoardThemes
import com.lts.puzzlegaming.sudoku.data.model.GameMode
import com.lts.puzzlegaming.sudoku.data.model.GameRules
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.data.model.SetupResult
import com.lts.puzzlegaming.sudoku.data.model.SmartHint
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.lts.puzzlegaming.sudoku.data.model.Settings
import com.lts.puzzlegaming.sudoku.data.model.formatTime
import com.lts.puzzlegaming.sudoku.logic.Tutorial
import com.lts.puzzlegaming.sudoku.ui.components.AdBanner
import com.lts.puzzlegaming.sudoku.ui.components.BoardLabelsFrame
import com.lts.puzzlegaming.sudoku.ui.components.SudokuBoard
import com.lts.puzzlegaming.sudoku.ui.viewmodel.GameEvent
import com.lts.puzzlegaming.sudoku.ui.viewmodel.GameViewModel
import com.lts.puzzlegaming.sudoku.util.Dictionary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// Khoảng bàn cờ được lấn ra mỗi bên vào phần lề 12dp của màn chơi
private val BoardBleed = 8.dp

// Chữ bay lên rồi mờ dần phía trên bàn cờ
private class Floater(val id: Long, val text: String, val color: Color)

@Composable
fun GameScreen(viewModel: GameViewModel, settings: Settings) {
    val state by viewModel.uiState.collectAsState()
    val rewardedReady by viewModel.rewardedReady.collectAsState()
    val dict = remember(settings.isVietnamese) { Dictionary(settings.isVietnamese) }
    val theme = BoardThemes[settings.themeIndex.coerceIn(BoardThemes.indices)]
    val activity = LocalContext.current as? Activity
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    val floaters = remember { mutableStateListOf<Floater>() }
    val home by viewModel.home.collectAsState()
    var showHintShop by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var pausedForRules by remember { mutableStateOf(false) }

    val currentSettings by rememberUpdatedState(settings)
    val currentDict by rememberUpdatedState(dict)

    fun haptic(type: Int) {
        if (currentSettings.isHapticEnabled) view.performHapticFeedback(type)
    }

    fun float(text: String, color: Color) {
        floaters += Floater(System.nanoTime(), text, color)
    }

    BackHandler { viewModel.goToHome() }
    // Đang mở bảng quy tắc thì nút Back chỉ đóng bảng
    BackHandler(enabled = showRules) {
        showRules = false
        if (pausedForRules) viewModel.setPaused(false)
        pausedForRules = false
    }

    // Nhận sự kiện từ ViewModel → chạy hiệu ứng
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            val d = currentDict
            when (e) {
                is GameEvent.Placed -> haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                is GameEvent.Mistake -> {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    float(d.wrong, Color(0xFFFF5252))
                    scope.launch {
                        for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) shake.animateTo(x, tween(45))
                    }
                }
                is GameEvent.UnitsCompleted -> {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    if (e.points > 0) float("+${e.points}", Color(0xFFFFD54F))
                }
                GameEvent.HintUsed -> haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                is GameEvent.MissionDone -> e.missions.forEach {
                    float("🎯 ${d.missionText(it)} +2⭐", Color(0xFF69F0AE))
                }
                GameEvent.Won, GameEvent.GameOver -> haptic(HapticFeedbackConstants.LONG_PRESS)
                GameEvent.AutoFillStarted -> float(d.autoFilling, Color(0xFF80D8FF))
                is GameEvent.ScanImported -> {
                    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                    float(d.scanImported(e.count), Color(0xFF80D8FF))
                    if (e.unreadable > 0) float(d.scanUnreadable(e.unreadable), Color(0xFFFFB74D))
                }
                GameEvent.NotesFilled -> {
                    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                    float(d.notesFilled, Color(0xFF8C9EFF))
                }
                is GameEvent.HintsGained -> {
                    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                    float(d.hintsGained(e.count), Color(0xFFFFD54F))
                }
                GameEvent.TutorialCorrect -> {
                    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                    float(d.tutorialCorrect, Color(0xFF69F0AE))
                }
                GameEvent.TutorialWrong -> {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    scope.launch {
                        for (x in listOf(10f, -8f, 6f, -4f, 0f)) shake.animateTo(x, tween(45))
                    }
                }
                GameEvent.NotesCleared -> {
                    haptic(HapticFeedbackConstants.VIRTUAL_KEY)
                    float(d.notesCleared, Color(0xFFB0BEC5))
                }
                GameEvent.SetupRejected -> {
                    haptic(HapticFeedbackConstants.LONG_PRESS)
                    scope.launch {
                        for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) shake.animateTo(x, tween(45))
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Banner trên cùng; giữ sẵn chỗ 50dp để bàn cờ không bị nhảy khi quảng cáo tải xong
            Box(
                modifier = Modifier.fillMaxWidth().height(50.dp),
                contentAlignment = Alignment.Center
            ) {
                AdBanner()
            }
            Spacer(Modifier.height(6.dp))
            TopBar(
                state, dict,
                onHome = { viewModel.goToHome() },
                onPause = { viewModel.setPaused(!state.isPaused) },
                onRules = {
                    // Đọc quy tắc thì tạm dừng đồng hồ, đóng lại thì chơi tiếp
                    pausedForRules = state.inProgress && !state.isPaused && !state.isSetup && !state.isLoading
                    if (pausedForRules) viewModel.setPaused(true)
                    showRules = true
                }
            )
            Spacer(Modifier.height(10.dp))

            BoxWithConstraints(
                modifier = Modifier
                    // fill = false: chỉ cao đúng bằng bàn cờ → thanh công cụ + phím số nằm sát ngay dưới,
                    // khoảng trống dư dồn xuống đáy màn hình
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
                // Ghim bàn cờ lên trên để không bị nhảy khi phần dưới đổi chiều cao (vd. mở khung gợi ý)
                contentAlignment = Alignment.TopCenter
            ) {
                // Bàn cờ lấn ra phần lề 2 bên (cột nhãn số hàng nằm trong lề) để to hơn,
                // nhưng không vượt quá chiều cao còn trống trên máy màn hình ngắn
                val side = minOf(maxWidth + BoardBleed * 2, maxHeight)
                Box(
                    modifier = Modifier
                        .requiredSize(side)
                        .offset { IntOffset(shake.value.roundToInt(), 0) },
                    contentAlignment = Alignment.Center
                ) {
                    // Chữ cột A–I ở trên, số hàng 1–9 bên trái (khớp tên ô kiểu G3 trong gợi ý)
                    BoardLabelsFrame(state, Modifier.fillMaxSize()) {
                        when {
                            state.isLoading || !state.hasBoard ->
                                LoadingBoard(theme, if (state.isSetup) dict.checking else dict.loading)
                            state.isPaused -> PausedBoard(theme, dict) { viewModel.setPaused(false) }
                            else -> SudokuBoard(
                                state = state,
                                theme = theme,
                                highlightSame = settings.highlightSame,
                                onCellClick = {
                                    haptic(HapticFeedbackConstants.CLOCK_TICK)
                                    viewModel.onCellTap(it)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                // Chữ bay
                floaters.forEach { f ->
                    key(f.id) { FloatingText(f) { floaters.remove(f) } }
                }
            }

            val smartHint = state.smartHint
            Spacer(Modifier.height(12.dp))
            if (state.isTutorial && !state.isWon) {
                // Hướng dẫn: thay Ghi nhanh + thanh công cụ bằng khung chỉ dẫn từng bước
                TutorialPanel(state, dict)
            } else if (smartHint == null || state.isPaused) {
                QuickInputBar(state, settings.quickInput, dict) { viewModel.toggleQuickInput() }
            }
            Spacer(Modifier.height(12.dp))
            if (state.isTutorial) {
                // Không có thanh công cụ trong hướng dẫn
            } else if (smartHint != null && !state.isPaused) {
                // Gợi ý thông minh chiếm chỗ thanh công cụ + bàn phím số tới khi đóng / áp dụng
                HintPanel(
                    hint = smartHint,
                    dict = dict,
                    onDetail = { viewModel.showHintDetail() },
                    onApply = { viewModel.applyHint() },
                    onClose = { viewModel.closeHint() }
                )
            } else if (state.isSetup) {
                SetupToolBar(
                    state = state,
                    dict = dict,
                    onUndo = { viewModel.undo() },
                    onErase = { viewModel.erase() },
                    onClearAll = { viewModel.clearSetup() },
                    onScan = { showScanner = true },
                    onConfirm = { viewModel.confirmSetup() }
                )
            } else {
                ToolBar(
                    state = state,
                    dict = dict,
                    onUndo = { viewModel.undo() },
                    onErase = { viewModel.erase() },
                    onNotes = { viewModel.toggleNotesMode() },
                    onFastNotes = { viewModel.toggleAutoNotes() },
                    onHint = {
                        if (state.hintsLeft > 0) viewModel.useHint() else showHintShop = true
                    }
                )
            }
            if (smartHint == null || state.isPaused) {
                Spacer(Modifier.height(10.dp))
                // Hướng dẫn luôn theo kiểu "chọn ô trước, bấm số sau" để người mới dễ theo
                NumberPad(state, theme) { if (state.isTutorial) viewModel.inputNumber(it) else viewModel.onNumberKey(it) }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Quét đề từ ảnh (chỉ ở màn Tự nhập đề), phủ toàn màn hình
        if (showScanner && state.isSetup) {
            ScanScreen(
                dict = dict,
                onResult = {
                    showScanner = false
                    viewModel.importScan(it.digits, it.unreadable)
                },
                onClose = { showScanner = false }
            )
        }

        AnimatedVisibility(
            visible = showRules,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.94f),
            exit = fadeOut(tween(150))
        ) {
            RulesDialog(dict) {
                showRules = false
                if (pausedForRules) viewModel.setPaused(false)
                pausedForRules = false
            }
        }

        AnimatedVisibility(
            visible = showHintShop && state.inProgress,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(150))
        ) {
            HintShopDialog(
                hintsLeft = state.hintsLeft,
                stars = home.stars,
                adReady = rewardedReady,
                dict = dict,
                onWatchAd = { activity?.let { viewModel.watchAdForHint(it) } },
                onExchange = { viewModel.exchangeStarForHint() },
                onUseHint = {
                    showHintShop = false
                    viewModel.useHint()
                },
                onClose = { showHintShop = false }
            )
        }

        AnimatedVisibility(
            visible = state.setupResult != null,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(150))
        ) {
            // Giữ kết quả cuối để nội dung không biến mất trong lúc chạy hiệu ứng đóng
            val result = remember { mutableStateOf(SetupResult.SUCCESS) }
            state.setupResult?.let { result.value = it }
            SetupResultDialog(
                result = result.value,
                clues = state.board.count { it != 0 },
                difficulty = dict.diff(state.difficulty),
                dict = dict,
                onDismiss = { viewModel.dismissSetupResult() },
                onReenter = { viewModel.clearSetup() }
            )
        }

        AnimatedVisibility(
            visible = state.isFinished,
            enter = fadeIn(tween(300)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(200))
        ) {
            FinishOverlay(
                state = state,
                dict = dict,
                canRevive = state.isGameOver && !state.reviveUsed && rewardedReady,
                onRevive = { activity?.let { viewModel.watchAdForRevive(it) } },
                onNewGame = { activity?.let { viewModel.newGameAfterFinish(it) } },
                onHome = { activity?.let { viewModel.homeAfterFinish(it) } ?: viewModel.goToHome() }
            )
        }
    }
}

@Composable
private fun FloatingText(f: Floater, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        onDone()
    }
    Text(
        f.text,
        color = f.color,
        fontSize = 26.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.graphicsLayer {
            translationY = -progress.value * 160f
            alpha = 1f - progress.value
            val s = 0.8f + 0.4f * minOf(progress.value * 4f, 1f)
            scaleX = s
            scaleY = s
        }
    )
}

@Composable
private fun TopBar(state: GameState, dict: Dictionary, onHome: () -> Unit, onPause: () -> Unit, onRules: () -> Unit) {
    val animatedScore by animateFloatAsState(state.score.toFloat(), tween(450), label = "score")
    if (state.isSetup) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton("🏠", onHome)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dict.setupTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(dict.setupGuide, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, textAlign = TextAlign.Center)
                Text(dict.clues(state.board.count { it != 0 }), color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            RoundIconButton("📖", onRules)
        }
        return
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton("🏠", onHome)
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                animatedScore.roundToLong().toString(),
                color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black
            )
            // Kỷ lục điểm của độ khó này (lưu trên máy), để người chơi biết mục tiêu cần vượt
            if (state.mode == GameMode.CLASSIC && state.bestScore > 0) {
                Text(
                    "🏆 ${dict.best} ${state.bestScore}",
                    color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
            }
            val modeLabel = when (state.mode) {
                GameMode.DAILY -> "📅 " + dict.diff(state.difficulty)
                GameMode.CUSTOM -> "✍ " + dict.diff(state.difficulty)
                GameMode.CLASSIC -> dict.diff(state.difficulty)
                GameMode.TUTORIAL -> dict.tutorialMode
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(modeLabel, color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                // Hướng dẫn không tính lỗi → ẩn bộ đếm lỗi
                if (!state.isTutorial) {
                    Text(
                        "${dict.mistakes} ${state.mistakes}/${GameRules.MAX_MISTAKES}",
                        color = if (state.mistakes > 0) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
                Text("⏱ ${formatTime(state.elapsedSec)}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1)
            }
        }
        // Nút Quy tắc nằm ngay cạnh nút tạm dừng
        RoundIconButton("📖", onRules, size = 38.dp)
        Spacer(Modifier.width(6.dp))
        RoundIconButton(if (state.isPaused) "▶" else "⏸", onPause, size = 38.dp)
    }
}

@Composable
private fun RoundIconButton(icon: String, onClick: () -> Unit, size: Dp = 42.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(icon, fontSize = 18.sp, color = Color.White)
    }
}

// Bảng quy tắc cách chơi, mở từ nút 📖 cạnh nút tạm dừng
@Composable
private fun RulesDialog(dict: Dictionary, onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF232849))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📖", fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Text(dict.rulesTitle, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                dict.rulesItems.forEach { (icon, title, body) ->
                    Row {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(icon, fontSize = 17.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Color(0xFFFFD54F), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(body, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
                Text(
                    "🎓 ${dict.rulesTutorialTip}",
                    color = Color(0xFF80D8FF), fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF80D8FF).copy(alpha = 0.1f))
                        .padding(10.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D5AFE)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(dict.gotIt, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

// Khung chỉ dẫn từng bước của chế độ hướng dẫn (thay chỗ thanh công cụ)
@Composable
private fun TutorialPanel(state: GameState, dict: Dictionary) {
    val step = state.tutorialStep
    val cell = state.tutorialCell
    if (step < 0 || cell < 0) return
    val selected = state.selected == cell
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Chiều cao cố định: nội dung đổi giữa các bước không làm bàn cờ co / giãn
            .height(TutorialPanelHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF232849))
            .border(1.dp, Color(0xFF69F0AE).copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎓 ${dict.tutorialTitle}", color = Color(0xFF69F0AE), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(dict.tutorialStepOf(step), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        // Thanh tiến độ các bước
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (k in 0 until Tutorial.STEPS) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (k < step) Color(0xFF69F0AE) else if (k == step) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.15f))
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val text = when {
                !selected -> (if (step == 0) dict.tutorialIntro + "\n\n" else "") + dict.tutorialTapCell(dict.cell(cell))
                else -> dict.tutorialReason(Tutorial.reason(state.board, cell))
            }
            Text(text, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
            if (selected) {
                // Chọn sai thì dòng báo sai thay chỗ câu hỏi "Số nào còn thiếu?"
                if (state.tutorialWrong > 0) {
                    Text(
                        dict.tutorialWrong(state.tutorialWrong, Tutorial.housesContaining(state.board, cell, state.tutorialWrong)),
                        color = Color(0xFFFF8A80), fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                } else {
                    Text(dict.tutorialPickNumber, color = Color(0xFFFFD54F), fontSize = 15.sp, lineHeight = 21.sp)
                }
            }
        }
    }
}

private val TutorialPanelHeight = 196.dp

// Bảng "Lấy thêm gợi ý": xem video (+3) hoặc đổi sao (1 sao = 1 gợi ý)
@Composable
private fun HintShopDialog(
    hintsLeft: Int,
    stars: Int,
    adReady: Boolean,
    dict: Dictionary,
    onWatchAd: () -> Unit,
    onExchange: () -> Unit,
    onUseHint: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF232849))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("💡", fontSize = 40.sp)
            Text(
                if (hintsLeft > 0) dict.hintsNow(hintsLeft) else dict.hintShopTitle,
                color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(4.dp))
            Text(dict.hintShopDesc, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))

            ShopOption(
                icon = "📺",
                title = dict.watchVideo,
                sub = if (adReady) dict.watchVideoSub else dict.videoNotReady,
                enabled = adReady,
                accent = Color(0xFF00C853),
                onClick = onWatchAd
            )
            Spacer(Modifier.height(10.dp))
            ShopOption(
                icon = "⭐",
                title = dict.exchangeStar,
                sub = if (stars > 0) dict.starsOwned(stars) else dict.noStars,
                enabled = stars >= GameRules.STARS_PER_HINT,
                accent = Color(0xFFFFB300),
                onClick = onExchange
            )

            Spacer(Modifier.height(18.dp))
            if (hintsLeft > 0) {
                Button(
                    onClick = onUseHint,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D5AFE)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.useHintNow, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Text(dict.close2, color = Color.White)
            }
        }
    }
}

@Composable
private fun ShopOption(icon: String, title: String, sub: String, enabled: Boolean, accent: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (enabled) accent.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 26.sp, modifier = Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.4f })
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = if (enabled) accent else Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun HintPanel(
    hint: SmartHint,
    dict: Dictionary,
    onDetail: () -> Unit,
    onApply: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF232849))
            .border(1.dp, Color(0xFFFFD54F).copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("💡", fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(dict.smartHint.uppercase(), color = Color(0xFFFFD54F), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(dict.hintTitle(hint), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = Color.White, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (hint.detailed || hint.step == null) dict.hintExplain(hint) else dict.hintFocus(hint),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState())
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Ô sai / mở ô: không có gì để "suy nghĩ thêm" → cho áp dụng luôn
            val canApply = hint.detailed || hint.wrongCell >= 0 || hint.step == null
            if (!canApply) {
                Button(
                    onClick = onDetail,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D5AFE)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.hintDetail, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)) {
                    Text(dict.close2, color = Color.White)
                }
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.hintApply, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SetupToolBar(
    state: GameState,
    dict: Dictionary,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onClearAll: () -> Unit,
    onScan: () -> Unit,
    onConfirm: () -> Unit
) {
    val active = state.hasBoard && !state.isLoading
    val hasNumbers = state.board.any { it != 0 }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton("↩", dict.undo, null, active && state.canUndo, false, onUndo)
            ToolButton("⌫", dict.erase, null, active, false, onErase)
            ToolButton("🗑", dict.clearAll, null, active && hasNumbers, false, onClearAll)
            ToolButton("📷", dict.scan, null, active, false, onScan)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onConfirm,
            enabled = active && hasNumbers,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(dict.confirm, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
    }
}

@Composable
private fun SetupResultDialog(
    result: SetupResult,
    clues: Int,
    difficulty: String,
    dict: Dictionary,
    onDismiss: () -> Unit,
    onReenter: () -> Unit
) {
    val success = result == SetupResult.SUCCESS
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF232849))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (success) dict.setupSuccessTitle else dict.setupErrorTitle,
                color = if (success) Color(0xFF69F0AE) else Color(0xFFFF8A80),
                fontSize = 22.sp, fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (success) dict.setupSuccessDesc(difficulty) else dict.setupError(result, clues),
                color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            if (success) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.startSolving, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            } else {
                // Đề sai: bắt buộc nhập lại – sửa các số đã nhập hoặc xóa hết để nhập từ đầu
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onReenter, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)) {
                        Text(dict.reenter, color = Color.White)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("✏ ${dict.fixBoard}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingBoard(theme: BoardTheme, text: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(theme.board)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = Color(theme.input))
        Spacer(Modifier.height(12.dp))
        Text(text, color = Color(theme.given), fontSize = 15.sp)
    }
}

// Tạm dừng thì che bàn cờ để không "gian lận" thời gian
@Composable
private fun PausedBoard(theme: BoardTheme, dict: Dictionary, onResume: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(theme.board))
            .clickable(onClick = onResume),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("⏸", fontSize = 48.sp, color = Color(theme.given))
        Text(dict.paused, color = Color(theme.given), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onResume,
            colors = ButtonDefaults.buttonColors(containerColor = Color(theme.input)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("▶  ${dict.resume}", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ToolBar(
    state: GameState,
    dict: Dictionary,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onFastNotes: () -> Unit,
    onHint: () -> Unit
) {
    val active = state.hasBoard && !state.isFinished && !state.isPaused && !state.isLoading && !state.isAutoFilling
    val hasEmpty = state.hasBoard && state.board.any { it == 0 }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ToolButton("↩", dict.undo, null, active && state.canUndo, false, onUndo)
        ToolButton("⌫", dict.erase, null, active, false, onErase)
        ToolButton("✏", dict.notes, if (state.notesMode) "ON" else "OFF", active, state.notesMode, onNotes)
        // Bật/tắt: chưa điền → "Tự ghi chú", đã điền → sáng lên thành "Xóa ghi chú"
        if (state.autoNotesOn) {
            ToolButton("🧹", dict.clearNotes, null, active, true, onFastNotes)
        } else {
            ToolButton("⚡", dict.fastNotes, null, active && hasEmpty, false, onFastNotes)
        }
        // Hết lượt vẫn bấm được → mở bảng "Lấy thêm gợi ý" (xem video / đổi sao)
        ToolButton("💡", dict.hint, if (state.hintsLeft > 0) state.hintsLeft.toString() else "+", active, false, onHint)
    }
}

@Composable
private fun RowScope.ToolButton(
    icon: String,
    label: String,
    badge: String?,
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) Color(0xFF3D5AFE) else Color.White.copy(alpha = 0.08f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Text(
                icon, fontSize = 22.sp, color = Color.White,
                modifier = Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.35f }
            )
            if (badge != null) {
                Text(
                    badge,
                    fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 16.dp, y = (-4).dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (highlighted) Color(0xFF00C853) else Color(0xFFFF7043))
                        .padding(horizontal = 4.dp)
                )
            }
        }
        Text(
            label, fontSize = 11.sp, maxLines = 1,
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.4f)
        )
    }
}

private val QuickColor = Color(0xFFFFB300)

// Thanh bật/tắt Ghi nhanh (chọn số trước, chạm ô sau) kèm dòng hướng dẫn ngắn
@Composable
private fun QuickInputBar(state: GameState, on: Boolean, dict: Dictionary, onToggle: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            when {
                !on -> dict.quickOff
                state.quickDigit == 0 -> dict.quickPick
                state.notesMode -> dict.quickTapNote(state.quickDigit)
                else -> dict.quickTap(state.quickDigit)
            },
            color = if (on) QuickColor else Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (on) QuickColor else Color.White.copy(alpha = 0.08f))
                .border(1.dp, if (on) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🎯 ${dict.quickInput}", color = if (on) Color(0xFF1B2040) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text(
                if (on) "ON" else "OFF",
                color = if (on) Color.White else Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Color(0xFF00C853) else Color(0xFFFF7043))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun NumberPad(state: GameState, theme: BoardTheme, onNumber: (Int) -> Unit) {
    val active = state.hasBoard && !state.isFinished && !state.isPaused && !state.isLoading && !state.isAutoFilling
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (v in 1..9) {
            val remaining = if (state.hasBoard) 9 - state.placedCount(v) else 9
            val enabled = active && remaining > 0
            val picked = state.quickDigit == v // Số đang chọn ở chế độ Ghi nhanh
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            !enabled -> Color.White.copy(alpha = 0.04f)
                            picked -> QuickColor
                            state.notesMode -> Color(0xFF3D5AFE).copy(alpha = 0.35f)
                            else -> Color.White.copy(alpha = 0.12f)
                        }
                    )
                    .border(
                        if (picked) 2.dp else 1.dp,
                        when {
                            picked && enabled -> Color.White
                            state.notesMode && enabled -> Color(0xFF8C9EFF)
                            else -> Color.Transparent
                        },
                        RoundedCornerShape(12.dp)
                    )
                    .clickable(enabled = enabled) { onNumber(v) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    v.toString(),
                    fontSize = if (state.notesMode) 20.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        !enabled -> Color.White.copy(alpha = 0.2f)
                        picked -> Color(0xFF1B2040)
                        else -> Color.White
                    }
                )
                Text(
                    if (remaining > 0) remaining.toString() else "✓",
                    fontSize = 10.sp,
                    color = if (picked && enabled) Color(0xFF1B2040).copy(alpha = 0.7f)
                    else Color(theme.accent).copy(alpha = if (enabled) 0.9f else 0.3f)
                )
            }
        }
    }
}

@Composable
private fun FinishOverlay(
    state: GameState,
    dict: Dictionary,
    canRevive: Boolean,
    onRevive: () -> Unit,
    onNewGame: () -> Unit,
    onHome: () -> Unit
) {
    val counter = remember { Animatable(0f) }
    LaunchedEffect(state.isWon, state.score) {
        counter.snapTo(0f)
        counter.animateTo(state.score.toFloat(), tween(1200, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF232849))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isWon && state.isTutorial) {
                Text(dict.tutorialDoneTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(dict.tutorialDoneDesc, color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
            } else if (state.isWon) {
                Text(dict.winTitle, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(8.dp))
                Text(
                    counter.value.roundToLong().toString(),
                    color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Black
                )
                if (state.newBestScore) {
                    Text("🏆 ${dict.newBestScore}", color = Color(0xFFFFD54F), fontSize = 15.sp, fontWeight = FontWeight.Black)
                }
                if (state.newBestTime) {
                    Text("🏆 ${dict.newBestTime}", color = Color(0xFFFFD54F), fontSize = 15.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(14.dp))
                if (state.mode == GameMode.CLASSIC) {
                    StatRow(dict.bestScore, state.bestScore.toString())
                }
                StatRow(dict.time, formatTime(state.elapsedSec))
                // Lần thắng đầu tiên ở độ khó này cũng hiện "Nhanh nhất" (chính là thời gian ván này)
                if (state.mode == GameMode.CLASSIC) {
                    val best = if (state.bestTime > 0) minOf(state.bestTime, state.elapsedSec) else state.elapsedSec
                    StatRow(dict.bestTime, formatTime(best))
                }
                StatRow(dict.mistakes, "${state.mistakes}/${GameRules.MAX_MISTAKES}")
                if (state.timeBonus > 0) StatRow(dict.timeBonus, "+${state.timeBonus}")
                if (state.noMistakeBonus > 0) StatRow(dict.mistakeBonus(state.mistakes), "+${state.noMistakeBonus}")
            } else {
                Text("💔", fontSize = 44.sp)
                Text(dict.gameOverTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(dict.gameOverDesc(GameRules.MAX_MISTAKES), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                StatRow(dict.score, state.score.toString())
                StatRow(dict.time, formatTime(state.elapsedSec))
            }
            Spacer(Modifier.height(20.dp))

            if (canRevive) {
                Button(
                    onClick = onRevive,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(dict.secondChance, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onHome, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp)) {
                    Text("🏠 ${dict.home}", color = Color.White)
                }
                Button(
                    onClick = onNewGame,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (state.isTutorial) dict.playEasy else "🔄 ${dict.playAgain}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.width(230.dp).padding(vertical = 2.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
