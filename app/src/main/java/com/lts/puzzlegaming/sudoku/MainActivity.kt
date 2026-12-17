package com.lts.puzzlegaming.sudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lts.puzzlegaming.sudoku.data.model.BoardThemes
import com.lts.puzzlegaming.sudoku.data.model.Screen
import com.lts.puzzlegaming.sudoku.ui.screens.GameScreen
import com.lts.puzzlegaming.sudoku.ui.screens.HomeScreen
import com.lts.puzzlegaming.sudoku.ui.screens.LeaderboardScreen
import com.lts.puzzlegaming.sudoku.ui.screens.StrategyScreen
import com.lts.puzzlegaming.sudoku.ui.viewmodel.GameViewModel
import com.lts.puzzlegaming.sudoku.util.AdsSdk
import com.lts.puzzlegaming.sudoku.util.AppUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15+ bắt buộc tràn viền → nền tối, icon thanh trạng thái màu sáng
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        // Khởi tạo SDK quảng cáo ở luồng nền để không làm chậm lúc mở app
        AdsSdk.initialize(this)
        // Báo bản mới trên Play ngay trong app (kiểu linh hoạt: tải ngầm, chơi tiếp được)
        AppUpdater.attach(this)

        setContent {
            val viewModel: GameViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()
            val settings by viewModel.settings.collectAsState()
            val theme = BoardThemes[settings.themeIndex.coerceIn(BoardThemes.indices)]

            // Ra nền thì dừng đồng hồ + lưu ván, quay lại thì chạy tiếp
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAppBackground() }
            LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForeground() }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { AppUpdater.check() }

            // onPrimary trắng: các nút tự đặt màu nền nhưng giữ màu chữ mặc định → mặc định là tím đậm, rất khó đọc
            MaterialTheme(colorScheme = darkColorScheme(onPrimary = Color.White)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(theme.backgroundTop), Color(theme.backgroundBottom))))
                ) {
                    when (state.currentScreen) {
                        Screen.HOME -> HomeScreen(viewModel, settings)
                        Screen.GAME -> GameScreen(viewModel, settings)
                        Screen.STRATEGY -> StrategyScreen(settings, onBack = { viewModel.closeStrategies() })
                        Screen.LEADERBOARD -> LeaderboardScreen(
                            settings,
                            initial = viewModel.home.value.selectedDifficulty,
                            onBack = { viewModel.closeStrategies() }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        AppUpdater.detach()
        super.onDestroy()
    }
}
