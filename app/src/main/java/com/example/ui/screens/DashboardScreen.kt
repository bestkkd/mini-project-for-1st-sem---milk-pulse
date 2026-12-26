package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.DateRangeFilter
import com.example.data.model.QualityGrade
import com.example.data.model.WorkspaceRole
import com.example.domain.MilkPulseStrings
import com.example.domain.QualityCalculator
import com.example.ui.components.AlertPill
import com.example.ui.components.CenterComparisonCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmerQrPassCard
import com.example.ui.components.InteractiveProductionBarChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.QualityGradeBadge
import com.example.ui.components.QualityTrendLineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncStatusChip
import com.example.ui.components.gradeColors
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RejectRed
import com.example.ui.theme.SlateTertiary
import com.example.ui.viewmodel.MilkPulseUiData
import java.util.Locale

@Composable
fun DashboardScreen(
    data: MilkPulseUiData,
    strings: MilkPulseStrings,
    isDark: Boolean = isSystemInDarkTheme(),
    onRangeSelected: (DateRangeFilter) -> Unit,
    onQuickCollectClick: () -> Unit,
    onViewAllRecordsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit
) {
    val summary = data.dashboardSummary
    val role = data.effectiveRole
    val isHindi = data.profile.languageEnum == AppLanguage.HI
    val curr = data.standards.currencySymbol
    val linkedFarmer = data.linkedFarmer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with Account Role & Cloud Sync Status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (role == WorkspaceRole.FARMER) {
                            linkedFarmer?.name ?: data.profile.displayName
                        } else {
                            data.centerName
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isHindi) role.labelHi else role.labelEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                SyncStatusChip(label = strings.cloudSynced)
            }
        }

        // Unlinked Farmer Account Notice
        if (data.isUnlinkedFarmerAccount) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlinked_farmer_notice")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = "Account linking info",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Farmer Account Pending Link",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "You are signed in as ${data.userEmail.ifBlank { "a Farmer" }}. Ask your Dairy Admin or Collection Center Operator to link this email to your Farmer profile (or assign Operator/Admin access) so your deliveries and payouts appear here automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Date Period Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateRangeFilter.entries) { range ->
                    FilterChip(
                        selected = data.dashboardRange == range,
                        onClick = { onRangeSelected(range) },
                        label = { Text(if (isHindi) range.labelHi else range.labelEn) },
                        modifier = Modifier.testTag("range_chip_${range.name.lowercase()}")
                    )
                }
            }
        }

        // Hero Volume & Payout Gradient Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                EmeraldPrimary,
                                Color(0xFF176B45),
                                Color(0xFF1E5A7A)
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (role == WorkspaceRole.FARMER) "My Milk Supplied" else strings.totalCollected,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", summary.totalLiters)} L",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = strings.qualityScore,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "${summary.avgQualityScore}/100 (${summary.overallGrade.name})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (role == WorkspaceRole.FARMER) "My Earnings" else strings.totalPayable,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "$curr${String.format(Locale.US, "%,.2f", summary.totalPayable)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFFFDFB0),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "${summary.totalBatches} batches • ${String.format(Locale.US, "%.1f", summary.rejectionRatePercent)}% reject",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Farmer Role Personal QR Pass
        if (role == WorkspaceRole.FARMER && linkedFarmer != null) {
            item {
                FarmerQrPassCard(
                    farmerCode = linkedFarmer.farmerCode,
                    farmerName = linkedFarmer.name,
                    centerName = linkedFarmer.centerName
                )
            }
        }

        // 4 Quality KPI Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = strings.avgFat,
                        value = "${String.format(Locale.US, "%.2f", summary.avgFat)}%",
                        subtitle = "Target ≥ ${data.standards.minFatGradeA}%",
                        icon = Icons.Filled.Opacity,
                        accentColor = AmberSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = strings.avgSnf,
                        value = "${String.format(Locale.US, "%.2f", summary.avgSnf)}%",
                        subtitle = "Target ≥ ${data.standards.minSnfGradeA}%",
                        icon = Icons.Filled.Science,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = strings.avgTemp,
                        value = "${String.format(Locale.US, "%.1f", summary.avgTempC)}°C",
                        subtitle = "Optimal ≤ ${data.standards.maxTempOptimalC}°C",
                        icon = Icons.Filled.DeviceThermostat,
                        accentColor = if (summary.avgTempC > data.standards.maxTempOptimalC) RejectRed else SlateTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = strings.avgProtein,
                        value = "${String.format(Locale.US, "%.2f", summary.avgProtein)}%",
                        subtitle = "${strings.rejectionRate}: ${String.format(Locale.US, "%.1f", summary.rejectionRatePercent)}%",
                        icon = Icons.Filled.Payments,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Grade Distribution Strip
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QualityGrade.entries.forEach { grade ->
                        val count = summary.gradeCounts[grade] ?: 0
                        val (fg, bg) = gradeColors(grade, isDark)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = fg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = grade.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Active Quality & Temperature Alerts
        if (summary.activeAlerts.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, RejectRed.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = strings.activeAlerts,
                                    tint = RejectRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${strings.activeAlerts} (${summary.activeAlerts.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RejectRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (role != WorkspaceRole.FARMER) {
                                TextButton(onClick = onOpenSettingsClick) {
                                    Text("Audit Log")
                                }
                            }
                        }

                        summary.activeAlerts.take(3).forEach { alertRec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${alertRec.farmerName} (${alertRec.farmerCode})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        QualityGradeBadge(grade = alertRec.gradeEnum, isDark = isDark)
                                    }
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", alertRec.quantityLiters)}L • Fat ${alertRec.fatPercent}% • SNF ${alertRec.snfPercent}% • ${alertRec.temperatureC}°C",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        alertRec.alertFlags.take(2).forEach { flag ->
                                            AlertPill(
                                                text = QualityCalculator.humanReadableAlert(flag, isHindi),
                                                isCritical = flag.contains("REJECT") || flag.contains("TEMP")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive 7-Day Production Bar Chart
        item {
            InteractiveProductionBarChart(
                title = strings.productionTrend,
                points = summary.dailyTrends
            )
        }

        // Dual-Line Fat & SNF Quality Trend Chart
        item {
            QualityTrendLineChart(
                title = strings.qualityTrend,
                points = summary.dailyTrends
            )
        }

        // Morning vs Evening Peak Collection Analytics
        item {
            val totalShift = (summary.morningLiters + summary.eveningLiters).coerceAtLeast(0.1)
            val morningPct = ((summary.morningLiters / totalShift) * 100).toInt()
            val eveningPct = 100 - morningPct
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = strings.shiftSplit,
                            tint = AmberSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.shiftSplit,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(morningPct.coerceAtLeast(1).toFloat())
                                .fillMaxSize()
                                .background(AmberSecondary)
                        )
                        Box(
                            modifier = Modifier
                                .weight(eveningPct.coerceAtLeast(1).toFloat())
                                .fillMaxSize()
                                .background(SlateTertiary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Morning: ${String.format(Locale.US, "%.1f", summary.morningLiters)} L ($morningPct%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberSecondary
                        )
                        Text(
                            text = "Evening: ${String.format(Locale.US, "%.1f", summary.eveningLiters)} L ($eveningPct%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateTertiary
                        )
                    }
                }
            }
        }

        // Center Comparisons (Admin & Operator ONLY)
        if (role != WorkspaceRole.FARMER && summary.centerComparisons.isNotEmpty()) {
            item {
                CenterComparisonCard(
                    title = strings.centerComparison,
                    centers = summary.centerComparisons
                )
            }
        }

        // Top Contributing Farmers (Admin & Operator ONLY)
        if (role != WorkspaceRole.FARMER) {
            item {
                SectionHeader(
                    title = strings.topFarmers,
                    trailing = "${summary.topFarmers.size} active"
                )
            }
            if (summary.topFarmers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.WaterDrop,
                        title = "No collections in this period",
                        description = "Record a milk delivery or switch date range to inspect farmer performance."
                    )
                }
            } else {
                items(summary.topFarmers, key = { it.farmerId.ifBlank { it.farmerName } }) { rank ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rank.farmerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${rank.farmerCode} • ${rank.deliveries} batches • Fat ${String.format(Locale.US, "%.1f", rank.avgFat)}% / SNF ${String.format(Locale.US, "%.1f", rank.avgSnf)}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", rank.totalLiters)} L",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$curr${String.format(Locale.US, "%,.0f", rank.totalPayable)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Links Footer
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (role != WorkspaceRole.FARMER) {
                    Surface(
                        onClick = onQuickCollectClick,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_quick_collect_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.navEntry,
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                Surface(
                    onClick = onViewAllRecordsClick,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("dashboard_view_records_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (role == WorkspaceRole.FARMER) "My Delivery History" else strings.navRecords,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
