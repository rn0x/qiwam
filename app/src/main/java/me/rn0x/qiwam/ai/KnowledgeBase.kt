package me.rn0x.qiwam.ai

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Locale

data class KnowledgeEntry(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val keywords: List<String> = emptyList(),
    val content: String = ""
)

data class KnowledgeHit(val entry: KnowledgeEntry, val score: Double)

/**
 * قاعدة معرفة غذائية عربية محلية مع بحث استرجاعي (RAG خفيف) بدون أي شبكة.
 */
class KnowledgeBase(private val entries: List<KnowledgeEntry>) {

    private val arabicStopWords = setOf(
        "في", "من", "على", "عن", "إلى", "الى", "هل", "ما", "ماذا", "كيف", "لماذا", "متى", "أنا", "انا",
        "هو", "هي", "هذا", "هذه", "ذلك", "التي", "الذي", "و", "أو", "او", "ثم", "مع", "كل", "بعد", "قبل",
        "لي", "لك", "لدي", "عندي", "أفضل", "افضل", "ممكن", "لو", "إذا", "اذا", "يا", "من فضلك", "أريد", "اريد"
    )

    fun normalize(text: String): String {
        return text.lowercase(Locale.ROOT)
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي')
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokens(text: String): List<String> =
        normalize(text).split(" ").filter { it.length >= 2 && it !in arabicStopWords }

    /** يجرد «ال» التعريف للمقارنة بين «عضلات» و«العضلات». */
    private fun canon(token: String): String =
        if (token.length >= 4 && token.startsWith("ال")) token.substring(2) else token

    fun search(query: String, limit: Int = 2): List<KnowledgeHit> {
        val qNorm = normalize(query)
        if (qNorm.isBlank()) return emptyList()
        val qTokens = tokens(query).map { canon(it) }.toSet()
        val scored = entries.mapNotNull { entry ->
            var score = 0.0
            val titleNorm = normalize(entry.title)
            for (kw in entry.keywords) {
                val k = normalize(kw)
                if (k.length >= 2 && qNorm.contains(k)) score += if (k.length >= 4) 3.2 else 2.0
            }
            val titleTokens = tokens(entry.title).map { canon(it) }
            val contentNorm by lazy { normalize(entry.content) }
            for (t in qTokens) {
                if (t in arabicStopWords) continue
                if (titleTokens.any { it == t || (t.length >= 4 && it.take(4) == t.take(4)) }) score += 1.6
                if (t.length >= 4 && contentNorm.contains(t)) score += 0.5
            }
            // تطابق تقريبي للجذور العربية البسيطة (أول 4 أحرف)
            for (t in qTokens) {
                if (t.length < 4 || t in arabicStopWords) continue
                for (kw in entry.keywords) {
                    val k = canon(normalize(kw))
                    if (k.length >= 4 && (k.take(4) == t.take(4) || t.contains(k.take(4)))) score += 1.2
                }
            }
            if (score > 0.0) KnowledgeHit(entry, score) else null
        }.sortedByDescending { it.score }
        return scored.take(limit)
    }

    companion object {
        private data class KbFile(val entries: List<KnowledgeEntry> = emptyList())

        /** قراءة قائمة المواضيع من ملف JSON (نفس بنية nutrition_kb/coach_kb). */
        fun entriesFromJson(json: String): List<KnowledgeEntry> =
            runCatching { Gson().fromJson(json, KbFile::class.java)?.entries.orEmpty() }.getOrDefault(emptyList())

        fun fromJson(json: String): KnowledgeBase {
            val entries = entriesFromJson(json)
            return KnowledgeBase(entries)
        }

        fun fromEntries(entries: List<KnowledgeEntry>) = KnowledgeBase(entries)
    }
}
