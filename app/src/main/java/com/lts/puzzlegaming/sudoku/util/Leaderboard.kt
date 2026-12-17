package com.lts.puzzlegaming.sudoku.util

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lts.puzzlegaming.sudoku.data.Dates
import com.lts.puzzlegaming.sudoku.data.ProgressRepository
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Một bảng xếp hạng: mỗi độ khó một bảng điểm cao nhất (mọi lúc) + mỗi ngày một bảng Thử thách ngày (theo thời gian)
data class Board(val id: String, val byTime: Boolean) {
    companion object {
        fun classic(d: Difficulty) = Board("classic_${d.name}", byTime = false)
        fun daily(date: String = Dates.today()) = Board("daily_$date", byTime = true)
    }
}

data class LeaderEntry(val uid: String, val name: String, val score: Long, val time: Long)

/**
 * Bảng xếp hạng thế giới không cần server riêng: Firebase Auth (ẩn danh) + Firestore, gói miễn phí.
 *
 * Dữ liệu: boards/{boardId}/scores/{uid} = { name, score, time, updatedAt }
 * Mỗi người chơi 1 dòng / bảng, chỉ được ghi dòng của chính mình và chỉ được ghi đè bằng kết quả tốt hơn
 * (kiểm tra trong firestore.rules).
 *
 * Chỉ gửi kỷ lục đã lưu trên máy (ProgressRepository) → đề tự nhập / quét / hướng dẫn không bao giờ lên bảng.
 */
object Leaderboard {
    const val TOP_LIMIT = 50L
    const val NAME_MAX = 20
    private const val NET_TIMEOUT_MS = 12_000L

    private var app: FirebaseApp? = null
    private lateinit var prefs: SharedPreferences
    private val syncLock = Mutex()

    val enabled: Boolean get() = app != null

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("LeaderboardPrefs", Context.MODE_PRIVATE)
        if (FirebaseConfig.PROJECT_ID.isBlank()) return
        app = runCatching {
            FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
                context.applicationContext,
                FirebaseOptions.Builder()
                    .setProjectId(FirebaseConfig.PROJECT_ID)
                    .setApplicationId(FirebaseConfig.APP_ID)
                    .setApiKey(FirebaseConfig.API_KEY)
                    .build()
            )
        }.getOrNull()
    }

    private val auth get() = FirebaseAuth.getInstance(app!!)
    private val db get() = FirebaseFirestore.getInstance(app!!)

    private fun scores(board: Board) = db.collection("boards").document(board.id).collection("scores")

    // Đăng nhập ẩn danh (lần đầu tạo uid, các lần sau dùng lại). Gỡ app / xóa dữ liệu thì thành người chơi mới.
    suspend fun uid(): String {
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().awaitNet().user?.uid ?: error("Sign-in failed")
    }

    // ---------------- Tên hiển thị ----------------

    fun currentName(uid: String?): String =
        prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() }
            ?: ("Player" + (uid?.takeLast(4)?.uppercase() ?: ""))

    fun cleanName(raw: String): String =
        raw.replace(Regex("\\s+"), " ").trim().take(NAME_MAX)

    // Đổi tên: xóa dấu "đã gửi" để lần đồng bộ sau ghi lại tên mới lên mọi bảng của mình
    suspend fun rename(raw: String, repo: ProgressRepository) {
        val name = cleanName(raw)
        if (name.isEmpty()) return
        prefs.edit().putString(KEY_NAME, name).apply()
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith(SENT_PREFIX) }.forEach { remove(it) } }.apply()
        syncLocalBests(repo)
    }

    // ---------------- Gửi kết quả ----------------

    /**
     * Đẩy các kỷ lục trên máy lên bảng (điểm cao nhất từng độ khó + thời gian Thử thách hôm nay).
     * Chỉ ghi khi có thay đổi so với lần gửi trước. Gọi sau mỗi ván thắng và khi mở bảng xếp hạng,
     * nên kỷ lục đạt được lúc offline sẽ được gửi bù.
     */
    suspend fun syncLocalBests(repo: ProgressRepository) {
        if (!enabled) return
        syncLock.withLock {
            val uid = uid()
            val name = currentName(uid)
            Difficulty.values().forEach { d ->
                val best = repo.bestScore(d)
                if (best > 0) send(Board.classic(d), uid, name, best, repo.bestTime(d))
            }
            val today = Dates.today()
            val daily = repo.dailySolvedTime(today)
            if (daily > 0) send(Board.daily(today), uid, name, 0L, daily)
        }
    }

    private suspend fun send(board: Board, uid: String, name: String, score: Long, time: Long) {
        val sig = "$name|$score|$time"
        val key = SENT_PREFIX + board.id
        if (prefs.getString(key, null) == sig) return
        val data = mapOf(
            "name" to name,
            "score" to score,
            "time" to time.coerceAtLeast(MIN_TIME),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            scores(board).document(uid).set(data).awaitNet()
            prefs.edit().putString(key, sig).apply()
        } catch (e: TimeoutCancellationException) {
            // Offline: Firestore đã xếp hàng ghi, lần đồng bộ sau sẽ kiểm tra lại
        } catch (e: Exception) {
            // Bị rules từ chối (vd. trên bảng đã có kết quả tốt hơn từ trước) → coi như đã gửi, khỏi thử lại mãi
            prefs.edit().putString(key, sig).apply()
        }
    }

    // ---------------- Đọc bảng ----------------

    suspend fun top(board: Board): List<LeaderEntry> {
        val q = if (board.byTime) scores(board).orderBy("time", Query.Direction.ASCENDING)
        else scores(board).orderBy("score", Query.Direction.DESCENDING)
        return q.limit(TOP_LIMIT).get().awaitNet().documents.map { doc ->
            LeaderEntry(
                uid = doc.id,
                name = doc.getString("name") ?: "?",
                score = doc.getLong("score") ?: 0L,
                time = doc.getLong("time") ?: 0L
            )
        }
    }

    suspend fun myEntry(board: Board): LeaderEntry? {
        val uid = uid()
        val doc = scores(board).document(uid).get().awaitNet()
        if (!doc.exists()) return null
        return LeaderEntry(uid, doc.getString("name") ?: "?", doc.getLong("score") ?: 0L, doc.getLong("time") ?: 0L)
    }

    // Hạng = số người tốt hơn + 1 (truy vấn đếm, rẻ hơn tải cả bảng)
    suspend fun rankOf(board: Board, me: LeaderEntry): Long {
        val better = if (board.byTime) scores(board).whereLessThan("time", me.time)
        else scores(board).whereGreaterThan("score", me.score)
        return better.count().get(AggregateSource.SERVER).awaitNet().count + 1
    }

    private suspend fun <T> Task<T>.awaitNet(): T = withTimeout(NET_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
            addOnCompleteListener { t ->
                if (t.isSuccessful) cont.resume(t.result)
                else cont.resumeWithException(t.exception ?: IllegalStateException("Task failed"))
            }
        }
    }

    private const val KEY_NAME = "name"
    private const val SENT_PREFIX = "sent_"
    private const val MIN_TIME = 30L // Khớp firestore.rules
}
