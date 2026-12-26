package me.rn0x.qiwam.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri

/**
 * فتح صفحة تقييم «قِوام» في متجر جوجل بلاي.
 * المسار الأول: متجر Play مباشرة (`market://details?id=...`)، وإن لم يوجد متجر على الجهاز
 * يُفتح رابط صفحة التطبيق على الويب كبديل — دون أي اتصال إجباري من التطبيق نفسه.
 */
object RateApp {
    private const val MARKET_BASE = "market://details?id="
    private const val WEB_BASE = "https://play.google.com/store/apps/details?id="

    fun marketUri(packageName: String): String = MARKET_BASE + packageName

    fun webUri(packageName: String): String = WEB_BASE + packageName

    fun openPlayStore(context: Context, packageName: String = context.packageName): Boolean {
        val openedInStore = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(marketUri(packageName)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
        if (openedInStore) return true
        // بديل: صفحة التطبيق على الويب إذا لم يكن متجر Play مثبتاً
        return ShareUtils.openUrl(context, webUri(packageName))
    }
}

/** يستخرج [Activity] من سياق Compose لإنهاء التطبيق عند تأكيد الخروج. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
