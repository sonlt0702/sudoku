package com.lts.puzzlegaming.sudoku.util

// Cấu hình project Firebase (lấy trong Firebase Console → Project settings → Your apps).
// Các giá trị này không phải bí mật: app nào cũng phải nhúng chúng, dữ liệu được bảo vệ bằng
// Firestore security rules (xem firestore.rules ở thư mục gốc).
// Để trống PROJECT_ID thì bảng xếp hạng tự tắt, app vẫn chạy bình thường.
object FirebaseConfig {
    const val PROJECT_ID = "sudoku-super-330f7"
    const val APP_ID = "1:166798624485:android:5814d696d54ec88932760c"
    const val API_KEY = "AIzaSyDSsNfEM7utxdaZmI8sWA6RULSfotN_17M"
}
