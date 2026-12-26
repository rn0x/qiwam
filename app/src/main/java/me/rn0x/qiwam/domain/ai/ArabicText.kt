package me.rn0x.qiwam.domain.ai

import java.text.Normalizer
import java.util.Locale

/**
 * تطبيع النص العربي/الإنجليزي لمطابقة أسماء الأطباق والمكوّنات:
 * إزالة التشكيل والتطويل، توحيد الألف/الهمزات/التاء المربوطة/الياء، تحويل الأرقام العربية إلى لاتينية،
 * إزالة علامات الترقيم، وتجريد «ال» التعريف من كل كلمة. خالص JVM وقابل للاختبار.
 */
object ArabicText {

    private val TASHKEEL = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}\\s]")
    private val SPACES = Regex("\\s+")

    fun stripDiacritics(text: String): String =
        TASHKEEL.replace(text, "").replace("\u0640", "")

    fun unifyLetters(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى', 'ی' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                'ء' -> ' '
                in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    /** الخريطة النهائية المخزّنة في الفهرس وفي وقت التشغيل (حتمية ونفسها في البناء والتطبيق). */
    fun normalize(text: String): String {
        if (text.isBlank()) return ""
        // مسار سريع بمرور واحد على المحارف بدل 6 تعبيرات نمطية لكل نص (مهم لفهرس 9,141 عنصراً).
        var source = text
        if (source.any { it in '\uF900'..'\uFAFF' || it in '\uFB50'..'\uFEFF' }) {
            source = Normalizer.normalize(source, Normalizer.Form.NFKC)
        }
        val sb = StringBuilder(source.length)
        var pendingSpace = false
        for (raw in source) {
            if (raw in '\u064B'..'\u065F' || raw == '\u0670' || raw in '\u06D6'..'\u06ED' || raw == '\u0640') continue
            val ch = when (raw) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى', 'ی' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                'ء' -> ' '
                in '\u0660'..'\u0669' -> '0' + (raw - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (raw - '\u06F0')
                else -> raw
            }
            if (ch.isLetterOrDigit()) {
                if (pendingSpace && sb.isNotEmpty()) sb.append(' ')
                pendingSpace = false
                sb.append(ch.lowercaseChar())
            } else {
                pendingSpace = true
            }
        }
        if (sb.isEmpty()) return ""
        val tokens = sb.split(' ').map { tok ->
            if (tok.length > 3 && tok.startsWith("ال") && tok[2].isLetter()) tok.substring(2) else tok
        }.filter { it.isNotEmpty() }
        return tokens.joinToString(" ")
    }

    fun tokens(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    fun containsArabic(text: String): Boolean = text.any { it.code in 0x0600..0x06FF }
}
