package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.model.Farmer
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.QualityStandards
import com.example.data.model.SensorSource
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CsvParsedRow(
    val farmerCode: String,
    val farmerName: String,
    val shift: MilkShift,
    val quantityLiters: Double,
    val fatPercent: Double,
    val snfPercent: Double,
    val proteinPercent: Double,
    val temperatureC: Double,
    val density: Double,
    val acidityPercent: Double,
    val phLevel: Double,
    val centerName: String,
    val vehicleId: String,
    val remarks: String
)

object CsvAndPdfManager {

    private val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun generateCsvContent(
        collections: List<MilkCollection>,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "DateTime,FarmerCode,FarmerName,Shift,QuantityL,FatPct,SnfPct,ProteinPct,TempC,Density,AcidityPct,pH,Grade,Score,RatePerL($currencySymbol),Payable($currencySymbol),Center,VehicleID,Alerts,Remarks"
        )
        collections.forEach { item ->
            val dt = dateTimeFmt.format(Date(item.recordedAtMillis))
            sb.appendLine(
                listOf(
                    dt,
                    escapeCsv(item.farmerCode),
                    escapeCsv(item.farmerName),
                    item.shift,
                    format2(item.quantityLiters),
                    format2(item.fatPercent),
                    format2(item.snfPercent),
                    format2(item.proteinPercent),
                    format1(item.temperatureC),
                    String.format(Locale.US, "%.3f", item.density),
                    format2(item.acidityPercent),
                    format2(item.phLevel),
                    item.qualityGrade,
                    item.qualityScore.toString(),
                    format2(item.ratePerLiter),
                    format2(item.payableAmount),
                    escapeCsv(item.centerName),
                    escapeCsv(item.vehicleId),
                    escapeCsv(item.alertFlags.joinToString(";")),
                    escapeCsv(item.remarks)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun writeCsvToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open output stream for CSV export")
    }

    fun parseCsvFromUri(
        context: Context,
        uri: Uri,
        farmers: List<Farmer>,
        standards: QualityStandards,
        defaultCenter: String
    ): Result<List<MilkCollection>> = runCatching {
        val lines = mutableListOf<String>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    if (line.isNotBlank()) lines.add(line)
                    line = reader.readLine()
                }
            }
        } ?: error("Unable to read CSV file")

        if (lines.size < 2) error("CSV file has no data rows (needs header + at least 1 row)")

        val farmersByCode = farmers.associateBy { it.farmerCode.uppercase(Locale.US) }
        val farmersByName = farmers.associateBy { it.name.lowercase(Locale.US) }
        val result = mutableListOf<MilkCollection>()
        val now = System.currentTimeMillis()

        // Expected columns:
        // FarmerCode,FarmerName,Shift,QuantityL,FatPct,SnfPct,ProteinPct,TempC,Density,AcidityPct,pH,Center,VehicleID,Remarks
        // Also supports minimal 6-col format: FarmerCode,FarmerName,Shift,QuantityL,FatPct,SnfPct
        lines.drop(1).take(100).forEachIndexed { idx, rawLine ->
            val cols = parseCsvLine(rawLine)
            if (cols.size < 6) return@forEachIndexed
            val codeRaw = cols.getOrElse(0) { "" }.trim().ifBlank { "CSV-${idx + 1}" }
            val nameRaw = cols.getOrElse(1) { "" }.trim()
            val matchedFarmer = farmersByCode[codeRaw.uppercase(Locale.US)]
                ?: farmersByName[nameRaw.lowercase(Locale.US)]

            val farmerId = matchedFarmer?.id?.ifBlank { "ext_${codeRaw.replace(Regex("[^a-zA-Z0-9_-]"), "_")}" }
                ?: "ext_${codeRaw.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
            val farmerCode = (matchedFarmer?.farmerCode ?: codeRaw).take(32)
            val farmerName = (matchedFarmer?.name ?: nameRaw.ifBlank { farmerCode }).take(80)
            val shift = MilkShift.fromRaw(cols.getOrElse(2) { "MORNING" }.trim().uppercase(Locale.US))
            val qty = cols.getOrElse(3) { "0" }.toDoubleOrNull()?.coerceIn(0.1, 50000.0) ?: return@forEachIndexed
            val fat = cols.getOrElse(4) { "4.0" }.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 4.0
            val snf = cols.getOrElse(5) { "8.5" }.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 8.5
            val protein = cols.getOrElse(6) { "3.3" }.toDoubleOrNull()?.coerceIn(0.0, 15.0) ?: 3.3
            val temp = cols.getOrElse(7) { "5.5" }.toDoubleOrNull()?.coerceIn(-5.0, 60.0) ?: 5.5
            val density = cols.getOrElse(8) { "1.030" }.toDoubleOrNull()?.coerceIn(0.95, 1.15) ?: 1.030
            val acidity = cols.getOrElse(9) { "0.14" }.toDoubleOrNull()?.coerceIn(0.0, 2.0) ?: 0.14
            val ph = cols.getOrElse(10) { "6.65" }.toDoubleOrNull()?.coerceIn(0.0, 14.0) ?: 6.65
            val center = cols.getOrElse(11) { defaultCenter }.trim().ifBlank { defaultCenter }.take(80)
            val vehicle = cols.getOrElse(12) { "CSV-BULK" }.trim().take(40)
            val remarks = cols.getOrElse(13) { "Imported from CSV" }.trim().take(400)

            val eval = QualityCalculator.evaluate(
                quantityLiters = qty,
                fatPercent = fat,
                snfPercent = snf,
                temperatureC = temp,
                phLevel = ph,
                acidityPercent = acidity,
                standards = standards
            )

            result.add(
                MilkCollection(
                    farmerId = farmerId,
                    farmerCode = farmerCode,
                    farmerName = farmerName,
                    farmerEmail = matchedFarmer?.email.orEmpty(),
                    recordedAtMillis = now - (idx * 60_000L),
                    shift = shift.name,
                    quantityLiters = qty,
                    fatPercent = fat,
                    snfPercent = snf,
                    proteinPercent = protein,
                    temperatureC = temp,
                    density = density,
                    acidityPercent = acidity,
                    phLevel = ph,
                    qualityGrade = eval.grade.name,
                    qualityScore = eval.score.toLong(),
                    ratePerLiter = eval.ratePerLiter,
                    payableAmount = eval.payableAmount,
                    centerName = center,
                    vehicleId = vehicle,
                    remarks = remarks,
                    samplePhotoUri = null,
                    sensorSource = SensorSource.CSV_IMPORT.name,
                    alertFlags = eval.alertFlags
                )
            )
        }
        if (result.isEmpty()) error("No valid milk collection rows found in CSV")
        result
    }

    fun writePdfReportToUri(
        context: Context,
        uri: Uri,
        collections: List<MilkCollection>,
        summary: DashboardSummary,
        standards: QualityStandards,
        centerName: String
    ): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0F5132") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#D1F4E0")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F5132")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#161D19")
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#4B5750")
            textSize = 9.5f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#D8DDD5")
            strokeWidth = 1f
        }
        val cardBgPaint = Paint().apply { color = Color.parseColor("#F5F3EC") }

        // Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 82f, headerBgPaint)
        canvas.drawText("MilkPulse — Dairy Collection & Quality Report", 28f, 38f, titlePaint)
        canvas.drawText(
            "Center: $centerName  |  Generated: ${dateTimeFmt.format(Date())}",
            28f,
            60f,
            subtitlePaint
        )

        // KPI Summary Box
        canvas.drawRoundRect(28f, 100f, (pageWidth - 28).toFloat(), 196f, 10f, 10f, cardBgPaint)
        canvas.drawText("Executive Summary", 42f, 122f, sectionPaint)
        val curr = standards.currencySymbol
        canvas.drawText("Total Volume: ${format1(summary.totalLiters)} L (${summary.totalBatches} batches)", 42f, 144f, bodyPaint)
        canvas.drawText("Total Payable: $curr${format2(summary.totalPayable)}", 310f, 144f, bodyPaint)
        canvas.drawText("Avg Fat: ${format2(summary.avgFat)}%   |   Avg SNF: ${format2(summary.avgSnf)}%", 42f, 164f, bodyPaint)
        canvas.drawText("Avg Temp: ${format1(summary.avgTempC)}°C   |   Quality Score: ${summary.avgQualityScore}/100", 310f, 164f, bodyPaint)
        canvas.drawText("Morning: ${format1(summary.morningLiters)} L   |   Evening: ${format1(summary.eveningLiters)} L", 42f, 184f, mutedPaint)
        canvas.drawText("Rejection Rate: ${format1(summary.rejectionRatePercent)}% (${summary.rejectedBatches} rejected)", 310f, 184f, mutedPaint)

        // Collection Table Header
        var y = 224f
        canvas.drawText("Milk Collection Entries (Latest ${minOf(collections.size, 26)})", 28f, y, sectionPaint)
        y += 18f
        canvas.drawLine(28f, y, (pageWidth - 28).toFloat(), y, dividerPaint)
        y += 14f

        val colHeaderPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        canvas.drawText("Date", 28f, y, colHeaderPaint)
        canvas.drawText("Farmer", 108f, y, colHeaderPaint)
        canvas.drawText("Shift", 232f, y, colHeaderPaint)
        canvas.drawText("Qty(L)", 280f, y, colHeaderPaint)
        canvas.drawText("Fat/SNF", 326f, y, colHeaderPaint)
        canvas.drawText("Temp", 386f, y, colHeaderPaint)
        canvas.drawText("Grade", 428f, y, colHeaderPaint)
        canvas.drawText("Payable", 482f, y, colHeaderPaint)
        y += 8f
        canvas.drawLine(28f, y, (pageWidth - 28).toFloat(), y, dividerPaint)
        y += 15f

        val shortDateFmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)
        collections.take(26).forEach { rec ->
            if (y > pageHeight - 50) return@forEach
            canvas.drawText(shortDateFmt.format(Date(rec.recordedAtMillis)), 28f, y, mutedPaint)
            canvas.drawText(rec.farmerName.take(20), 108f, y, bodyPaint)
            canvas.drawText(rec.shift.take(4), 232f, y, mutedPaint)
            canvas.drawText(format1(rec.quantityLiters), 280f, y, bodyPaint)
            canvas.drawText("${format1(rec.fatPercent)}/${format1(rec.snfPercent)}", 326f, y, bodyPaint)
            canvas.drawText("${format1(rec.temperatureC)}°C", 386f, y, bodyPaint)
            canvas.drawText(rec.qualityGrade, 428f, y, colHeaderPaint)
            canvas.drawText("$curr${format2(rec.payableAmount)}", 482f, y, bodyPaint)
            y += 19f
            canvas.drawLine(28f, y - 6f, (pageWidth - 28).toFloat(), y - 6f, dividerPaint)
        }

        // Footer
        canvas.drawText(
            "MilkPulse Quality Standards: Grade A >= ${standards.minFatGradeA}% Fat / ${standards.minSnfGradeA}% SNF | Reject > ${standards.maxTempRejectC}°C",
            28f,
            (pageHeight - 24).toFloat(),
            mutedPaint
        )

        pdfDocument.finishPage(page)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdfDocument.writeTo(out)
            out.flush()
        } ?: error("Unable to open output stream for PDF export")
        pdfDocument.close()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains("\n")) {
            "\"$clean\""
        } else clean
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString())
        return out
    }

    private fun format1(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun format2(v: Double) = String.format(Locale.US, "%.2f", v)
}
