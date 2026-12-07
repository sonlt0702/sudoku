package com.lts.puzzlegaming.sudoku.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.lts.puzzlegaming.sudoku.util.AdIds
import com.lts.puzzlegaming.sudoku.util.AdsSdk
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    // Chờ SDK khởi tạo xong mới tạo banner, tránh treo luồng chính
    val ready by AdsSdk.ready.collectAsState()
    val unitId = AdIds.banner(LocalContext.current) // Bản debug tự dùng ID test
    if (!ready || unitId.isEmpty()) return
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = unitId
                loadAd(AdRequest.Builder().build())
            }
        },
        onRelease = { it.destroy() }
    )
}
