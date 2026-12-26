package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MilkRepository
import com.example.data.model.AppLanguage
import com.example.data.model.AuditLogEntry
import com.example.data.model.DateRangeFilter
import com.example.data.model.Farmer
import com.example.data.model.MilkCollection
import com.example.data.model.MilkShift
import com.example.data.model.QualityGrade
import com.example.data.model.QualityStandards
import com.example.data.model.RoleAssignment
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WorkspaceRole
import com.example.domain.CsvAndPdfManager
import com.example.domain.DashboardSummary
import com.example.domain.DefaultIotSensorBridge
import com.example.domain.IotSensorAdapter
import com.example.domain.QualityCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordFilterState(
    val searchQuery: String = "",
    val dateRange: DateRangeFilter = DateRangeFilter.MONTH,
    val selectedGrade: QualityGrade? = null,
    val selectedShift: MilkShift? = null,
    val selectedFarmerId: String? = null,
    val selectedCenter: String? = null
)

data class MilkPulseUiData(
    val profile: UserProfile,
    val effectiveRole: WorkspaceRole,
    val userEmail: String,
    val centerName: String,
    val linkedFarmer: Farmer?,
    val isUnlinkedFarmerAccount: Boolean,
    val roleAssignments: List<RoleAssignment>,
    val farmers: List<Farmer>,
    val allCollections: List<MilkCollection>,
    val filteredRecords: List<MilkCollection>,
    val standards: QualityStandards,
    val auditLogs: List<AuditLogEntry>,
    val dashboardRange: DateRangeFilter,
    val dashboardSummary: DashboardSummary,
    val filters: RecordFilterState,
    val centers: List<String>,
    val unacknowledgedAlertsCount: Int,
    val isBusy: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MilkPulseViewModel(
    private val repository: MilkRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?,
    val iotSensorBridge: IotSensorAdapter = DefaultIotSensorBridge()
) : ViewModel() {

    private val normalizedEmail = MilkRepository.normalizeEmail(initialEmail)

    private val _dashboardRange = MutableStateFlow(DateRangeFilter.WEEK)
    val dashboardRange: StateFlow<DateRangeFilter> = _dashboardRange.asStateFlow()

    private val _filters = MutableStateFlow(RecordFilterState())
    val filters: StateFlow<RecordFilterState> = _filters.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureAccountInitialized(initialDisplayName, initialEmail)
                .onFailure { err ->
                    Log.w(TAG, "Account init warning: ${err.message}")
                }
        }
    }

    // 1. Authoritative role stream resolved from Firestore /role_assignments/{email} + bootstrapped admin
    private val myRoleAssignmentFlow = repository.observeMyRoleAssignment(normalizedEmail, currentUserId)

    private val effectiveRoleFlow = myRoleAssignmentFlow
        .map { assignment -> resolveEffectiveRole(assignment) }
        .distinctUntilChanged()

    // 2. Role-scoped data streams: each role ONLY subscribes to collections authorized by firestore.rules
    private val roleScopedDataFlow = effectiveRoleFlow.flatMapLatest { role ->
        val farmersFlow = when (role) {
            WorkspaceRole.ADMIN, WorkspaceRole.OPERATOR -> repository.observeAllFarmers(currentUserId)
            WorkspaceRole.FARMER -> repository.observeFarmerByEmail(normalizedEmail, currentUserId)
        }
        val collectionsFlow = when (role) {
            WorkspaceRole.ADMIN, WorkspaceRole.OPERATOR -> repository.observeAllCollections(currentUserId)
            WorkspaceRole.FARMER -> repository.observeCollectionsForFarmerEmail(normalizedEmail, currentUserId)
        }
        val auditLogsFlow = when (role) {
            WorkspaceRole.ADMIN, WorkspaceRole.OPERATOR -> repository.observeAuditLogs(currentUserId)
            WorkspaceRole.FARMER -> flowOf(emptyList())
        }
        val roleAssignmentsFlow = when (role) {
            WorkspaceRole.ADMIN -> repository.observeAllRoleAssignments(currentUserId)
            WorkspaceRole.OPERATOR, WorkspaceRole.FARMER -> flowOf(emptyList())
        }
        combine(
            farmersFlow,
            collectionsFlow,
            repository.observeQualityStandards(currentUserId),
            auditLogsFlow,
            roleAssignmentsFlow
        ) { farmers, collections, standards, logs, assignments ->
            RoleScopedData(
                role = role,
                farmers = farmers,
                collections = collections,
                standards = standards,
                auditLogs = logs,
                roleAssignments = assignments
            )
        }
    }

    private val identityFlow = combine(
        repository.observeUserProfile(currentUserId),
        myRoleAssignmentFlow
    ) { profile, assignment ->
        IdentitySnapshot(
            profile = profile ?: UserProfile(
                userId = currentUserId,
                displayName = initialDisplayName.ifBlank { "Dairy User" },
                email = normalizedEmail.takeIf { it.isNotBlank() }
            ),
            myAssignment = assignment
        )
    }

    val uiState: StateFlow<UiState<MilkPulseUiData>> = combine(
        identityFlow,
        roleScopedDataFlow,
        _dashboardRange,
        _filters,
        _isBusy
    ) { identity, scoped, dashRange, filters, busy ->
        val role = scoped.role
        val linkedFarmer = if (role == WorkspaceRole.FARMER) {
            scoped.farmers.firstOrNull { it.id == identity.myAssignment?.linkedFarmerId }
                ?: scoped.farmers.firstOrNull()
        } else null

        val isUnlinkedFarmer = role == WorkspaceRole.FARMER && linkedFarmer == null && scoped.collections.isEmpty()

        val centerName = when {
            linkedFarmer != null -> linkedFarmer.centerName
            !identity.myAssignment?.centerName.isNullOrBlank() -> identity.myAssignment.centerName
            else -> "Green Valley Center"
        }

        val summary = QualityCalculator.buildDashboardSummary(
            allCollections = scoped.collections,
            range = dashRange
        )

        val dateFiltered = QualityCalculator.filterByDateRange(scoped.collections, filters.dateRange)
        val filteredRecords = dateFiltered.filter { item ->
            val matchesQuery = filters.searchQuery.isBlank() ||
                item.farmerName.contains(filters.searchQuery, ignoreCase = true) ||
                item.farmerCode.contains(filters.searchQuery, ignoreCase = true) ||
                item.centerName.contains(filters.searchQuery, ignoreCase = true) ||
                item.vehicleId.contains(filters.searchQuery, ignoreCase = true) ||
                item.remarks.contains(filters.searchQuery, ignoreCase = true)
            val matchesGrade = filters.selectedGrade == null || item.gradeEnum == filters.selectedGrade
            val matchesShift = filters.selectedShift == null || item.shiftEnum == filters.selectedShift
            val matchesFarmer = filters.selectedFarmerId == null || item.farmerId == filters.selectedFarmerId
            val matchesCenter = filters.selectedCenter == null || item.centerName == filters.selectedCenter
            matchesQuery && matchesGrade && matchesShift && matchesFarmer && matchesCenter
        }

        val centers = (scoped.farmers.map { it.centerName } + scoped.collections.map { it.centerName } + centerName)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val unackedAlerts = scoped.auditLogs.count { !it.acknowledged && it.severity != "INFO" }

        MilkPulseUiData(
            profile = identity.profile,
            effectiveRole = role,
            userEmail = normalizedEmail,
            centerName = centerName,
            linkedFarmer = linkedFarmer,
            isUnlinkedFarmerAccount = isUnlinkedFarmer,
            roleAssignments = scoped.roleAssignments,
            farmers = scoped.farmers,
            allCollections = scoped.collections,
            filteredRecords = filteredRecords,
            standards = scoped.standards,
            auditLogs = scoped.auditLogs,
            dashboardRange = dashRange,
            dashboardSummary = summary,
            filters = filters,
            centers = centers,
            unacknowledgedAlertsCount = unackedAlerts,
            isBusy = busy
        )
    }
        .map<MilkPulseUiData, UiState<MilkPulseUiData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing MilkPulse workspace", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to sync dairy workspace"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private fun resolveEffectiveRole(assignment: RoleAssignment?): WorkspaceRole {
        if (normalizedEmail == MilkRepository.BOOTSTRAPPED_ADMIN_EMAIL) {
            return WorkspaceRole.ADMIN
        }
        return assignment?.roleEnum ?: WorkspaceRole.FARMER
    }

    fun setDashboardRange(range: DateRangeFilter) {
        _dashboardRange.value = range
    }

    fun updateFilters(transform: (RecordFilterState) -> RecordFilterState) {
        _filters.value = transform(_filters.value)
    }

    fun clearFilters() {
        _filters.value = RecordFilterState()
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.updatePersonalPreferences(language = language)
                .onSuccess { _messages.tryEmit("Language: ${language.label}") }
                .onFailure { err -> _messages.tryEmit("Language update failed: ${err.localizedMessage}") }
        }
    }

    fun updateTheme(theme: ThemePreference) {
        viewModelScope.launch {
            repository.updatePersonalPreferences(themeMode = theme)
                .onFailure { err -> _messages.tryEmit("Theme update failed: ${err.localizedMessage}") }
        }
    }

    fun assignAccountRole(
        targetEmail: String,
        displayName: String,
        role: WorkspaceRole,
        centerName: String,
        linkedFarmerId: String?,
        actorRole: WorkspaceRole
    ) {
        if (actorRole != WorkspaceRole.ADMIN) {
            _messages.tryEmit("Only Admins can assign account roles.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.assignAccountRole(
                targetEmail = targetEmail,
                displayName = displayName,
                role = role,
                centerName = centerName,
                linkedFarmerId = linkedFarmerId,
                actorRole = actorRole
            ).onSuccess {
                _messages.tryEmit("Assigned $targetEmail as ${role.labelEn}")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Role assignment failed")
            }
            _isBusy.value = false
        }
    }

    fun removeAccountRole(targetEmail: String, actorRole: WorkspaceRole) {
        if (actorRole != WorkspaceRole.ADMIN) {
            _messages.tryEmit("Only Admins can remove account roles.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeAccountRole(targetEmail, actorRole)
                .onSuccess { _messages.tryEmit("Removed role for $targetEmail") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Could not remove role") }
            _isBusy.value = false
        }
    }

    fun saveFarmer(farmer: Farmer, actorRole: WorkspaceRole) {
        if (actorRole == WorkspaceRole.FARMER) {
            _messages.tryEmit("Farmers cannot modify supplier records.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveFarmer(farmer, actorRole)
                .onSuccess { _messages.tryEmit("Saved farmer ${farmer.name}") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to save farmer") }
            _isBusy.value = false
        }
    }

    fun deleteFarmer(farmer: Farmer, actorRole: WorkspaceRole) {
        if (actorRole != WorkspaceRole.ADMIN) {
            _messages.tryEmit("Only Admins can delete farmer profiles.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteFarmer(farmer, actorRole)
                .onSuccess { _messages.tryEmit("Removed ${farmer.name}") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Delete failed") }
            _isBusy.value = false
        }
    }

    fun addMilkCollection(collection: MilkCollection, actorRole: WorkspaceRole, onDone: () -> Unit = {}) {
        if (actorRole == WorkspaceRole.FARMER) {
            _messages.tryEmit("Farmers have read-only access and cannot log collections.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addMilkCollection(collection, actorRole)
                .onSuccess {
                    _messages.tryEmit("Recorded %.1fL (Grade %s)".format(collection.quantityLiters, collection.qualityGrade))
                    onDone()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Failed to record milk delivery")
                }
            _isBusy.value = false
        }
    }

    fun deleteMilkCollection(collection: MilkCollection, actorRole: WorkspaceRole) {
        if (actorRole == WorkspaceRole.FARMER) {
            _messages.tryEmit("Farmers cannot delete collection records.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteMilkCollection(collection, actorRole)
                .onSuccess { _messages.tryEmit("Collection record deleted") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Delete failed") }
            _isBusy.value = false
        }
    }

    fun saveQualityStandards(standards: QualityStandards, actorRole: WorkspaceRole) {
        if (actorRole != WorkspaceRole.ADMIN) {
            _messages.tryEmit("Only Admins can edit quality standards.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveQualityStandards(standards, actorRole)
                .onSuccess { _messages.tryEmit("Quality & rate standards saved") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Save failed") }
            _isBusy.value = false
        }
    }

    fun acknowledgeLog(logId: String, actorRole: WorkspaceRole) {
        if (actorRole == WorkspaceRole.FARMER) return
        viewModelScope.launch {
            repository.acknowledgeAuditLog(logId)
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "Failed to acknowledge alert") }
        }
    }

    fun loadSampleDairyData(standards: QualityStandards, actorRole: WorkspaceRole) {
        if (actorRole != WorkspaceRole.ADMIN) {
            _messages.tryEmit("Only Admins can load sample dairy data.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadSampleDairyData(standards)
                .onSuccess { count ->
                    _messages.tryEmit("Loaded sample dairy dataset ($count records)")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Could not load sample data")
                }
            _isBusy.value = false
        }
    }

    fun importCsvFile(
        context: Context,
        uri: Uri,
        farmers: List<Farmer>,
        standards: QualityStandards,
        defaultCenter: String,
        actorRole: WorkspaceRole
    ) {
        if (actorRole == WorkspaceRole.FARMER) {
            _messages.tryEmit("Farmers cannot import collection batches.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val parsed = CsvAndPdfManager.parseCsvFromUri(context, uri, farmers, standards, defaultCenter)
            parsed.onSuccess { items ->
                repository.bulkAddMilkCollections(items, actorRole)
                    .onSuccess { count -> _messages.tryEmit("Imported $count records from CSV") }
                    .onFailure { err -> _messages.tryEmit("Upload failed: ${err.localizedMessage}") }
            }.onFailure { err ->
                _messages.tryEmit("CSV error: ${err.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    fun exportCsvReport(
        context: Context,
        uri: Uri,
        collections: List<MilkCollection>,
        standards: QualityStandards,
        actorRole: WorkspaceRole
    ) {
        viewModelScope.launch {
            val csv = CsvAndPdfManager.generateCsvContent(collections, standards.currencySymbol)
            CsvAndPdfManager.writeCsvToUri(context, uri, csv)
                .onSuccess {
                    repository.logReportExport("CSV", collections.size, actorRole)
                    _messages.tryEmit("CSV exported (${collections.size} rows)")
                }
                .onFailure { err ->
                    _messages.tryEmit("CSV export failed: ${err.localizedMessage}")
                }
        }
    }

    fun exportPdfReport(
        context: Context,
        uri: Uri,
        collections: List<MilkCollection>,
        summary: DashboardSummary,
        standards: QualityStandards,
        centerName: String,
        actorRole: WorkspaceRole
    ) {
        viewModelScope.launch {
            CsvAndPdfManager.writePdfReportToUri(context, uri, collections, summary, standards, centerName)
                .onSuccess {
                    repository.logReportExport("PDF", collections.size, actorRole)
                    _messages.tryEmit("PDF report saved (${collections.size} records)")
                }
                .onFailure { err ->
                    _messages.tryEmit("PDF export failed: ${err.localizedMessage}")
                }
        }
    }

    private data class IdentitySnapshot(
        val profile: UserProfile,
        val myAssignment: RoleAssignment?
    )

    private data class RoleScopedData(
        val role: WorkspaceRole,
        val farmers: List<Farmer>,
        val collections: List<MilkCollection>,
        val standards: QualityStandards,
        val auditLogs: List<AuditLogEntry>,
        val roleAssignments: List<RoleAssignment>
    )

    private companion object {
        const val TAG = "MilkPulseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
