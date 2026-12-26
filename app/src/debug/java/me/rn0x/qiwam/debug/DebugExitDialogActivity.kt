package me.rn0x.qiwam.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import me.rn0x.qiwam.data.preferences.ThemeMode
import me.rn0x.qiwam.ui.components.ExitConfirmDialog
import me.rn0x.qiwam.ui.theme.QiwamTheme

/**
 * معاينة QA (بناء debug فقط) لنافذة «هل تريد الخروج؟» مع زر التقييم، نهاري/ليلي:
 * am start -n me.rn0x.qiwam/.debug.DebugExitDialogActivity --es theme dark
 */
class DebugExitDialogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requestedTheme = intent.getStringExtra("theme")
        setContent {
            val mode = when (requestedTheme) {
                "dark" -> ThemeMode.DARK
                "light" -> ThemeMode.LIGHT
                else -> ThemeMode.SYSTEM
            }
            QiwamTheme(mode) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    var visible by remember { mutableStateOf(true) }
                    if (visible) {
                        ExitConfirmDialog(
                            onDismiss = { visible = false },
                            onRate = { visible = false },
                            onExit = { visible = false }
                        )
                    }
                }
            }
        }
    }
}
