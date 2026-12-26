package me.rn0x.qiwam.core.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object ArabicDates {
    private val dayNames = listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
    private val monthNames = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    fun dayName(date: LocalDate): String = dayNames[date.dayOfWeek.value - 1]
    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]
    fun full(date: LocalDate): String = "${dayName(date)}، ${date.dayOfMonth} ${monthName(date.monthValue)} ${date.year}"
    fun medium(date: LocalDate): String = "${date.dayOfMonth} ${monthName(date.monthValue)}"
    fun short(date: LocalDate): String = "${date.dayOfMonth}/${date.monthValue}"
    fun weekdayShort(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "اثنين"; 2 -> "ثلاثاء"; 3 -> "أربعاء"; 4 -> "خميس"; 5 -> "جمعة"; 6 -> "سبت"; else -> "أحد"
    }
    /** «اليوم» أو «أمس» أو التاريخ الكامل — لعناوين سجل الوجبات واليوميات. */
    fun relativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "اليوم"
        today.minusDays(1) -> "أمس"
        else -> full(date)
    }
}

object Fmt {
    private val intFormat = NumberFormat.getIntegerInstance(Locale.US)

    fun int(value: Number): String = intFormat.format(value.toLong())
    fun kcal(value: Double): String = int(value.roundToInt())
    fun kcal(value: Int): String = int(value)
    fun double(value: Double, digits: Int = 1): String = String.format(Locale.US, "%.${digits}f", value)

    fun timeFromMinutes(totalMinutes: Int): String {
        val m = ((totalMinutes % 1440) + 1440) % 1440
        val h = m / 60
        val min = m % 60
        val suffix = if (h < 12) "ص" else "م"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$h12:${min.toString().padStart(2, '0')} $suffix"
    }

    fun clock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return "${(s / 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
    }

    fun timeOfDay(epochMillis: Long): String {
        val time = java.time.Instant.ofEpochMilli(epochMillis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        return timeFromMinutes(time.hour * 60 + time.minute)
    }

    fun greeting(name: String, hour: Int = LocalTime.now().hour): String {
        val part = when (hour) {
            in 5..11 -> "صباح الخير"
            in 12..16 -> "مساء النور"
            in 17..23 -> "مساء الخير"
            else -> "ليلة هادئة"
        }
        return "$part، ${name.ifBlank { "صديق قِوام" }}"
    }

    fun percent(value: Float): String = "${(value * 100).roundToInt().coerceIn(0, 100)}%"

    fun kg(value: Double): String = "${double(value, 1)} كغ"
    fun cm(value: Double): String = "${double(value, 0)} سم"
}

object DateKeys {
    fun today(): String = LocalDate.now().toString()
    fun of(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
    fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()
}
