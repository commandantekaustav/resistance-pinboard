package com.example.data.firebase

import android.content.Context
import com.example.data.model.ActiveFocusPresence
import com.example.data.model.BrainDumpItem
import com.example.data.model.ComplianceItem
import com.example.data.model.CompliancePillar
import com.example.data.model.ComplianceStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.CustomRole
import com.example.data.model.EnergyLevel
import com.example.data.model.FileCategory
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.Project
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.domain.StartupOpsEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirebaseProvider.getFirestore(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your Atisa workspace.")
    }

    private fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        if (raw.isNotBlank()) return raw.take(60)
        val emailPrefix = auth.currentUser?.email?.substringBefore("@")?.trim().orEmpty()
        return if (emailPrefix.isNotBlank()) emailPrefix.take(60) else "Teammate"
    }

    // --- 1. Private User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        focusMinutes: Int = 25,
        reminderIntervalMinutes: Int = 60,
        calmModeEnabled: Boolean = false
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to currentDisplayName(),
                    "focusMinutes" to focusMinutes.coerceIn(5, 90),
                    "reminderIntervalMinutes" to reminderIntervalMinutes.coerceIn(0, 240),
                    "calmModeEnabled" to calmModeEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                auth.currentUser?.email?.take(120)?.let { payload["email"] = it }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserFocusSettings(
        focusMinutes: Int,
        reminderIntervalMinutes: Int,
        calmModeEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "focusMinutes" to focusMinutes.coerceIn(5, 90),
                        "reminderIntervalMinutes" to reminderIntervalMinutes.coerceIn(0, 240),
                        "calmModeEnabled" to calmModeEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ensureUserProfile(focusMinutes, reminderIntervalMinutes, calmModeEnabled).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- 2. Team Projects, Invite Self-Healing, Treasury & Presence ---
    fun observeProjects(userId: String): Flow<List<Project>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects"
        emitAll(
            db.collection("projects")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createProject(
        name: String,
        description: String,
        sprintName: String,
        sprintDeadlineMs: Long,
        githubOwner: String,
        githubRepo: String,
        milestoneEmails: List<String>
    ): Result<String> {
        var docPath = "projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty." }
            val cleanSprint = sprintName.trim().ifBlank { "Sprint 1" }.take(60)
            val cleanDesc = description.trim().take(400)
            val cleanOwner = githubOwner.trim().take(80)
            val cleanRepo = githubRepo.trim().take(100)
            val cleanEmails = milestoneEmails.map { it.trim().take(120) }.filter { it.contains("@") }.take(10)
            val inviteCode = generateInviteCode()
            val displayName = currentDisplayName()
            val defaultRole = CustomRole.forBaseRole(ProjectRole.EDITOR)

            val projectRef = db.collection("projects").document()
            val inviteRef = db.collection("project_invites").document(inviteCode)
            docPath = projectRef.path

            val projectPayload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "description" to cleanDesc,
                "sprintName" to cleanSprint,
                "sprintDeadlineMs" to sprintDeadlineMs.coerceAtLeast(0L),
                "githubOwner" to cleanOwner,
                "githubRepo" to cleanRepo,
                "inviteCode" to inviteCode,
                "webhookUrl" to "",
                "memberUids" to listOf(uid),
                "roles" to mapOf(uid to ProjectRole.OWNER.name),
                "memberRoleIds" to mapOf(uid to ProjectRole.OWNER.name),
                "customRoles" to CustomRole.defaultRoles().map { it.toFirestoreMap() },
                "reportsTo" to emptyMap<String, String>(),
                "memberRanks" to mapOf(uid to ProjectRole.OWNER.defaultRank),
                "taskEditorUids" to listOf(uid),
                "taskManagerUids" to listOf(uid),
                "taskDeleterUids" to listOf(uid),
                "defaultJoinRoleId" to defaultRole.id,
                "cashReserveInr" to 0.0,
                "usdToInrRate" to 84.5,
                "shippedMomentumCount" to 0L,
                "activeFocusSessions" to emptyMap<String, Any>(),
                "memberNames" to mapOf(uid to displayName),
                "milestoneEmails" to cleanEmails,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val invitePayload = mapOf(
                "projectId" to projectRef.id,
                "ownerId" to uid,
                "projectName" to cleanName,
                "defaultRoleId" to defaultRole.id,
                "defaultBaseTier" to defaultRole.tier.name,
                "defaultRank" to defaultRole.rank,
                "defaultCanEditTasks" to defaultRole.canEditTasks,
                "defaultCanManageAllTasks" to defaultRole.canManageAllTasks,
                "defaultCanDeleteAnyTask" to defaultRole.canDeleteAnyTask,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Firestore rules require the project document to exist before the
            // invite lookup is created, so write the project first and then the
            // invite. If the invite write is interrupted, ensureProjectInviteSynced()
            // repairs it the next time an Owner/Admin opens the workspace.
            projectRef.set(projectPayload).await()

            docPath = "project_invites/$inviteCode"
            var inviteError: Exception? = null
            for (attempt in 0 until 2) {
                try {
                    inviteRef.set(invitePayload).await()
                    inviteError = null
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    inviteError = e
                    if (attempt == 0) delay(300)
                }
            }
            inviteError?.let { throw it }

            Result.success(projectRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ensureProjectInviteSynced(project: Project): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val role = project.roleFor(uid)
        if (role != ProjectRole.OWNER && role != ProjectRole.ADMIN) return Result.success(Unit)
        val code = normalizeInviteCode(project.inviteCode)
        if (!code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
            return Result.failure(IllegalStateException("Workspace invite code is invalid. Refresh it from the Team tab."))
        }

        val inviteRef = db.collection("project_invites").document(code)
        val defaultJoinRole = project.defaultJoinRole()
        val invitePayload = mapOf(
            "projectId" to project.id,
            "ownerId" to project.ownerId,
            "projectName" to project.name.take(80),
            "defaultRoleId" to defaultJoinRole.id,
            "defaultBaseTier" to defaultJoinRole.tier.name,
            "defaultRank" to defaultJoinRole.rank,
            "defaultCanEditTasks" to defaultJoinRole.canEditTasks,
            "defaultCanManageAllTasks" to defaultJoinRole.canManageAllTasks,
            "defaultCanDeleteAnyTask" to defaultJoinRole.canDeleteAnyTask,
            "createdAt" to FieldValue.serverTimestamp()
        )
        return try {
            val snap = inviteRef.get().await()
            if (!snap.exists()) {
                inviteRef.set(invitePayload).await()
            } else {
                val needsUpdate = snap.getString("defaultRoleId") != defaultJoinRole.id ||
                    snap.getString("defaultBaseTier") != defaultJoinRole.tier.name ||
                    snap.getString("projectName") != project.name.take(80) ||
                    snap.getLong("defaultRank")?.toInt() != defaultJoinRole.rank ||
                    snap.getBoolean("defaultCanEditTasks") != defaultJoinRole.canEditTasks ||
                    snap.getBoolean("defaultCanManageAllTasks") != defaultJoinRole.canManageAllTasks ||
                    snap.getBoolean("defaultCanDeleteAnyTask") != defaultJoinRole.canDeleteAnyTask
                if (needsUpdate) {
                    inviteRef.update(invitePayload - "createdAt").await()
                }
            }
            backfillAuthorizationIndex(project)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "project_invites/$code")
            Result.failure(e)
        }
    }

    /**
     * Rebuilds the denormalized rank/permission index on the project document.
     * Safe to call repeatedly; no-op when the index already matches.
     */
    suspend fun backfillAuthorizationIndex(project: Project) {
        val index = project.authorizationIndex()
        val ranksMatch = project.memberRanks == index.memberRanks
        val editorsMatch = project.taskEditorUids.toSet() == index.taskEditorUids.toSet()
        val managersMatch = project.taskManagerUids.toSet() == index.taskManagerUids.toSet()
        val deletersMatch = project.taskDeleterUids.toSet() == index.taskDeleterUids.toSet()
        if (ranksMatch && editorsMatch && managersMatch && deletersMatch) return

        val payload = index.toFirestoreMap().toMutableMap()
        payload["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("projects").document(project.id).update(payload).await()
    }

    suspend fun regenerateInviteCode(project: Project): Result<String> {
        val docPath = "projects/${project.id}"
        return try {
            requireUserId()
            val oldCode = normalizeInviteCode(project.inviteCode)
            val newCode = generateInviteCode()
            val defaultJoinRole = project.defaultJoinRole()

            val newInviteRef = db.collection("project_invites").document(newCode)
            val batch = db.batch()
            batch.update(
                db.collection("projects").document(project.id),
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                newInviteRef,
                mapOf(
                    "projectId" to project.id,
                    "ownerId" to project.ownerId,
                    "projectName" to project.name.take(80),
                    "defaultRoleId" to defaultJoinRole.id,
                    "defaultBaseTier" to defaultJoinRole.tier.name,
                    "defaultRank" to defaultJoinRole.rank,
                    "defaultCanEditTasks" to defaultJoinRole.canEditTasks,
                    "defaultCanManageAllTasks" to defaultJoinRole.canManageAllTasks,
                    "defaultCanDeleteAnyTask" to defaultJoinRole.canDeleteAnyTask,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (oldCode.matches(Regex("^[A-Z0-9]{6,12}$")) && oldCode != newCode) {
                batch.delete(db.collection("project_invites").document(oldCode))
            }
            // Atomic: never leave the workspace pointing at a code with no lookup doc.
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinProjectByInviteCode(
        rawCode: String,
        existingProjects: List<Project> = emptyList()
    ): Result<Pair<String, String>> {
        val candidates = inviteCodeCandidates(rawCode)
        val primaryCode = candidates.firstOrNull().orEmpty()
        var docPath = "project_invites/$primaryCode"
        return try {
            val uid = requireUserId()
            require(primaryCode.matches(Regex("^[A-Z0-9]{6,12}$"))) {
                "Enter a valid 6-character team invite code."
            }

            val alreadyMember = existingProjects.firstOrNull { proj ->
                normalizeInviteCode(proj.inviteCode) in candidates
            }
            if (alreadyMember != null) {
                return Result.success(alreadyMember.id to "Already a member")
            }

            var inviteDoc: DocumentSnapshot? = null
            for (candidate in candidates) {
                docPath = "project_invites/$candidate"
                val snap = db.collection("project_invites").document(candidate).get().await()
                if (snap.exists()) {
                    inviteDoc = snap
                    break
                }
            }

            if (inviteDoc == null || !inviteDoc.exists()) {
                return Result.failure(
                    IllegalArgumentException("No workspace found for code $primaryCode. Ask the project owner to open the Team tab to sync or refresh the invite code.")
                )
            }
            val projectId = inviteDoc.getString("projectId")
                ?: return Result.failure(IllegalStateException("Invite record is missing projectId."))
            val defaultRoleId = inviteDoc.getString("defaultRoleId")
                ?.takeIf { it.isNotBlank() }
                ?: ProjectRole.EDITOR.name
            val rawBaseTier = inviteDoc.getString("defaultBaseTier")
            val safeBaseTier = if (rawBaseTier == ProjectRole.VIEWER.name) {
                ProjectRole.VIEWER.name
            } else {
                ProjectRole.EDITOR.name
            }

            docPath = "projects/$projectId"
            val displayName = currentDisplayName()
            db.collection("projects").document(projectId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "roles.$uid" to safeBaseTier,
                    "memberRoleIds.$uid" to defaultRoleId,
                    "memberNames.$uid" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(projectId to defaultRoleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProjectSettings(
        projectId: String,
        name: String,
        description: String,
        sprintName: String,
        sprintDeadlineMs: Long,
        githubOwner: String,
        githubRepo: String,
        webhookUrl: String,
        milestoneEmails: List<String>
    ): Result<Unit> {
        val docPath = "projects/$projectId"
        return try {
            requireUserId()
            require(projectId.isNotBlank()) { "Project ID required" }
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty" }
            val cleanEmails = milestoneEmails.map { it.trim().take(120) }.filter { it.contains("@") }.take(10)

            db.collection("projects").document(projectId).update(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(400),
                    "sprintName" to sprintName.trim().ifBlank { "Sprint 1" }.take(60),
                    "sprintDeadlineMs" to sprintDeadlineMs.coerceAtLeast(0L),
                    "githubOwner" to githubOwner.trim().take(80),
                    "githubRepo" to githubRepo.trim().take(100),
                    "webhookUrl" to webhookUrl.trim().take(300),
                    "milestoneEmails" to cleanEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProjectTreasury(
        projectId: String,
        cashReserveInr: Double,
        usdToInrRate: Double
    ): Result<Unit> {
        val docPath = "projects/$projectId"
        return try {
            requireUserId()
            require(projectId.isNotBlank()) { "Project ID required." }
            db.collection("projects").document(projectId).update(
                mapOf(
                    "cashReserveInr" to cashReserveInr.coerceAtLeast(0.0),
                    "usdToInrRate" to usdToInrRate.coerceIn(1.0, 500.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setFocusPresence(
        projectId: String,
        taskTitle: String?,
        mode: String = "FOCUS",
        incrementMomentum: Boolean = false
    ) {
        if (projectId.isBlank()) return
        val uid = auth.currentUser?.uid ?: return
        val docPath = "projects/$projectId"
        try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (taskTitle == null) {
                updates["activeFocusSessions.$uid"] = FieldValue.delete()
            } else {
                val presence = ActiveFocusPresence(
                    uid = uid,
                    userName = currentDisplayName(),
                    taskTitle = taskTitle.take(120),
                    mode = mode,
                    startedAtMs = System.currentTimeMillis()
                )
                updates["activeFocusSessions.$uid"] = presence.toFirestoreMap()
            }
            if (incrementMomentum) {
                updates["shippedMomentumCount"] = FieldValue.increment(1L)
            }
            db.collection("projects").document(projectId).update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
        }
    }

    // --- 3. Custom Roles & Dual Hierarchy ---
    suspend fun updateMemberCustomRole(
        project: Project,
        targetUid: String,
        customRole: CustomRole
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val actorUid = requireUserId()
            require(targetUid != project.ownerId) { "Project owner role cannot be changed." }
            require(customRole.tier != ProjectRole.OWNER) { "Cannot assign secondary OWNER role." }
            require(project.canOutrank(actorUid, targetUid)) {
                "You can only change roles for teammates ranked below you."
            }
            if (actorUid != project.ownerId) {
                require(customRole.rank < project.rankFor(actorUid)) {
                    "You cannot assign a role with equal or higher rank than your own."
                }
            }
            val updatedRoles = project.roles.toMutableMap().apply {
                this[targetUid] = customRole.tier.name
            }
            val updatedRoleIds = project.memberRoleIds.toMutableMap().apply {
                this[targetUid] = customRole.id
            }
            db.collection("projects").document(project.id).update(
                mapOf(
                    "roles" to updatedRoles,
                    "memberRoleIds" to updatedRoleIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCustomRole(
        project: Project,
        role: CustomRole
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val actorUid = requireUserId()
            val cleanName = role.name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Role name cannot be empty." }
            require(role.id != ProjectRole.OWNER.name) { "Owner role cannot be modified." }
            val safeTier = if (role.tier == ProjectRole.OWNER) ProjectRole.ADMIN else role.tier
            val safeRank = role.rank.coerceIn(1, 99)
            if (actorUid != project.ownerId) {
                require(safeRank < project.rankFor(actorUid)) {
                    "Custom role rank must be lower than your own rank (${project.rankFor(actorUid)})."
                }
            }
            val normalizedRole = role.copy(
                id = role.id.ifBlank { "ROLE_${System.currentTimeMillis()}" },
                name = cleanName,
                description = role.description.trim().take(120),
                rank = safeRank,
                baseTier = safeTier.name,
                systemRole = role.id in setOf(ProjectRole.ADMIN.name, ProjectRole.EDITOR.name, ProjectRole.VIEWER.name)
            )
            val merged = project.effectiveCustomRoles()
                .filterNot { it.id == normalizedRole.id }
                .plus(normalizedRole)
                .sortedByDescending { it.rank }
                .take(20)

            val updatedRoles = project.roles.toMutableMap()
            project.memberRoleIds.forEach { (uid, assignedRoleId) ->
                if (assignedRoleId == normalizedRole.id && uid != project.ownerId) {
                    updatedRoles[uid] = normalizedRole.tier.name
                }
            }

            db.collection("projects").document(project.id).update(
                mapOf(
                    "customRoles" to merged.map { it.toFirestoreMap() },
                    "roles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomRole(
        project: Project,
        roleId: String
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val actorUid = requireUserId()
            require(roleId !in setOf(ProjectRole.OWNER.name, ProjectRole.ADMIN.name, ProjectRole.EDITOR.name, ProjectRole.VIEWER.name)) {
                "Built-in system roles cannot be deleted."
            }
            val target = project.effectiveCustomRoles().firstOrNull { it.id == roleId }
                ?: return Result.failure(IllegalArgumentException("Role not found."))
            if (actorUid != project.ownerId) {
                require(target.rank < project.rankFor(actorUid)) {
                    "You cannot delete a role with equal or higher rank than your own."
                }
            }
            val remaining = project.effectiveCustomRoles().filterNot { it.id == roleId }
            val updatedRoles = project.roles.toMutableMap()
            val updatedRoleIds = project.memberRoleIds.toMutableMap()
            project.memberRoleIds.forEach { (uid, assignedId) ->
                if (assignedId == roleId && uid != project.ownerId) {
                    updatedRoleIds[uid] = ProjectRole.EDITOR.name
                    updatedRoles[uid] = ProjectRole.EDITOR.name
                }
            }
            val nextDefaultJoin = if (project.defaultJoinRoleId == roleId) ProjectRole.EDITOR.name else project.defaultJoinRoleId
            db.collection("projects").document(project.id).update(
                mapOf(
                    "customRoles" to remaining.map { it.toFirestoreMap() },
                    "roles" to updatedRoles,
                    "memberRoleIds" to updatedRoleIds,
                    "defaultJoinRoleId" to nextDefaultJoin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberSupervisor(
        project: Project,
        targetUid: String,
        supervisorUid: String?
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val actorUid = requireUserId()
            require(targetUid != project.ownerId) { "Project owner sits at the top of the hierarchy." }
            require(project.canOutrank(actorUid, targetUid)) {
                "You can only update reporting lines for teammates ranked below you."
            }
            val updatedReportsTo = project.reportsTo.toMutableMap()
            if (supervisorUid.isNullOrBlank()) {
                updatedReportsTo.remove(targetUid)
            } else {
                require(supervisorUid in project.memberUids) { "Selected supervisor is not in this project." }
                require(!project.wouldCreateReportingCycle(targetUid, supervisorUid)) {
                    "Cannot assign supervisor: this would create a circular reporting loop."
                }
                require(project.rankFor(supervisorUid) >= project.rankFor(targetUid)) {
                    "Supervisor must have an equal or higher hierarchy rank."
                }
                updatedReportsTo[targetUid] = supervisorUid
            }
            db.collection("projects").document(project.id).update(
                mapOf(
                    "reportsTo" to updatedReportsTo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDefaultJoinRole(
        project: Project,
        customRole: CustomRole
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            requireUserId()
            require(customRole.tier in setOf(ProjectRole.EDITOR, ProjectRole.VIEWER)) {
                "Default invite role must use Editor or Viewer base tier to prevent privilege escalation."
            }
            db.collection("projects").document(project.id).update(
                mapOf(
                    "defaultJoinRoleId" to customRole.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            ensureProjectInviteSynced(project.copy(defaultJoinRoleId = customRole.id))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeMember(project: Project, targetUid: String): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val actorUid = requireUserId()
            require(targetUid != project.ownerId) { "Project owner cannot be removed." }
            require(project.canOutrank(actorUid, targetUid)) {
                "You can only remove teammates ranked below you."
            }
            val updatedUids = project.memberUids.filterNot { it == targetUid }
            val updatedRoles = project.roles.filterKeys { it != targetUid }
            val updatedRoleIds = project.memberRoleIds.filterKeys { it != targetUid }
            val updatedReportsTo = project.reportsTo
                .filterKeys { it != targetUid }
                .filterValues { it != targetUid }
            val updatedNames = project.memberNames.filterKeys { it != targetUid }
            db.collection("projects").document(project.id).update(
                mapOf(
                    "memberUids" to updatedUids,
                    "roles" to updatedRoles,
                    "memberRoleIds" to updatedRoleIds,
                    "reportsTo" to updatedReportsTo,
                    "memberNames" to updatedNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- 4. Sprint Tasks & Neurodivergent Scaffolds ---
    fun observeTasks(projectId: String, userId: String): Flow<List<SprintTask>> = flow {
        if (projectId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects/$projectId/tasks"
        emitAll(
            db.collection("projects").document(projectId).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SprintTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<SprintTask> { it.focused && it.taskStatus != TaskStatus.DONE }
                                .thenBy { it.taskStatus == TaskStatus.DONE }
                                .thenBy { if (it.dueDateMs > 0L) it.dueDateMs else Long.MAX_VALUE }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createTask(
        project: Project,
        title: String,
        description: String,
        priority: TaskPriority,
        energyLevel: EnergyLevel = EnergyLevel.FLOW,
        ifStuckPlan: String = "",
        assigneeUid: String,
        assigneeName: String,
        dueDateMs: Long,
        estimateMinutes: Int,
        milestone: Boolean,
        focused: Boolean,
        substeps: List<String>,
        githubIssueNumber: Long = 0L
    ): Result<String> {
        var docPath = "projects/${project.id}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val cleanSubsteps = substeps.map { it.trim().take(140) }.filter { it.isNotEmpty() }.take(10)
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)

            val taskRef = db.collection("projects").document(project.id).collection("tasks").document()
            docPath = taskRef.path
            val payload = mapOf(
                "projectId" to project.id,
                "creatorId" to uid,
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "status" to TaskStatus.TODO.name,
                "priority" to priority.name,
                "energyLevel" to energyLevel.name,
                "ifStuckPlan" to ifStuckPlan.trim().take(240),
                "assigneeUid" to assigneeUid.take(128),
                "assigneeName" to assigneeName.trim().take(60),
                "dueDateMs" to dueDateMs.coerceAtLeast(0L),
                "estimateMinutes" to estimateMinutes.coerceIn(5, 480),
                "milestone" to milestone,
                "focused" to focused,
                "substeps" to cleanSubsteps,
                "completedSubsteps" to emptyList<String>(),
                "githubIssueNumber" to githubIssueNumber.coerceAtLeast(0L),
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            taskRef.set(payload).await()
            Result.success(taskRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        projectId: String,
        taskId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val docPath = "projects/$projectId/tasks/$taskId"
        return try {
            requireUserId()
            require(projectId.isNotBlank() && taskId.isNotBlank()) { "Valid project and task IDs required." }
            val payload = updates.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("projects").document(projectId)
                .collection("tasks").document(taskId)
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(projectId: String, taskId: String): Result<Unit> {
        val docPath = "projects/$projectId/tasks/$taskId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("tasks").document(taskId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- 5. Searchable Project Files ---
    fun observeProjectFiles(projectId: String, userId: String): Flow<List<ProjectFile>> = flow {
        if (projectId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects/$projectId/files"
        emitAll(
            db.collection("projects").document(projectId).collection("files")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProjectFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createProjectFile(
        project: Project,
        name: String,
        pathValue: String,
        category: FileCategory,
        url: String,
        notes: String,
        tags: List<String>
    ): Result<String> {
        var docPath = "projects/${project.id}/files"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            val cleanPath = pathValue.trim().ifBlank { cleanName }.take(240)
            require(cleanName.isNotEmpty()) { "File name is required." }
            val cleanTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(8)
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)

            val fileRef = db.collection("projects").document(project.id).collection("files").document()
            docPath = fileRef.path
            fileRef.set(
                mapOf(
                    "projectId" to project.id,
                    "creatorId" to uid,
                    "name" to cleanName,
                    "path" to cleanPath,
                    "fileType" to category.name,
                    "url" to url.trim().take(300),
                    "notes" to notes.trim().take(600),
                    "tags" to cleanTags,
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(fileRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectFile(projectId: String, fileId: String): Result<Unit> {
        val docPath = "projects/$projectId/files/$fileId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("files").document(fileId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- 6. Bootstrapped Startup Ledger, Runway & Cloud Credits ---
    fun observeLedger(projectId: String, userId: String): Flow<List<LedgerEntry>> = flow {
        if (projectId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects/$projectId/ledger"
        emitAll(
            db.collection("projects").document(projectId).collection("ledger")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun addLedgerEntry(
        project: Project,
        title: String,
        category: LedgerCategory,
        amount: Double,
        currency: CurrencyCode,
        recurringMonthly: Boolean,
        creditRemaining: Double = 0.0,
        expiryDateMs: Long = 0L,
        tdsApplicable: Boolean = false,
        tdsRatePercent: Double = 0.0,
        gstIncluded: Boolean = false,
        msmeVendor: Boolean = false,
        vendorInvoiceMs: Long = 0L,
        paid: Boolean = true,
        notes: String = ""
    ): Result<String> {
        var docPath = "projects/${project.id}/ledger"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Entry title is required." }
            require(amount >= 0.0) { "Amount cannot be negative." }
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)
            val effectiveRemaining = if (category.isCreditPool && creditRemaining <= 0.0) amount else creditRemaining

            val ref = db.collection("projects").document(project.id).collection("ledger").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "projectId" to project.id,
                    "creatorId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "amount" to amount.coerceAtLeast(0.0),
                    "currency" to currency.name,
                    "recurringMonthly" to recurringMonthly,
                    "creditRemaining" to effectiveRemaining.coerceAtLeast(0.0),
                    "expiryDateMs" to expiryDateMs.coerceAtLeast(0L),
                    "tdsApplicable" to tdsApplicable,
                    "tdsRatePercent" to tdsRatePercent.coerceIn(0.0, 30.0),
                    "gstIncluded" to gstIncluded,
                    "msmeVendor" to msmeVendor,
                    "vendorInvoiceMs" to vendorInvoiceMs.coerceAtLeast(0L),
                    "paid" to paid,
                    "notes" to notes.trim().take(600),
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLedgerEntry(
        projectId: String,
        entryId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val docPath = "projects/$projectId/ledger/$entryId"
        return try {
            requireUserId()
            val payload = updates.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("projects").document(projectId)
                .collection("ledger").document(entryId)
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLedgerEntry(projectId: String, entryId: String): Result<Unit> {
        val docPath = "projects/$projectId/ledger/$entryId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("ledger").document(entryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- 7. India Statutory & AI Governance Compliance Vault ---
    fun observeCompliance(projectId: String, userId: String): Flow<List<ComplianceItem>> = flow {
        if (projectId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects/$projectId/compliance"
        emitAll(
            db.collection("projects").document(projectId).collection("compliance")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ComplianceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ComplianceItem> { it.complianceStatus == ComplianceStatus.COMPLIANT }
                                .thenBy { if (it.dueDateMs > 0L) it.dueDateMs else Long.MAX_VALUE }
                        )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun seedIndiaCompliancePack(project: Project): Result<Int> {
        val docPath = "projects/${project.id}/compliance"
        return try {
            val uid = requireUserId()
            val displayName = project.memberNames[uid] ?: currentDisplayName()
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)
            val templates = StartupOpsEngine.defaultIndiaAiComplianceTemplates()
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            templates.forEach { tpl ->
                val ref = db.collection("projects").document(project.id).collection("compliance").document()
                batch.set(
                    ref,
                    mapOf(
                        "projectId" to project.id,
                        "creatorId" to uid,
                        "title" to tpl.title.take(140),
                        "pillar" to tpl.pillar.name,
                        "status" to ComplianceStatus.PENDING.name,
                        "mandatoryStage" to tpl.mandatoryStage.take(40),
                        "dueDateMs" to (nowMs + tpl.daysUntilDue * 86_400_000L),
                        "assigneeUid" to uid,
                        "assigneeName" to displayName.take(60),
                        "evidenceUrl" to "",
                        "notes" to tpl.notes.take(600),
                        "memberUids" to members,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(templates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComplianceItem(
        project: Project,
        title: String,
        pillar: CompliancePillar,
        mandatoryStage: String,
        dueDateMs: Long,
        assigneeUid: String,
        assigneeName: String,
        evidenceUrl: String,
        notes: String
    ): Result<String> {
        var docPath = "projects/${project.id}/compliance"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Compliance title is required." }
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)

            val ref = db.collection("projects").document(project.id).collection("compliance").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "projectId" to project.id,
                    "creatorId" to uid,
                    "title" to cleanTitle,
                    "pillar" to pillar.name,
                    "status" to ComplianceStatus.PENDING.name,
                    "mandatoryStage" to mandatoryStage.trim().ifBlank { "Ongoing" }.take(40),
                    "dueDateMs" to dueDateMs.coerceAtLeast(0L),
                    "assigneeUid" to assigneeUid.take(128),
                    "assigneeName" to assigneeName.trim().take(60),
                    "evidenceUrl" to evidenceUrl.trim().take(300),
                    "notes" to notes.trim().take(600),
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateComplianceItem(
        projectId: String,
        itemId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        val docPath = "projects/$projectId/compliance/$itemId"
        return try {
            requireUserId()
            val payload = updates.toMutableMap().apply {
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("projects").document(projectId)
                .collection("compliance").document(itemId)
                .update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComplianceItem(projectId: String, itemId: String): Result<Unit> {
        val docPath = "projects/$projectId/compliance/$itemId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("compliance").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- 8. Neurodivergent Brain-Dump Inbox ("Parking Lot") ---
    fun observeBrainDumps(projectId: String, userId: String): Flow<List<BrainDumpItem>> = flow {
        if (projectId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "projects/$projectId/brain_dumps"
        emitAll(
            db.collection("projects").document(projectId).collection("brain_dumps")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BrainDumpItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filterNot { it.triaged }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun addBrainDump(project: Project, rawText: String): Result<String> {
        var docPath = "projects/${project.id}/brain_dumps"
        return try {
            val uid = requireUserId()
            val cleanText = rawText.trim().take(400)
            require(cleanText.isNotEmpty()) { "Write a quick thought first." }
            val members = if (uid in project.memberUids) project.memberUids else (project.memberUids + uid).take(25)
            val ref = db.collection("projects").document(project.id).collection("brain_dumps").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "projectId" to project.id,
                    "creatorId" to uid,
                    "creatorName" to (project.memberNames[uid] ?: currentDisplayName()).take(60),
                    "text" to cleanText,
                    "triaged" to false,
                    "triagedTo" to "",
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markBrainDumpTriaged(
        projectId: String,
        dumpId: String,
        triagedTo: String
    ): Result<Unit> {
        val docPath = "projects/$projectId/brain_dumps/$dumpId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("brain_dumps").document(dumpId)
                .update(
                    mapOf(
                        "triaged" to true,
                        "triagedTo" to triagedTo.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- 9. Automatic Subcollection Membership Sync (for newly joined teammates) ---
    suspend fun syncSubcollectionMemberUids(
        project: Project,
        tasks: List<SprintTask>,
        files: List<ProjectFile>,
        ledger: List<LedgerEntry> = emptyList(),
        compliance: List<ComplianceItem> = emptyList(),
        brainDumps: List<BrainDumpItem> = emptyList()
    ) {
        val uid = auth.currentUser?.uid ?: return
        val role = project.roleFor(uid)
        if (role != ProjectRole.OWNER && role != ProjectRole.ADMIN) return
        val expectedSet = project.memberUids.toSet()

        val staleTasks = tasks.filter { it.memberUids.toSet() != expectedSet }
        val staleFiles = files.filter { it.memberUids.toSet() != expectedSet }
        val staleLedger = ledger.filter { it.memberUids.toSet() != expectedSet }
        val staleCompliance = compliance.filter { it.memberUids.toSet() != expectedSet }
        val staleDumps = brainDumps.filter { it.memberUids.toSet() != expectedSet }

        if (staleTasks.isEmpty() && staleFiles.isEmpty() &&
            staleLedger.isEmpty() && staleCompliance.isEmpty() && staleDumps.isEmpty()
        ) return

        try {
            val batch = db.batch()
            val payload = mapOf(
                "memberUids" to project.memberUids,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            staleTasks.take(80).forEach { item ->
                batch.update(db.collection("projects").document(project.id).collection("tasks").document(item.id), payload)
            }
            staleFiles.take(80).forEach { item ->
                batch.update(db.collection("projects").document(project.id).collection("files").document(item.id), payload)
            }
            staleLedger.take(80).forEach { item ->
                batch.update(db.collection("projects").document(project.id).collection("ledger").document(item.id), payload)
            }
            staleCompliance.take(80).forEach { item ->
                batch.update(db.collection("projects").document(project.id).collection("compliance").document(item.id), payload)
            }
            staleDumps.take(50).forEach { item ->
                batch.update(db.collection("projects").document(project.id).collection("brain_dumps").document(item.id), payload)
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/sync")
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    companion object {
        fun normalizeInviteCode(raw: String): String =
            raw.uppercase().filter { it.isLetterOrDigit() }.take(12)

        fun inviteCodeCandidates(raw: String): List<String> {
            val primary = normalizeInviteCode(raw)
            if (primary.isEmpty()) return emptyList()
            val list = linkedSetOf(primary)
            if (primary.any { it == '0' || it == '1' || it == 'O' || it == 'I' }) {
                list.add(primary.replace('0', 'O').replace('1', 'I'))
                list.add(primary.replace('O', '0').replace('I', '1'))
                list.add(primary.replace('0', 'D').replace('1', 'L'))
            }
            return list.toList()
        }
    }
}
