package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.AuditLogEntry
import com.example.data.model.AuditSeverity
import com.example.data.model.Farmer
import com.example.data.model.MilkCollection
import com.example.data.model.QualityStandards
import com.example.data.model.RoleAssignment
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfile
import com.example.data.model.WorkspaceRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class MilkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "karthik24kkd@gmail.com"
        private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

        fun normalizeEmail(raw: String?): String = raw?.trim()?.lowercase(Locale.US).orEmpty()
        fun isValidEmail(email: String): Boolean = email.length in 5..120 && EMAIL_REGEX.matches(email)
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun requireVerifiedEmail(): String {
        val email = normalizeEmail(auth.currentUser?.email)
        require(isValidEmail(email)) { "A verified Google email is required." }
        return email
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun roleAssignmentsCol() = db.collection("role_assignments")
    private fun farmersCol() = db.collection("dairy_farmers")
    private fun collectionsCol() = db.collection("dairy_collections")
    private fun standardsDoc() = db.collection("dairy_settings").document("quality_standards")
    private fun auditLogsCol() = db.collection("dairy_audit_logs")

    // --- REALTIME STREAMS (STRICTLY ALIGNED TO RBAC RULES) ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeMyRoleAssignment(email: String, userId: String): Flow<RoleAssignment?> {
        val normalized = normalizeEmail(email)
        if (!isValidEmail(normalized)) return flowOf(null)
        val path = "role_assignments/$normalized"
        return roleAssignmentsCol().document(normalized).snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(RoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, path, userId)
                throw error
            }
    }

    /** Admin-only stream of all role assignments. */
    fun observeAllRoleAssignments(userId: String): Flow<List<RoleAssignment>> {
        val path = "role_assignments"
        return roleAssignmentsCol().snapshots()
            .map { snap ->
                snap.toObjects(RoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<RoleAssignment> { it.roleEnum.ordinal }.thenBy { it.email })
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    /** Staff-only (Admin / Operator) stream of all farmers. */
    fun observeAllFarmers(userId: String): Flow<List<Farmer>> {
        val path = "dairy_farmers"
        return farmersCol().snapshots()
            .map { snap ->
                snap.toObjects(Farmer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.farmerCode }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    /** Farmer-only stream strictly scoped by verified email (matches firestore.rules). */
    fun observeFarmerByEmail(email: String, userId: String): Flow<List<Farmer>> {
        val normalized = normalizeEmail(email)
        if (!isValidEmail(normalized)) return flowOf(emptyList())
        val path = "dairy_farmers"
        return farmersCol()
            .whereEqualTo("email", normalized)
            .snapshots()
            .map { snap ->
                snap.toObjects(Farmer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    /** Staff-only (Admin / Operator) stream of all milk collections. */
    fun observeAllCollections(userId: String): Flow<List<MilkCollection>> {
        val path = "dairy_collections"
        return collectionsCol()
            .orderBy("recordedAtMillis", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(MilkCollection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    /**
     * Farmer-only stream strictly filtered by farmerEmail == normalizedEmail.
     * Sorted client-side by recordedAtMillis to avoid requiring a composite index.
     */
    fun observeCollectionsForFarmerEmail(email: String, userId: String): Flow<List<MilkCollection>> {
        val normalized = normalizeEmail(email)
        if (!isValidEmail(normalized)) return flowOf(emptyList())
        val path = "dairy_collections"
        return collectionsCol()
            .whereEqualTo("farmerEmail", normalized)
            .snapshots()
            .map { snap ->
                snap.toObjects(MilkCollection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.recordedAtMillis }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeQualityStandards(userId: String): Flow<QualityStandards> {
        val path = "dairy_settings/quality_standards"
        return standardsDoc().snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(QualityStandards::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: QualityStandards()
                } else QualityStandards()
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.GET, path, userId)
                throw error
            }
    }

    /** Staff-only (Admin / Operator) audit logs stream. */
    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntry>> {
        val path = "dairy_audit_logs"
        return auditLogsCol()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- INITIALIZATION & SEEDING ---

    suspend fun ensureAccountInitialized(
        displayName: String,
        email: String?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val normalized = normalizeEmail(email)
            path = "users/$uid"

            val profileSnap = userDoc(uid).get().await()
            if (!profileSnap.exists()) {
                val safeName = displayName.trim().ifBlank { "Dairy User" }.take(80)
                val profilePayload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to normalized.takeIf { it.isNotBlank() }?.take(120),
                    "preferredLanguage" to AppLanguage.EN.name,
                    "darkThemeMode" to ThemePreference.SYSTEM.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDoc(uid).set(profilePayload).await()
            }

            // If this account is the Bootstrapped Admin (or already has ADMIN role), ensure cooperative defaults exist
            val existingRoleSnap = if (isValidEmail(normalized)) {
                roleAssignmentsCol().document(normalized).get().await()
            } else null
            val isAdminAccount = normalized == BOOTSTRAPPED_ADMIN_EMAIL ||
                existingRoleSnap?.getString("role") == WorkspaceRole.ADMIN.name

            if (isAdminAccount && isValidEmail(normalized)) {
                if (existingRoleSnap == null || !existingRoleSnap.exists()) {
                    path = "role_assignments/$normalized"
                    roleAssignmentsCol().document(normalized).set(
                        roleAssignmentCreateMap(
                            email = normalized,
                            displayName = displayName.trim().ifBlank { "Primary Admin" },
                            role = WorkspaceRole.ADMIN,
                            centerName = "Green Valley Center",
                            linkedFarmerId = null,
                            assignedBy = normalized
                        )
                    ).await()
                }
                val standardsSnap = standardsDoc().get().await()
                val defaults = QualityStandards()
                if (!standardsSnap.exists()) {
                    path = "dairy_settings/quality_standards"
                    standardsDoc().set(qualityStandardsCreateMap(defaults)).await()
                }
                val farmersEmpty = farmersCol().limit(1).get().await().isEmpty
                if (farmersEmpty) {
                    seedSampleDairyDataInternal(defaults)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadSampleDairyData(standards: QualityStandards): Result<Int> {
        val path = "dairy_collections"
        return try {
            requireUserId()
            val count = seedSampleDairyDataInternal(standards)
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedSampleDairyDataInternal(standards: QualityStandards): Int {
        val batch = db.batch()
        val persistedFarmers = mutableListOf<Pair<String, Farmer>>()

        SeedDataGenerator.sampleFarmers().forEach { farmer ->
            val docRef = farmersCol().document()
            persistedFarmers.add(docRef.id to farmer)
            batch.set(docRef, farmerCreateMap(farmer))
        }

        val collections = SeedDataGenerator.sampleCollections(persistedFarmers, standards)
        collections.forEach { col ->
            val docRef = collectionsCol().document()
            batch.set(docRef, collectionCreateMap(col))
        }

        batch.set(
            auditLogsCol().document(),
            auditLogCreateMap(
                action = "SEED_DATA_LOADED",
                role = WorkspaceRole.ADMIN,
                summary = "Initialized ${persistedFarmers.size} farmers and ${collections.size} milk batches.",
                severity = AuditSeverity.INFO
            )
        )
        batch.set(
            auditLogsCol().document(),
            auditLogCreateMap(
                action = "QUALITY_ALERT",
                role = WorkspaceRole.OPERATOR,
                summary = "Batch rejected for Kavita Sharma (FRM-104): Temperature 13.4°C exceeded chilling limit.",
                severity = AuditSeverity.ALERT
            )
        )
        batch.commit().await()
        return collections.size
    }

    // --- PERSONAL UI PREFERENCES (LANGUAGE & THEME ONLY) ---

    suspend fun updatePersonalPreferences(
        language: AppLanguage? = null,
        themeMode: ThemePreference? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            language?.let { updates["preferredLanguage"] = it.name }
            themeMode?.let { updates["darkThemeMode"] = it.name }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN ROLE ASSIGNMENT MANAGEMENT ---

    suspend fun assignAccountRole(
        targetEmail: String,
        displayName: String,
        role: WorkspaceRole,
        centerName: String,
        linkedFarmerId: String?,
        actorRole: WorkspaceRole
    ): Result<Unit> {
        val normalizedTarget = normalizeEmail(targetEmail)
        var path = "role_assignments/$normalizedTarget"
        return try {
            requireUserId()
            val actorEmail = requireVerifiedEmail()
            require(isValidEmail(normalizedTarget)) { "Enter a valid Google email address." }
            val safeName = displayName.trim().ifBlank { normalizedTarget.substringBefore("@") }.take(80)
            val safeCenter = centerName.trim().ifBlank { "Green Valley Center" }.take(80)
            val safeLinkedFarmerId = if (role == WorkspaceRole.FARMER) {
                linkedFarmerId?.trim()?.takeIf { it.isNotBlank() }?.take(128)
            } else null

            val ref = roleAssignmentsCol().document(normalizedTarget)
            path = ref.path
            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "role" to role.name,
                    "centerName" to safeCenter,
                    "linkedFarmerId" to safeLinkedFarmerId,
                    "assignedBy" to actorEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            } else {
                ref.set(
                    roleAssignmentCreateMap(
                        email = normalizedTarget,
                        displayName = safeName,
                        role = role,
                        centerName = safeCenter,
                        linkedFarmerId = safeLinkedFarmerId,
                        assignedBy = actorEmail
                    )
                ).await()
            }

            // If linking a Farmer account to a Farmer profile, sync email onto Farmer doc & backfill existing collections
            if (role == WorkspaceRole.FARMER && !safeLinkedFarmerId.isNullOrBlank()) {
                syncFarmerEmailAcrossRecords(safeLinkedFarmerId, normalizedTarget)
            }

            addAuditLogInternal(
                "ROLE_ASSIGNED",
                actorRole,
                "Assigned $normalizedTarget as ${role.labelEn} ($safeCenter)",
                AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeAccountRole(targetEmail: String, actorRole: WorkspaceRole): Result<Unit> {
        val normalizedTarget = normalizeEmail(targetEmail)
        val path = "role_assignments/$normalizedTarget"
        return try {
            requireUserId()
            require(normalizedTarget != BOOTSTRAPPED_ADMIN_EMAIL) {
                "Primary bootstrapped admin cannot be removed."
            }
            roleAssignmentsCol().document(normalizedTarget).delete().await()
            addAuditLogInternal(
                "ROLE_REMOVED",
                actorRole,
                "Removed role assignment for $normalizedTarget",
                AuditSeverity.WARNING
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncFarmerEmailAcrossRecords(farmerId: String, normalizedEmail: String) {
        val farmerRef = farmersCol().document(farmerId)
        val farmerSnap = farmerRef.get().await()
        if (farmerSnap.exists()) {
            farmerRef.update(
                mapOf(
                    "email" to normalizedEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        // Backfill farmerEmail on existing milk collections for this farmer so they appear immediately upon login
        val existingCols = collectionsCol()
            .whereEqualTo("farmerId", farmerId)
            .get()
            .await()
        if (!existingCols.isEmpty) {
            existingCols.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "farmerEmail" to normalizedEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
        }
    }

    // --- FARMERS CRUD ---

    suspend fun saveFarmer(farmer: Farmer, actorRole: WorkspaceRole): Result<String> {
        var path = "dairy_farmers"
        return try {
            requireUserId()
            val actorEmail = requireVerifiedEmail()
            require(farmer.farmerCode.trim().length in 2..32) { "Farmer code must be 2-32 characters" }
            require(farmer.name.trim().length in 2..80) { "Farmer name must be 2-80 characters" }

            val cleanEmail = normalizeEmail(farmer.email)
            if (cleanEmail.isNotEmpty()) {
                require(isValidEmail(cleanEmail)) { "Enter a valid farmer Google email or leave blank" }
            }

            val sanitized = farmer.copy(
                farmerCode = farmer.farmerCode.trim().take(32),
                name = farmer.name.trim().take(80),
                email = cleanEmail,
                phone = farmer.phone.trim().take(30),
                village = farmer.village.trim().take(80),
                cattleCount = farmer.cattleCount.coerceIn(0L, 5000L),
                centerName = farmer.centerName.trim().ifBlank { "Green Valley Center" }.take(80)
            )

            val docId: String
            if (sanitized.id.isBlank()) {
                val docRef = farmersCol().document()
                docId = docRef.id
                path = docRef.path
                docRef.set(farmerCreateMap(sanitized)).await()
                addAuditLogInternal(
                    "FARMER_ADDED",
                    actorRole,
                    "Registered farmer ${sanitized.name} (${sanitized.farmerCode}) at ${sanitized.centerName}",
                    AuditSeverity.INFO
                )
            } else {
                val docRef = farmersCol().document(sanitized.id)
                docId = sanitized.id
                path = docRef.path
                docRef.update(
                    mapOf(
                        "farmerCode" to sanitized.farmerCode,
                        "name" to sanitized.name,
                        "email" to sanitized.email,
                        "phone" to sanitized.phone,
                        "village" to sanitized.village,
                        "cattleCount" to sanitized.cattleCount,
                        "centerName" to sanitized.centerName,
                        "active" to sanitized.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                addAuditLogInternal(
                    "FARMER_UPDATED",
                    actorRole,
                    "Updated profile for ${sanitized.name} (${sanitized.farmerCode})",
                    AuditSeverity.INFO
                )
            }

            // If farmer has a Google email, register their FARMER role assignment and backfill collections
            if (cleanEmail.isNotEmpty()) {
                val roleRef = roleAssignmentsCol().document(cleanEmail)
                val roleSnap = try {
                    roleRef.get().await()
                } catch (e: FirebaseFirestoreException) {
                    if (actorRole == WorkspaceRole.OPERATOR && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        null
                    } else throw e
                }
                if (roleSnap != null) {
                    if (!roleSnap.exists()) {
                        roleRef.set(
                            roleAssignmentCreateMap(
                                email = cleanEmail,
                                displayName = sanitized.name,
                                role = WorkspaceRole.FARMER,
                                centerName = sanitized.centerName,
                                linkedFarmerId = docId,
                                assignedBy = actorEmail
                            )
                        ).await()
                    } else if (roleSnap.getString("role") == WorkspaceRole.FARMER.name) {
                        roleRef.update(
                            mapOf(
                                "displayName" to sanitized.name,
                                "centerName" to sanitized.centerName,
                                "linkedFarmerId" to docId,
                                "assignedBy" to actorEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                syncFarmerEmailAcrossRecords(docId, cleanEmail)
            }

            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFarmer(farmer: Farmer, actorRole: WorkspaceRole): Result<Unit> {
        var path = "dairy_farmers/${farmer.id}"
        return try {
            requireUserId()
            require(farmer.id.isNotBlank()) { "Farmer ID cannot be blank" }
            val docRef = farmersCol().document(farmer.id)
            path = docRef.path
            docRef.delete().await()
            addAuditLogInternal(
                "FARMER_REMOVED",
                actorRole,
                "Removed farmer ${farmer.name} (${farmer.farmerCode})",
                AuditSeverity.WARNING
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MILK COLLECTIONS CRUD ---

    suspend fun addMilkCollection(
        collection: MilkCollection,
        actorRole: WorkspaceRole
    ): Result<String> {
        var path = "dairy_collections"
        return try {
            requireUserId()
            require(collection.quantityLiters > 0.0) { "Quantity must be greater than 0" }
            val docRef = collectionsCol().document()
            path = docRef.path
            docRef.set(collectionCreateMap(collection)).await()

            val severity = when {
                collection.qualityGrade == "REJECT" -> AuditSeverity.ALERT
                collection.alertFlags.isNotEmpty() -> AuditSeverity.WARNING
                else -> AuditSeverity.INFO
            }
            val action = if (severity == AuditSeverity.ALERT) "QUALITY_ALERT" else "COLLECTION_CREATED"
            val summary = "Logged %.1fL Grade %s from %s (Fat %.1f%%, SNF %.1f%%, %.1f°C)".format(
                collection.quantityLiters,
                collection.qualityGrade,
                collection.farmerName,
                collection.fatPercent,
                collection.snfPercent,
                collection.temperatureC
            ).take(300)
            addAuditLogInternal(action, actorRole, summary, severity)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun bulkAddMilkCollections(
        items: List<MilkCollection>,
        actorRole: WorkspaceRole
    ): Result<Int> {
        val path = "dairy_collections"
        return try {
            requireUserId()
            val batch = db.batch()
            items.take(100).forEach { col ->
                batch.set(collectionsCol().document(), collectionCreateMap(col))
            }
            batch.set(
                auditLogsCol().document(),
                auditLogCreateMap(
                    action = "BULK_CSV_IMPORT",
                    role = actorRole,
                    summary = "Imported ${items.size} milk collection entries via CSV.",
                    severity = AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMilkCollection(
        collection: MilkCollection,
        actorRole: WorkspaceRole
    ): Result<Unit> {
        var path = "dairy_collections/${collection.id}"
        return try {
            requireUserId()
            require(collection.id.isNotBlank()) { "Collection ID cannot be blank" }
            val docRef = collectionsCol().document(collection.id)
            path = docRef.path
            docRef.delete().await()
            addAuditLogInternal(
                "COLLECTION_DELETED",
                actorRole,
                "Deleted %.1fL record for %s".format(collection.quantityLiters, collection.farmerName),
                AuditSeverity.WARNING
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUALITY STANDARDS (ADMIN ONLY) ---

    suspend fun saveQualityStandards(
        standards: QualityStandards,
        actorRole: WorkspaceRole
    ): Result<Unit> {
        val ref = standardsDoc()
        val path = ref.path
        return try {
            requireUserId()
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "minFatGradeA" to standards.minFatGradeA.coerceIn(0.0, 15.0),
                        "minFatGradeB" to standards.minFatGradeB.coerceIn(0.0, 15.0),
                        "minSnfGradeA" to standards.minSnfGradeA.coerceIn(0.0, 15.0),
                        "minSnfGradeB" to standards.minSnfGradeB.coerceIn(0.0, 15.0),
                        "maxTempOptimalC" to standards.maxTempOptimalC.coerceIn(-5.0, 40.0),
                        "maxTempRejectC" to standards.maxTempRejectC.coerceIn(0.0, 50.0),
                        "minPh" to standards.minPh.coerceIn(4.0, 9.0),
                        "maxPh" to standards.maxPh.coerceIn(4.0, 9.0),
                        "baseRatePerLiter" to standards.baseRatePerLiter.coerceIn(0.0, 500.0),
                        "fatBonusPerPercent" to standards.fatBonusPerPercent.coerceIn(0.0, 100.0),
                        "snfBonusPerPercent" to standards.snfBonusPerPercent.coerceIn(0.0, 100.0),
                        "currencySymbol" to standards.currencySymbol.trim().ifBlank { "₹" }.take(6),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(qualityStandardsCreateMap(standards)).await()
            }
            addAuditLogInternal(
                "STANDARDS_UPDATED",
                actorRole,
                "Updated quality grading thresholds (Grade A Fat >= ${standards.minFatGradeA}%, Base Rate ${standards.currencySymbol}${standards.baseRatePerLiter}/L)",
                AuditSeverity.INFO
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AUDIT LOGS (STAFF ONLY) ---

    suspend fun acknowledgeAuditLog(logId: String): Result<Unit> {
        val ref = auditLogsCol().document(logId)
        return try {
            requireUserId()
            require(logId.isNotBlank()) { "Log ID must not be blank" }
            ref.update(mapOf("acknowledged" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun logReportExport(format: String, recordCount: Int, actorRole: WorkspaceRole) {
        if (actorRole == WorkspaceRole.FARMER) return
        try {
            requireUserId()
            addAuditLogInternal(
                "REPORT_EXPORTED",
                actorRole,
                "Exported $format report covering $recordCount milk collection entries.",
                AuditSeverity.INFO
            )
        } catch (_: Exception) {
            // Non-blocking audit write
        }
    }

    private suspend fun addAuditLogInternal(
        action: String,
        role: WorkspaceRole,
        summary: String,
        severity: AuditSeverity
    ) {
        auditLogsCol().document().set(
            auditLogCreateMap(action, role, summary, severity)
        ).await()
    }

    // --- STRICT PAYLOAD MAP BUILDERS (1:1 PARITY WITH firestore.rules) ---

    private fun roleAssignmentCreateMap(
        email: String,
        displayName: String,
        role: WorkspaceRole,
        centerName: String,
        linkedFarmerId: String?,
        assignedBy: String
    ): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "email" to email,
            "displayName" to displayName.trim().take(80),
            "role" to role.name,
            "centerName" to centerName.trim().ifBlank { "Green Valley Center" }.take(80),
            "linkedFarmerId" to linkedFarmerId?.takeIf { it.isNotBlank() }?.take(128),
            "assignedBy" to assignedBy.take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun farmerCreateMap(f: Farmer): Map<String, Any> = mapOf(
        "farmerCode" to f.farmerCode.trim().take(32),
        "name" to f.name.trim().take(80),
        "email" to normalizeEmail(f.email).take(120),
        "phone" to f.phone.trim().take(30),
        "village" to f.village.trim().take(80),
        "cattleCount" to f.cattleCount.coerceIn(0L, 5000L),
        "centerName" to f.centerName.trim().ifBlank { "Green Valley Center" }.take(80),
        "active" to f.active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun collectionCreateMap(c: MilkCollection): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "farmerId" to c.farmerId.ifBlank { "unlinked" }.take(128),
            "farmerCode" to c.farmerCode.ifBlank { "FRM" }.take(32),
            "farmerName" to c.farmerName.ifBlank { "Unknown Farmer" }.take(80),
            "farmerEmail" to normalizeEmail(c.farmerEmail).take(120),
            "recordedAtMillis" to c.recordedAtMillis.coerceIn(946684800000L, 4102444800000L),
            "shift" to c.shiftEnum.name,
            "quantityLiters" to c.quantityLiters.coerceIn(0.1, 50000.0),
            "fatPercent" to c.fatPercent.coerceIn(0.0, 20.0),
            "snfPercent" to c.snfPercent.coerceIn(0.0, 20.0),
            "proteinPercent" to c.proteinPercent.coerceIn(0.0, 15.0),
            "temperatureC" to c.temperatureC.coerceIn(-5.0, 60.0),
            "density" to c.density.coerceIn(0.95, 1.15),
            "acidityPercent" to c.acidityPercent.coerceIn(0.0, 2.0),
            "phLevel" to c.phLevel.coerceIn(0.0, 14.0),
            "qualityGrade" to c.gradeEnum.name,
            "qualityScore" to c.qualityScore.coerceIn(0L, 100L),
            "ratePerLiter" to c.ratePerLiter.coerceIn(0.0, 500.0),
            "payableAmount" to c.payableAmount.coerceIn(0.0, 10_000_000.0),
            "centerName" to c.centerName.trim().ifBlank { "Green Valley Center" }.take(80),
            "vehicleId" to c.vehicleId.trim().take(40),
            "remarks" to c.remarks.trim().take(400),
            "samplePhotoUri" to c.samplePhotoUri?.takeIf { it.isNotBlank() }?.take(500),
            "sensorSource" to c.sensorEnum.name,
            "alertFlags" to c.alertFlags.take(10),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun qualityStandardsCreateMap(s: QualityStandards): Map<String, Any> = mapOf(
        "minFatGradeA" to s.minFatGradeA.coerceIn(0.0, 15.0),
        "minFatGradeB" to s.minFatGradeB.coerceIn(0.0, 15.0),
        "minSnfGradeA" to s.minSnfGradeA.coerceIn(0.0, 15.0),
        "minSnfGradeB" to s.minSnfGradeB.coerceIn(0.0, 15.0),
        "maxTempOptimalC" to s.maxTempOptimalC.coerceIn(-5.0, 40.0),
        "maxTempRejectC" to s.maxTempRejectC.coerceIn(0.0, 50.0),
        "minPh" to s.minPh.coerceIn(4.0, 9.0),
        "maxPh" to s.maxPh.coerceIn(4.0, 9.0),
        "baseRatePerLiter" to s.baseRatePerLiter.coerceIn(0.0, 500.0),
        "fatBonusPerPercent" to s.fatBonusPerPercent.coerceIn(0.0, 100.0),
        "snfBonusPerPercent" to s.snfBonusPerPercent.coerceIn(0.0, 100.0),
        "currencySymbol" to s.currencySymbol.trim().ifBlank { "₹" }.take(6),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun auditLogCreateMap(
        action: String,
        role: WorkspaceRole,
        summary: String,
        severity: AuditSeverity
    ): Map<String, Any> = mapOf(
        "action" to action.take(50),
        "actorRole" to role.name,
        "summary" to summary.take(300),
        "severity" to severity.name,
        "acknowledged" to false,
        "createdAt" to FieldValue.serverTimestamp()
    )
}
