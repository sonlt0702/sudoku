package com.lts.puzzlegaming.sudoku.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lts.puzzlegaming.sudoku.data.ProgressRepository
import com.lts.puzzlegaming.sudoku.util.Board
import com.lts.puzzlegaming.sudoku.util.LeaderEntry
import com.lts.puzzlegaming.sudoku.util.Leaderboard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LeaderboardUi(
    val board: Board? = null,
    val loading: Boolean = false,
    val error: Boolean = false,
    val entries: List<LeaderEntry> = emptyList(),
    val me: LeaderEntry? = null,
    val myRank: Long = 0,      // 0 = chưa có trên bảng
    val myUid: String? = null,
    val name: String = ""
)

class LeaderboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProgressRepository(application)
    private val _ui = MutableStateFlow(LeaderboardUi())
    val ui: StateFlow<LeaderboardUi> = _ui.asStateFlow()
    private var loadJob: Job? = null

    init {
        Leaderboard.init(application)
    }

    fun select(board: Board) {
        if (_ui.value.board == board && !_ui.value.error) return
        load(board)
    }

    fun reload() {
        _ui.value.board?.let { load(it) }
    }

    private fun load(board: Board) {
        _ui.value = _ui.value.copy(board = board, loading = true, error = false, entries = emptyList(), me = null, myRank = 0)
        if (!Leaderboard.enabled) {
            _ui.value = _ui.value.copy(loading = false)
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                Leaderboard.syncLocalBests(repo) // Có kỷ lục chưa gửi thì gửi trước để thấy ngay hạng của mình
                val uid = Leaderboard.uid()
                val entries = Leaderboard.top(board)
                val me = Leaderboard.myEntry(board)
                val rank = when {
                    me == null -> 0L
                    entries.any { it.uid == uid } -> entries.indexOfFirst { it.uid == uid } + 1L
                    else -> Leaderboard.rankOf(board, me)
                }
                _ui.value = _ui.value.copy(
                    loading = false, entries = entries, me = me, myRank = rank,
                    myUid = uid, name = Leaderboard.currentName(uid)
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                _ui.value = _ui.value.copy(loading = false, error = true, name = Leaderboard.currentName(_ui.value.myUid))
            }
        }
    }

    fun rename(newName: String) {
        if (!Leaderboard.enabled) return
        viewModelScope.launch {
            runCatching { Leaderboard.rename(newName, repo) }
            _ui.value = _ui.value.copy(name = Leaderboard.currentName(_ui.value.myUid))
            _ui.value.board?.let { load(it) }
        }
    }
}
