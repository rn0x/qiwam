package me.rn0x.qiwam.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import me.rn0x.qiwam.ui.screens.SplashScreen
import me.rn0x.qiwam.ui.theme.QiwamTheme

/** QA (debug فقط): معاينة شاشة البداية بمدة موسّعة لالتقاط حركة شريط التقدّم خطوة بخطوة. */
class DebugSplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val duration = intent.getLongExtra("durationMs", 6000L).coerceIn(1500L, 20000L)
        setContent {
            QiwamTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SplashScreen(durationMs = duration)
                }
            }
        }
    }
}
