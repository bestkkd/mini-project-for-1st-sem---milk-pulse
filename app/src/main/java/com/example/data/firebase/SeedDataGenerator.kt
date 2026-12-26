package com.example.data.firebase

import com.example.data.model.Farmer
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.QualityStandards
import com.example.data.model.SensorSource
import com.example.domain.QualityCalculator

object SeedDataGenerator {

    fun sampleFarmers(): List<Farmer> = listOf(
        Farmer(
            farmerCode = "FRM-101",
            name = "Rajesh Patel",
            phone = "+91 98250 11201",
            village = "Anandpur",
            cattleCount = 16,
            centerName = "Green Valley Center",
            active = true
        ),
        Farmer(
            farmerCode = "FRM-102",
            name = "Sunita Devi",
            phone = "+91 98250 11202",
            village = "Kheda Meadow",
            cattleCount = 12,
            centerName = "Green Valley Center",
            active = true
        ),
        Farmer(
            farmerCode = "FRM-103",
            name = "Mahesh Yadav",
            phone = "+91 98250 11203",
            village = "Nadiad East",
            cattleCount = 22,
            centerName = "Sunrise Chilling Hub",
            active = true
        ),
        Farmer(
            farmerCode = "FRM-104",
            name = "Kavita Sharma",
            phone = "+91 98250 11204",
            village = "Borsad Farm",
            cattleCount = 9,
            centerName = "Green Valley Center",
            active = true
        ),
        Farmer(
            farmerCode = "FRM-105",
            name = "Harpreet Singh",
            phone = "+91 98250 11205",
            village = "Ludhiana Dairy Belt",
            cattleCount = 28,
            centerName = "Sunrise Chilling Hub",
            active = true
        ),
        Farmer(
            farmerCode = "FRM-106",
            name = "Meena Kumari",
            phone = "+91 98250 11206",
            village = "Anandpur",
            cattleCount = 10,
            centerName = "Green Valley Center",
            active = true
        )
    )

    private data class SeedBatchSpec(
        val farmerIndex: Int,
        val daysAgo: Int,
        val shift: MilkShift,
        val qty: Double,
        val fat: Double,
        val snf: Double,
        val protein: Double,
        val temp: Double,
        val density: Double,
        val acidity: Double,
        val ph: Double,
        val vehicle: String,
        val remarks: String
    )

    fun sampleCollections(
        persistedFarmers: List<Pair<String, Farmer>>,
        standards: QualityStandards
    ): List<MilkCollection> {
        if (persistedFarmers.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val specs = listOf(
            // Today
            SeedBatchSpec(0, 0, MilkShift.MORNING, 46.5, 4.7, 8.8, 3.5, 4.8, 1.031, 0.14, 6.65, "TNK-01", "Chilled morning batch, Grade A"),
            SeedBatchSpec(1, 0, MilkShift.MORNING, 34.0, 4.4, 8.6, 3.4, 5.4, 1.030, 0.14, 6.68, "TNK-01", "Clean stainless cans"),
            SeedBatchSpec(2, 0, MilkShift.MORNING, 62.0, 4.9, 8.9, 3.6, 4.5, 1.032, 0.13, 6.64, "TNK-02", "High fat buffalo-cow blend"),
            SeedBatchSpec(3, 0, MilkShift.MORNING, 18.5, 3.4, 7.9, 3.1, 13.4, 1.026, 0.19, 6.42, "TNK-01", "Delayed transport — temp exceeded chilling limit"),
            SeedBatchSpec(4, 0, MilkShift.EVENING, 74.0, 4.6, 8.7, 3.5, 5.2, 1.031, 0.14, 6.66, "TNK-02", "Evening shift bulk cooler"),
            // Yesterday
            SeedBatchSpec(0, 1, MilkShift.MORNING, 44.0, 4.6, 8.7, 3.4, 5.1, 1.031, 0.14, 6.66, "TNK-01", "Consistent yield"),
            SeedBatchSpec(1, 1, MilkShift.EVENING, 31.5, 4.1, 8.3, 3.3, 6.8, 1.029, 0.15, 6.63, "TNK-01", "Evening delivery"),
            SeedBatchSpec(2, 1, MilkShift.MORNING, 59.5, 4.8, 8.8, 3.5, 4.9, 1.031, 0.14, 6.65, "TNK-02", "Top purity score"),
            SeedBatchSpec(5, 1, MilkShift.EVENING, 26.0, 3.8, 8.1, 3.2, 8.2, 1.028, 0.15, 6.61, "TNK-01", "Slightly warm on arrival"),
            // 2 days ago
            SeedBatchSpec(4, 2, MilkShift.MORNING, 71.0, 4.5, 8.6, 3.4, 5.0, 1.030, 0.14, 6.65, "TNK-02", "Morning shift verified"),
            SeedBatchSpec(0, 2, MilkShift.EVENING, 41.0, 4.4, 8.5, 3.4, 5.5, 1.030, 0.14, 6.67, "TNK-01", "Good SNF balance"),
            SeedBatchSpec(3, 2, MilkShift.MORNING, 29.0, 3.9, 8.2, 3.2, 6.2, 1.029, 0.15, 6.62, "TNK-01", "Normal Grade B"),
            // 3 days ago
            SeedBatchSpec(2, 3, MilkShift.MORNING, 64.0, 5.0, 9.0, 3.7, 4.6, 1.032, 0.13, 6.66, "TNK-02", "Premium morning batch"),
            SeedBatchSpec(5, 3, MilkShift.MORNING, 28.5, 4.3, 8.5, 3.3, 5.9, 1.030, 0.14, 6.64, "TNK-01", "Grade A standard"),
            // 4 days ago
            SeedBatchSpec(1, 4, MilkShift.MORNING, 35.0, 4.5, 8.6, 3.4, 5.3, 1.031, 0.14, 6.65, "TNK-01", "Verified at center"),
            SeedBatchSpec(4, 4, MilkShift.EVENING, 69.0, 4.4, 8.6, 3.4, 5.8, 1.030, 0.14, 6.66, "TNK-02", "Evening collection"),
            // 5 days ago
            SeedBatchSpec(0, 5, MilkShift.MORNING, 45.0, 4.6, 8.7, 3.5, 5.0, 1.031, 0.14, 6.66, "TNK-01", "Routine morning shift"),
            // 6 days ago
            SeedBatchSpec(2, 6, MilkShift.EVENING, 58.0, 4.7, 8.8, 3.5, 4.9, 1.031, 0.14, 6.65, "TNK-02", "Weekly opener batch")
        )

        return specs.mapIndexed { idx, spec ->
            val (farmerId, farmer) = persistedFarmers[spec.farmerIndex % persistedFarmers.size]
            val eval = QualityCalculator.evaluate(
                quantityLiters = spec.qty,
                fatPercent = spec.fat,
                snfPercent = spec.snf,
                temperatureC = spec.temp,
                phLevel = spec.ph,
                acidityPercent = spec.acidity,
                standards = standards
            )
            val shiftOffset = if (spec.shift == MilkShift.MORNING) 2 * 3_600_000L else 0L
            val recordedAt = now - (spec.daysAgo * dayMs) - shiftOffset - (idx * 180_000L)
            MilkCollection(
                farmerId = farmerId,
                farmerCode = farmer.farmerCode,
                farmerName = farmer.name,
                farmerEmail = farmer.email,
                recordedAtMillis = recordedAt,
                shift = spec.shift.name,
                quantityLiters = spec.qty,
                fatPercent = spec.fat,
                snfPercent = spec.snf,
                proteinPercent = spec.protein,
                temperatureC = spec.temp,
                density = spec.density,
                acidityPercent = spec.acidity,
                phLevel = spec.ph,
                qualityGrade = eval.grade.name,
                qualityScore = eval.score.toLong(),
                ratePerLiter = eval.ratePerLiter,
                payableAmount = eval.payableAmount,
                centerName = farmer.centerName,
                vehicleId = spec.vehicle,
                remarks = spec.remarks,
                samplePhotoUri = null,
                sensorSource = SensorSource.MANUAL.name,
                alertFlags = eval.alertFlags
            )
        }
    }
}
