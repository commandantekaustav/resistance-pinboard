package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProjectRole(val label: String, val description: String, val defaultRank: Int) {
    OWNER("Owner", "Full workspace, hierarchy, treasury, and deletion control", 100),
    ADMIN("Admin", "Manage settings, GitHub sync, ops, roles, and tasks", 80),
    EDITOR("Editor", "Create and update tasks, milestones, compliance, and files", 50),
    VIEWER("Viewer", "Read-only access to sprint board, ops, and files", 10);

    companion object {
        fun fromRaw(raw: String?): ProjectRole =
            entries.firstOrNull { it.name == raw } ?: VIEWER
    }
}

/**
 * Cognitive Energy / Spoon routing based on Interest-Based Nervous System (Dodson)
 * and Spoon Theory — lets teammates match tasks to their current neurochemical state.
 */
enum class EnergyLevel(val label: String, val shortBadge: String, val guidance: String) {
    QUICK_WIN("Quick Win", "QUICK · ≤10m", "Low executive friction — ideal for low-energy initiation"),
    FLOW("Steady Flow", "FLOW", "Clear execution — structured engineering or ops work"),
    DEEP_WORK("Deep Synthesis", "DEEP", "High cognitive load — architecture, research, or model tuning");

    companion object {
        fun fromRaw(raw: String?): EnergyLevel =
            entries.firstOrNull { it.name == raw } ?: FLOW
    }
}

@Keep
@IgnoreExtraProperties
data class CustomRole(
    val id: String = ProjectRole.EDITOR.name,
    val name: String = ProjectRole.EDITOR.label,
    val description: String = ProjectRole.EDITOR.description,
    val rank: Int = ProjectRole.EDITOR.defaultRank,
    val baseTier: String = ProjectRole.EDITOR.name,
    val canEditTasks: Boolean = true,
    val canDeleteAnyTask: Boolean = false,
    val canManageAllTasks: Boolean = false,
    val canManageFiles: Boolean = true,
    val canManageOps: Boolean = false,
    val canManageMembers: Boolean = false,
    val canManageRoles: Boolean = false,
    val canManageSettings: Boolean = false,
    val systemRole: Boolean = false
) {
    val tier: ProjectRole get() = ProjectRole.fromRaw(baseTier)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name.trim().take(40),
        "description" to description.trim().take(120),
        "rank" to rank.coerceIn(1, 100),
        "baseTier" to tier.name,
        "canEditTasks" to canEditTasks,
        "canDeleteAnyTask" to canDeleteAnyTask,
        "canManageAllTasks" to canManageAllTasks,
        "canManageFiles" to canManageFiles,
        "canManageOps" to canManageOps,
        "canManageMembers" to canManageMembers,
        "canManageRoles" to canManageRoles,
        "canManageSettings" to canManageSettings,
        "systemRole" to systemRole
    )

    companion object {
        fun defaultRoles(): List<CustomRole> = listOf(
            CustomRole(
                id = ProjectRole.OWNER.name,
                name = "Owner",
                description = "Founder control over workspace, treasury, compliance, and hierarchy",
                rank = 100,
                baseTier = ProjectRole.OWNER.name,
                canEditTasks = true,
                canDeleteAnyTask = true,
                canManageAllTasks = true,
                canManageFiles = true,
                canManageOps = true,
                canManageMembers = true,
                canManageRoles = true,
                canManageSettings = true,
                systemRole = true
            ),
            CustomRole(
                id = ProjectRole.ADMIN.name,
                name = "Admin",
                description = "Manage settings, runway ledger, compliance, roles, and tasks",
                rank = 80,
                baseTier = ProjectRole.ADMIN.name,
                canEditTasks = true,
                canDeleteAnyTask = true,
                canManageAllTasks = true,
                canManageFiles = true,
                canManageOps = true,
                canManageMembers = true,
                canManageRoles = true,
                canManageSettings = true,
                systemRole = true
            ),
            CustomRole(
                id = "LEAD",
                name = "Tech / Ops Lead",
                description = "Lead sprint execution, manage AI compute ops, and mentor reports",
                rank = 65,
                baseTier = ProjectRole.EDITOR.name,
                canEditTasks = true,
                canDeleteAnyTask = true,
                canManageAllTasks = true,
                canManageFiles = true,
                canManageOps = true,
                canManageMembers = true,
                canManageRoles = false,
                canManageSettings = false,
                systemRole = false
            ),
            CustomRole(
                id = ProjectRole.EDITOR.name,
                name = "Engineer / Editor",
                description = "Ship tasks, update compliance evidence, and index specs",
                rank = 50,
                baseTier = ProjectRole.EDITOR.name,
                canEditTasks = true,
                canDeleteAnyTask = false,
                canManageAllTasks = false,
                canManageFiles = true,
                canManageOps = false,
                canManageMembers = false,
                canManageRoles = false,
                canManageSettings = false,
                systemRole = true
            ),
            CustomRole(
                id = ProjectRole.VIEWER.name,
                name = "Observer / Advisor",
                description = "Read-only visibility into sprint velocity, runway, and filings",
                rank = 10,
                baseTier = ProjectRole.VIEWER.name,
                canEditTasks = false,
                canDeleteAnyTask = false,
                canManageAllTasks = false,
                canManageFiles = false,
                canManageOps = false,
                canManageMembers = false,
                canManageRoles = false,
                canManageSettings = false,
                systemRole = true
            )
        )

        fun forBaseRole(role: ProjectRole): CustomRole =
            defaultRoles().first { it.id == role.name }
    }
}

enum class TaskStatus(val label: String) {
    TODO("To Do"),
    IN_PROGRESS("Doing"),
    DONE("Done");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

// Permission helper for task completion:
// - Workspace Owner/CEO is unrestricted across the workspace.
// - Any subtree root (ancestor in `reportsTo`) is unrestricted within their own subtree.
// - Assigned member can always complete their own task.
// - Upward-delegated tasks grant task-scoped authority to the requester (`upwardRequesterUid`) for this task only.
// - Unassigned tasks fall back to `canModifyTask`.
fun Project.canCompleteTask(actorUid: String, task: SprintTask): Boolean {
    if (actorUid.isBlank()) return false
    if (actorUid == ownerId) return true
    if (task.assigneeUid.isNotBlank()) {
        if (actorUid == task.assigneeUid) return true
        if (isSupervisorOf(actorUid, task.assigneeUid)) return true
        if (task.isUpwardDelegated && task.upwardRequesterUid == actorUid) return true
        return false
    }
    return canModifyTask(actorUid, task)
}

enum class TaskPriority(val label: String) {
    LOW("Calm"),
    MEDIUM("Normal"),
    HIGH("Critical");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class FileCategory(val label: String) {
    CODE("Code"),
    DOC("Doc"),
    DESIGN("Design"),
    SPEC("Spec"),
    LINK("Link");

    companion object {
        fun fromRaw(raw: String?): FileCategory =
            entries.firstOrNull { it.name == raw } ?: DOC
    }
}

enum class CurrencyCode(val symbol: String, val label: String) {
    INR("₹", "INR (₹)"),
    USD("$", "USD ($)");

    companion object {
        fun fromRaw(raw: String?): CurrencyCode =
            entries.firstOrNull { it.name == raw } ?: INR
    }
}

enum class LedgerCategory(
    val label: String,
    val shortCode: String,
    val isCreditPool: Boolean,
    val isInflow: Boolean,
    val isAiCompute: Boolean
) {
    LLM_API("LLM & API Tokens", "LLM/API", isCreditPool = false, isInflow = false, isAiCompute = true),
    GPU_COMPUTE("GPU & Training Compute", "GPU", isCreditPool = false, isInflow = false, isAiCompute = true),
    SAAS_INFRA("Cloud & SaaS Infra", "INFRA", isCreditPool = false, isInflow = false, isAiCompute = false),
    CONTRACTOR_LEGAL("Contractors, CA & Legal", "OPS/LEGAL", isCreditPool = false, isInflow = false, isAiCompute = false),
    CLOUD_CREDIT("Cloud / AI Credit Grant", "CREDITS", isCreditPool = true, isInflow = true, isAiCompute = true),
    REVENUE_GRANT("Revenue / Startup Grant", "INFLOW", isCreditPool = false, isInflow = true, isAiCompute = false);

    companion object {
        fun fromRaw(raw: String?): LedgerCategory =
            entries.firstOrNull { it.name == raw } ?: LLM_API
    }
}

enum class CompliancePillar(val label: String, val shortTag: String) {
    DPDP_AI("DPDP Act & AI Governance", "DPDP · AI"),
    MCA_ROC("MCA & ROC Filings", "MCA · ROC"),
    DPIIT_IP("DPIIT & IP Assignment", "DPIIT · IP"),
    GST_TDS("GST, LUT & TDS Tax", "GST · TDS");

    companion object {
        fun fromRaw(raw: String?): CompliancePillar =
            entries.firstOrNull { it.name == raw } ?: DPDP_AI
    }
}

enum class ComplianceStatus(val label: String) {
    PENDING("Pending"),
    IN_REVIEW("In Review"),
    COMPLIANT("Compliant");

    companion object {
        fun fromRaw(raw: String?): ComplianceStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

/**
 * Lightweight ambient body-doubling presence record stored inside Project.activeFocusSessions.
 */
@Keep
@IgnoreExtraProperties
data class ActiveFocusPresence(
    val uid: String = "",
    val userName: String = "",
    val taskTitle: String = "",
    val mode: String = "FOCUS", // "IGNITION_2M" or "FOCUS"
    val startedAtMs: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "uid" to uid.take(128),
        "userName" to userName.trim().take(60),
        "taskTitle" to taskTitle.trim().take(120),
        "mode" to if (mode == "IGNITION_2M") "IGNITION_2M" else "FOCUS",
        "startedAtMs" to startedAtMs.coerceAtLeast(0L)
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val focusMinutes: Long = 25L,
    val reminderIntervalMinutes: Long = 60L,
    val calmModeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Denormalized authorization index written to the project document by Owner/Admin
 * clients. Firestore rules use these fields to enforce rank without scanning the
 * customRoles list on every request.
 */
data class ProjectAuthorizationIndex(
    val memberRanks: Map<String, Int>,
    val taskEditorUids: List<String>,
    val taskManagerUids: List<String>,
    val taskDeleterUids: List<String>,
    val memberAncestors: Map<String, List<String>> = emptyMap()
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "memberRanks" to memberRanks,
        "taskEditorUids" to taskEditorUids,
        "taskManagerUids" to taskManagerUids,
        "taskDeleterUids" to taskDeleterUids,
        "memberAncestors" to memberAncestors
    )
}

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val sprintName: String = "Sprint 1",
    val sprintDeadlineMs: Long = 0L,
    val githubOwner: String = "",
    val githubRepo: String = "",
    val inviteCode: String = "",
    val webhookUrl: String = "",
    val memberUids: List<String> = emptyList(),
    val roles: Map<String, String> = emptyMap(),
    val memberNames: Map<String, String> = emptyMap(),
    val milestoneEmails: List<String> = emptyList(),
    val customRoles: List<CustomRole> = emptyList(),
    val memberRoleIds: Map<String, String> = emptyMap(),
    val reportsTo: Map<String, String> = emptyMap(),
    // Denormalized authorization index. Owner/Admin clients keep this in sync so
    // Firestore rules can enforce rank without scanning the customRoles list.
    val memberRanks: Map<String, Int> = emptyMap(),
    val taskEditorUids: List<String> = emptyList(),
    val taskManagerUids: List<String> = emptyList(),
    val taskDeleterUids: List<String> = emptyList(),
    val memberAncestors: Map<String, List<String>> = emptyMap(),
    val defaultJoinRoleId: String = ProjectRole.EDITOR.name,
    val cashReserveInr: Double = 0.0,
    val usdToInrRate: Double = 84.5,
    val shippedMomentumCount: Long = 0L,
    val activeFocusSessions: Map<String, ActiveFocusPresence> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleFor(uid: String): ProjectRole {
        if (uid == ownerId) return ProjectRole.OWNER
        val custom = customRoleFor(uid)
        return custom.tier
    }

    fun effectiveCustomRoles(): List<CustomRole> {
        val defaults = CustomRole.defaultRoles().associateBy { it.id }.toMutableMap()
        customRoles.forEach { role ->
            if (role.id.isNotBlank() && role.id != ProjectRole.OWNER.name) {
                defaults[role.id] = role
            }
        }
        return defaults.values.sortedByDescending { it.rank }
    }

    fun customRoleFor(uid: String): CustomRole {
        if (uid == ownerId) return CustomRole.forBaseRole(ProjectRole.OWNER)
        val roleId = memberRoleIds[uid] ?: roles[uid]
        val all = effectiveCustomRoles()
        return all.firstOrNull { it.id == roleId }
            ?: CustomRole.forBaseRole(ProjectRole.fromRaw(roles[uid]))
    }

    fun rankFor(uid: String): Int = customRoleFor(uid).rank

    fun canOutrank(actorUid: String, targetUid: String): Boolean {
        if (actorUid == targetUid) return false
        if (targetUid == ownerId) return false
        if (actorUid == ownerId) return true
        return rankFor(actorUid) > rankFor(targetUid)
    }

    fun isSupervisorOf(supervisorUid: String, targetUid: String): Boolean {
        if (supervisorUid.isBlank() || targetUid.isBlank() || supervisorUid == targetUid) return false
        var current: String? = reportsTo[targetUid]
        val visited = mutableSetOf<String>()
        while (!current.isNullOrBlank() && visited.add(current)) {
            if (current == supervisorUid) return true
            current = reportsTo[current]
        }
        return false
    }

    fun wouldCreateReportingCycle(memberUid: String, proposedSupervisorUid: String): Boolean {
        if (memberUid == proposedSupervisorUid) return true
        return isSupervisorOf(memberUid, proposedSupervisorUid)
    }

    fun canAssignTaskTo(actorUid: String, assigneeUid: String): Boolean {
        if (assigneeUid.isBlank() || actorUid == assigneeUid) return true
        if (actorUid == ownerId) return true
        return rankFor(actorUid) >= rankFor(assigneeUid) || isSupervisorOf(actorUid, assigneeUid)
    }

    /**
     * Hierarchy-aware task edit/close check. Owners and Admins are unrestricted.
     * Everyone else may modify a task they created, a task assigned to them, a
     * report's task, or (with canManageAllTasks) any task at or below their rank.
     */
    fun canModifyTask(actorUid: String, task: SprintTask): Boolean {
        if (actorUid.isBlank()) return false
        if (actorUid == ownerId) return true
        val actorRole = customRoleFor(actorUid)
        if (actorRole.tier == ProjectRole.ADMIN) return true
        if (!actorRole.canEditTasks || actorRole.tier == ProjectRole.VIEWER) return false
        if (task.creatorId == actorUid || task.assigneeUid == actorUid) return true
        // Direct supervisor of the creator or assignee (mirrors the Firestore rule).
        if (reportsTo[task.creatorId] == actorUid || reportsTo[task.assigneeUid] == actorUid) return true
        if (!actorRole.canManageAllTasks) return false
        val actorRank = actorRole.rank
        val creatorRank = if (task.creatorId.isBlank()) 0 else rankFor(task.creatorId)
        val assigneeRank = if (task.assigneeUid.isBlank()) 0 else rankFor(task.assigneeUid)
        return actorRank >= creatorRank && actorRank >= assigneeRank
    }

    fun canDeleteTask(actorUid: String, taskCreatorUid: String): Boolean {
        if (actorUid == ownerId || actorUid == taskCreatorUid) return true
        val actorRole = customRoleFor(actorUid)
        if (actorRole.tier == ProjectRole.ADMIN) return true
        if (!actorRole.canDeleteAnyTask) return false
        return rankFor(actorUid) >= rankFor(taskCreatorUid) || isSupervisorOf(actorUid, taskCreatorUid)
    }

    fun authorizationIndex(): ProjectAuthorizationIndex {
        val ranks = linkedMapOf<String, Int>()
        val editors = linkedSetOf<String>()
        val managers = linkedSetOf<String>()
        val deleters = linkedSetOf<String>()
        memberUids.forEach { uid ->
            val role = customRoleFor(uid)
            ranks[uid] = role.rank
            val unrestricted = uid == ownerId || role.tier == ProjectRole.ADMIN
            if (unrestricted || (role.canEditTasks && role.tier != ProjectRole.VIEWER)) editors += uid
            if (unrestricted || role.canManageAllTasks) managers += uid
            if (unrestricted || role.canDeleteAnyTask) deleters += uid
        }
        return ProjectAuthorizationIndex(
            memberRanks = ranks,
            taskEditorUids = editors.toList(),
            taskManagerUids = managers.toList(),
            taskDeleterUids = deleters.toList(),
            memberAncestors = com.example.domain.HierarchyApprovalEngine.buildMemberAncestors(this)
        )
    }

    fun defaultJoinRole(): CustomRole {
        val candidate = effectiveCustomRoles().firstOrNull { it.id == defaultJoinRoleId }
        return if (candidate != null && candidate.tier in setOf(ProjectRole.EDITOR, ProjectRole.VIEWER)) {
            candidate
        } else {
            CustomRole.forBaseRole(ProjectRole.EDITOR)
        }
    }

    fun activeCoFocusPeers(nowMs: Long = System.currentTimeMillis()): List<ActiveFocusPresence> {
        val maxAgeMs = 2 * 3_600_000L // 2-hour TTL prevents stale ghost sessions
        return activeFocusSessions.values
            .filter { it.uid.isNotBlank() && it.startedAtMs > 0L && (nowMs - it.startedAtMs) <= maxAgeMs }
            .sortedByDescending { it.startedAtMs }
    }

    fun hasGitHubRepo(): Boolean = githubOwner.isNotBlank() && githubRepo.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class SprintTask(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val creatorId: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = TaskStatus.TODO.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val energyLevel: String = EnergyLevel.FLOW.name,
    val ifStuckPlan: String = "",
    val assigneeUid: String = "",
    val assigneeName: String = "",
    val dueDateMs: Long = 0L,
    val estimateMinutes: Long = 25L,
    val milestone: Boolean = false,
    val focused: Boolean = false,
    val substeps: List<String> = emptyList(),
    val completedSubsteps: List<String> = emptyList(),
    val githubIssueNumber: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val stakeholderUids: List<String> = emptyList(),
    val upwardRequesterUid: String = "",
    val isUpwardDelegated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val taskStatus: TaskStatus get() = TaskStatus.fromRaw(status)
    val taskPriority: TaskPriority get() = TaskPriority.fromRaw(priority)
    val taskEnergy: EnergyLevel get() = EnergyLevel.fromRaw(energyLevel)
    val nextMicroStep: String?
        get() = substeps.firstOrNull { it !in completedSubsteps }
}

/**
 * Effective focus block duration in minutes for this task, falling back to [fallbackMinutes]
 * only when [SprintTask.estimateMinutes] is unset or non-positive.
 */
fun SprintTask.effectiveDurationMinutes(fallbackMinutes: Int = 25): Int {
    val raw = estimateMinutes.toInt()
    return if (raw > 0) raw.coerceIn(1, 240) else fallbackMinutes.coerceIn(5, 90)
}

/**
 * Resolves the active Focus Now task using the exact priority order rendered on FocusDashboardScreen:
 * 1. Pinned (`focused == true`) open task matching [selectedEnergyFilter]
 * 2. First open task matching [selectedEnergyFilter]
 * 3. First open task overall when [selectedEnergyFilter] is null
 */
fun List<SprintTask>.resolveActiveFocusTask(selectedEnergyFilter: EnergyLevel? = null): SprintTask? {
    val openTasks = filter { it.taskStatus != TaskStatus.DONE }
    val energyFilteredOpen = if (selectedEnergyFilter == null) {
        openTasks
    } else {
        openTasks.filter { it.taskEnergy == selectedEnergyFilter }
    }
    return energyFilteredOpen.firstOrNull { it.focused }
        ?: energyFilteredOpen.firstOrNull()
        ?: if (selectedEnergyFilter == null) openTasks.firstOrNull() else null
}

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val creatorId: String = "",
    val name: String = "",
    val path: String = "",
    val fileType: String = FileCategory.DOC.name,
    val url: String = "",
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val category: FileCategory get() = FileCategory.fromRaw(fileType)
}

/**
 * Working-memory offload item ("Parking Lot") — <3s capture with zero required metadata.
 */
@Keep
@IgnoreExtraProperties
data class BrainDumpItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val text: String = "",
    val triaged: Boolean = false,
    val triagedTo: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Bootstrapped AI Startup Ledger entry supporting INR/USD, recurring burn, cloud credit pools,
 * Indian TDS (Sec 194J / 194C), GST ITC, and MSME 45-Day (Sec 43B(h)) tracking.
 */
@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val creatorId: String = "",
    val title: String = "",
    val category: String = LedgerCategory.LLM_API.name,
    val amount: Double = 0.0,
    val currency: String = CurrencyCode.INR.name,
    val recurringMonthly: Boolean = true,
    val creditRemaining: Double = 0.0,
    val expiryDateMs: Long = 0L,
    val tdsApplicable: Boolean = false,
    val tdsRatePercent: Double = 0.0,
    val gstIncluded: Boolean = false,
    val msmeVendor: Boolean = false,
    val vendorInvoiceMs: Long = 0L,
    val paid: Boolean = true,
    val notes: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val ledgerCategory: LedgerCategory get() = LedgerCategory.fromRaw(category)
    val currencyCode: CurrencyCode get() = CurrencyCode.fromRaw(currency)
}

/**
 * Indian AI Startup Statutory & Data Governance compliance item.
 */
@Keep
@IgnoreExtraProperties
data class ComplianceItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val creatorId: String = "",
    val title: String = "",
    val pillar: String = CompliancePillar.DPDP_AI.name,
    val status: String = ComplianceStatus.PENDING.name,
    val mandatoryStage: String = "Day-1",
    val dueDateMs: Long = 0L,
    val assigneeUid: String = "",
    val assigneeName: String = "",
    val evidenceUrl: String = "",
    val notes: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val compliancePillar: CompliancePillar get() = CompliancePillar.fromRaw(pillar)
    val complianceStatus: ComplianceStatus get() = ComplianceStatus.fromRaw(status)
}

data class MilestoneEmailDraft(
    val projectName: String,
    val sprintName: String,
    val milestoneTitle: String,
    val completionPercent: Int,
    val recipients: List<String>,
    val subject: String,
    val body: String,
    val webhookDispatched: Boolean = false,
    val webhookStatusNote: String? = null
)

/**
 * Cross-subtree or upward task-assignment request stored under
 * `projects/{projectId}/task_requests/{requestId}`.
 */
@Keep
@IgnoreExtraProperties
data class TaskAssignmentRequest(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val category: String = "CROSS_SUBTREE",
    val requesterUid: String = "",
    val assigneeUid: String = "",
    val approverManagerUid: String = "",
    val commonAncestorUid: String = "",
    val title: String = "",
    val description: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDateMs: Long = 0L,
    val managerDecision: String = "PENDING",
    val ancestorDecision: String = "PENDING",
    val assigneeDecision: String = "PENDING",
    val effectiveStatus: String = "PENDING",
    val stakeholderUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Schedule postponement/preponement request routed to the Workspace Owner.
 */
@Keep
@IgnoreExtraProperties
data class ScheduleChangeRequest(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val taskId: String = "",
    val requesterUid: String = "",
    val ownerUid: String = "",
    val kind: String = "POSTPONE",
    val priority: String = TaskPriority.MEDIUM.name,
    val proposedDueDateMs: Long = 0L,
    val reason: String = "",
    val status: String = "PENDING_OWNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Zero-cost stakeholder notification stored under `projects/{projectId}/notifications/{notifId}`.
 */
@Keep
@IgnoreExtraProperties
data class WorkspaceNotification(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val taskId: String = "",
    val eventType: String = "TASK_UPDATE",
    val title: String = "",
    val body: String = "",
    val recipientUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
