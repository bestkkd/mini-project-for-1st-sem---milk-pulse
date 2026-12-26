package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.DateRangeFilter
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.QualityGrade
import com.example.data.model.WorkspaceRole
import com.example.domain.MilkPulseStrings
import com.example.domain.QualityCalculator
import com.example.ui.components.AlertPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QualityGradeBadge
import com.example.ui.viewmodel.MilkPulseUiData
import com.example.ui.viewmodel.RecordFilterState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordsScreen(
    data: MilkPulseUiData,
    strings: MilkPulseStrings,
    isDark: Boolean = isSystemInDarkTheme(),
    onUpdateFilters: ((RecordFilterState) -> RecordFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onDeleteRecord: (MilkCollection) -> Unit,
    onExportCsvUri: (Uri) -> Unit,
    onExportPdfUri: (Uri) -> Unit
) {
    val isHindi = data.profile.languageEnum == AppLanguage.HI
    val curr = data.standards.currencySymbol
    val canDelete = data.effectiveRole != WorkspaceRole.FARMER
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvUri(uri)
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportPdfUri(uri)
    }

    val totalFilteredLiters = data.filteredRecords.sumOf { it.quantityLiters }
    val totalFilteredPayable = data.filteredRecords.sumOf { it.payableAmount }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("records_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Export Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.navRecords} (${data.filteredRecords.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", totalFilteredLiters)} L • $curr${String.format(Locale.US, "%,.2f", totalFilteredPayable)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pdfExportLauncher.launch("MilkPulse_Report_${System.currentTimeMillis()}.pdf") },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.exportPdf, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                    OutlinedButton(
                        onClick = { csvExportLauncher.launch("MilkPulse_Export_${System.currentTimeMillis()}.csv") },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("export_csv_button")
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = strings.exportCsv, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                }
            }
        }

        // Search Field
        item {
            OutlinedTextField(
                value = data.filters.searchQuery,
                onValueChange = { q -> onUpdateFilters { it.copy(searchQuery = q) } },
                placeholder = { Text(strings.searchRecords) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (data.filters.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilters { it.copy(searchQuery = "") } }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("records_search_input")
            )
        }

        // Filter Chips: Date Range + Grade + Shift + Center
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DateRangeFilter.entries) { range ->
                        FilterChip(
                            selected = data.filters.dateRange == range,
                            onClick = { onUpdateFilters { it.copy(dateRange = range) } },
                            label = { Text(if (isHindi) range.labelHi else range.labelEn) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QualityGrade.entries) { grade ->
                        FilterChip(
                            selected = data.filters.selectedGrade == grade,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(selectedGrade = if (it.selectedGrade == grade) null else grade)
                                }
                            },
                            label = { Text(grade.labelEn) }
                        )
                    }
                    items(MilkShift.entries) { shift ->
                        FilterChip(
                            selected = data.filters.selectedShift == shift,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(selectedShift = if (it.selectedShift == shift) null else shift)
                                }
                            },
                            label = { Text(if (isHindi) shift.labelHi else shift.labelEn) }
                        )
                    }
                    items(data.centers) { center ->
                        FilterChip(
                            selected = data.filters.selectedCenter == center,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(selectedCenter = if (it.selectedCenter == center) null else center)
                                }
                            },
                            label = { Text(center) }
                        )
                    }
                }
                val hasActiveFilters = data.filters.selectedGrade != null ||
                    data.filters.selectedShift != null ||
                    data.filters.selectedCenter != null ||
                    data.filters.searchQuery.isNotBlank()
                if (hasActiveFilters) {
                    TextButton(onClick = onClearFilters) {
                        Text("Reset Filters")
                    }
                }
            }
        }

        if (data.filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Description,
                    title = "No matching milk records",
                    description = "Try broadening the date range or clearing grade and search filters."
                )
            }
        } else {
            items(data.filteredRecords, key = { it.id.ifBlank { "${it.farmerId}_${it.recordedAtMillis}" } }) { rec ->
                MilkRecordCard(
                    record = rec,
                    currencySymbol = curr,
                    dateFormatted = dateFmt.format(Date(rec.recordedAtMillis)),
                    isHindi = isHindi,
                    isDark = isDark,
                    canDelete = canDelete,
                    onDelete = { onDeleteRecord(rec) }
                )
            }
        }
    }
}

@Composable
private fun MilkRecordCard(
    record: MilkCollection,
    currencySymbol: String,
    dateFormatted: String,
    isHindi: Boolean,
    isDark: Boolean,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("milk_record_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.farmerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${record.farmerCode} • ${record.shiftEnum.labelEn} • $dateFormatted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                QualityGradeBadge(
                    grade = record.gradeEnum,
                    score = record.qualityScore.toInt(),
                    isDark = isDark
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCol("Qty", "${String.format(Locale.US, "%.1f", record.quantityLiters)} L")
                MetricCol("Fat", "${String.format(Locale.US, "%.1f", record.fatPercent)}%")
                MetricCol("SNF", "${String.format(Locale.US, "%.1f", record.snfPercent)}%")
                MetricCol("Temp", "${String.format(Locale.US, "%.1f", record.temperatureC)}°C")
                MetricCol("Payable", "$currencySymbol${String.format(Locale.US, "%.0f", record.payableAmount)}")
            }

            Text(
                text = "Protein ${String.format(Locale.US, "%.1f", record.proteinPercent)}% • Density ${String.format(Locale.US, "%.3f", record.density)} • pH ${String.format(Locale.US, "%.2f", record.phLevel)} • ${record.centerName} (${record.vehicleId.ifBlank { "Direct" }})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (record.alertFlags.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(record.alertFlags) { flag ->
                        AlertPill(
                            text = QualityCalculator.humanReadableAlert(flag, isHindi),
                            isCritical = flag.contains("REJECT") || flag.contains("TEMP")
                        )
                    }
                }
            }

            if (record.remarks.isNotBlank() || !record.samplePhotoUri.isNullOrBlank() || canDelete) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!record.samplePhotoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = record.samplePhotoUri,
                                contentDescription = "Milk sample photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        if (record.remarks.isNotBlank()) {
                            Text(
                                text = record.remarks,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete record",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
