package me.rn0x.qiwam.ai

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.util.Locale

/**
 * وصف ملف في مانيفست النماذج الموحّد (Gemma 4 E2B + نموذج تقسيم FoodSeg103 المدمج).
 * model = null للملفات المشتركة (التقسيم المدمج)، أو GEMMA4 لملفات النموذج (llm/mmproj).
 */
data class ModelFileSpec(
    val id: String,
    val fileName: String,
    val kind: String,
    val model: AnalysisModel?,
    val sizeBytes: Long,
    val sha256: String,
    val titleAr: String,
    val subtitleAr: String,
    val licenseAr: String,
    val required: Boolean,
    val autoDownload: Boolean,
    val urls: List<String>
) {
    val primaryUrl: String get() = urls.firstOrNull().orEmpty()
    val sizeLabel: String get() = String.format(Locale.US, "%.0f MB", sizeBytes / 1_000_000.0)
    val shareable: Boolean get() = model == null
}

class ModelManifest(val files: List<ModelFileSpec>, val version: Int = 2, val modelVersion: String = "") {

    fun shared(includeOptional: Boolean = false): List<ModelFileSpec> =
        files.filter { it.model == null && (it.required || includeOptional) }

    fun modelFiles(includeOptional: Boolean = false): List<ModelFileSpec> =
        files.filter { it.model == AnalysisModel.GEMMA4 && (it.required || includeOptional) }

    /** كل ملفات الإعداد: تقسيم FoodSeg المدمج + نموذج Gemma 4 E2B (llm + mmproj). */
    fun setupFiles(): List<ModelFileSpec> =
        shared(includeOptional = false) + modelFiles(includeOptional = false).filter { it.autoDownload }

    fun setupTotalBytes(): Long = setupFiles().sumOf { it.sizeBytes }

    fun byId(id: String): ModelFileSpec? = files.firstOrNull { it.id == id }

    fun byKind(kind: String): ModelFileSpec? = files.firstOrNull { it.kind == kind }

    companion object {
        private const val ASSET = "data/model_manifest.json"

        fun load(context: Context): ModelManifest {
            val json = runCatching {
                context.applicationContext.assets.open(ASSET).bufferedReader().use { it.readText() }
            }.getOrNull() ?: return fallback()
            return parse(json)
        }

        fun parse(json: String): ModelManifest {
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return fallback()
            val version = optInt(root, "version", 2)
            val modelVersion = optString(root, "modelVersion")
            val list = ArrayList<ModelFileSpec>()
            fun addArray(arr: JsonArray?, model: AnalysisModel?) {
                if (arr == null) return
                for (el in arr) {
                    val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val urls = ArrayList<String>()
                    o.get("urls")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { u ->
                        if (!u.isJsonNull && u.isJsonPrimitive) urls.add(u.asString)
                    }
                    list.add(
                        ModelFileSpec(
                            id = optString(o, "id"),
                            fileName = optString(o, "fileName"),
                            kind = optString(o, "kind"),
                            model = model,
                            sizeBytes = optLong(o, "sizeBytes", 0L),
                            sha256 = optString(o, "sha256"),
                            titleAr = optString(o, "titleAr"),
                            subtitleAr = optString(o, "subtitleAr"),
                            licenseAr = optString(o, "licenseAr"),
                            required = optBool(o, "required", true),
                            autoDownload = optBool(o, "autoDownload", true),
                            urls = urls
                        )
                    )
                }
            }
            addArray(root.get("shared")?.takeIf { it.isJsonArray }?.asJsonArray, null)
            addArray(root.get("model")?.takeIf { it.isJsonArray }?.asJsonArray, AnalysisModel.GEMMA4)
            return if (list.any { it.kind == "vlm_llm" }) ModelManifest(list, version, modelVersion) else fallback()
        }

        /** احتياط مضمّن إن غاب الأصل (لا يحدث في البناء الطبيعي). */
        fun fallback(): ModelManifest {
            val g = VlmModelCatalog.GEMMA4
            val files = listOf(
                ModelFileSpec(
                    "foodseg_model", "foodseg_deeplab_r50_int8.onnx", "segmentation", null, 27_553_815L, "",
                    "تقسيم مكونات الطعام — FoodSeg103", "DeepLabV3+ ResNet50 بمعايرة int8 (MIT)", "MIT",
                    required = true, autoDownload = true, urls = emptyList()
                ),
                ModelFileSpec(
                    "gemma4_llm", g.llm.name, "vlm_llm", AnalysisModel.GEMMA4, g.llm.size, g.llm.sha256,
                    "Gemma 4 E2B — النموذج", "نموذج فهم صور الطعام QAT Q4_0 (Google)", g.licenseAr,
                    required = true, autoDownload = true, urls = g.llm.urls
                ),
                ModelFileSpec(
                    "gemma4_mmproj", g.mmproj.name, "vlm_mmproj", AnalysisModel.GEMMA4, g.mmproj.size, g.mmproj.sha256,
                    "Gemma 4 E2B — الإسقاط البصري", "مشفّر الرؤية mmproj Q8_0 (ggml-org)", g.licenseAr,
                    required = true, autoDownload = true, urls = g.mmproj.urls
                )
            )
            return ModelManifest(files, 2, "2026-12-22-r5")
        }

        private fun optString(o: JsonObject, key: String): String {
            val e = o.get(key) ?: return ""
            return if (!e.isJsonNull && e.isJsonPrimitive) e.asString else ""
        }
        private fun optLong(o: JsonObject, key: String, def: Long): Long {
            val e = o.get(key) ?: return def
            return runCatching { if (!e.isJsonNull && e.isJsonPrimitive) e.asLong else def }.getOrDefault(def)
        }
        private fun optInt(o: JsonObject, key: String, def: Int): Int {
            val e = o.get(key) ?: return def
            return runCatching { if (!e.isJsonNull && e.isJsonPrimitive) e.asInt else def }.getOrDefault(def)
        }
        private fun optBool(o: JsonObject, key: String, def: Boolean): Boolean {
            val e = o.get(key) ?: return def
            return runCatching { if (!e.isJsonNull && e.isJsonPrimitive) e.asBoolean else def }.getOrDefault(def)
        }

        /** مسار تخزين الملف: المشترك في shared/ وملفات Gemma في gemma4/. */
        fun targetDir(root: File, spec: ModelFileSpec): File =
            File(root, spec.model?.key ?: "shared").apply { mkdirs() }

        fun targetFile(root: File, spec: ModelFileSpec): File = File(targetDir(root, spec), spec.fileName)
    }
}
