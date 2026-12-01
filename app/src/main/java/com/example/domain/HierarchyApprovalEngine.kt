package com.example.domain

import com.example.data.model.Project
import com.example.data.model.TaskPriority

enum class AssignmentCategory {
    DIRECT,
    CROSS_SUBTREE,
    UPWARD_REQUEST
}

enum class ApprovalDecision {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): ApprovalDecision =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ScheduleChangeKind {
    POSTPONE,
    PREPONE;

    companion object {
        fun fromRaw(raw: String?): ScheduleChangeKind =
            entries.firstOrNull { it.name == raw } ?: POSTPONE
    }
}

data class AssignmentRoute(
    val category: AssignmentCategory,
    val requesterUid: String,
    val assigneeUid: String,
    val approverManagerUid: String = "",
    val commonAncestorUid: String = "",
    val stakeholderUids: List<String> = emptyList()
)

object HierarchyApprovalEngine {

    /**
     * Returns the ordered chain of ancestors for [uid] walking up `reportsTo`,
     * cycle-guarded and terminated at `project.ownerId` when reachable or as fallback root.
     */
    fun ancestorsOf(project: Project, uid: String): List<String> {
        if (uid.isBlank() || uid == project.ownerId) return emptyList()
        val chain = mutableListOf<String>()
        val visited = mutableSetOf(uid)
        var current: String? = project.reportsTo[uid]
        while (!current.isNullOrBlank() && visited.add(current) && chain.size < 25) {
            chain += current
            if (current == project.ownerId) break
            current = project.reportsTo[current]
        }
        if (project.ownerId.isNotBlank() && project.ownerId !in chain) {
            chain += project.ownerId
        }
        return chain
    }

    /**
     * Owner/CEO is the global root (unrestricted across the workspace).
     * Any other member is a subtree root for every descendant in their `reportsTo` subtree.
     */
    fun isSubtreeRootOf(project: Project, rootUid: String, targetUid: String): Boolean {
        if (rootUid.isBlank() || targetUid.isBlank() || rootUid == targetUid) return false
        if (rootUid == project.ownerId) return true
        return project.isSupervisorOf(rootUid, targetUid)
    }

    /**
     * Lowest common ancestor (W) of [uidA] and [uidB] in `reportsTo`, falling back to `ownerId`.
     */
    fun lowestCommonAncestor(project: Project, uidA: String, uidB: String): String {
        if (uidA.isBlank() || uidB.isBlank()) return project.ownerId
        if (uidA == project.ownerId || uidB == project.ownerId) return project.ownerId
        val pathA = (listOf(uidA) + ancestorsOf(project, uidA)).toSet()
        val pathB = listOf(uidB) + ancestorsOf(project, uidB)
        return pathB.firstOrNull { it in pathA } ?: project.ownerId
    }

    /**
     * Classifies an assignment from [requesterUid] (U) to [assigneeUid] (V):
     * 1. DIRECT: U is Owner, U == V, or V is inside U's subtree.
     * 2. UPWARD_REQUEST: V is an ancestor of U; V accepts/rejects directly and grants
     *    task-scoped authority to U for this task only.
     * 3. CROSS_SUBTREE: U and V are in different subtrees; requires approval by V's
     *    immediate manager (X) or the common ancestor (W).
     */
    fun classifyAssignment(
        project: Project,
        requesterUid: String,
        assigneeUid: String
    ): AssignmentRoute {
        if (assigneeUid.isBlank() || requesterUid == assigneeUid || requesterUid == project.ownerId) {
            return AssignmentRoute(
                category = AssignmentCategory.DIRECT,
                requesterUid = requesterUid,
                assigneeUid = assigneeUid,
                stakeholderUids = listOf(requesterUid, assigneeUid).filter { it.isNotBlank() }.distinct()
            )
        }
        if (isSubtreeRootOf(project, requesterUid, assigneeUid)) {
            return AssignmentRoute(
                category = AssignmentCategory.DIRECT,
                requesterUid = requesterUid,
                assigneeUid = assigneeUid,
                stakeholderUids = listOf(requesterUid, assigneeUid).distinct()
            )
        }
        if (isSubtreeRootOf(project, assigneeUid, requesterUid)) {
            return AssignmentRoute(
                category = AssignmentCategory.UPWARD_REQUEST,
                requesterUid = requesterUid,
                assigneeUid = assigneeUid,
                approverManagerUid = assigneeUid,
                commonAncestorUid = assigneeUid,
                stakeholderUids = listOf(requesterUid, assigneeUid).distinct()
            )
        }
        val immediateManagerX = project.reportsTo[assigneeUid]?.takeIf { it.isNotBlank() } ?: project.ownerId
        val commonAncestorW = lowestCommonAncestor(project, requesterUid, assigneeUid)
        return AssignmentRoute(
            category = AssignmentCategory.CROSS_SUBTREE,
            requesterUid = requesterUid,
            assigneeUid = assigneeUid,
            approverManagerUid = immediateManagerX,
            commonAncestorUid = commonAncestorW,
            stakeholderUids = listOf(requesterUid, assigneeUid, immediateManagerX, commonAncestorW)
                .filter { it.isNotBlank() }
                .distinct()
        )
    }

    /**
     * Resolves cross-subtree approval between immediate manager X and common ancestor W.
     * During any disagreement (or whenever W decides), common ancestor W takes the final decision.
     */
    fun resolveCrossSubtreeDecision(
        managerDecision: ApprovalDecision,
        ancestorDecision: ApprovalDecision
    ): ApprovalDecision {
        if (ancestorDecision != ApprovalDecision.PENDING) return ancestorDecision
        return managerDecision
    }

    /**
     * Postponement or preponement requests depend on priority and always require Workspace Owner approval.
     */
    fun requiresOwnerApprovalForScheduleChange(priority: TaskPriority): Boolean {
        return priority in setOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH)
    }

    fun canApproveScheduleChange(project: Project, actorUid: String): Boolean =
        actorUid.isNotBlank() && actorUid == project.ownerId

    /**
     * Builds the denormalized `memberAncestors` map written into the project document so
     * Firestore Security Rules can verify subtree membership in O(1) without loops.
     */
    fun buildMemberAncestors(project: Project): Map<String, List<String>> {
        val result = linkedMapOf<String, List<String>>()
        project.memberUids.forEach { uid ->
            if (uid.isNotBlank()) {
                result[uid] = ancestorsOf(project, uid)
            }
        }
        return result
    }
}
