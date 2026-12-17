package com.lts.puzzlegaming.sudoku.util

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

sealed interface UpdateState {
    data object None : UpdateState
    data object Available : UpdateState                         // Có bản mới, chờ người chơi bấm Cập nhật
    data class Downloading(val percent: Int) : UpdateState      // Đang tải ngầm, vẫn chơi được
    data object Ready : UpdateState                             // Tải xong, chờ khởi động lại để cài
}

/**
 * Cập nhật trong app kiểu linh hoạt (Play In-App Updates, FLEXIBLE).
 * Chỉ hoạt động với bản cài từ Google Play; bản cài tay (adb, APK) luôn ở trạng thái None.
 * Mọi lỗi đều bỏ qua im lặng: không có cập nhật thì app chạy như bình thường.
 */
object AppUpdater {
    var state by mutableStateOf<UpdateState>(UpdateState.None)
        private set

    private var manager: AppUpdateManager? = null
    private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var dismissed = false // Người chơi bấm "Để sau": không nhắc lại trong lần mở app này

    private val listener = InstallStateUpdatedListener { s ->
        state = when (s.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = s.totalBytesToDownload()
                UpdateState.Downloading(if (total > 0) (s.bytesDownloaded() * 100 / total).toInt() else 0)
            }
            InstallStatus.PENDING -> UpdateState.Downloading(0)
            InstallStatus.DOWNLOADED -> UpdateState.Ready
            InstallStatus.FAILED, InstallStatus.CANCELED -> UpdateState.Available
            else -> state
        }
    }

    /** Gọi trong onCreate của Activity, trước khi Activity vào STARTED. */
    fun attach(activity: ComponentActivity) {
        val m = runCatching { AppUpdateManagerFactory.create(activity) }.getOrNull() ?: return
        manager = m
        launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            // Người chơi đóng hộp thoại của Play mà không đồng ý → coi như "Để sau"
            if (result.resultCode != android.app.Activity.RESULT_OK) dismiss()
        }
        m.registerListener(listener)
    }

    fun detach() {
        manager?.unregisterListener(listener)
        manager = null
        launcher = null
    }

    /** Gọi mỗi khi app trở lại màn hình (onResume): kiểm tra bản mới hoặc bản đã tải xong. */
    fun check() {
        val m = manager ?: return
        m.appUpdateInfo.addOnSuccessListener { info ->
            state = when {
                info.installStatus() == InstallStatus.DOWNLOADED -> UpdateState.Ready
                info.installStatus() == InstallStatus.DOWNLOADING -> UpdateState.Downloading(
                    if (info.totalBytesToDownload() > 0) (info.bytesDownloaded() * 100 / info.totalBytesToDownload()).toInt() else 0
                )
                !dismissed &&
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> UpdateState.Available
                else -> UpdateState.None
            }
        }
    }

    /** Người chơi bấm "Cập nhật": mở hộp thoại của Play, đồng ý thì tải ngầm. */
    fun start() {
        val m = manager ?: return
        val l = launcher ?: return
        m.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
            ) {
                runCatching {
                    m.startUpdateFlowForResult(info, l, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
                }
            }
        }
    }

    /** Tải xong: cài và khởi động lại app (ván đang chơi đã được lưu khi app ra nền). */
    fun install() {
        manager?.completeUpdate()
    }

    fun dismiss() {
        dismissed = true
        if (state == UpdateState.Available) state = UpdateState.None
    }
}
