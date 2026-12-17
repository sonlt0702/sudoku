package com.lts.puzzlegaming.sudoku.util

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AdIds {
    // TODO: Tạo app Sudoku trên AdMob, tạo các đơn vị quảng cáo rồi dán ID thật vào đây
    // (nhớ đổi cả APPLICATION_ID trong AndroidManifest.xml).
    // Khi còn để trống, bản release sẽ không tải quảng cáo tương ứng và tự ẩn các nút "Xem quảng cáo".
    private const val BANNER_REAL = "ca-app-pub-2183432079991094/1488085210"
    private const val INTERSTITIAL_REAL = "ca-app-pub-2183432079991094/7834001716"
    private const val REWARDED_REAL = "ca-app-pub-2183432079991094/8658504930"

    // ID test chính thức của Google (dùng cho bản debug, tránh tự xem/bấm quảng cáo thật của mình)
    private const val BANNER_TEST = "ca-app-pub-3940256099942544/6300978111"
    private const val INTERSTITIAL_TEST = "ca-app-pub-3940256099942544/1033173712"
    private const val REWARDED_TEST = "ca-app-pub-3940256099942544/5224354917"

    fun isDebug(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    fun banner(context: Context) = if (isDebug(context)) BANNER_TEST else BANNER_REAL
    fun interstitial(context: Context) = if (isDebug(context)) INTERSTITIAL_TEST else INTERSTITIAL_REAL
    fun rewarded(context: Context) = if (isDebug(context)) REWARDED_TEST else REWARDED_REAL
}

/**
 * Khởi tạo SDK quảng cáo ở luồng nền. Chỉ được tải quảng cáo SAU KHI khởi tạo xong:
 * nếu gọi load trên luồng chính trong lúc SDK đang khởi tạo, luồng chính sẽ chờ khóa
 * của SDK → app treo ở màn hình trắng.
 */
object AdsSdk {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private var started = false
    private val pending = mutableListOf<() -> Unit>()

    fun initialize(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        // Callback hoàn tất được SDK gọi trên luồng chính
        Thread { MobileAds.initialize(app) { onReady() } }.start()
    }

    private fun onReady() {
        _ready.value = true
        pending.toList().forEach { it() }
        pending.clear()
    }

    // Gọi trên luồng chính
    fun whenReady(action: () -> Unit) {
        if (_ready.value) action() else pending += action
    }
}

/**
 * Quản lý quảng cáo toàn màn hình + quảng cáo có thưởng.
 * Quảng cáo toàn màn hình bị giới hạn tần suất để không làm phiền người chơi.
 */
class AdManager(private val context: Context) {

    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false

    private var rewarded: RewardedAd? = null
    private var rewardedLoading = false
    private val _rewardedReady = MutableStateFlow(false)
    val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

    // Đang hiện quảng cáo toàn màn hình (xen kẽ hoặc có thưởng).
    // Màn quảng cáo của AdMob trong suốt nên activity chỉ bị onPause, không onStop
    // → phải tự báo để dừng đồng hồ ván chơi.
    private val _fullScreenShowing = MutableStateFlow(false)
    val fullScreenShowing: StateFlow<Boolean> = _fullScreenShowing.asStateFlow()

    private var gamesSinceLastAd = 0
    private var lastFullScreenAdAt = 0L

    init {
        AdsSdk.initialize(context)
        AdsSdk.whenReady {
            loadInterstitial()
            loadRewarded()
        }
    }

    private fun loadInterstitial() {
        val id = AdIds.interstitial(context)
        if (id.isEmpty() || interstitial != null || interstitialLoading) return
        interstitialLoading = true
        InterstitialAd.load(
            context, id, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    interstitial = null
                    interstitialLoading = false
                }

                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }
            }
        )
    }

    private fun loadRewarded() {
        val id = AdIds.rewarded(context)
        if (id.isEmpty() || rewarded != null || rewardedLoading) return
        rewardedLoading = true
        RewardedAd.load(
            context, id, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    rewarded = null
                    rewardedLoading = false
                    _rewardedReady.value = false
                }

                override fun onAdLoaded(ad: RewardedAd) {
                    rewarded = ad
                    rewardedLoading = false
                    _rewardedReady.value = true
                }
            }
        )
    }

    fun onGameFinished() {
        gamesSinceLastAd++
    }

    /**
     * Hiện quảng cáo toàn màn hình nếu đủ điều kiện: ít nhất 2 ván kể từ lần trước
     * và cách lần quảng cáo trước tối thiểu 90 giây. Trả về true nếu đã hiện.
     */
    fun maybeShowInterstitial(activity: Activity): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (gamesSinceLastAd < 2 || now - lastFullScreenAdAt < 90_000) return false
        val ad = interstitial ?: run { loadInterstitial(); return false }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                _fullScreenShowing.value = false
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitial = null
                _fullScreenShowing.value = false
                loadInterstitial()
            }
        }
        _fullScreenShowing.value = true
        ad.show(activity)
        gamesSinceLastAd = 0
        lastFullScreenAdAt = now
        return true
    }

    // Hiện quảng cáo có thưởng; onReward chỉ được gọi khi người chơi xem hết
    fun showRewarded(activity: Activity, onReward: () -> Unit) {
        val ad = rewarded ?: run { loadRewarded(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null
                _rewardedReady.value = false
                _fullScreenShowing.value = false
                loadRewarded()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewarded = null
                _rewardedReady.value = false
                _fullScreenShowing.value = false
                loadRewarded()
            }
        }
        _fullScreenShowing.value = true
        ad.show(activity) { onReward() }
        // Vừa xem quảng cáo có thưởng thì không chèn thêm quảng cáo toàn màn hình ngay sau đó
        lastFullScreenAdAt = SystemClock.elapsedRealtime()
    }
}
