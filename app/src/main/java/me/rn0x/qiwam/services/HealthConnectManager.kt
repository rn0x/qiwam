package me.rn0x.qiwam.services

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HealthAvailability(val label: String) {
    AVAILABLE("متاح"),
    UPDATE_REQUIRED("يتطلب تحديث خدمة Health Connect"),
    UNAVAILABLE("غير متاح على هذا الجهاز")
}

/**
 * تكامل Health Connect (البديل الرسمي لـ Google Fit) لقراءة خطوات اليوم.
 * يتعامل مع غياب الخدمة أو رفض الصلاحية دون تعطل، مع بقاء الإدخال اليدوي متاحاً دائماً.
 */
class HealthConnectManager(context: Context) {
    private val appContext = context.applicationContext

    val readStepsPermission: String = HealthPermission.getReadPermission(StepsRecord::class)

    fun availability(): HealthAvailability = runCatching {
        when (HealthConnectClient.getSdkStatus(appContext)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
            else -> HealthAvailability.UNAVAILABLE
        }
    }.getOrDefault(HealthAvailability.UNAVAILABLE)

    fun isAvailable(): Boolean = availability() == HealthAvailability.AVAILABLE

    fun client(): HealthConnectClient? = if (isAvailable()) runCatching { HealthConnectClient.getOrCreate(appContext) }.getOrNull() else null

    suspend fun grantedPermissions(): Set<String> {
        val c = client() ?: return emptySet()
        return runCatching { c.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
    }

    /** يقرأ مجموع خطوات اليوم من Health Connect؛ يعيد null إذا لم تتوفر الصلاحية/الخدمة */
    suspend fun readTodaySteps(): Int? {
        val c = client() ?: return null
        val granted = runCatching { c.permissionController.getGrantedPermissions() }.getOrNull() ?: return null
        if (readStepsPermission !in granted) return null
        return runCatching {
            val zone = ZoneId.systemDefault()
            val start = LocalDate.now().atStartOfDay(zone).toInstant()
            val end = Instant.now()
            var token: String? = null
            var total = 0L
            do {
                val response = c.readRecords(
                    ReadRecordsRequest(
                        recordType = StepsRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        pageToken = token,
                        pageSize = 500
                    )
                )
                total += response.records.sumOf { it.count }
                token = response.pageToken
            } while (token != null)
            total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }.getOrNull()
    }
}
