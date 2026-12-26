package me.rn0x.qiwam.debug

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.TextView

/** شاشة QA (debug فقط): am start -n me.rn0x.qiwam/.debug.DebugVlmActivity --es image <path> [--es mode vlm|vlmraw] */
class DebugVlmActivity : Activity() {
    private lateinit var tv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        tv = TextView(this)
        setContentView(tv)
        runIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runIntent(intent)
    }

    private fun runIntent(intent: Intent) {
        tv.text = "QIWAM debug VLM..."
        val appContext = applicationContext
        val img = intent.getStringExtra("image") ?: ""
        val mode = intent.getStringExtra("mode") ?: "vlm"
        val fake = intent.getBooleanExtra("fake_extra", false)
        val repeat = intent.getIntExtra("repeat", 1)
        val tier = intent.getStringExtra("tier") ?: "light"
        val threads = intent.getIntExtra("threads", 0)
        val imgTokens = intent.getIntExtra("img_tokens", 0)
        Thread {
            DebugVlmRunner.run(appContext, img, mode, fake, repeat, tier, threads = threads, imgTokens = imgTokens) { result ->
                runOnUiThread { tv.text = result }
            }
        }.start()
    }
}
