package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.MilkRepository
import com.example.data.model.AppLanguage
import com.example.data.model.AuditSeverity
import com.example.data.model.QualityStandards
import com.example.data.model.ThemePreference
import com.example.data.model.WorkspaceRole
import com.example.domain.MilkPulseStrings
import com.example.ui.theme.GradeBAmber
import com.example.ui.theme.RejectRed
import com.example.ui.viewmodel.MilkPulseUiData
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    data: MilkPulseUiData,
    strings: MilkPulseStrings,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeSelected: (ThemePreference) -> Unit,
    onSaveStandards: (QualityStandards) -> Unit,
    onAssignAccountRole: (email: String, name: String, role: WorkspaceRole, center: String, linkedFarmerId: String?) -> Unit,
    onRemoveAccountRole: (email: String) -> Unit,
    onAcknowledgeLog: (String) -> Unit,
    onLoadSampleData: () -> Unit,
    onSignOut: () -> Unit
) {
    val role = data.effectiveRole
    val isAdmin = role == WorkspaceRole.ADMIN
    val isStaff = role == WorkspaceRole.ADMIN || role == WorkspaceRole.OPERATOR
    val isHindi = data.profile.languageEnum == AppLanguage.HI
    val logTimeFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }

    var showAssignRoleDialog by remember { mutableStateOf(false) }

    // Editable quality standards state (Admin only)
    var minFatA by remember(data.standards) { mutableStateOf(data.standards.minFatGradeA.toString()) }
    var minFatB by remember(data.standards) { mutableStateOf(data.standards.minFatGradeB.toString()) }
    var minSnfA by remember(data.standards) { mutableStateOf(data.standards.minSnfGradeA.toString()) }
    var minSnfB by remember(data.standards) { mutableStateOf(data.standards.minSnfGradeB.toString()) }
    var maxTempOpt by remember(data.standards) { mutableStateOf(data.standards.maxTempOptimalC.toString()) }
    var maxTempRej by remember(data.standards) { mutableStateOf(data.standards.maxTempRejectC.toString()) }
    var baseRate by remember(data.standards) { mutableStateOf(data.standards.baseRatePerLiter.toString()) }
    var fatBonus by remember(data.standards) { mutableStateOf(data.standards.fatBonusPerPercent.toString()) }
    var snfBonus by remember(data.standards) { mutableStateOf(data.standards.snfBonusPerPercent.toString()) }
    var currency by remember(data.standards) { mutableStateOf(data.standards.currencySymbol) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Locked Account Identity & Role Badge Card (No free role switching!)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_role_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = data.profile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Assigned Role",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isHindi) role.labelHi else role.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (data.userEmail.isNotBlank()) {
                        Text(
                            text = data.userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = when (role) {
                            WorkspaceRole.ADMIN -> "${data.centerName} • Full admin access: manage roles, quality standards, farmers & collections."
                            WorkspaceRole.OPERATOR -> "${data.centerName} • Operator access: log milk collections, manage farmer profiles & view alerts."
                            WorkspaceRole.FARMER -> "${data.centerName} • Farmer access: view your personal deliveries, quality grades & earnings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // ADMIN ONLY: Account & Role Management
        if (isAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_role_management_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Account Roles",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Account Roles (${data.roleAssignments.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { showAssignRoleDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("assign_role_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = "Assign role", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Assign Role")
                            }
                        }
                        Text(
                            text = "Assign each Google account as Admin, Center Operator, or Farmer. Users automatically see only the screens authorized for their assigned role.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        data.roleAssignments.forEach { assignment ->
                            val linkedFarmer = data.farmers.firstOrNull { it.id == assignment.linkedFarmerId }
                            val isPrimaryAdmin = assignment.email == MilkRepository.BOOTSTRAPPED_ADMIN_EMAIL
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = assignment.displayName.ifBlank { assignment.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = assignment.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val detail = buildString {
                                            append(assignment.roleEnum.labelEn)
                                            if (linkedFarmer != null) {
                                                append(" • ${linkedFarmer.name} (${linkedFarmer.farmerCode})")
                                            } else {
                                                append(" • ${assignment.centerName}")
                                            }
                                        }
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (!isPrimaryAdmin) {
                                        IconButton(onClick = { onRemoveAccountRole(assignment.email) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Remove role",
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
            }
        }

        // Appearance & Language Preferences (All Roles)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${strings.languageLabel} & ${strings.appearanceLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = data.profile.languageEnum == lang,
                                onClick = { onLanguageSelected(lang) },
                                label = { Text(lang.label) },
                                modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { theme ->
                            FilterChip(
                                selected = data.profile.themeEnum == theme,
                                onClick = { onThemeSelected(theme) },
                                label = { Text(if (isHindi) theme.labelHi else theme.labelEn) },
                                modifier = Modifier.testTag("theme_chip_${theme.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Quality & Pricing Standards (Editable ONLY by Admin; Read-Only Reference for Operator & Farmer)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.qualityStandards,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!isAdmin) {
                        Text(
                            text = "Managed by Dairy Admin (read-only reference for your account).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StdField("Min Fat A %", minFatA, { minFatA = it }, isAdmin, Modifier.weight(1f))
                        StdField("Min Fat B %", minFatB, { minFatB = it }, isAdmin, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StdField("Min SNF A %", minSnfA, { minSnfA = it }, isAdmin, Modifier.weight(1f))
                        StdField("Min SNF B %", minSnfB, { minSnfB = it }, isAdmin, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StdField("Optimal Temp °C", maxTempOpt, { maxTempOpt = it }, isAdmin, Modifier.weight(1f))
                        StdField("Reject Temp °C", maxTempRej, { maxTempRej = it }, isAdmin, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StdField("Base Rate/L", baseRate, { baseRate = it }, isAdmin, Modifier.weight(1f))
                        StdField("Fat Bonus", fatBonus, { fatBonus = it }, isAdmin, Modifier.weight(1f))
                        StdField("SNF Bonus", snfBonus, { snfBonus = it }, isAdmin, Modifier.weight(1f))
                    }
                    if (isAdmin) {
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { if (it.length <= 4) currency = it },
                            label = { Text("Currency Symbol (₹, $, €)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveStandards(
                                    data.standards.copy(
                                        minFatGradeA = minFatA.toDoubleOrNull() ?: data.standards.minFatGradeA,
                                        minFatGradeB = minFatB.toDoubleOrNull() ?: data.standards.minFatGradeB,
                                        minSnfGradeA = minSnfA.toDoubleOrNull() ?: data.standards.minSnfGradeA,
                                        minSnfGradeB = minSnfB.toDoubleOrNull() ?: data.standards.minSnfGradeB,
                                        maxTempOptimalC = maxTempOpt.toDoubleOrNull() ?: data.standards.maxTempOptimalC,
                                        maxTempRejectC = maxTempRej.toDoubleOrNull() ?: data.standards.maxTempRejectC,
                                        baseRatePerLiter = baseRate.toDoubleOrNull() ?: data.standards.baseRatePerLiter,
                                        fatBonusPerPercent = fatBonus.toDoubleOrNull() ?: data.standards.fatBonusPerPercent,
                                        snfBonusPerPercent = snfBonus.toDoubleOrNull() ?: data.standards.snfBonusPerPercent,
                                        currencySymbol = currency.trim().ifBlank { "₹" }
                                    )
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_standards_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Quality Standards")
                        }
                    }
                }
            }
        }

        // STAFF ONLY (Admin & Operator): Notifications & Audit Log Trail
        if (isStaff) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${strings.auditLogs} (${data.auditLogs.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (data.auditLogs.isEmpty()) {
                            Text(
                                text = "No audit events recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            data.auditLogs.take(12).forEach { log ->
                                val accent = when (log.severityEnum) {
                                    AuditSeverity.ALERT -> RejectRed
                                    AuditSeverity.WARNING -> GradeBAmber
                                    AuditSeverity.INFO -> MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = accent.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${log.action} • ${log.actorRole}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = log.summary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            val tsText = log.createdAt?.toDate()?.let { logTimeFmt.format(it) } ?: "Just now"
                                            Text(
                                                text = tsText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!log.acknowledged && log.severityEnum != AuditSeverity.INFO) {
                                            TextButton(onClick = { onAcknowledgeLog(log.id) }) {
                                                Icon(Icons.Filled.Check, contentDescription = "Acknowledge", modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Ack")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Seed Data (Admin Only) & Sign Out Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onLoadSampleData,
                        enabled = !data.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("load_seed_data_button")
                    ) {
                        Icon(Icons.Filled.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.loadSeedData)
                    }
                }

                Button(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.signOut)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Admin Assign Account Role Dialog
    if (isAdmin && showAssignRoleDialog) {
        var targetEmail by remember { mutableStateOf("") }
        var targetName by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(WorkspaceRole.FARMER) }
        var centerName by remember { mutableStateOf(data.centerName) }
        var selectedFarmer by remember { mutableStateOf(data.farmers.firstOrNull()) }
        var farmerDropdownExpanded by remember { mutableStateOf(false) }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAssignRoleDialog = false },
            title = { Text("Assign Account Role") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = targetEmail,
                        onValueChange = { targetEmail = it },
                        label = { Text("Google Account Email") },
                        placeholder = { Text("user@gmail.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetName,
                        onValueChange = { targetName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Role", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WorkspaceRole.entries) { r ->
                            FilterChip(
                                selected = selectedRole == r,
                                onClick = { selectedRole = r },
                                label = { Text(r.labelEn) }
                            )
                        }
                    }

                    if (selectedRole == WorkspaceRole.FARMER && data.farmers.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = farmerDropdownExpanded,
                            onExpandedChange = { farmerDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedFarmer?.let { "${it.name} (${it.farmerCode})" } ?: "Select Farmer Profile",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Link to Farmer Profile") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = farmerDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = farmerDropdownExpanded,
                                onDismissRequest = { farmerDropdownExpanded = false }
                            ) {
                                data.farmers.forEach { farmer ->
                                    DropdownMenuItem(
                                        text = { Text("${farmer.name} (${farmer.farmerCode})") },
                                        onClick = {
                                            selectedFarmer = farmer
                                            if (targetName.isBlank()) targetName = farmer.name
                                            centerName = farmer.centerName
                                            farmerDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = centerName,
                            onValueChange = { centerName = it },
                            label = { Text("Collection Center") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = MilkRepository.normalizeEmail(targetEmail)
                        if (!MilkRepository.isValidEmail(clean)) {
                            err = "Enter a valid Google email address."
                        } else {
                            onAssignAccountRole(
                                clean,
                                targetName.trim().ifBlank { clean.substringBefore("@") },
                                selectedRole,
                                centerName.trim().ifBlank { data.centerName },
                                if (selectedRole == WorkspaceRole.FARMER) selectedFarmer?.id else null
                            )
                            showAssignRoleDialog = false
                        }
                    }
                ) {
                    Text("Save Role")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAssignRoleDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StdField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) onValueChange(it) },
        label = { Text(label, maxLines = 1) },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
