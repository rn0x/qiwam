package me.rn0x.qiwam

import me.rn0x.qiwam.core.util.RateApp
import me.rn0x.qiwam.ui.components.ExitDialogCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات نافذة تأكيد الخروج + وجهة تقييم التطبيق على متجر Play (المرحلة 50). */
class RateAppTest {

    @Test
    fun marketUri_targetsQiwamPlayStoreListing() {
        assertEquals("market://details?id=me.rn0x.qiwam", RateApp.marketUri(BuildConfig.APPLICATION_ID))
    }

    @Test
    fun webUri_isHttpsPlayStoreFallback() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=me.rn0x.qiwam",
            RateApp.webUri(BuildConfig.APPLICATION_ID)
        )
    }

    @Test
    fun packageName_matchesApplicationId() {
        assertEquals("me.rn0x.qiwam", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun exitDialogCopy_titleAsksExitQuestion() {
        assertEquals("هل تريد الخروج؟", ExitDialogCopy.TITLE)
        assertTrue("عنوان النافذة يجب أن يكون سؤالاً", ExitDialogCopy.TITLE.endsWith("؟"))
    }

    @Test
    fun exitDialogCopy_taglineIncludesRequestedRatingPhrase() {
        assertTrue(ExitDialogCopy.TAGLINE.contains("تقييمك يساعدنا على جعل التطبيق أفضل"))
        assertTrue(ExitDialogCopy.TAGLINE.contains("رأيك يهمّنا"))
    }

    @Test
    fun exitDialogCopy_hasRateAndExitButtons() {
        assertEquals("تقييم التطبيق", ExitDialogCopy.RATE)
        assertEquals("خروج", ExitDialogCopy.EXIT)
    }

    @Test
    fun exitDialogCopy_allTextsAreArabicWithoutLatinLetters() {
        listOf(
            ExitDialogCopy.TITLE, ExitDialogCopy.TAGLINE, ExitDialogCopy.RATE,
            ExitDialogCopy.EXIT, ExitDialogCopy.RATE_FAILED
        ).forEach { text ->
            assertTrue("نص غير عربي: $text", text.isNotBlank() && text.none { it in 'A'..'Z' || it in 'a'..'z' })
        }
    }
}
