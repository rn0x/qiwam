package me.rn0x.qiwam.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** مستقبِل QA (debug فقط)؛ يفضَّل استخدام DebugVlmActivity لأن البثّ الخلفي له مهلة ANR قصيرة. */
class DebugVlmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        val img = intent.getStringExtra("image") ?: ""
        val mode = intent.getStringExtra("mode") ?: "vlm"
        Thread {
            try {
                DebugVlmRunner.run(app, img, mode, false)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
