package me.rn0x.qiwam

import me.rn0x.qiwam.ai.AssetPackCatalog
import me.rn0x.qiwam.ai.AssetPackDelivery
import me.rn0x.qiwam.ai.AssetPackPolicy
import me.rn0x.qiwam.ai.AssetPackSource
import me.rn0x.qiwam.ai.AssetPackSpec
import me.rn0x.qiwam.ai.ModelManifest
import me.rn0x.qiwam.ai.SpeechModelManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking

/**
 * المرحلة 51 — اختبارات حِزَم أصول Play Asset Delivery (fast-follow / on-demand) ومرايا التنزيل.
 * تتحقق من مطابقة الوصف (asset_packs.json) لمانيفست النماذج وحدود متجر Play، ومن منطق التجميع والتحقق
 * والحذف بعد النسخ، ومن أن التفعيل مقصور على تثبيت متجر Play (أو مفتاح debug للاختبار).
 */
class AssetPackTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val manifest = ModelManifest.parse(TestData.readAsset("data/model_manifest.json"))
    private val json = TestData.readAsset("data/asset_packs.json")
    private val packs = AssetPackCatalog.parse(json)

    @Test fun `descriptor parses five packs and matches built-in defaults`() {
        assertEquals(5, packs.size)
        assertEquals(AssetPackCatalog.defaults(), packs)
        assertEquals(5, packs.map { it.packName }.toSet().size)
        assertEquals(5, packs.map { it.fileName }.toSet().size)
        assertTrue(packs.all { it.delivery == AssetPackCatalog.DELIVERY_FAST_FOLLOW || it.delivery == AssetPackCatalog.DELIVERY_ON_DEMAND })
        assertEquals(1, packs.count { it.delivery == AssetPackCatalog.DELIVERY_FAST_FOLLOW })
        assertEquals(4, packs.count { it.delivery == AssetPackCatalog.DELIVERY_ON_DEMAND })
        assertTrue(packs.none { it.target == "segmentation" })
    }

    @Test fun `every asset pack fits Google Play per-pack limit of 1_5 GB`() {
        for (p in packs) {
            assertTrue("${p.packName} exceeds Play limit: ${p.sizeBytes}", p.sizeBytes in 1..AssetPackCatalog.PLAY_PACK_LIMIT_BYTES)
            assertTrue(p.packName.matches(Regex("[a-z][a-z0-9_]*")))
        }
        assertTrue(packs.sumOf { it.sizeBytes } > 4_000_000_000L)
    }

    @Test fun `whisper pack matches speech model size hash and file name`() {
        val w = packs.single { it.target == AssetPackCatalog.TARGET_WHISPER }
        assertEquals("whisper_small", w.packName)
        assertEquals(AssetPackCatalog.DELIVERY_FAST_FOLLOW, w.delivery)
        assertEquals(SpeechModelManager.FILE_NAME, w.fileName)
        assertEquals(SpeechModelManager.SIZE_BYTES, w.sizeBytes)
        assertEquals(SpeechModelManager.SHA256, w.sha256)
        assertTrue(w.fileName.endsWith(".bin"))
    }

    @Test fun `gemma mmproj pack matches manifest hash and size`() {
        val mm = manifest.byId("gemma4_mmproj")!!
        val p = packs.single { it.target == AssetPackCatalog.TARGET_GEMMA_MMPROJ }
        assertEquals("gemma_mmproj", p.packName)
        assertEquals(mm.fileName, p.fileName)
        assertEquals(mm.sizeBytes, p.sizeBytes)
        assertEquals(mm.sha256, p.sha256)
        assertEquals(AssetPackCatalog.DELIVERY_ON_DEMAND, p.delivery)
    }

    @Test fun `gemma llm is split into three ordered chunks summing to the manifest size`() {
        val llm = manifest.byId("gemma4_llm")!!
        val parts = packs.filter { it.target == AssetPackCatalog.TARGET_GEMMA_LLM }.sortedBy { it.partIndex }
        assertEquals(listOf(1, 2, 3), parts.map { it.partIndex })
        assertEquals(listOf("gemma_llm_1", "gemma_llm_2", "gemma_llm_3"), parts.map { it.packName })
        assertEquals(llm.sizeBytes, parts.sumOf { it.sizeBytes })
        assertTrue(parts.all { it.delivery == AssetPackCatalog.DELIVERY_ON_DEMAND })
        assertTrue(parts.all { it.fileName.startsWith(llm.fileName + ".part") })
        assertTrue(parts.all { it.sizeBytes <= AssetPackCatalog.PLAY_PACK_LIMIT_BYTES })
        assertEquals(3_349_516_256L, parts.sumOf { it.sizeBytes })
    }

    @Test fun `gradle asset pack modules and settings match descriptor and app wires Play Asset Delivery`() {
        val root = File("..")
        val settings = File(root, "settings.gradle.kts").readText()
        val appGradle = File(root, "app/build.gradle.kts").readText()
        val rootGradle = File(root, "build.gradle.kts").readText()
        assertTrue(rootGradle.contains("com.android.asset-pack"))
        assertTrue(appGradle.contains("com.google.android.play:asset-delivery:2.3.0"))
        assertTrue(appGradle.contains("assetPacks.addAll"))
        for (p in packs) {
            assertTrue(settings.contains("include(\":assetpacks:${p.packName}\")"))
            assertTrue(appGradle.contains("\":assetpacks:${p.packName}\""))
            val build = File(root, "assetpacks/${p.packName}/build.gradle.kts")
            assertTrue("missing build file for ${p.packName}", build.exists())
            val text = build.readText()
            assertTrue(text.contains("id(\"com.android.asset-pack\")"))
            assertTrue(text.contains("packName = \"${p.packName}\""))
            assertTrue(text.contains("deliveryType = \"${p.delivery}\""))
            assertTrue(File(root, "assetpacks/${p.packName}/src/main/assets").isDirectory)
        }
    }

    @Test fun `policy allows Play asset packs only for Play installs or explicit debug force`() {
        assertTrue(AssetPackPolicy.shouldEnable("com.android.vending", false))
        assertTrue(AssetPackPolicy.shouldEnable("com.android.vending", true))
        assertTrue(AssetPackPolicy.shouldEnable(null, true))
        assertFalse(AssetPackPolicy.shouldEnable(null, false))
        assertFalse(AssetPackPolicy.shouldEnable("com.android.shell", false))
        assertFalse(AssetPackPolicy.shouldEnable("com.android.packageinstaller", false))
    }

    @Test fun `manifest lists primary and mirror URL for every large model file`() {
        val llm = manifest.byId("gemma4_llm")!!
        val mm = manifest.byId("gemma4_mmproj")!!
        assertTrue(llm.urls.size >= 2)
        assertTrue(mm.urls.size >= 2)
        assertTrue(llm.urls.first().startsWith("https://huggingface.co/"))
        assertTrue(llm.urls[1].startsWith("https://hf-mirror.com/"))
        assertTrue(llm.urls.all { it.endsWith(llm.fileName) })
        assertTrue(mm.urls.first().startsWith("https://huggingface.co/"))
        assertTrue(mm.urls[1].startsWith("https://hf-mirror.com/"))
        assertTrue(mm.urls.all { it.endsWith(mm.fileName) })
    }

    @Test fun `speech model URLs list primary then mirror for the same file`() {
        assertEquals(2, SpeechModelManager.URLS.size)
        assertEquals(SpeechModelManager.URL_MAIN, SpeechModelManager.URLS.first())
        assertEquals(SpeechModelManager.URL_MAIN, SpeechModelManager.URLS[0])
        assertTrue(SpeechModelManager.URLS[0].startsWith("https://huggingface.co/"))
        assertTrue(SpeechModelManager.URLS[1].startsWith("https://hf-mirror.com/"))
        assertTrue(SpeechModelManager.URLS.all { it.endsWith("/" + SpeechModelManager.FILE_NAME) })
    }

    // ---------- منطق التسليم ----------

    private class FakeSource(
        val installed: MutableMap<String, File> = mutableMapOf(),
        val fetchable: MutableMap<String, File> = mutableMapOf()
    ) : AssetPackSource {
        val fetched = ArrayList<String>()
        val removed = ArrayList<String>()
        override fun installedFile(packName: String, fileName: String): File? =
            installed[packName]?.takeIf { it.name == fileName && it.exists() }

        override suspend fun fetchFile(packName: String, fileName: String, onProgress: (Long, Long) -> Unit): File? {
            fetched.add(packName)
            val f = fetchable[packName] ?: return null
            if (f.name != fileName) return null
            onProgress(f.length(), f.length())
            installed[packName] = f
            return f
        }

        override suspend fun removePack(packName: String) {
            removed.add(packName)
            installed.remove(packName)
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String = sha256(file.readBytes())

    @Test fun `deliver copies installed single pack file verifies hash and removes the pack`() = runBlocking {
        val body = ByteArray(256 * 1024) { (it * 31 % 251).toByte() }
        val srcDir = temp.newFolder("src")
        val packFile = File(srcDir, "model.bin").apply { writeBytes(body) }
        val hash = sha256(body)
        val spec = AssetPackSpec("test_pack", "test_target", AssetPackCatalog.DELIVERY_ON_DEMAND, "model.bin", body.size.toLong(), hash)
        val source = FakeSource(installed = mutableMapOf("test_pack" to packFile))
        val delivery = AssetPackDelivery(source, listOf(spec))
        val destDir = temp.newFolder("dest")
        val progress = ArrayList<Long>()
        val ok = delivery.deliver("test_target", destDir, "model.bin", body.size.toLong(), hash, fetchIfMissing = false) { done, _ -> progress.add(done) }
        assertTrue(ok)
        assertTrue(File(destDir, "model.bin").readBytes().contentEquals(body))
        assertFalse(File(destDir, "model.bin.packpart").exists())
        assertEquals(listOf("test_pack"), source.removed)
        assertTrue(source.fetched.isEmpty())
        assertEquals(body.size.toLong(), progress.last())
    }

    @Test fun `deliver assembles chunked target in order fetches missing parts verifies full hash and removes every pack`() = runBlocking {
        val p1 = ByteArray(64 * 1024) { (it % 17).toByte() }
        val p2 = ByteArray(80 * 1024) { (it % 23).toByte() }
        val p3 = ByteArray(33 * 1024) { (it % 29).toByte() }
        val all = p1 + p2 + p3
        val root = temp.newFolder("chunks")
        val f1 = File(root, "model.gguf.part1").apply { writeBytes(p1) }
        val f2 = File(root, "model.gguf.part2").apply { writeBytes(p2) }
        val f3 = File(root, "model.gguf.part3").apply { writeBytes(p3) }
        val specs = listOf(
            AssetPackSpec("part1_pack", "llm", AssetPackCatalog.DELIVERY_ON_DEMAND, "model.gguf.part1", p1.size.toLong(), partIndex = 1),
            AssetPackSpec("part2_pack", "llm", AssetPackCatalog.DELIVERY_ON_DEMAND, "model.gguf.part2", p2.size.toLong(), partIndex = 2),
            AssetPackSpec("part3_pack", "llm", AssetPackCatalog.DELIVERY_ON_DEMAND, "model.gguf.part3", p3.size.toLong(), partIndex = 3)
        )
        // الجزء الأول مثبت مسبقاً، والثاني والثالث يُجلبان عند الطلب وبترتيب معاكس في القائمة لإثبات الفرز.
        val source = FakeSource(
            installed = mutableMapOf("part1_pack" to f1),
            fetchable = mutableMapOf("part2_pack" to f2, "part3_pack" to f3)
        )
        val delivery = AssetPackDelivery(source, specs.reversed())
        val destDir = temp.newFolder("dest_chunks")
        val progress = ArrayList<Long>()
        val ok = delivery.deliver("llm", destDir, "model.gguf", all.size.toLong(), sha256(all), fetchIfMissing = true) { done, total ->
            assertEquals(all.size.toLong(), total)
            progress.add(done)
        }
        assertTrue(ok)
        assertTrue(File(destDir, "model.gguf").readBytes().contentEquals(all))
        assertFalse(File(destDir, "model.gguf.packpart").exists())
        assertEquals(listOf("part2_pack", "part3_pack"), source.fetched)
        assertEquals(listOf("part1_pack", "part2_pack", "part3_pack"), source.removed)
        assertTrue(progress.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(all.size.toLong(), progress.last())
    }

    @Test fun `deliver rejects wrong full hash and leaves no target or temp file`() = runBlocking {
        val body = ByteArray(32 * 1024) { 7 }
        val srcDir = temp.newFolder("src_bad")
        val packFile = File(srcDir, "model.bin").apply { writeBytes(body) }
        val spec = AssetPackSpec("bad_pack", "bad", AssetPackCatalog.DELIVERY_ON_DEMAND, "model.bin", body.size.toLong(), sha256(body))
        val source = FakeSource(installed = mutableMapOf("bad_pack" to packFile))
        val delivery = AssetPackDelivery(source, listOf(spec))
        val destDir = temp.newFolder("dest_bad")
        val ok = delivery.deliver("bad", destDir, "model.bin", body.size.toLong(), "00".repeat(32), fetchIfMissing = false)
        assertFalse(ok)
        assertFalse(File(destDir, "model.bin").exists())
        assertFalse(File(destDir, "model.bin.packpart").exists())
    }

    @Test fun `deliver rejects part size mismatch or missing offline pack without touching target`() = runBlocking {
        val spec = AssetPackSpec("size_pack", "t", AssetPackCatalog.DELIVERY_ON_DEMAND, "a.bin", 1024L, "")
        val badFile = File(temp.newFolder("src_size"), "a.bin").apply { writeBytes(ByteArray(2048)) }
        val dest1 = temp.newFolder("dest_size")
        assertFalse(
            AssetPackDelivery(FakeSource(installed = mutableMapOf("size_pack" to badFile)), listOf(spec))
                .deliver("t", dest1, "a.bin", 1024L, "", fetchIfMissing = false)
        )
        assertFalse(File(dest1, "a.bin").exists())

        val dest2 = temp.newFolder("dest_offline")
        val offline = FakeSource()
        assertFalse(
            AssetPackDelivery(offline, listOf(spec))
                .deliver("t", dest2, "a.bin", 1024L, "", fetchIfMissing = false)
        )
        assertTrue(offline.fetched.isEmpty())
        assertFalse(File(dest2, "a.bin").exists())
    }

    @Test fun `delivery disabled without Play source and unknown target are false`() = runBlocking {
        val dest = temp.newFolder("dest_disabled")
        val disabled = AssetPackDelivery(null, packs)
        assertFalse(disabled.available)
        assertFalse(disabled.deliver("whisper", dest, "x.bin", 1L, ""))
        val enabled = AssetPackDelivery(FakeSource(), packs)
        assertTrue(enabled.available)
        assertTrue(enabled.hasTarget("gemma4_llm"))
        assertFalse(enabled.hasTarget("nope"))
        assertFalse(enabled.deliver("nope", dest, "x.bin", 1L, ""))
        assertNull(enabled.specsFor("nope").firstOrNull())
        assertNotNull(enabled.specsFor("gemma4_llm").firstOrNull())
    }
}
