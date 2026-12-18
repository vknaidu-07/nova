package io.nova.controller

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.nova.controller.domain.DesktopKeyRepeat

/** Main-thread scheduler owned and cancelled by the new desktop keyboard pane. */
internal class DesktopRepeater(emit: (String,String,String)->Unit) {
    private val handler=Handler(Looper.getMainLooper())
    private val model=DesktopKeyRepeat(emit)
    private val tick=object: Runnable {override fun run(){model.tick(SystemClock.uptimeMillis());schedule()}}
    fun input(type: String,id: String,action: String){model.input(type,id,action,SystemClock.uptimeMillis());schedule()}
    private fun schedule(){handler.removeCallbacks(tick);model.delay(SystemClock.uptimeMillis())?.let{handler.postDelayed(tick,it)}}
    fun clear(){handler.removeCallbacks(tick);model.clear()}
}
