package me.rn0x.qiwam.domain.ai

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/** صنف من أصناف FoodSeg103 (104 صنفاً مع الخلفية). */
data class SegClassInfo(
    @SerializedName("id") val id: Int,
    @SerializedName("label") val labelEn: String = "",
    @SerializedName("ar") val nameAr: String = "",
    @SerializedName("query") val query: String = "",
    @SerializedName("w") val densityWeight: Double = 0.7
)

class SegClasses(val classes: List<SegClassInfo>) {
    private val byId: Map<Int, SegClassInfo> = classes.associateBy { it.id }
    fun get(id: Int): SegClassInfo? = byId[id]
    fun size(): Int = classes.size

    companion object {
        private val gson = Gson()
        private data class File(val version: Int = 1, val classes: List<SegClassInfo> = emptyList())
        fun fromJson(json: String): SegClasses {
            val f = runCatching { gson.fromJson(json, File::class.java) }.getOrNull() ?: File()
            return SegClasses(f.classes)
        }
        fun empty(): SegClasses = SegClasses(emptyList())
    }
}
