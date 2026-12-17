package com.lts.puzzlegaming.sudoku.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lts.puzzlegaming.sudoku.data.model.Difficulty
import com.lts.puzzlegaming.sudoku.data.model.Settings
import com.lts.puzzlegaming.sudoku.data.model.formatTime
import com.lts.puzzlegaming.sudoku.ui.viewmodel.LeaderboardViewModel
import com.lts.puzzlegaming.sudoku.util.Board
import com.lts.puzzlegaming.sudoku.util.Dictionary
import com.lts.puzzlegaming.sudoku.util.LeaderEntry
import com.lts.puzzlegaming.sudoku.util.Leaderboard

private val LbMuted = Color.White.copy(alpha = 0.65f)
private val LbSurface = Color.White.copy(alpha = 0.06f)
private val Gold = Color(0xFFFFD54F)

private fun boardColor(board: Board?): Color = when (board?.id) {
    Board.classic(Difficulty.EASY).id -> Color(0xFF43C59E)
    Board.classic(Difficulty.MEDIUM).id -> Color(0xFF4F8EF7)
    Board.classic(Difficulty.HARD).id -> Color(0xFFFFA94D)
    Board.classic(Difficulty.EXPERT).id -> Color(0xFFF06595)
    Board.classic(Difficulty.MASTER).id -> Color(0xFFB04BFF)
    else -> Color(0xFF26C6DA) // Thử thách ngày
}

private fun groupDigits(n: Long): String = "%,d".format(n).replace(',', '.')

// Màn "Bảng xếp hạng thế giới": tab từng độ khó (điểm cao nhất) + tab Hôm nay (Thử thách ngày, thời gian nhanh nhất)
@Composable
fun LeaderboardScreen(settings: Settings, initial: Difficulty, onBack: () -> Unit) {
    val vm: LeaderboardViewModel = viewModel()
    val ui by vm.ui.collectAsState()
    val dict = remember(settings.isVietnamese) { Dictionary(settings.isVietnamese) }
    val tabs = remember { Difficulty.values().map { Board.classic(it) } + Board.daily() }
    var editing by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { if (ui.board == null) vm.select(Board.classic(initial)) }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        // Đầu trang
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("‹", color = Color.White, fontSize = 26.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text("🌍 ${dict.leaderboardTitle}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        }

        // Tên người chơi
        if (Leaderboard.enabled) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LbSurface)
                    .clickable { editing = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("👤", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(dict.yourName, color = LbMuted, fontSize = 11.sp)
                    Text(
                        ui.name.ifEmpty { "…" }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text("✎ ${dict.rename}", color = Color(0xFF8FB8FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Tab độ khó + Hôm nay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { b ->
                val selected = ui.board == b
                val color = boardColor(b)
                val label = if (b.byTime) "📅 ${dict.todayTab}"
                else dict.diff(Difficulty.valueOf(b.id.removePrefix("classic_")))
                Text(
                    label,
                    color = if (selected) Color.White else LbMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) color.copy(alpha = 0.85f) else LbSurface)
                        .border(1.dp, color.copy(alpha = if (selected) 1f else 0.35f), RoundedCornerShape(50))
                        .clickable { vm.select(b) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !Leaderboard.enabled -> CenterMessage(dict.boardDisabled)
                ui.loading -> CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
                ui.error -> CenterMessage(dict.boardOffline, dict.retry) { vm.reload() }
                ui.entries.isEmpty() -> CenterMessage(dict.boardEmpty)
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(ui.entries, key = { _, e -> e.uid }) { i, e ->
                        EntryRow(i + 1L, e, ui.board?.byTime == true, e.uid == ui.myUid, dict, boardColor(ui.board))
                    }
                    item {
                        Text(
                            dict.boardNote, color = LbMuted.copy(alpha = 0.5f), fontSize = 11.sp, lineHeight = 15.sp,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        // Hạng của mình (luôn thấy, kể cả khi không nằm trong top)
        if (Leaderboard.enabled && !ui.loading && !ui.error) {
            val me = ui.me
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(boardColor(ui.board).copy(alpha = 0.18f))
                    .border(1.dp, boardColor(ui.board).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (me == null) {
                    Text(
                        if (ui.board?.byTime == true) dict.notRankedDaily else dict.notRankedClassic,
                        color = Color.White, fontSize = 13.sp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dict.yourRank(ui.myRank), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                        Text(valueText(me, ui.board?.byTime == true), color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    if (editing) {
        RenameDialog(ui.name, dict, onDismiss = { editing = false }) {
            editing = false
            vm.rename(it)
        }
    }
}

private fun valueText(e: LeaderEntry, byTime: Boolean): String =
    if (byTime) "⏱ ${formatTime(e.time)}" else groupDigits(e.score)

@Composable
private fun EntryRow(rank: Long, e: LeaderEntry, byTime: Boolean, isMe: Boolean, dict: Dictionary, accent: Color) {
    val medal = when (rank) { 1L -> "🥇"; 2L -> "🥈"; 3L -> "🥉"; else -> null }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isMe) accent.copy(alpha = 0.22f) else LbSurface)
            .then(if (isMe) Modifier.border(1.dp, accent, RoundedCornerShape(14.dp)) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(38.dp), contentAlignment = Alignment.Center) {
            if (medal != null) Text(medal, fontSize = 22.sp)
            else Text("#$rank", color = LbMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (isMe) "${e.name} (${dict.you})" else e.name,
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!byTime && e.time > 0) Text("⏱ ${formatTime(e.time)}", color = LbMuted, fontSize = 11.sp)
        }
        Text(valueText(e, byTime), color = if (rank <= 3) Gold else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun CenterMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text, color = LbMuted, fontSize = 14.sp, lineHeight = 20.sp)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAction) { Text(action, color = Color(0xFF8FB8FF), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun RenameDialog(current: String, dict: Dictionary, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    // Chọn sẵn cả tên cũ: gõ là thay luôn, không phải xóa từng chữ
    var field by remember { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val text = field.text
    val clean = Leaderboard.cleanName(text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B2040),
        title = { Text(dict.yourName, color = Color.White) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { if (it.text.length <= Leaderboard.NAME_MAX) field = it },
                singleLine = true,
                modifier = Modifier.focusRequester(focus),
                supportingText = { Text("${text.length}/${Leaderboard.NAME_MAX}", color = LbMuted) }
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(clean) }, enabled = clean.isNotEmpty()) { Text(dict.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dict.cancel) }
        }
    )
}
