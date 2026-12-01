package com.example

import com.example.data.backup.LocalVaultBackupCodec
import com.example.data.model.Project
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import com.example.data.model.TaskPriority
import com.example.data.model.canCompleteTask
import com.example.domain.ApprovalDecision
import com.example.domain.AssignmentCategory
import com.example.domain.HierarchyApprovalEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class HierarchyApprovalAndBackupTest {

    // Org tree:
    //   ceo (owner)
    //   ├── leadA
    //   │   └── devA (U)
    //   └── leadB (X)
    //       └── devB (V)
    private val ceo = "ceo_owner"
    private val leadA = "lead_a"
    private val devA = "dev_a"
    private val leadB = "lead_b"
    private val devB = "dev_b"

    private val project = Project(
        id = "proj_tree",
        ownerId = ceo,
        memberUids = listOf(ceo, leadA, devA, leadB, devB),
        roles = mapOf(
            ceo to ProjectRole.OWNER.name,
            leadA to ProjectRole.EDITOR.name,
            devA to ProjectRole.EDITOR.name,
            leadB to ProjectRole.EDITOR.name,
            devB to ProjectRole.EDITOR.name
        ),
        reportsTo = mapOf(
            leadA to ceo,
            devA to leadA,
            leadB to ceo,
            devB to leadB
        )
    )

    @Test
    fun directAssignmentAllowedForSubtreeReporteesAndOwner() {
        val leadToDev = HierarchyApprovalEngine.classifyAssignment(project, leadA, devA)
        assertEquals(AssignmentCategory.DIRECT, leadToDev.category)

        val ceoToAny = HierarchyApprovalEngine.classifyAssignment(project, ceo, devB)
        assertEquals(AssignmentCategory.DIRECT, ceoToAny.category)
    }

    @Test
    fun crossSubtreeAssignmentRoutesToImmediateManagerXAndCommonAncestorW() {
        val route = HierarchyApprovalEngine.classifyAssignment(project, devA, devB)
        assertEquals(AssignmentCategory.CROSS_SUBTREE, route.category)
        assertEquals(leadB, route.approverManagerUid) // X = immediate manager of V
        assertEquals(ceo, route.commonAncestorUid)    // W = LCA(devA, devB)
        assertTrue(route.stakeholderUids.containsAll(listOf(devA, devB, leadB, ceo)))
    }

    @Test
    fun commonAncestorWOverridesImmediateManagerXOnEveryDisagreement() {
        // X rejects, W approves -> W wins
        assertEquals(
            ApprovalDecision.APPROVED,
            HierarchyApprovalEngine.resolveCrossSubtreeDecision(
                managerDecision = ApprovalDecision.REJECTED,
                ancestorDecision = ApprovalDecision.APPROVED
            )
        )
        // X approves, W rejects -> W wins
        assertEquals(
            ApprovalDecision.REJECTED,
            HierarchyApprovalEngine.resolveCrossSubtreeDecision(
                managerDecision = ApprovalDecision.APPROVED,
                ancestorDecision = ApprovalDecision.REJECTED
            )
        )
        // Only X has acted so far -> X stands until W overrides
        assertEquals(
            ApprovalDecision.APPROVED,
            HierarchyApprovalEngine.resolveCrossSubtreeDecision(
                managerDecision = ApprovalDecision.APPROVED,
                ancestorDecision = ApprovalDecision.PENDING
            )
        )
    }

    @Test
    fun upwardAssignmentIsSeparateCategoryWithTaskScopedAuthorityOnly() {
        val route = HierarchyApprovalEngine.classifyAssignment(project, devA, leadA)
        assertEquals(AssignmentCategory.UPWARD_REQUEST, route.category)
        assertEquals(leadA, route.approverManagerUid)

        val upwardAcceptedTask = SprintTask(
            id = "task_up",
            projectId = "proj_tree",
            creatorId = devA,
            assigneeUid = leadA,
            upwardRequesterUid = devA,
            isUpwardDelegated = true,
            title = "Approve production key"
        )
        val normalLeadTask = SprintTask(
            id = "task_lead_normal",
            projectId = "proj_tree",
            creatorId = leadA,
            assigneeUid = leadA,
            title = "Lead quarterly roadmap"
        )

        // devA has scoped authority on the accepted upward task ONLY
        assertTrue(project.canCompleteTask(devA, upwardAcceptedTask))
        assertTrue(project.canCompleteTask(leadA, upwardAcceptedTask))
        // Outside that task, devA has NO authority over leadA's normal tasks
        assertFalse(project.canCompleteTask(devA, normalLeadTask))
    }

    @Test
    fun subtreeRootIsUnrestrictedInsideSubtreeOnly() {
        val devATask = SprintTask(id = "ta", projectId = "proj_tree", creatorId = devA, assigneeUid = devA)
        val devBTask = SprintTask(id = "tb", projectId = "proj_tree", creatorId = devB, assigneeUid = devB)

        assertTrue(project.canCompleteTask(leadA, devATask))
        assertFalse(project.canCompleteTask(leadA, devBTask))
        assertTrue(project.canCompleteTask(ceo, devBTask))
    }

    @Test
    fun schedulePostponeAndPreponeRequireOwnerApproval() {
        assertTrue(HierarchyApprovalEngine.requiresOwnerApprovalForScheduleChange(TaskPriority.HIGH))
        assertTrue(HierarchyApprovalEngine.canApproveScheduleChange(project, ceo))
        assertFalse(HierarchyApprovalEngine.canApproveScheduleChange(project, leadA))
        assertFalse(HierarchyApprovalEngine.canApproveScheduleChange(project, devA))
    }

    @Test
    fun localVaultBackupCodecEncryptsDecryptsAndRejectsWrongPassphrase() {
        val payload = """{"workspace":"Atisa","tasks":[{"id":"t1","status":"DONE"}]}"""
        val encrypted = LocalVaultBackupCodec.encryptSnapshot(payload, "zero-trust-pass-2026")
        assertTrue(encrypted.contains("PBKDF2-SHA256+AES-256-GCM"))
        assertFalse(encrypted.contains("Atisa"))

        val decrypted = LocalVaultBackupCodec.decryptSnapshot(encrypted, "zero-trust-pass-2026")
        assertEquals(payload, decrypted)

        assertThrows(AEADBadTagException::class.java) {
            LocalVaultBackupCodec.decryptSnapshot(encrypted, "wrong-passphrase")
        }
    }
}
