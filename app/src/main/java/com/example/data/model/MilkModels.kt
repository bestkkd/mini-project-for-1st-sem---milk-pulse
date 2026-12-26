package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkspaceRole(val labelEn: String, val labelHi: String) {
    ADMIN("Admin / Quality Mgr", "एडमिन / गुणवत्ता प्रबंधक"),
    OPERATOR("Center Operator", "संग्रह केंद्र ऑपरेटर"),
    FARMER("Farmer", "किसान");

    companion object {
        fun fromRaw(raw: String?): WorkspaceRole =
            entries.firstOrNull { it.name == raw } ?: FARMER
    }
}

enum class MilkShift(val labelEn: String, val labelHi: String) {
    MORNING("Morning", "सुबह"),
    EVENING("Evening", "शाम");

    companion object {
        fun fromRaw(raw: String?): MilkShift =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

enum class QualityGrade(val labelEn: String, val labelHi: String) {
    A("Grade A", "ग्रेड A"),
    B("Grade B", "ग्रेड B"),
    C("Grade C", "ग्रेड C"),
    REJECT("Reject", "अस्वीकृत");

    companion object {
        fun fromRaw(raw: String?): QualityGrade =
            entries.firstOrNull { it.name == raw } ?: B
    }
}

enum class AppLanguage(val label: String) {
    EN("English"),
    HI("हिन्दी");

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class ThemePreference(val labelEn: String, val labelHi: String) {
    SYSTEM("System", "सिस्टम"),
    LIGHT("Light", "लाइट"),
    DARK("Dark", "डार्क");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class SensorSource(val labelEn: String) {
    MANUAL("Manual Entry"),
    IOT_FLOW_TEMP("IoT Probe"),
    CSV_IMPORT("CSV Import");

    companion object {
        fun fromRaw(raw: String?): SensorSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class AuditSeverity {
    INFO, WARNING, ALERT;

    companion object {
        fun fromRaw(raw: String?): AuditSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class DateRangeFilter(val labelEn: String, val labelHi: String, val days: Int?) {
    TODAY("Today", "आज", 1),
    WEEK("7 Days", "7 दिन", 7),
    MONTH("30 Days", "30 दिन", 30),
    ALL("All Time", "सभी", null)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Dairy User",
    val email: String? = null,
    val preferredLanguage: String = AppLanguage.EN.name,
    val darkThemeMode: String = ThemePreference.SYSTEM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val languageEnum: AppLanguage get() = AppLanguage.fromRaw(preferredLanguage)
    val themeEnum: ThemePreference get() = ThemePreference.fromRaw(darkThemeMode)
}

@Keep
@IgnoreExtraProperties
data class RoleAssignment(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = WorkspaceRole.FARMER.name,
    val centerName: String = "Green Valley Center",
    val linkedFarmerId: String? = null,
    val assignedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: WorkspaceRole get() = WorkspaceRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Farmer(
    @DocumentId val id: String = "",
    val farmerCode: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val village: String = "",
    val cattleCount: Long = 0L,
    val centerName: String = "Green Valley Center",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MilkCollection(
    @DocumentId val id: String = "",
    val farmerId: String = "",
    val farmerCode: String = "",
    val farmerName: String = "",
    val farmerEmail: String = "",
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val shift: String = MilkShift.MORNING.name,
    val quantityLiters: Double = 0.0,
    val fatPercent: Double = 0.0,
    val snfPercent: Double = 0.0,
    val proteinPercent: Double = 0.0,
    val temperatureC: Double = 4.5,
    val density: Double = 1.030,
    val acidityPercent: Double = 0.14,
    val phLevel: Double = 6.65,
    val qualityGrade: String = QualityGrade.A.name,
    val qualityScore: Long = 90L,
    val ratePerLiter: Double = 0.0,
    val payableAmount: Double = 0.0,
    val centerName: String = "Green Valley Center",
    val vehicleId: String = "",
    val remarks: String = "",
    val samplePhotoUri: String? = null,
    val sensorSource: String = SensorSource.MANUAL.name,
    val alertFlags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val gradeEnum: QualityGrade get() = QualityGrade.fromRaw(qualityGrade)
    val shiftEnum: MilkShift get() = MilkShift.fromRaw(shift)
    val sensorEnum: SensorSource get() = SensorSource.fromRaw(sensorSource)
}

@Keep
@IgnoreExtraProperties
data class QualityStandards(
    @DocumentId val id: String = "",
    val minFatGradeA: Double = 4.2,
    val minFatGradeB: Double = 3.5,
    val minSnfGradeA: Double = 8.5,
    val minSnfGradeB: Double = 8.0,
    val maxTempOptimalC: Double = 7.0,
    val maxTempRejectC: Double = 12.0,
    val minPh: Double = 6.5,
    val maxPh: Double = 6.8,
    val baseRatePerLiter: Double = 42.0,
    val fatBonusPerPercent: Double = 5.5,
    val snfBonusPerPercent: Double = 3.0,
    val currencySymbol: String = "₹",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val action: String = "",
    val actorRole: String = WorkspaceRole.ADMIN.name,
    val summary: String = "",
    val severity: String = AuditSeverity.INFO.name,
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val severityEnum: AuditSeverity get() = AuditSeverity.fromRaw(severity)
}
