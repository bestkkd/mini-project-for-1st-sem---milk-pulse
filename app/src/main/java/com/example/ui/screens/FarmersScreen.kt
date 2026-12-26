package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.MilkRepository
import com.example.data.model.Farmer
import com.example.data.model.WorkspaceRole
import com.example.domain.MilkPulseStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmerQrPassCard
import com.example.ui.components.QualityGradeBadge
import com.example.ui.viewmodel.MilkPulseUiData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmersScreen(
    data: MilkPulseUiData,
    strings: MilkPulseStrings,
    onSaveFarmer: (Farmer) -> Unit,
    onDeleteFarmer: (Farmer) -> Unit
) {
    if (data.effectiveRole == WorkspaceRole.FARMER) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Filled.Groups,
                title = "Staff Directory Only",
                description = "Supplier management is available only to Collection Center Operators and Admins."
            )
        }
        return
    }

    var search by remember { mutableStateOf("") }
    var editingFarmer by remember { mutableStateOf<Farmer?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var inspectingFarmer by remember { mutableStateOf<Farmer?>(null) }

    val curr = data.standards.currencySymbol
    val canManage = data.effectiveRole != WorkspaceRole.FARMER
    val canDelete = data.effectiveRole == WorkspaceRole.ADMIN

    val filteredFarmers = remember(search, data.farmers) {
        if (search.isBlank()) data.farmers
        else data.farmers.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.farmerCode.contains(search, ignoreCase = true) ||
                it.email.contains(search, ignoreCase = true) ||
                it.village.contains(search, ignoreCase = true) ||
                it.centerName.contains(search, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("farmers_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.navFarmers} (${data.farmers.size})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Link a farmer's Google email so they can log in to their Farmer-only view",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canManage) {
                    Button(
                        onClick = {
                            val nextNum = 101 + data.farmers.size
                            editingFarmer = Farmer(
                                farmerCode = "FRM-$nextNum",
                                centerName = data.centerName,
                                active = true
                            )
                            showAddEditDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_farmer_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.addFarmer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addFarmer)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search farmer name, code, email, village...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search farmers") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farmers_search_input")
            )
        }

        if (filteredFarmers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Groups,
                    title = "No farmers found",
                    description = "Add your dairy suppliers to track collection volume, milk quality, and payouts."
                )
            }
        } else {
            items(filteredFarmers, key = { it.id.ifBlank { it.farmerCode } }) { farmer ->
                val deliveries = data.allCollections.filter { it.farmerId == farmer.id }
                val totalL = deliveries.sumOf { it.quantityLiters }
                val avgFat = if (deliveries.isNotEmpty()) deliveries.map { it.fatPercent }.average() else 0.0
                val totalPay = deliveries.sumOf { it.payableAmount }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectingFarmer = farmer }
                        .testTag("farmer_card_${farmer.farmerCode}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = farmer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = if (farmer.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = farmer.farmerCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (farmer.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "${farmer.village.ifBlank { "Local" }} • ${farmer.centerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (farmer.email.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Login: ${farmer.email}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (canManage) {
                                Row {
                                    IconButton(onClick = {
                                        editingFarmer = farmer
                                        showAddEditDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit farmer", modifier = Modifier.size(20.dp))
                                    }
                                    if (canDelete) {
                                        IconButton(onClick = { onDeleteFarmer(farmer) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete farmer", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.1f", totalL)} L (${deliveries.size} batches)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Avg Fat ${String.format(Locale.US, "%.1f", avgFat)}% • ${farmer.cattleCount} cattle",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$curr${String.format(Locale.US, "%,.0f", totalPay)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Farmer Detail & QR Pass Bottom Sheet
    val inspected = inspectingFarmer
    if (inspected != null) {
        val farmerDeliveries = data.allCollections.filter { it.farmerId == inspected.id }
        val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }
        ModalBottomSheet(onDismissRequest = { inspectingFarmer = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FarmerQrPassCard(
                    farmerCode = inspected.farmerCode,
                    farmerName = inspected.name,
                    centerName = inspected.centerName
                )
                if (inspected.email.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Linked Farmer Login: ${inspected.email}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (inspected.phone.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("${inspected.phone} • ${inspected.village} • ${inspected.cattleCount} cattle", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    text = "Recent Deliveries (${farmerDeliveries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (farmerDeliveries.isEmpty()) {
                    Text(
                        text = "No milk collections recorded for this farmer yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    farmerDeliveries.take(6).forEach { rec ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", rec.quantityLiters)} L • ${rec.shiftEnum.labelEn}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${dateFmt.format(Date(rec.recordedAtMillis))} • Fat ${rec.fatPercent}% / SNF ${rec.snfPercent}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    QualityGradeBadge(grade = rec.gradeEnum)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "$curr${String.format(Locale.US, "%.2f", rec.payableAmount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Add / Edit Farmer Dialog (with Farmer Google Email linking)
    if (showAddEditDialog && editingFarmer != null) {
        val initial = editingFarmer!!
        var code by remember(initial) { mutableStateOf(initial.farmerCode) }
        var name by remember(initial) { mutableStateOf(initial.name) }
        var email by remember(initial) { mutableStateOf(initial.email) }
        var phone by remember(initial) { mutableStateOf(initial.phone) }
        var village by remember(initial) { mutableStateOf(initial.village) }
        var cattle by remember(initial) { mutableStateOf(initial.cattleCount.toString()) }
        var center by remember(initial) { mutableStateOf(initial.centerName) }
        var active by remember(initial) { mutableStateOf(initial.active) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddEditDialog = false },
            title = { Text(if (initial.id.isBlank()) "Register New Farmer" else "Edit Farmer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Farmer ID Code (e.g. FRM-107)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Farmer Google Email (for Farmer Login)") },
                        placeholder = { Text("farmer@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = village,
                            onValueChange = { village = it },
                            label = { Text("Village") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cattle,
                            onValueChange = { if (it.all(Char::isDigit)) cattle = it },
                            label = { Text("Cattle") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(96.dp)
                        )
                    }
                    OutlinedTextField(
                        value = center,
                        onValueChange = { center = it },
                        label = { Text("Collection Center") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Supplier", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanEmail = MilkRepository.normalizeEmail(email)
                        when {
                            code.trim().length < 2 -> err = "Farmer code must be at least 2 characters"
                            name.trim().length < 2 -> err = "Name must be at least 2 characters"
                            cleanEmail.isNotEmpty() && !MilkRepository.isValidEmail(cleanEmail) ->
                                err = "Enter a valid email address or leave blank"
                            else -> {
                                onSaveFarmer(
                                    initial.copy(
                                        farmerCode = code.trim(),
                                        name = name.trim(),
                                        email = cleanEmail,
                                        phone = phone.trim(),
                                        village = village.trim(),
                                        cattleCount = cattle.toLongOrNull() ?: 0L,
                                        centerName = center.trim().ifBlank { data.centerName },
                                        active = active
                                    )
                                )
                                showAddEditDialog = false
                            }
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}
