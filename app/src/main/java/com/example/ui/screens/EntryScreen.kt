package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.Farmer
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.SensorSource
import com.example.data.model.WorkspaceRole
import com.example.domain.IotConnectionState
import com.example.domain.IotSensorAdapter
import com.example.domain.MilkPulseStrings
import com.example.domain.QualityCalculator
import com.example.ui.components.AlertPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QualityGradeBadge
import com.example.ui.components.gradeColors
import com.example.ui.viewmodel.MilkPulseUiData
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(
    data: MilkPulseUiData,
    strings: MilkPulseStrings,
    iotBridge: IotSensorAdapter,
    isDark: Boolean = isSystemInDarkTheme(),
    onSaveCollection: (MilkCollection, () -> Unit) -> Unit,
    onImportCsvUri: (Uri) -> Unit
) {
    if (data.effectiveRole == WorkspaceRole.FARMER) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Filled.CheckCircle,
                title = "Operator & Admin Only",
                description = "Milk collection entry is restricted to authorized Collection Center Operators and Admins."
            )
        }
        return
    }

    val isHindi = data.profile.languageEnum == AppLanguage.HI
    val curr = data.standards.currencySymbol

    var selectedFarmer by remember(data.farmers) { mutableStateOf(data.farmers.firstOrNull()) }
    var farmerMenuExpanded by remember { mutableStateOf(false) }
    var showQrLookupDialog by remember { mutableStateOf(false) }
    var showCsvHelpDialog by remember { mutableStateOf(false) }

    var shift by remember { mutableStateOf(MilkShift.MORNING) }
    var quantityText by remember { mutableStateOf("35.0") }
    var fatText by remember { mutableStateOf("4.5") }
    var snfText by remember { mutableStateOf("8.6") }
    var proteinText by remember { mutableStateOf("3.4") }
    var tempText by remember { mutableStateOf("5.2") }
    var densityText by remember { mutableStateOf("1.031") }
    var acidityText by remember { mutableStateOf("0.14") }
    var phText by remember { mutableStateOf("6.65") }
    var centerText by remember(selectedFarmer, data.centerName) {
        mutableStateOf(selectedFarmer?.centerName ?: data.centerName)
    }
    var vehicleText by remember { mutableStateOf("TNK-01") }
    var remarksText by remember { mutableStateOf("") }
    var samplePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) samplePhotoUri = uri
    }

    // Zero-permission SAF CSV Document Picker
    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCsvUri(uri)
    }

    // Compute live historical average for yield drop alert detection
    val farmerAvgLiters = remember(selectedFarmer, data.allCollections) {
        val fid = selectedFarmer?.id
        if (fid.isNullOrBlank()) null
        else {
            val past = data.allCollections.filter { it.farmerId == fid }
            if (past.size >= 2) past.map { it.quantityLiters }.average() else null
        }
    }

    val qty = quantityText.toDoubleOrNull() ?: 0.0
    val fat = fatText.toDoubleOrNull() ?: 0.0
    val snf = snfText.toDoubleOrNull() ?: 0.0
    val protein = proteinText.toDoubleOrNull() ?: 3.3
    val temp = tempText.toDoubleOrNull() ?: 5.0
    val density = densityText.toDoubleOrNull() ?: 1.030
    val acidity = acidityText.toDoubleOrNull() ?: 0.14
    val ph = phText.toDoubleOrNull() ?: 6.65

    val liveEval = remember(qty, fat, snf, temp, ph, acidity, data.standards, farmerAvgLiters) {
        QualityCalculator.evaluate(
            quantityLiters = qty,
            fatPercent = fat,
            snfPercent = snf,
            temperatureC = temp,
            phLevel = ph,
            acidityPercent = acidity,
            standards = data.standards,
            farmerHistoricalAvgLiters = farmerAvgLiters
        )
    }
    val (gradeFg, gradeBg) = gradeColors(liveEval.grade, isDark)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("entry_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen Header + Bulk CSV Import button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.logMilkDelivery,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Instant lab grading & dynamic Fat/SNF payout",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showCsvHelpDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("bulk_csv_import_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = strings.bulkCsvImport, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.bulkCsvImport)
                }
            }
        }

        // Live Quality & Payout Preview Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = gradeBg),
                border = BorderStroke(1.5.dp, gradeFg.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QualityGradeBadge(
                            grade = liveEval.grade,
                            score = liveEval.score,
                            isDark = isDark
                        )
                        Text(
                            text = "$curr${String.format(Locale.US, "%.2f", liveEval.ratePerLiter)} / L",
                            style = MaterialTheme.typography.labelLarge,
                            color = gradeFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "Estimated Payable",
                            style = MaterialTheme.typography.bodySmall,
                            color = gradeFg.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "$curr${String.format(Locale.US, "%,.2f", liveEval.payableAmount)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = gradeFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (liveEval.alertFlags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            liveEval.alertFlags.take(3).forEach { flag ->
                                AlertPill(
                                    text = QualityCalculator.humanReadableAlert(flag, isHindi),
                                    isCritical = flag.contains("REJECT")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Farmer Picker + QR Code Quick Lookup
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = farmerMenuExpanded,
                            onExpandedChange = { farmerMenuExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedFarmer?.let { "${it.name} (${it.farmerCode})" }
                                    ?: "No farmers registered yet",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(strings.selectFarmer) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = farmerMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("farmer_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = farmerMenuExpanded,
                                onDismissRequest = { farmerMenuExpanded = false }
                            ) {
                                data.farmers.forEach { farmer ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(farmer.name, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${farmer.farmerCode} • ${farmer.centerName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedFarmer = farmer
                                            centerText = farmer.centerName
                                            farmerMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { showQrLookupDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("qr_farmer_lookup_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = "Lookup Farmer ID / QR Code",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Shift Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.shiftLabel,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        MilkShift.entries.forEach { s ->
                            FilterChip(
                                selected = shift == s,
                                onClick = { shift = s },
                                label = { Text(if (isHindi) s.labelHi else s.labelEn) },
                                modifier = Modifier.testTag("shift_chip_${s.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Quantity & Core Quality Lab Inputs
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quantity & Milk Analyzer Metrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = strings.quantityLiters,
                            testTag = "input_quantity",
                            modifier = Modifier.weight(1f)
                        )
                        NumericField(
                            value = tempText,
                            onValueChange = { tempText = it },
                            label = strings.tempCelsius,
                            testTag = "input_temp",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericField(
                            value = fatText,
                            onValueChange = { fatText = it },
                            label = strings.fatPercent,
                            testTag = "input_fat",
                            modifier = Modifier.weight(1f)
                        )
                        NumericField(
                            value = snfText,
                            onValueChange = { snfText = it },
                            label = strings.snfPercent,
                            testTag = "input_snf",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericField(
                            value = proteinText,
                            onValueChange = { proteinText = it },
                            label = strings.proteinPercent,
                            testTag = "input_protein",
                            modifier = Modifier.weight(1f)
                        )
                        NumericField(
                            value = densityText,
                            onValueChange = { densityText = it },
                            label = strings.densityLabel,
                            testTag = "input_density",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumericField(
                            value = acidityText,
                            onValueChange = { acidityText = it },
                            label = strings.acidityLabel,
                            testTag = "input_acidity",
                            modifier = Modifier.weight(1f)
                        )
                        NumericField(
                            value = phText,
                            onValueChange = { phText = it },
                            label = strings.phLabel,
                            testTag = "input_ph",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Logistics, Sample Photo & IoT Sensor Integration Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Collection Logistics & Sample Evidence",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = centerText,
                            onValueChange = { centerText = it },
                            label = { Text(strings.centerLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_center")
                        )
                        OutlinedTextField(
                            value = vehicleText,
                            onValueChange = { vehicleText = it },
                            label = { Text(strings.vehicleLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_vehicle")
                        )
                    }
                    OutlinedTextField(
                        value = remarksText,
                        onValueChange = { remarksText = it },
                        label = { Text(strings.remarksLabel) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_remarks")
                    )

                    // Sample Photo Picker Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attach_sample_photo_button")
                        ) {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = strings.attachSamplePhoto, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.attachSamplePhoto)
                        }
                        if (samplePhotoUri != null) {
                            Box(modifier = Modifier.size(56.dp)) {
                                AsyncImage(
                                    model = samplePhotoUri,
                                    contentDescription = "Selected milk sample photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                IconButton(
                                    onClick = { samplePhotoUri = null },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove photo",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // IoT Sensor Integration-Ready Status Strip
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.BluetoothSearching,
                                contentDescription = "IoT Sensor Bridge",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${iotBridge.adapterName} • Ready",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                val statusText = when (val st = iotBridge.getConnectionState()) {
                                    is IotConnectionState.Disconnected ->
                                        "No physical sensor paired (${iotBridge.supportedProtocols.joinToString(", ")})"
                                    is IotConnectionState.Paired ->
                                        "Connected: ${st.deviceName} (${st.protocol})"
                                    is IotConnectionState.Error -> st.reason
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!formError.isNullOrBlank()) {
            item {
                Text(
                    text = formError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Submit Button
        item {
            Button(
                onClick = {
                    val farmer = selectedFarmer
                    when {
                        farmer == null -> formError = "Please register or select a farmer first."
                        qty <= 0.0 || qty > 50000.0 -> formError = "Enter a valid milk quantity (0.1 – 50,000 L)."
                        fat < 0.0 || fat > 20.0 -> formError = "Fat % must be between 0 and 20."
                        snf < 0.0 || snf > 20.0 -> formError = "SNF % must be between 0 and 20."
                        temp < -5.0 || temp > 60.0 -> formError = "Temperature must be between -5°C and 60°C."
                        else -> {
                            formError = null
                            val record = MilkCollection(
                                farmerId = farmer.id,
                                farmerCode = farmer.farmerCode,
                                farmerName = farmer.name,
                                farmerEmail = farmer.email,
                                recordedAtMillis = System.currentTimeMillis(),
                                shift = shift.name,
                                quantityLiters = qty,
                                fatPercent = fat,
                                snfPercent = snf,
                                proteinPercent = protein.coerceIn(0.0, 15.0),
                                temperatureC = temp,
                                density = density.coerceIn(0.95, 1.15),
                                acidityPercent = acidity.coerceIn(0.0, 2.0),
                                phLevel = ph.coerceIn(0.0, 14.0),
                                qualityGrade = liveEval.grade.name,
                                qualityScore = liveEval.score.toLong(),
                                ratePerLiter = liveEval.ratePerLiter,
                                payableAmount = liveEval.payableAmount,
                                centerName = centerText.ifBlank { data.centerName },
                                vehicleId = vehicleText.trim(),
                                remarks = remarksText.trim(),
                                samplePhotoUri = samplePhotoUri?.toString(),
                                sensorSource = SensorSource.MANUAL.name,
                                alertFlags = liveEval.alertFlags
                            )
                            onSaveCollection(record) {
                                quantityText = ""
                                remarksText = ""
                                samplePhotoUri = null
                            }
                        }
                    }
                },
                enabled = !data.isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_collection_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.saveCollection, style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    // Farmer ID / QR Quick Lookup Dialog
    if (showQrLookupDialog) {
        var codeInput by remember { mutableStateOf("") }
        val matches = remember(codeInput, data.farmers) {
            if (codeInput.isBlank()) data.farmers
            else data.farmers.filter {
                it.farmerCode.contains(codeInput, ignoreCase = true) ||
                    it.name.contains(codeInput, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showQrLookupDialog = false },
            title = { Text("Quick Farmer ID / QR Lookup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("Enter Farmer Code (e.g., FRM-101)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    matches.take(5).forEach { f ->
                        Surface(
                            onClick = {
                                selectedFarmer = f
                                centerText = f.centerName
                                showQrLookupDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(f.name, fontWeight = FontWeight.SemiBold)
                                Text(f.farmerCode, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrLookupDialog = false }) { Text("Close") }
            }
        )
    }

    // CSV Bulk Import Format Dialog
    if (showCsvHelpDialog) {
        AlertDialog(
            onDismissRequest = { showCsvHelpDialog = false },
            title = { Text("Bulk Upload via CSV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select a .csv file (exported from Excel or Google Sheets) with a header row followed by milk collection rows:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "FarmerCode,FarmerName,Shift,QuantityL,FatPct,SnfPct,ProteinPct,TempC,Density,AcidityPct,pH,Center,VehicleID,Remarks",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "Tip: Only the first 6 columns are strictly required; quality grades and payouts are computed automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCsvHelpDialog = false
                        csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    }
                ) {
                    Text("Choose CSV File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCsvHelpDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NumericField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.isEmpty() || input.matches(Regex("^-?\\d*\\.?\\d*$"))) {
                onValueChange(input)
            }
        },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag(testTag)
    )
}
