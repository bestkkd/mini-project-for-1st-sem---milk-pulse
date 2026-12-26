package com.example.domain

import com.example.data.model.DateRangeFilter
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.QualityGrade
import com.example.data.model.QualityStandards
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class QualityEvaluation(
    val grade: QualityGrade,
    val score: Int,
    val ratePerLiter: Double,
    val payableAmount: Double,
    val alertFlags: List<String>
)

data class DailyTrendPoint(
    val dayLabel: String,
    val dayKey: String,
    val totalLiters: Double,
    val avgFat: Double,
    val avgSnf: Double,
    val batchCount: Int
)

data class FarmerRanking(
    val farmerId: String,
    val farmerCode: String,
    val farmerName: String,
    val totalLiters: Double,
    val avgFat: Double,
    val avgSnf: Double,
    val avgScore: Double,
    val totalPayable: Double,
    val deliveries: Int
)

data class CenterComparison(
    val centerName: String,
    val totalLiters: Double,
    val avgFat: Double,
    val avgScore: Double,
    val batches: Int
)

data class DashboardSummary(
    val totalLiters: Double,
    val totalPayable: Double,
    val avgFat: Double,
    val avgSnf: Double,
    val avgProtein: Double,
    val avgTempC: Double,
    val avgQualityScore: Int,
    val overallGrade: QualityGrade,
    val totalBatches: Int,
    val rejectedBatches: Int,
    val rejectionRatePercent: Double,
    val morningLiters: Double,
    val eveningLiters: Double,
    val gradeCounts: Map<QualityGrade, Int>,
    val dailyTrends: List<DailyTrendPoint>,
    val topFarmers: List<FarmerRanking>,
    val centerComparisons: List<CenterComparison>,
    val activeAlerts: List<MilkCollection>
)

object QualityCalculator {

    fun evaluate(
        quantityLiters: Double,
        fatPercent: Double,
        snfPercent: Double,
        temperatureC: Double,
        phLevel: Double,
        acidityPercent: Double,
        standards: QualityStandards,
        farmerHistoricalAvgLiters: Double? = null
    ): QualityEvaluation {
        val alerts = mutableListOf<String>()

        if (temperatureC > standards.maxTempRejectC) {
            alerts.add("HIGH_TEMP_REJECT")
        } else if (temperatureC > standards.maxTempOptimalC) {
            alerts.add("WARM_TEMP")
        }

        if (fatPercent < standards.minFatGradeB) {
            alerts.add("LOW_FAT")
        }
        if (snfPercent < standards.minSnfGradeB) {
            alerts.add("LOW_SNF")
        }
        if (phLevel > 0.0 && (phLevel < standards.minPh || phLevel > standards.maxPh)) {
            alerts.add("PH_OUT_OF_RANGE")
        }
        if (acidityPercent > 0.18) {
            alerts.add("HIGH_ACIDITY")
        }
        if (farmerHistoricalAvgLiters != null && farmerHistoricalAvgLiters >= 5.0) {
            if (quantityLiters < farmerHistoricalAvgLiters * 0.65) {
                alerts.add("QTY_DROP")
            }
        }

        // Compute score (0..100)
        var score = 100.0
        if (fatPercent < standards.minFatGradeA) {
            score -= (standards.minFatGradeA - fatPercent) * 18.0
        }
        if (snfPercent < standards.minSnfGradeA) {
            score -= (standards.minSnfGradeA - snfPercent) * 16.0
        }
        if (temperatureC > standards.maxTempOptimalC) {
            score -= (temperatureC - standards.maxTempOptimalC) * 6.5
        }
        if (phLevel > 0.0 && (phLevel < standards.minPh || phLevel > standards.maxPh)) {
            score -= 15.0
        }
        if (acidityPercent > 0.16) {
            score -= (acidityPercent - 0.16) * 200.0
        }
        val clampedScore = score.roundToInt().coerceIn(0, 100)

        // Determine grade
        val isRejected = temperatureC > standards.maxTempRejectC ||
            fatPercent < 2.5 ||
            snfPercent < 7.0 ||
            (phLevel > 0.0 && (phLevel < 6.1 || phLevel > 7.2)) ||
            acidityPercent > 0.22

        val grade = when {
            isRejected -> QualityGrade.REJECT
            fatPercent >= standards.minFatGradeA &&
                snfPercent >= standards.minSnfGradeA &&
                temperatureC <= standards.maxTempOptimalC &&
                clampedScore >= 85 -> QualityGrade.A
            fatPercent >= standards.minFatGradeB &&
                snfPercent >= standards.minSnfGradeB &&
                temperatureC <= standards.maxTempRejectC &&
                clampedScore >= 65 -> QualityGrade.B
            else -> QualityGrade.C
        }

        // Rate calculation based on Fat & SNF above baseline
        val fatDelta = max(0.0, fatPercent - 3.0)
        val snfDelta = max(0.0, snfPercent - 7.5)
        val rawRate = when (grade) {
            QualityGrade.REJECT -> 0.0
            QualityGrade.C -> max(18.0, (standards.baseRatePerLiter * 0.82) + fatDelta * standards.fatBonusPerPercent * 0.6)
            QualityGrade.B -> standards.baseRatePerLiter + fatDelta * standards.fatBonusPerPercent * 0.85 + snfDelta * standards.snfBonusPerPercent * 0.8
            QualityGrade.A -> standards.baseRatePerLiter + fatDelta * standards.fatBonusPerPercent + snfDelta * standards.snfBonusPerPercent
        }
        val rate = (rawRate * 100.0).roundToInt() / 100.0
        val payable = (rate * max(0.0, quantityLiters) * 100.0).roundToInt() / 100.0

        return QualityEvaluation(
            grade = grade,
            score = clampedScore,
            ratePerLiter = min(rate, 500.0),
            payableAmount = min(payable, 10_000_000.0),
            alertFlags = alerts.take(10)
        )
    }

    fun filterByDateRange(
        collections: List<MilkCollection>,
        range: DateRangeFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MilkCollection> {
        val days = range.days ?: return collections
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            if (days == 1) {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            } else {
                add(Calendar.DAY_OF_YEAR, -(days - 1))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        val cutoff = cal.timeInMillis
        return collections.filter { it.recordedAtMillis >= cutoff }
    }

    fun buildDashboardSummary(
        allCollections: List<MilkCollection>,
        range: DateRangeFilter,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardSummary {
        val scoped = filterByDateRange(allCollections, range, nowMillis)
        val totalLiters = scoped.sumOf { it.quantityLiters }
        val totalPayable = scoped.sumOf { it.payableAmount }
        val count = scoped.size

        val avgFat = if (count > 0) scoped.map { it.fatPercent }.average() else 0.0
        val avgSnf = if (count > 0) scoped.map { it.snfPercent }.average() else 0.0
        val avgProtein = if (count > 0) scoped.map { it.proteinPercent }.average() else 0.0
        val avgTemp = if (count > 0) scoped.map { it.temperatureC }.average() else 0.0
        val avgScore = if (count > 0) scoped.map { it.qualityScore.toDouble() }.average().roundToInt() else 0

        val overallGrade = when {
            count == 0 -> QualityGrade.A
            avgScore >= 85 -> QualityGrade.A
            avgScore >= 68 -> QualityGrade.B
            avgScore >= 50 -> QualityGrade.C
            else -> QualityGrade.REJECT
        }

        val rejected = scoped.count { it.gradeEnum == QualityGrade.REJECT }
        val rejectionRate = if (count > 0) (rejected * 100.0 / count) else 0.0

        val morningLiters = scoped.filter { it.shiftEnum == MilkShift.MORNING }.sumOf { it.quantityLiters }
        val eveningLiters = scoped.filter { it.shiftEnum == MilkShift.EVENING }.sumOf { it.quantityLiters }

        val gradeCounts = QualityGrade.entries.associateWith { g ->
            scoped.count { it.gradeEnum == g }
        }

        // Build 7-day trend always from recent collections for rich charts
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale.US)
        val groupedByDay = allCollections.groupBy { keyFmt.format(Date(it.recordedAtMillis)) }
        val dailyTrends = (6 downTo 0).map { daysAgo ->
            val c = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = keyFmt.format(c.time)
            val label = labelFmt.format(c.time)
            val dayItems = groupedByDay[key].orEmpty()
            DailyTrendPoint(
                dayLabel = label,
                dayKey = key,
                totalLiters = dayItems.sumOf { it.quantityLiters },
                avgFat = if (dayItems.isNotEmpty()) dayItems.map { it.fatPercent }.average() else 0.0,
                avgSnf = if (dayItems.isNotEmpty()) dayItems.map { it.snfPercent }.average() else 0.0,
                batchCount = dayItems.size
            )
        }

        val topFarmers = scoped
            .groupBy { it.farmerId.ifBlank { it.farmerName } }
            .values
            .map { list ->
                val first = list.first()
                FarmerRanking(
                    farmerId = first.farmerId,
                    farmerCode = first.farmerCode,
                    farmerName = first.farmerName,
                    totalLiters = list.sumOf { it.quantityLiters },
                    avgFat = list.map { it.fatPercent }.average(),
                    avgSnf = list.map { it.snfPercent }.average(),
                    avgScore = list.map { it.qualityScore.toDouble() }.average(),
                    totalPayable = list.sumOf { it.payableAmount },
                    deliveries = list.size
                )
            }
            .sortedByDescending { it.totalLiters }
            .take(5)

        val centerComparisons = scoped
            .groupBy { it.centerName.ifBlank { "Main Center" } }
            .map { (center, list) ->
                CenterComparison(
                    centerName = center,
                    totalLiters = list.sumOf { it.quantityLiters },
                    avgFat = list.map { it.fatPercent }.average(),
                    avgScore = list.map { it.qualityScore.toDouble() }.average(),
                    batches = list.size
                )
            }
            .sortedByDescending { it.totalLiters }

        val activeAlerts = scoped
            .filter { it.gradeEnum == QualityGrade.REJECT || it.alertFlags.isNotEmpty() }
            .sortedByDescending { it.recordedAtMillis }
            .take(8)

        return DashboardSummary(
            totalLiters = totalLiters,
            totalPayable = totalPayable,
            avgFat = avgFat,
            avgSnf = avgSnf,
            avgProtein = avgProtein,
            avgTempC = avgTemp,
            avgQualityScore = avgScore,
            overallGrade = overallGrade,
            totalBatches = count,
            rejectedBatches = rejected,
            rejectionRatePercent = rejectionRate,
            morningLiters = morningLiters,
            eveningLiters = eveningLiters,
            gradeCounts = gradeCounts,
            dailyTrends = dailyTrends,
            topFarmers = topFarmers,
            centerComparisons = centerComparisons,
            activeAlerts = activeAlerts
        )
    }

    fun humanReadableAlert(flag: String, isHindi: Boolean): String = when (flag) {
        "HIGH_TEMP_REJECT" -> if (isHindi) "अत्यधिक तापमान (अस्वीकृत)" else "Critical Temp (>Limit)"
        "WARM_TEMP" -> if (isHindi) "तापमान चेतावनी" else "Warm Milk Temp"
        "LOW_FAT" -> if (isHindi) "कम फैट %" else "Low Fat %"
        "LOW_SNF" -> if (isHindi) "कम SNF %" else "Low SNF %"
        "PH_OUT_OF_RANGE" -> if (isHindi) "pH मानक से बाहर" else "pH Out of Range"
        "HIGH_ACIDITY" -> if (isHindi) "उच्च अम्लता" else "High Acidity"
        "QTY_DROP" -> if (isHindi) "मात्रा में अचानक गिरावट" else "Unusual Yield Drop"
        else -> flag
    }
}
