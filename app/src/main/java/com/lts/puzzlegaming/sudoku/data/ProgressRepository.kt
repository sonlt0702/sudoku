package com.lts.puzzlegaming.sudoku.data

import android.content.Context
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import com.lts.puzzlegaming.sudoku.data.model.GameMode
import com.lts.puzzlegaming.sudoku.data.model.GameState
import com.lts.puzzlegaming.sudoku.data.model.MissionProgress
import com.lts.puzzlegaming.sudoku.data.model.MissionType
import com.lts.puzzlegaming.sudoku.data.model.Settings
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

object Dates {
    private fun format(cal: Calendar): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)

    fun today(): String = format(Calendar.getInstance())

    fun yesterday(): String = format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) })
}

// Lưu toàn bộ tiến trình người chơi: cài đặt, kỷ lục, nhiệm vụ, sao, chuỗi ngày, ván đang chơi dở
class ProgressRepository(context: Context) {

    private val prefs = context.getSharedPreferences("SudokuPrefs", Context.MODE_PRIVATE)

    // ---------------- Cài đặt ----------------

    fun loadSettings(): Settings = Settings(
        isSoundEnabled = prefs.getBoolean(KEY_SOUND, true),
        isHapticEnabled = prefs.getBoolean(KEY_HAPTIC, true),
        // Lần đầu mở app: theo ngôn ngữ của máy
        isVietnamese = prefs.getBoolean(KEY_LANG_VN, Locale.getDefault().language == "vi"),
        themeIndex = prefs.getInt(KEY_THEME, 0),
        autoRemoveNotes = prefs.getBoolean(KEY_AUTO_NOTES, true),
        highlightSame = prefs.getBoolean(KEY_HIGHLIGHT_SAME, true),
        autoFill = prefs.getBoolean(KEY_AUTO_FILL, true),
        quickInput = prefs.getBoolean(KEY_QUICK_INPUT, false)
    )

    fun saveSettings(s: Settings) {
        prefs.edit()
            .putBoolean(KEY_SOUND, s.isSoundEnabled)
            .putBoolean(KEY_HAPTIC, s.isHapticEnabled)
            .putBoolean(KEY_LANG_VN, s.isVietnamese)
            .putInt(KEY_THEME, s.themeIndex)
            .putBoolean(KEY_AUTO_NOTES, s.autoRemoveNotes)
            .putBoolean(KEY_HIGHLIGHT_SAME, s.highlightSame)
            .putBoolean(KEY_AUTO_FILL, s.autoFill)
            .putBoolean(KEY_QUICK_INPUT, s.quickInput)
            .apply()
    }

    // ---------------- Kỷ lục & thống kê ----------------

    fun bestScore(d: Difficulty): Long = prefs.getLong("best_score_${d.name}", 0L)
    fun bestTime(d: Difficulty): Long = prefs.getLong("best_time_${d.name}", 0L) // 0 = chưa thắng ván nào
    fun wins(d: Difficulty): Int = prefs.getInt("wins_${d.name}", 0)

    fun dailySolvedTime(date: String): Long = prefs.getLong("daily_time_$date", 0L)

    fun bestFor(state: GameState): Long =
        if (state.mode == GameMode.CLASSIC) bestScore(state.difficulty) else 0L

    // Kết quả ghi nhận ván thắng: ván này có phá kỷ lục thời gian / điểm không
    data class WinRecord(val newBestTime: Boolean = false, val newBestScore: Boolean = false)

    // Ghi nhận ván thắng (lưu ngay trên máy), trả về kỷ lục nào vừa bị phá
    fun recordWin(state: GameState): WinRecord {
        // Đề tự nhập không tính vào kỷ lục (tránh tự nhập đề dễ để phá kỷ lục)
        if (state.mode == GameMode.CUSTOM || state.mode == GameMode.TUTORIAL) return WinRecord()
        val editor = prefs.edit()
        if (state.mode == GameMode.DAILY) {
            val key = "daily_time_${state.dailyDate}"
            val old = prefs.getLong(key, 0L)
            if (old == 0L || state.elapsedSec < old) editor.putLong(key, state.elapsedSec)
            editor.apply()
            return WinRecord()
        }
        val d = state.difficulty
        val oldTime = bestTime(d)
        val newBestTime = oldTime == 0L || state.elapsedSec < oldTime
        val newBestScore = state.score > bestScore(d)
        if (newBestTime) editor.putLong("best_time_${d.name}", state.elapsedSec)
        if (newBestScore) editor.putLong("best_score_${d.name}", state.score)
        editor.putInt("wins_${d.name}", wins(d) + 1)
        // commit() thay vì apply(): kỷ lục được ghi xuống máy ngay, không mất nếu app bị tắt ngay sau khi thắng
        editor.commit()
        return WinRecord(newBestTime, newBestScore)
    }

    // ---------------- Chuỗi ngày & sao ----------------

    // Gọi khi mở app, trả về số ngày liên tiếp
    fun touchLoginStreak(): Int {
        val today = Dates.today()
        val last = prefs.getString(KEY_LAST_DAY, null)
        val streak = when (last) {
            today -> prefs.getInt(KEY_STREAK, 1)
            Dates.yesterday() -> prefs.getInt(KEY_STREAK, 0) + 1
            else -> 1
        }
        prefs.edit().putString(KEY_LAST_DAY, today).putInt(KEY_STREAK, streak).apply()
        return streak
    }

    // Số sao đang có (tiêu được, vd. đổi lấy gợi ý)
    val stars: Int get() = prefs.getInt(KEY_STARS, 0)

    // Tổng số sao đã từng kiếm được, không bao giờ giảm → dùng để mở khóa giao diện
    // (bản cũ chưa lưu riêng thì lấy bằng số sao đang có)
    val starsEarned: Int get() = prefs.getInt(KEY_STARS_EARNED, stars)

    // Tiêu sao, trả về false nếu không đủ
    fun spendStars(n: Int): Boolean {
        if (n <= 0 || stars < n) return false
        prefs.edit()
            .putInt(KEY_STARS_EARNED, starsEarned) // Chốt tổng đã kiếm trước khi số dư giảm
            .putInt(KEY_STARS, stars - n)
            .apply()
        return true
    }

    // ---------------- Nhiệm vụ hằng ngày ----------------

    private fun ensureMissionDay(today: String) {
        if (prefs.getString(KEY_MISSION_DAY, null) == today) return
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(MISSION_PREFIX) }.forEach { editor.remove(it) }
        editor.putString(KEY_MISSION_DAY, today).apply()
    }

    // 3 nhiệm vụ mỗi ngày, giống nhau với mọi người chơi trong cùng ngày
    fun todayMissions(): List<MissionProgress> {
        val today = Dates.today()
        ensureMissionDay(today)
        return MissionType.values().toList()
            .shuffled(Random(today.toLong()))
            .take(3)
            .map { MissionProgress(it, prefs.getInt(MISSION_PREFIX + it.name, 0)) }
    }

    // Ghi nhận tiến độ (cộng dồn), trả về các nhiệm vụ vừa hoàn thành (đã cộng sao)
    fun recordMission(type: MissionType, value: Int): List<MissionType> {
        val mission = todayMissions().find { it.type == type } ?: return emptyList()
        if (mission.done) return emptyList()
        val newProgress = mission.progress + value
        val editor = prefs.edit().putInt(MISSION_PREFIX + type.name, newProgress)
        val completed = newProgress >= type.target
        if (completed) {
            editor.putInt(KEY_STARS, stars + MissionType.STARS_PER_MISSION)
            editor.putInt(KEY_STARS_EARNED, starsEarned + MissionType.STARS_PER_MISSION)
        }
        editor.apply()
        return if (completed) listOf(type) else emptyList()
    }

    // ---------------- Lưu ván đang chơi dở ----------------

    fun saveGame(s: GameState) {
        val json = JSONObject()
            .put("v", 1)
            .put("difficulty", s.difficulty.name)
            .put("mode", s.mode.name)
            .put("dailyDate", s.dailyDate)
            .put("seed", s.seed)
            .put("givens", s.givens.joinToString(""))
            .put("solution", s.solution.joinToString(""))
            .put("board", s.board.joinToString(""))
            .put("notes", s.notes.joinToString(","))
            .put("mistakes", s.mistakes)
            .put("hintsLeft", s.hintsLeft)
            .put("hintsUsed", s.hintsUsed)
            .put("elapsed", s.elapsedSec)
            .put("score", s.score)
            .put("reviveUsed", s.reviveUsed)
            .put("isSetup", s.isSetup)
            .put("autoNotesOn", s.autoNotesOn)
        prefs.edit().putString(KEY_SAVED_GAME, json.toString()).apply()
    }

    fun clearSavedGame() {
        prefs.edit().remove(KEY_SAVED_GAME).apply()
    }

    fun loadGame(): GameState? {
        val raw = prefs.getString(KEY_SAVED_GAME, null) ?: return null
        return try {
            val j = JSONObject(raw)
            val mode = GameMode.valueOf(j.getString("mode"))
            val dailyDate = j.optString("dailyDate", "")
            if (mode == GameMode.DAILY && dailyDate != Dates.today()) return null // Thử thách ngày đã hết hạn
            val digits = { key: String -> j.getString(key).map { it.digitToInt() } }
            val notes = j.getString("notes").split(",").map { it.toInt() }
            val board = digits("board")
            require(board.size == 81 && notes.size == 81)
            GameState(
                difficulty = Difficulty.valueOf(j.getString("difficulty")),
                mode = mode,
                dailyDate = dailyDate,
                seed = j.getLong("seed"),
                givens = digits("givens"),
                solution = digits("solution"),
                board = board,
                notes = notes,
                mistakes = j.getInt("mistakes"),
                hintsLeft = j.getInt("hintsLeft"),
                hintsUsed = j.getInt("hintsUsed"),
                elapsedSec = j.getLong("elapsed"),
                score = j.getLong("score"),
                reviveUsed = j.getBoolean("reviveUsed"),
                isSetup = j.optBoolean("isSetup", false),
                autoNotesOn = j.optBoolean("autoNotesOn", false),
                isPaused = true // Mở lại app thì để người chơi tự bấm tiếp tục
            )
        } catch (e: Exception) {
            clearSavedGame() // Dữ liệu hỏng thì bỏ qua
            null
        }
    }

    companion object {
        private const val KEY_SOUND = "KEY_SOUND_ENABLED"
        private const val KEY_LANG_VN = "KEY_IS_VIETNAMESE"
        private const val KEY_HAPTIC = "KEY_HAPTIC_ENABLED"
        private const val KEY_THEME = "KEY_THEME"
        private const val KEY_AUTO_NOTES = "KEY_AUTO_REMOVE_NOTES"
        private const val KEY_HIGHLIGHT_SAME = "KEY_HIGHLIGHT_SAME"
        private const val KEY_AUTO_FILL = "KEY_AUTO_FILL"
        private const val KEY_QUICK_INPUT = "KEY_QUICK_INPUT"
        private const val KEY_LAST_DAY = "KEY_LAST_DAY"
        private const val KEY_STREAK = "KEY_STREAK"
        private const val KEY_STARS = "KEY_STARS"
        private const val KEY_STARS_EARNED = "KEY_STARS_EARNED"
        private const val KEY_MISSION_DAY = "KEY_MISSION_DAY"
        private const val MISSION_PREFIX = "mission_"
        private const val KEY_SAVED_GAME = "KEY_SAVED_GAME"
    }
}
