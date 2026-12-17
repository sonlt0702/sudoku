package com.lts.puzzlegaming.sudoku.ui.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lts.puzzlegaming.sudoku.data.Dates
import com.lts.puzzlegaming.sudoku.data.ProgressRepository
import com.lts.puzzlegaming.sudoku.data.model.BoardSnapshot
import com.lts.puzzlegaming.sudoku.data.model.BoardThemes
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import com.lts.puzzlegaming.sudoku.data.model.GameMode
import com.lts.puzzlegaming.sudoku.data.model.GameRules
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.data.model.MissionProgress
import com.lts.puzzlegaming.sudoku.data.model.MissionType
import com.lts.puzzlegaming.sudoku.data.model.Screen
import com.lts.puzzlegaming.sudoku.data.model.SetupResult
import com.lts.puzzlegaming.sudoku.data.model.SmartHint
import com.lts.puzzlegaming.sudoku.logic.SudokuGrader
import com.lts.puzzlegaming.sudoku.logic.Tutorial
import com.lts.puzzlegaming.sudoku.data.model.Settings
import com.lts.puzzlegaming.sudoku.logic.CustomCheck
import com.lts.puzzlegaming.sudoku.logic.SudokuEngine
import com.lts.puzzlegaming.sudoku.util.AdManager
import com.lts.puzzlegaming.sudoku.util.Leaderboard
import com.lts.puzzlegaming.sudoku.util.SoundManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

// Sự kiện một lần để UI chạy hiệu ứng (chữ bay, rung máy)
sealed class GameEvent {
    data class Placed(val cell: Int, val points: Long) : GameEvent()
    data class Mistake(val cell: Int) : GameEvent()
    data class UnitsCompleted(val units: Int, val points: Long) : GameEvent()
    data object HintUsed : GameEvent()
    data class MissionDone(val missions: List<MissionType>) : GameEvent()
    data object Won : GameEvent()
    data object GameOver : GameEvent()
    data object SetupRejected : GameEvent()
    data object AutoFillStarted : GameEvent()
    data object NotesFilled : GameEvent()
    data object NotesCleared : GameEvent()
    data class HintsGained(val count: Int) : GameEvent()
    data object TutorialCorrect : GameEvent()
    data class ScanImported(val count: Int, val unreadable: Int) : GameEvent()
    data object TutorialWrong : GameEvent()
}

data class HomeInfo(
    val selectedDifficulty: Difficulty = Difficulty.MEDIUM,
    val bestTimes: Map<Difficulty, Long> = emptyMap(),
    val bestScores: Map<Difficulty, Long> = emptyMap(),
    val wins: Map<Difficulty, Int> = emptyMap(),
    val dailyTime: Long = 0, // 0 = hôm nay chưa giải
    val missions: List<MissionProgress> = emptyList(),
    val stars: Int = 0,       // Số sao đang có
    val starsEarned: Int = 0, // Tổng sao đã kiếm (mở khóa giao diện)
    val streak: Int = 1
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProgressRepository(application)
    private val soundManager = SoundManager(application)
    private val ads = AdManager(application)

    private val _uiState = MutableStateFlow(GameState())
    val uiState: StateFlow<GameState> = _uiState.asStateFlow()

    private val _settings = MutableStateFlow(repo.loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _home = MutableStateFlow(HomeInfo())
    val home: StateFlow<HomeInfo> = _home.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    val rewardedReady: StateFlow<Boolean> = ads.rewardedReady

    private val undoStack = ArrayDeque<BoardSnapshot>()
    private val streak = repo.touchLoginStreak()
    private var generateJob: Job? = null
    private var flashJob: Job? = null
    private var autoFillJob: Job? = null
    private var appActive = true

    init {
        // Có ván chơi dở từ lần trước → nạp lại để người chơi bấm "Tiếp tục"
        repo.loadGame()?.let { saved ->
            _uiState.value = saved.copy(
                bestScore = repo.bestFor(saved),
                bestTime = repo.bestTime(saved.difficulty),
                setupConflicts = if (saved.isSetup) SudokuEngine.conflicts(saved.board) else emptySet()
            )
        }
        refreshHome()
        startTimer()
        Leaderboard.init(application)
        syncLeaderboard() // Gửi bù kỷ lục đạt được lúc offline / trước khi có bảng xếp hạng
    }

    // Đẩy kỷ lục trên máy lên bảng xếp hạng thế giới (chạy nền, lỗi mạng thì để lần sau)
    private fun syncLeaderboard() {
        if (!Leaderboard.enabled) return
        viewModelScope.launch { runCatching { Leaderboard.syncLocalBests(repo) } }
    }

    private fun refreshHome() {
        _home.value = _home.value.copy(
            bestTimes = Difficulty.values().associateWith { repo.bestTime(it) },
            bestScores = Difficulty.values().associateWith { repo.bestScore(it) },
            wins = Difficulty.values().associateWith { repo.wins(it) },
            dailyTime = repo.dailySolvedTime(Dates.today()),
            missions = repo.todayMissions(),
            stars = repo.stars,
            starsEarned = repo.starsEarned,
            streak = streak
        )
    }

    // Đồng hồ chỉ chạy khi đang ở màn chơi, không tạm dừng, app đang mở
    // và không có quảng cáo toàn màn hình che bàn cờ (vd. quảng cáo hiện lúc sang ván mới)
    private fun startTimer() {
        viewModelScope.launch {
            while (true) {
                delay(1000)
                val s = _uiState.value
                if (appActive && !ads.fullScreenShowing.value &&
                    s.currentScreen == Screen.GAME && s.inProgress && !s.isPaused && !s.isLoading &&
                    !s.isSetup && s.setupResult == null // Chờ người chơi đóng hộp thoại "Đề hợp lệ" mới bắt đầu tính giờ
                ) {
                    _uiState.value = s.copy(elapsedSec = s.elapsedSec + 1)
                }
            }
        }
    }

    // ---------------- Cài đặt ----------------

    private fun updateSettings(transform: (Settings) -> Settings) {
        _settings.value = transform(_settings.value)
        repo.saveSettings(_settings.value)
    }

    fun toggleSound() = updateSettings { it.copy(isSoundEnabled = !it.isSoundEnabled) }
    fun toggleHaptic() = updateSettings { it.copy(isHapticEnabled = !it.isHapticEnabled) }
    fun toggleLanguage() = updateSettings { it.copy(isVietnamese = !it.isVietnamese) }
    fun toggleAutoRemoveNotes() = updateSettings { it.copy(autoRemoveNotes = !it.autoRemoveNotes) }
    fun toggleHighlightSame() = updateSettings { it.copy(highlightSame = !it.highlightSame) }
    fun toggleAutoFill() = updateSettings { it.copy(autoFill = !it.autoFill) }

    fun selectTheme(index: Int) {
        val theme = BoardThemes.getOrNull(index) ?: return
        if (repo.starsEarned >= theme.starsRequired) updateSettings { it.copy(themeIndex = index) }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        _home.value = _home.value.copy(selectedDifficulty = difficulty)
    }

    // ---------------- Điều hướng ----------------

    fun startGame() {
        startNew(_home.value.selectedDifficulty, GameMode.CLASSIC, Random.nextLong(), "")
    }

    fun startDailyChallenge() {
        val today = Dates.today()
        val s = _uiState.value
        // Đang giải dở thử thách hôm nay → chơi tiếp thay vì tạo lại
        if (s.mode == GameMode.DAILY && s.dailyDate == today && s.inProgress) {
            resumeGame()
            return
        }
        startNew(GameRules.DAILY_DIFFICULTY, GameMode.DAILY, today.toLong(), today)
    }

    // Tự nhập đề: mở bàn cờ trống ở bước nhập số cho trước
    // Hướng dẫn cho người mới: đề cố định, điền lần lượt từng ô theo Tutorial.ORDER
    fun startTutorial() {
        generateJob?.cancel()
        undoStack.clear()
        repo.clearSavedGame()
        _uiState.value = GameState(
            currentScreen = Screen.GAME,
            mode = GameMode.TUTORIAL,
            difficulty = Difficulty.EASY,
            givens = Tutorial.GIVENS,
            solution = Tutorial.SOLUTION,
            board = Tutorial.GIVENS,
            notes = List(SudokuEngine.CELLS) { 0 }
        )
        repo.saveGame(_uiState.value)
    }

    fun startCustomGame() {
        generateJob?.cancel()
        undoStack.clear()
        repo.clearSavedGame()
        val empty = List(SudokuEngine.CELLS) { 0 }
        _uiState.value = GameState(
            currentScreen = Screen.GAME,
            mode = GameMode.CUSTOM,
            givens = empty,
            solution = empty,
            board = empty,
            notes = empty,
            selected = 0,
            isSetup = true
        )
        repo.saveGame(_uiState.value)
    }

    private fun startNew(difficulty: Difficulty, mode: GameMode, seed: Long, dailyDate: String) {
        generateJob?.cancel()
        undoStack.clear()
        repo.clearSavedGame()
        _uiState.value = GameState(
            currentScreen = Screen.GAME,
            difficulty = difficulty,
            mode = mode,
            dailyDate = dailyDate,
            seed = seed,
            isLoading = true
        )
        generateJob = viewModelScope.launch {
            // Sinh đề có thể mất vài trăm ms ở độ khó cao → chạy ở luồng nền
            val puzzle = withContext(Dispatchers.Default) { SudokuEngine.generate(difficulty, seed) }
            val s = _uiState.value
            _uiState.value = s.copy(
                givens = puzzle.givens.toList(),
                solution = puzzle.solution.toList(),
                board = puzzle.givens.toList(),
                notes = List(SudokuEngine.CELLS) { 0 },
                bestScore = repo.bestFor(s),
                bestTime = repo.bestTime(difficulty),
                isLoading = false
            )
            repo.saveGame(_uiState.value)
        }
    }

    // Màn Học chiến lược: chỉ đổi màn hình, ván đang chơi dở giữ nguyên (đồng hồ chỉ chạy ở màn GAME)
    fun openStrategies() {
        _uiState.value = _uiState.value.copy(currentScreen = Screen.STRATEGY)
    }

    fun closeStrategies() {
        _uiState.value = _uiState.value.copy(currentScreen = Screen.HOME)
    }

    // Bảng xếp hạng thế giới: cũng chỉ đổi màn hình như Học chiến lược
    fun openLeaderboard() {
        _uiState.value = _uiState.value.copy(currentScreen = Screen.LEADERBOARD)
    }

    fun resumeGame() {
        _uiState.value = _uiState.value.copy(currentScreen = Screen.GAME, isPaused = false)
    }

    fun goToHome() {
        stopAutoFill()
        val s = _uiState.value
        if (s.isLoading && s.isSetup) {
            // Đang kiểm tra đề tự nhập → hủy kiểm tra nhưng giữ lại các số đã nhập
            generateJob?.cancel()
            _uiState.value = s.copy(currentScreen = Screen.HOME, isLoading = false)
            repo.saveGame(_uiState.value)
        } else if (s.isLoading) {
            generateJob?.cancel()
            _uiState.value = GameState()
        } else {
            if (s.inProgress) repo.saveGame(s)
            _uiState.value = s.copy(currentScreen = Screen.HOME)
        }
        refreshHome()
    }

    // ---------------- Vòng đời app ----------------

    fun onAppBackground() {
        appActive = false
        stopAutoFill()
        val s = _uiState.value
        if (s.currentScreen == Screen.GAME && s.inProgress && !s.isLoading) {
            // Lúc nhập đề không có đồng hồ → không cần che bàn cờ, chỉ lưu lại
            _uiState.value = if (s.isSetup) s else s.copy(isPaused = true)
            repo.saveGame(_uiState.value)
        }
    }

    fun onAppForeground() {
        appActive = true
    }

    fun setPaused(paused: Boolean) {
        val s = _uiState.value
        // Luôn cho phép bỏ tạm dừng (kể cả khi đang nhập đề), nếu không người chơi bị kẹt ở màn tạm dừng
        if (paused && (!s.inProgress || s.isLoading || s.isSetup)) return
        _uiState.value = s.copy(isPaused = paused)
        if (paused) repo.saveGame(_uiState.value)
    }

    // ---------------- Lượt chơi ----------------

    private fun canAct(): Boolean {
        val s = _uiState.value
        return s.hasBoard && !s.isFinished && !s.isPaused && !s.isLoading && !s.isAutoFilling && s.smartHint == null
    }

    fun selectCell(i: Int) {
        if (!canAct()) return
        _uiState.value = _uiState.value.copy(selected = i, tutorialWrong = 0)
    }

    // ---------------- Ghi nhanh (chọn số trước, chạm ô sau) ----------------

    fun toggleQuickInput() {
        updateSettings { it.copy(quickInput = !it.quickInput) }
        _uiState.value = _uiState.value.copy(quickDigit = 0)
    }

    // Phím số: Ghi nhanh → chọn / bỏ chọn số; bình thường → điền vào ô đang chọn
    fun onNumberKey(v: Int) {
        if (!_settings.value.quickInput) {
            inputNumber(v)
            return
        }
        if (!canAct()) return
        val s = _uiState.value
        _uiState.value = s.copy(quickDigit = if (s.quickDigit == v) 0 else v)
    }

    // Chạm ô: Ghi nhanh và đã chọn số → điền (hoặc bật/tắt ghi chú) số đó vào ô ngay
    fun onCellTap(i: Int) {
        if (!canAct()) return
        selectCell(i)
        val s = _uiState.value
        val v = s.quickDigit
        if (!_settings.value.quickInput || v == 0) return
        // Chạm lại ô đang có đúng số đó (do người chơi điền, chưa bị khóa vì đúng) → xóa
        val removable = !s.isGiven(i) && (s.isSetup || s.board[i] != s.solution[i])
        if (!s.notesMode && s.board[i] == v && removable) {
            erase()
            return
        }
        inputNumber(v)
        // Số đã điền đủ 9 ô → bỏ chọn
        val after = _uiState.value
        if (!after.isSetup && after.hasBoard && after.placedCount(v) == 9) {
            _uiState.value = after.copy(quickDigit = 0)
        }
    }

    fun toggleNotesMode() {
        if (!canAct() || _uiState.value.isSetup) return
        _uiState.value = _uiState.value.copy(notesMode = !_uiState.value.notesMode)
    }

    private fun pushUndo(s: GameState) {
        undoStack.addLast(BoardSnapshot(s.board, s.notes, s.selected, s.score, s.autoNotesOn))
        if (undoStack.size > GameRules.MAX_UNDO) undoStack.removeFirst()
    }

    fun inputNumber(v: Int) {
        if (!canAct()) return
        val s = _uiState.value
        val i = s.selected
        if (s.isTutorial) {
            tutorialInput(s, v)
            return
        }
        if (s.isSetup) {
            if (i < 0 || s.board[i] == v) return
            pushUndo(s)
            setSetupBoard(s, s.board.toMutableList().apply { this[i] = v })
            soundManager.playMove(_settings.value.isSoundEnabled)
            return
        }
        if (i < 0 || s.isGiven(i) || s.board[i] == s.solution[i]) return // Ô cho sẵn hoặc đã điền đúng thì khóa

        if (s.notesMode) {
            if (s.board[i] != 0) return
            pushUndo(s)
            val notes = s.notes.toMutableList().apply { this[i] = this[i] xor (1 shl v) }
            _uiState.value = s.copy(notes = notes, canUndo = true)
            soundManager.playMove(_settings.value.isSoundEnabled, pitch = 1.3f)
            repo.saveGame(_uiState.value)
            return
        }
        if (s.board[i] == v) return

        pushUndo(s)
        if (v != s.solution[i]) {
            val board = s.board.toMutableList().apply { this[i] = v }
            val mistakes = s.mistakes + 1
            _uiState.value = s.copy(board = board, mistakes = mistakes, canUndo = true)
            soundManager.playError(_settings.value.isSoundEnabled)
            _events.tryEmit(GameEvent.Mistake(i))
            if (mistakes >= GameRules.MAX_MISTAKES) onGameOver() else repo.saveGame(_uiState.value)
            return
        }
        placeCorrect(s, i, awardPoints = true)
    }

    // Điền đúng ô i: xóa ghi chú liên quan, cộng điểm, kiểm tra hàng/cột/khối hoàn thành và thắng
    private fun placeCorrect(s: GameState, i: Int, awardPoints: Boolean) {
        val v = s.solution[i]
        val board = s.board.toMutableList().apply { this[i] = v }
        val notes = s.notes.toMutableList().apply { this[i] = 0 }
        if (_settings.value.autoRemoveNotes) {
            val mask = (1 shl v).inv()
            SudokuEngine.peers(i).forEach { notes[it] = notes[it] and mask }
        }

        val units = completedUnits(board, s.solution, i)
        val cellPoints = if (awardPoints) s.difficulty.cellPoints.toLong() else 0L
        val unitPoints = if (awardPoints) units.size * GameRules.UNIT_BONUS else 0L
        val flash = units.flatMap { it.toList() }.toSet()

        _uiState.value = s.copy(
            board = board,
            notes = notes,
            score = s.score + cellPoints + unitPoints,
            flashCells = flash,
            canUndo = undoStack.isNotEmpty()
        )

        if (units.isEmpty()) {
            soundManager.playMove(_settings.value.isSoundEnabled)
        } else {
            soundManager.playClear(_settings.value.isSoundEnabled, units.size)
            _events.tryEmit(GameEvent.UnitsCompleted(units.size, unitPoints))
            recordMission(MissionType.COMPLETE_UNITS, units.size)
            flashJob?.cancel()
            flashJob = viewModelScope.launch {
                delay(650)
                _uiState.value = _uiState.value.copy(flashCells = emptySet())
            }
        }
        if (cellPoints > 0) _events.tryEmit(GameEvent.Placed(i, cellPoints))
        recordMission(MissionType.FILL_CELLS, 1)

        if (board == s.solution) onWin() else {
            repo.saveGame(_uiState.value)
            maybeAutoFill()
        }
    }

    // ---------------- Hướng dẫn ----------------

    // Chỉ nhận số ở đúng ô đang hướng dẫn; chọn sai thì giải thích, không tính lỗi
    private fun tutorialInput(s: GameState, v: Int) {
        val target = s.tutorialCell
        if (target < 0 || s.selected != target) return
        if (v != s.solution[target]) {
            _uiState.value = s.copy(tutorialWrong = v)
            soundManager.playError(_settings.value.isSoundEnabled)
            _events.tryEmit(GameEvent.TutorialWrong)
            return
        }
        _events.tryEmit(GameEvent.TutorialCorrect)
        placeCorrect(s.copy(tutorialWrong = 0), target, awardPoints = false)
        // Bước tiếp theo: bỏ chọn để người chơi tự tìm ô kế tiếp được tô sáng
        val after = _uiState.value
        if (after.isTutorial && !after.isWon) _uiState.value = after.copy(selected = -1)
    }

    // ---------------- Tự động điền ----------------

    // Chỉ còn vài ô và tất cả đều hiển nhiên (mỗi ô chỉ còn 1 khả năng) → tự điền lần lượt
    private fun maybeAutoFill() {
        val s = _uiState.value
        // Không tự điền trong hướng dẫn — người mới phải tự làm từng bước
        if (!_settings.value.autoFill || s.isAutoFilling || !s.inProgress || s.isSetup || s.isTutorial) return
        val order = SudokuEngine.autoFillOrder(s.board, s.solution, GameRules.AUTO_FILL_MAX_CELLS) ?: return
        _uiState.value = s.copy(isAutoFilling = true, selected = -1, notesMode = false)
        autoFillJob = viewModelScope.launch {
            delay(GameRules.AUTO_FILL_START_MS)
            _events.tryEmit(GameEvent.AutoFillStarted)
            for (i in order) {
                // Chọn sáng ô trước để người chơi kịp thấy ô nào sắp được điền
                _uiState.value = _uiState.value.copy(selected = i)
                delay(GameRules.AUTO_FILL_FOCUS_MS)
                val cur = _uiState.value
                if (!cur.inProgress) break
                placeCorrect(cur, i, awardPoints = true)
                // Giữ lại một nhịp để thấy con số vừa điền trước khi sang ô kế tiếp
                delay(GameRules.AUTO_FILL_STEP_MS)
            }
            _uiState.value = _uiState.value.copy(isAutoFilling = false, selected = -1)
        }
    }

    private fun stopAutoFill() {
        autoFillJob?.cancel()
        autoFillJob = null
        if (_uiState.value.isAutoFilling) _uiState.value = _uiState.value.copy(isAutoFilling = false)
    }

    private fun completedUnits(board: List<Int>, solution: List<Int>, i: Int): List<IntArray> =
        listOf(
            SudokuEngine.rowCells(SudokuEngine.row(i)),
            SudokuEngine.colCells(SudokuEngine.col(i)),
            SudokuEngine.boxCells(SudokuEngine.box(i))
        ).filter { unit -> unit.all { board[it] == solution[it] } }

    // ---------------- Tự nhập đề ----------------

    private fun setSetupBoard(s: GameState, board: List<Int>, scanned: Set<Int>? = null, unreadable: Set<Int>? = null) {
        _uiState.value = s.copy(
            board = board,
            setupConflicts = SudokuEngine.conflicts(board),
            // Ô quét được người chơi sửa / xóa thì bỏ tô màu
            scannedCells = scanned ?: s.scannedCells.filter { board[it] != 0 && board[it] == s.board[it] }.toSet(),
            // Ô không đọc được: bỏ tô khi người chơi đã điền
            scanUnreadable = unreadable ?: s.scanUnreadable.filter { board[it] == 0 }.toSet(),
            canUndo = undoStack.isNotEmpty()
        )
        repo.saveGame(_uiState.value)
    }

    // Đưa kết quả quét ảnh vào bàn nhập đề (thay toàn bộ, hoàn tác được) để người chơi soát rồi Xác nhận
    fun importScan(digits: List<Int>, unreadable: Set<Int>) {
        val s = _uiState.value
        if (!s.isSetup || s.isLoading || digits.size != SudokuEngine.CELLS) return
        if (s.board.any { it != 0 }) pushUndo(s)
        setSetupBoard(
            // Chọn sẵn ô đầu tiên chưa đọc được để người chơi điền luôn
            s.copy(setupResult = null, selected = unreadable.minOrNull() ?: -1),
            digits,
            scanned = digits.indices.filter { digits[it] != 0 }.toSet(),
            unreadable = unreadable
        )
        _events.tryEmit(GameEvent.ScanImported(digits.count { it != 0 }, unreadable.size))
    }

    fun clearSetup() {
        val s = _uiState.value
        if (!s.isSetup || s.isLoading) return
        if (s.board.any { it != 0 }) pushUndo(s)
        setSetupBoard(s.copy(setupResult = null, selected = 0), List(SudokuEngine.CELLS) { 0 })
    }

    fun dismissSetupResult() {
        _uiState.value = _uiState.value.copy(setupResult = null)
    }

    // Bấm Xác nhận: kiểm tra đề ở luồng nền, hợp lệ thì chuyển sang giải như bình thường
    fun confirmSetup() {
        val s = _uiState.value
        if (!s.isSetup || s.isLoading) return
        val clues = s.board.count { it != 0 }
        if (clues == SudokuEngine.CELLS) {
            _uiState.value = s.copy(setupResult = SetupResult.ALREADY_SOLVED)
            soundManager.playError(_settings.value.isSoundEnabled)
            return
        }
        _uiState.value = s.copy(isLoading = true)
        generateJob = viewModelScope.launch {
            val (check, difficulty) = withContext(Dispatchers.Default) {
                val c = SudokuEngine.checkCustom(s.board)
                c to if (c is CustomCheck.Valid) SudokuEngine.difficultyOf(s.board.toIntArray()) else Difficulty.MEDIUM
            }
            val cur = _uiState.value
            if (check is CustomCheck.Valid) {
                undoStack.clear()
                _uiState.value = cur.copy(
                    isLoading = false,
                    isSetup = false,
                    scannedCells = emptySet(),
                    scanUnreadable = emptySet(),
                    givens = s.board,
                    solution = check.solution.toList(),
                    difficulty = difficulty,
                    bestTime = 0,
                    selected = -1,
                    canUndo = false,
                    setupConflicts = emptySet(),
                    setupResult = SetupResult.SUCCESS
                )
                // Đề hợp lệ: lướt piano (tiếng chúc mừng để dành cho lúc giải xong)
                soundManager.playClear(_settings.value.isSoundEnabled)
                repo.saveGame(_uiState.value)
            } else {
                _uiState.value = cur.copy(
                    isLoading = false,
                    setupConflicts = (check as? CustomCheck.Conflict)?.cells ?: cur.setupConflicts,
                    setupResult = when (check) {
                        is CustomCheck.Conflict -> SetupResult.CONFLICT
                        is CustomCheck.TooFew -> SetupResult.TOO_FEW
                        CustomCheck.NoSolution -> SetupResult.NO_SOLUTION
                        else -> SetupResult.MULTIPLE_SOLUTIONS
                    }
                )
                soundManager.playError(_settings.value.isSoundEnabled)
                _events.tryEmit(GameEvent.SetupRejected)
            }
        }
    }

    /**
     * Nút "Tự ghi chú" dạng bật/tắt (hoàn tác được):
     * - Lần 1: điền toàn bộ ứng viên có thể vào các ô trống CHƯA có ghi chú
     *   (ô người chơi đã tự ghi chú thì giữ nguyên, không thêm số khác vào).
     *   Chỉ tính theo các số đã điền ĐÚNG — số sai đã hiện đỏ, không để nó loại nhầm ứng viên.
     * - Lần 2: xóa sạch toàn bộ ghi chú trên bàn.
     */
    fun toggleAutoNotes() {
        if (!canAct()) return
        val s = _uiState.value
        if (s.isSetup) return
        pushUndo(s)
        if (s.autoNotesOn) {
            _uiState.value = s.copy(notes = List(SudokuEngine.CELLS) { 0 }, autoNotesOn = false, canUndo = true)
            soundManager.playMove(_settings.value.isSoundEnabled, pitch = 0.8f)
            _events.tryEmit(GameEvent.NotesCleared)
        } else {
            val known = s.board.mapIndexed { i, v -> if (v == s.solution[i]) v else 0 }
            val notes = s.notes.mapIndexed { i, old ->
                if (s.board[i] == 0 && old == 0) SudokuEngine.candidates(known, i) else old
            }
            _uiState.value = s.copy(notes = notes, autoNotesOn = true, canUndo = true)
            soundManager.playMove(_settings.value.isSoundEnabled, pitch = 1.3f)
            _events.tryEmit(GameEvent.NotesFilled)
        }
        repo.saveGame(_uiState.value)
    }

    fun erase() {
        if (!canAct()) return
        val s = _uiState.value
        val i = s.selected
        if (s.isSetup) {
            if (i < 0 || s.board[i] == 0) return
            pushUndo(s)
            setSetupBoard(s, s.board.toMutableList().apply { this[i] = 0 })
            soundManager.playMove(_settings.value.isSoundEnabled, pitch = 0.8f)
            return
        }
        if (i < 0 || s.isGiven(i) || s.board[i] == s.solution[i]) return
        if (s.board[i] == 0 && s.notes[i] == 0) return
        pushUndo(s)
        _uiState.value = s.copy(
            board = s.board.toMutableList().apply { this[i] = 0 },
            notes = s.notes.toMutableList().apply { this[i] = 0 },
            canUndo = true
        )
        soundManager.playMove(_settings.value.isSoundEnabled, pitch = 0.8f)
        repo.saveGame(_uiState.value)
    }

    fun undo() {
        if (!canAct()) return
        val snap = undoStack.removeLastOrNull() ?: return
        val s = _uiState.value
        _uiState.value = s.copy(
            board = snap.board,
            notes = snap.notes,
            selected = snap.selected,
            score = snap.score,
            autoNotesOn = snap.autoNotesOn,
            canUndo = undoStack.isNotEmpty(),
            setupConflicts = if (s.isSetup) SudokuEngine.conflicts(snap.board) else emptySet(),
            // Hoàn tác lần nhập từ ảnh thì bỏ tô các ô quét không còn trên bàn
            scannedCells = s.scannedCells.filter { snap.board[it] == s.board[it] }.toSet(),
            scanUnreadable = s.scanUnreadable.filter { snap.board[it] == 0 }.toSet()
        )
        soundManager.playMove(_settings.value.isSoundEnabled, pitch = 0.8f)
        repo.saveGame(_uiState.value)
    }

    // ---------------- Gợi ý thông minh ----------------

    /**
     * Mở gợi ý (tốn 1 lượt): ưu tiên chỉ ra ô điền sai; nếu không thì tìm bước suy luận dễ nhất
     * tiếp theo (kỹ thuật nào, ô nào, suy ra / loại được số gì); bế tắc thì mở đáp án 1 ô.
     */
    fun useHint() {
        if (!canAct()) return
        val s = _uiState.value
        if (s.isSetup || s.hintsLeft <= 0) return
        val wrong = s.board.indices.firstOrNull { s.isWrong(it) }
        val hint = when {
            wrong != null -> SmartHint(wrongCell = wrong)
            else -> SudokuGrader.nextStep(s.board, s.solution, s.notes)?.let { SmartHint(step = it) }
                ?: SmartHint(
                    revealCell = s.selected.takeIf { it >= 0 && s.board[it] == 0 }
                        ?: s.board.indices.filter { s.board[it] == 0 }.randomOrNull()
                        ?: return
                )
        }
        _uiState.value = s.copy(
            smartHint = hint,
            hintsLeft = s.hintsLeft - 1,
            hintsUsed = s.hintsUsed + 1,
            selected = -1,
            notesMode = false
        )
        _events.tryEmit(GameEvent.HintUsed)
        repo.saveGame(_uiState.value)
    }

    // Nấc 2: hiện đầy đủ ô căn cứ, số bị loại và lời giải thích (không tốn thêm lượt)
    fun showHintDetail() {
        val h = _uiState.value.smartHint ?: return
        _uiState.value = _uiState.value.copy(smartHint = h.copy(detailed = true))
    }

    fun closeHint() {
        _uiState.value = _uiState.value.copy(smartHint = null)
    }

    // Áp dụng gợi ý: điền số / xóa ô sai / gạch các ứng viên bị loại trong ghi chú
    fun applyHint() {
        val s = _uiState.value
        val h = s.smartHint ?: return
        val cleared = s.copy(smartHint = null)
        val step = h.step
        when {
            h.wrongCell >= 0 -> {
                pushUndo(cleared)
                _uiState.value = cleared.copy(
                    board = cleared.board.toMutableList().apply { this[h.wrongCell] = 0 },
                    notes = cleared.notes.toMutableList().apply { this[h.wrongCell] = 0 },
                    selected = h.wrongCell,
                    canUndo = true
                )
                soundManager.playMove(_settings.value.isSoundEnabled, pitch = 0.8f)
                repo.saveGame(_uiState.value)
            }
            step == null || step.isPlacement -> {
                val cell = step?.placeCell ?: h.revealCell
                // Hoàn tác về trước lúc gợi ý sẽ làm mất ô vừa được gợi ý → xóa lịch sử
                undoStack.clear()
                placeCorrect(cleared.copy(selected = cell), cell, awardPoints = false)
            }
            else -> {
                // Ghi các ứng viên (sau khi loại) vào ghi chú của các ô liên quan để người chơi thấy rõ
                pushUndo(cleared)
                val notes = cleared.notes.toMutableList()
                // Chuỗi suy luận: các ô trong chuỗi chỉ là giả sử → chỉ ghi ô bị loại số
                val cells = if (step.isChain) step.eliminations.keys.toList() else step.patternCells + step.eliminations.keys
                for (i in cells.distinct()) {
                    if (cleared.board[i] == 0) notes[i] = step.candidates[i] and (step.eliminations[i] ?: 0).inv()
                }
                _uiState.value = cleared.copy(notes = notes, canUndo = true)
                soundManager.playMove(_settings.value.isSoundEnabled, pitch = 1.3f)
                repo.saveGame(_uiState.value)
            }
        }
    }

    private fun onWin() {
        val s = _uiState.value
        // Hướng dẫn không tính điểm thưởng
        val timeBonus = if (s.isTutorial) 0L else (GameRules.TIME_BONUS_SECONDS - s.elapsedSec).coerceAtLeast(0) *
            GameRules.TIME_BONUS_PER_SECOND * (s.difficulty.ordinal + 1)
        val noMistakeBonus = if (s.isTutorial) 0L else GameRules.mistakeBonus(s.mistakes)
        val finished = s.copy(
            score = s.score + timeBonus + noMistakeBonus,
            isWon = true,
            selected = -1,
            notesMode = false,
            canUndo = false,
            timeBonus = timeBonus,
            noMistakeBonus = noMistakeBonus
        )
        val record = repo.recordWin(finished)
        _uiState.value = finished.copy(
            newBestTime = record.newBestTime,
            newBestScore = record.newBestScore,
            bestScore = maxOf(finished.bestScore, finished.score)
        )

        if (record.newBestScore || record.newBestTime || s.mode == GameMode.DAILY) syncLeaderboard()
        undoStack.clear()
        repo.clearSavedGame()
        ads.onGameFinished()
        soundManager.playBig(_settings.value.isSoundEnabled)
        _events.tryEmit(GameEvent.Won)

        // Đề tự nhập không tính nhiệm vụ thắng ván (tránh tự nhập đề dễ để lấy sao)
        if (s.mode != GameMode.CUSTOM && s.mode != GameMode.TUTORIAL) {
            recordMission(MissionType.WIN_GAMES, 1)
            if (s.difficulty >= Difficulty.HARD) recordMission(MissionType.WIN_HARD, 1)
            if (s.mistakes == 0) recordMission(MissionType.NO_MISTAKE, 1)
            if (s.hintsUsed == 0) recordMission(MissionType.NO_HINT, 1)
            if (s.elapsedSec < MissionType.FAST_WIN_SECONDS) recordMission(MissionType.FAST_WIN, 1)
            if (s.mode == GameMode.DAILY) recordMission(MissionType.DAILY, 1)
        }
        refreshHome()
    }

    private fun onGameOver() {
        _uiState.value = _uiState.value.copy(isGameOver = true, notesMode = false, canUndo = false)
        undoStack.clear()
        repo.clearSavedGame()
        ads.onGameFinished()
        _events.tryEmit(GameEvent.GameOver)
    }

    private fun recordMission(type: MissionType, value: Int) {
        val done = repo.recordMission(type, value)
        if (done.isNotEmpty()) _events.tryEmit(GameEvent.MissionDone(done))
    }

    // ---------------- Quảng cáo có thưởng ----------------

    // Xem hết video có thưởng → +3 gợi ý
    fun watchAdForHint(activity: Activity) {
        if (!canAct()) return
        ads.showRewarded(activity) { addHints(GameRules.HINTS_PER_AD) }
    }

    // Đổi sao kiếm từ nhiệm vụ lấy gợi ý (1 sao = 1 gợi ý)
    fun exchangeStarForHint() {
        val s = _uiState.value
        if (!s.inProgress || s.isSetup) return
        if (!repo.spendStars(GameRules.STARS_PER_HINT)) return
        addHints(1)
        refreshHome()
    }

    private fun addHints(n: Int) {
        val cur = _uiState.value
        _uiState.value = cur.copy(hintsLeft = cur.hintsLeft + n)
        _events.tryEmit(GameEvent.HintsGained(n))
        repo.saveGame(_uiState.value)
    }

    // Cơ hội thứ hai: được sai thêm 1 lần, ô sai được xóa đi
    fun watchAdForRevive(activity: Activity) {
        val s = _uiState.value
        if (!s.isGameOver || s.reviveUsed) return
        ads.showRewarded(activity) {
            val cur = _uiState.value
            val board = cur.board.mapIndexed { i, v -> if (v != 0 && v != cur.solution[i]) 0 else v }
            _uiState.value = cur.copy(
                board = board,
                mistakes = GameRules.MAX_MISTAKES - 1,
                isGameOver = false,
                reviveUsed = true
            )
            repo.saveGame(_uiState.value)
        }
    }

    // ---------------- Sau khi kết thúc ván ----------------

    fun newGameAfterFinish(activity: Activity) {
        ads.maybeShowInterstitial(activity)
        when (_uiState.value.mode) {
            GameMode.CUSTOM -> startCustomGame()
            // Xong hướng dẫn → chơi thử một ván Dễ thật
            GameMode.TUTORIAL -> startNew(Difficulty.EASY, GameMode.CLASSIC, Random.nextLong(), "")
            else -> startNew(_uiState.value.difficulty, GameMode.CLASSIC, Random.nextLong(), "")
        }
    }

    fun homeAfterFinish(activity: Activity) {
        ads.maybeShowInterstitial(activity)
        goToHome()
    }

    override fun onCleared() {
        super.onCleared()
        soundManager.release()
    }
}
