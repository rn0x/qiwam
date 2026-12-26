package me.rn0x.qiwam.services

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.rn0x.qiwam.QiwamApp
import me.rn0x.qiwam.core.util.DateKeys
import me.rn0x.qiwam.domain.nutrition.NutritionCalculator

/** يستقبل زر «شربت 250 مل» من إشعار الماء ويسجّل الكمية محلياً */
class WaterActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WATER_250) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? QiwamApp
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = app.container.repository
                val today = DateKeys.today()
                repo.addWater(250, today)
                val profile = repo.getProfile()
                val goal = profile?.let { NutritionCalculator.calculate(it).waterMl } ?: 2500
                val total = repo.getWaterByDate(today).sumOf { it.amountMl }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(2200)
                NotificationHelper.showWaterLogged(context.applicationContext, total, goal)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WATER_250 = "me.rn0x.qiwam.action.WATER_250"
    }
}
