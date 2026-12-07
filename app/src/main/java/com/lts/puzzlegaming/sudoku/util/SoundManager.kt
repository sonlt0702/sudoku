package com.lts.puzzlegaming.sudoku.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.lts.puzzlegaming.sudoku.R

/**
 * Âm thanh của game (tự tổng hợp, xem SoundGenerator trong thư mục test):
 * - key_tap: nhấn phím khi điền số / ghi chú / xóa
 * - piano_run: lướt piano khi hoàn thành hàng, cột hoặc khối
 * - win_fanfare: chúc mừng khi giải xong cả bàn
 * - error: điền sai
 */
class SoundManager(context: Context) {
    private val soundPool: SoundPool
    private val tapId: Int
    private val pianoRunId: Int
    private val winId: Int
    private val errorId: Int

    init {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(audioAttributes)
            .build()

        tapId = soundPool.load(context, R.raw.key_tap, 1)
        pianoRunId = soundPool.load(context, R.raw.piano_run, 1)
        winId = soundPool.load(context, R.raw.win_fanfare, 1)
        errorId = soundPool.load(context, R.raw.error, 1)
    }

    // Tiếng nhấn phím; pitch < 1 cho xóa / hoàn tác, > 1 cho ghi chú
    fun playMove(isSoundEnabled: Boolean, pitch: Float = 1f) {
        if (isSoundEnabled) soundPool.play(tapId, 0.9f, 0.9f, 0, 0, pitch.coerceIn(0.5f, 2f))
    }

    // Lướt piano; hoàn thành nhiều nhóm cùng lúc thì lướt cao hơn một chút
    fun playClear(isSoundEnabled: Boolean, units: Int = 1) {
        if (isSoundEnabled) {
            val pitch = (1f + 0.06f * (units - 1).coerceAtLeast(0)).coerceAtMost(1.25f)
            soundPool.play(pianoRunId, 1f, 1f, 1, 0, pitch)
        }
    }

    // Chúc mừng giải xong cả bàn
    fun playBig(isSoundEnabled: Boolean) {
        if (isSoundEnabled) soundPool.play(winId, 1f, 1f, 2, 0, 1f)
    }

    fun playError(isSoundEnabled: Boolean) {
        if (isSoundEnabled) soundPool.play(errorId, 0.9f, 0.9f, 1, 0, 1f)
    }

    fun release() {
        soundPool.release()
    }
}
