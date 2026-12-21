package com.nightmelody.pro

import android.os.CountDownTimer

/** A cancellable one-shot timer. The owner supplies the real player pause callback. */
class SleepTimer(private val onFinish: () -> Unit) {
    private var timer: CountDownTimer? = null

    fun start(minutes: Int) {
        cancel()
        val safeMinutes = minutes.coerceIn(1, 240)
        timer = object : CountDownTimer(safeMinutes * 60_000L, 1_000L) {
            override fun onTick(millisUntilFinished: Long) = Unit
            override fun onFinish() {
                timer = null
                onFinish()
            }
        }.start()
    }

    fun cancel() {
        timer?.cancel()
        timer = null
    }
}
