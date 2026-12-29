package me.rn0x.qiwam.ai

import me.rn0x.qiwam.domain.onboarding.SetupFlow

/**
 * ملخّص موحّد لحالة تجهيز النماذج المحلية (Gemma 4 E2B + FoodSeg103 المدمج + Whisper).
 * يُستخدم في لوحة التجهيز والمؤشر العائم وشريط الحالة في الرئيسية حتى تتطابق الأرقام في كل مكان.
 */
data class ModelSetupSummary(
    val gemmaSupported: Boolean,
    val gemmaReady: Boolean,
    val segReady: Boolean,
    val speechReady: Boolean,
    val modelsReady: Boolean,
    val doneBytes: Long,
    val totalBytes: Long,
    val remainingBytes: Long,
    val percent: Int,
    val active: Boolean,
    val gemmaActive: Boolean,
    val speechDownloading: Boolean,
    val waitingWifi: Boolean,
    val failed: Boolean,
    val paused: Boolean,
    val speedBps: Long,
    val etaSec: Int,
    val doneNeeded: Int,
    val neededCount: Int
) {
    val remainingLabel: String get() = ModelFileState.mbLabel(remainingBytes)
    val doneLabel: String get() = ModelFileState.mbLabel(doneBytes)
    val totalLabel: String get() = ModelFileState.mbLabel(totalBytes)
    val speedLabel: String get() = if (speedBps > 2048L) "${ModelFileState.mbLabel(speedBps)}/ث" else ""
    val progress: Float get() = (percent / 100f).coerceIn(0f, 1f)

    /** هل يستحق المؤشر العائم الظهور الآن؟ (تنزيل جارٍ أو بانتظار الشبكة أو متوقف مؤقتاً أو متعذر) */
    val shouldShowFloating: Boolean
        get() = !modelsReady && (active || waitingWifi || paused || failed)

    val statusLabelAr: String
        get() = when {
            modelsReady -> "اكتمل تجهيز النماذج المحلية"
            active -> "جارٍ تجهيز النماذج المحلية"
            waitingWifi -> "بانتظار اتصال Wi-Fi"
            failed -> "تعذّر إكمال التنزيل"
            paused -> "التجهيز متوقف مؤقتاً"
            else -> "تجهيز النماذج المحلية"
        }
}

object ModelSetupProgress {

    fun summarize(
        setup: SetupState,
        files: List<ModelFileState>,
        speech: SpeechModelState
    ): ModelSetupSummary {
        val gemmaSupported = setup.advice.supported
        val gemmaFiles = files.filter { it.spec.model == AnalysisModel.GEMMA4 }
        val segFile = files.firstOrNull { it.spec.kind == "segmentation" }
        val gemmaReady = setup.allDone && setup.totalBytes > 0
        val segReady = segFile?.status == DownloadStatus.COMPLETED
        val speechReady = speech.ready
        val modelsReady = SetupFlow.requiredModelsReady(gemmaSupported, gemmaReady, speechReady)

        val requiredFiles = if (gemmaSupported) {
            files.filter { it.spec.model == AnalysisModel.GEMMA4 || it.spec.kind == "segmentation" }
        } else {
            files.filter { it.spec.kind == "segmentation" }
        }
        fun doneOf(st: ModelFileState): Long =
            if (st.status == DownloadStatus.COMPLETED) st.spec.sizeBytes
            else st.downloadedBytes.coerceIn(0L, st.spec.sizeBytes)

        val gemmaPartDone = requiredFiles.sumOf { doneOf(it) }
        val gemmaPartTotal = requiredFiles.sumOf { it.spec.sizeBytes }
        val speechDone = if (speechReady) SpeechModelManager.SIZE_BYTES
        else speech.downloadedBytes.coerceIn(0L, SpeechModelManager.SIZE_BYTES)

        val totalBytes = (gemmaPartTotal + SpeechModelManager.SIZE_BYTES).coerceAtLeast(1L)
        val doneBytes = (gemmaPartDone + speechDone).coerceIn(0L, totalBytes)
        val remainingBytes = (totalBytes - doneBytes).coerceAtLeast(0L)
        val percent = ((doneBytes * 100) / totalBytes).toInt().coerceIn(0, 100)

        val activeStatuses = setOf(
            DownloadStatus.PREPARING, DownloadStatus.DOWNLOADING,
            DownloadStatus.VERIFYING, DownloadStatus.QUEUED
        )
        val gemmaActive = gemmaSupported && (setup.busy || gemmaFiles.any { it.status in activeStatuses })
        val speechDownloading = speech.status == SpeechModelStatus.DOWNLOADING
        val active = gemmaActive || speechDownloading
        val waitingWifi = setup.waitingForWifi || gemmaFiles.any { it.status == DownloadStatus.WAITING_WIFI }
        val failed = setup.storageError != null ||
            gemmaFiles.any { it.status == DownloadStatus.FAILED } ||
            speech.status == SpeechModelStatus.ERROR ||
            segFile?.status == DownloadStatus.FAILED
        val paused = !active && !modelsReady && !failed && !waitingWifi &&
            (gemmaFiles.any { it.status == DownloadStatus.PAUSED } ||
                speech.status == SpeechModelStatus.PAUSED || doneBytes > 0L)

        val speedBps = (if (gemmaActive) setup.speedBps else 0L) +
            (if (speechDownloading) speech.speedBps else 0L)
        val etaSec = if (speedBps > 2048L && remainingBytes > 0L) {
            (remainingBytes / speedBps).coerceAtMost(86_400L).toInt()
        } else -1

        val neededCount = if (gemmaSupported) 3 else 2
        val doneNeeded = (if (gemmaSupported && gemmaReady) 1 else 0) +
            (if (segReady) 1 else 0) + (if (speechReady) 1 else 0)

        return ModelSetupSummary(
            gemmaSupported = gemmaSupported,
            gemmaReady = gemmaReady,
            segReady = segReady,
            speechReady = speechReady,
            modelsReady = modelsReady,
            doneBytes = doneBytes,
            totalBytes = totalBytes,
            remainingBytes = remainingBytes,
            percent = percent,
            active = active,
            gemmaActive = gemmaActive,
            speechDownloading = speechDownloading,
            waitingWifi = waitingWifi,
            failed = failed,
            paused = paused,
            speedBps = speedBps,
            etaSec = etaSec,
            doneNeeded = doneNeeded,
            neededCount = neededCount
        )
    }
}
