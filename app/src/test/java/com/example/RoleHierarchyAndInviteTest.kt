package com.example

import com.example.data.firebase.ProjectRepository
import com.example.data.model.ActiveFocusPresence
import com.example.data.model.CustomRole
import com.example.data.model.EnergyLevel
import com.example.data.model.Project
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleHierarchyAndInviteTest {

    @Test
    fun inviteCodeNormalizationStripsFormattingAndHandlesConfusables() {
        assertEquals("K7M4P9", ProjectRepository.normalizeInviteCode("  k7m-4p9  "))
        val candidates = ProjectRepository.inviteCodeCandidates("k0m1p9")
        assertTrue(candidates.contains("K0M1P9"))
        assertTrue(candidates.contains("KOMIP9"))
    }

    @Test
    fun numericRankHierarchyPreventsLowerOrEqualRankModification() {
        val qaLead = CustomRole(
            id = "QA_LEAD",
            name = "QA Lead",
            rank = 70,
            baseTier = ProjectRole.ADMIN.name,
            canEditTasks = true,
            canDeleteAnyTask = true,
            canManageOps = true,
            canManageMembers = true
        )
        val dev = CustomRole(
            id = "DEV",
            name = "Developer",
            rank = 50,
            baseTier = ProjectRole.EDITOR.name,
            canEditTasks = true
        )
        val project = Project(
            id = "p1",
            ownerId = "owner",
            memberUids = listOf("owner", "lead1", "lead2", "dev1"),
            roles = mapOf(
                "owner" to ProjectRole.OWNER.name,
                "lead1" to ProjectRole.ADMIN.name,
                "lead2" to ProjectRole.ADMIN.name,
                "dev1" to ProjectRole.EDITOR.name
            ),
            customRoles = listOf(qaLead, dev),
            memberRoleIds = mapOf(
                "owner" to ProjectRole.OWNER.name,
                "lead1" to "QA_LEAD",
                "lead2" to "QA_LEAD",
                "dev1" to "DEV"
            )
        )

        assertTrue(project.canOutrank("owner", "lead1"))
        assertTrue(project.canOutrank("lead1", "dev1"))
        assertFalse(project.canOutrank("lead1", "lead2"))
        assertFalse(project.canOutrank("dev1", "lead1"))
        assertFalse(project.canOutrank("lead1", "owner"))
        assertTrue(project.customRoleFor("lead1").canManageOps)
        assertFalse(project.customRoleFor("dev1").canManageOps)
    }

    @Test
    fun orgChartReportingDetectsCyclesAndEnforcesTaskPermissions() {
        val lead = CustomRole(
            id = "LEAD",
            name = "Tech Lead",
            rank = 65,
            baseTier = ProjectRole.EDITOR.name,
            canEditTasks = true,
            canDeleteAnyTask = true
        )
        val project = Project(
            id = "p1",
            ownerId = "owner",
            memberUids = listOf("owner", "lead", "dev"),
            roles = mapOf(
                "owner" to ProjectRole.OWNER.name,
                "lead" to ProjectRole.EDITOR.name,
                "dev" to ProjectRole.EDITOR.name
            ),
            customRoles = listOf(lead),
            memberRoleIds = mapOf(
                "owner" to ProjectRole.OWNER.name,
                "lead" to "LEAD",
                "dev" to ProjectRole.EDITOR.name
            ),
            reportsTo = mapOf(
                "lead" to "owner",
                "dev" to "lead"
            )
        )

        assertTrue(project.isSupervisorOf("owner", "dev"))
        assertTrue(project.isSupervisorOf("lead", "dev"))
        assertTrue(project.wouldCreateReportingCycle("owner", "dev"))
        assertFalse(project.wouldCreateReportingCycle("dev", "owner"))

        assertTrue(project.canAssignTaskTo("lead", "dev"))
        assertFalse(project.canAssignTaskTo("dev", "lead"))
        assertTrue(project.canAssignTaskTo("dev", "dev"))

        assertTrue(project.canDeleteTask("lead", "dev"))
        assertFalse(project.canDeleteTask("dev", "lead"))
        assertTrue(project.canDeleteTask("dev", "dev"))
    }

    @Test
    fun neurodivergentMicroStepAndBodyDoublingTtlBehaveDeterministically() {
        val task = SprintTask(
            id = "t1",
            title = "Ship DPDP Consent Banner",
            energyLevel = EnergyLevel.QUICK_WIN.name,
            ifStuckPlan = "Render static English banner first",
            substeps = listOf("Add strings", "Wire DataStore flag", "Write test"),
            completedSubsteps = listOf("Add strings")
        )
        assertEquals(EnergyLevel.QUICK_WIN, task.taskEnergy)
        assertEquals("Wire DataStore flag", task.nextMicroStep)

        val now = 1_760_000_000_000L
        val project = Project(
            id = "p1",
            activeFocusSessions = mapOf(
                "fresh" to ActiveFocusPresence(uid = "fresh", userName = "Aarav", taskTitle = "Eval loop", mode = "IGNITION_2M", startedAtMs = now - 5 * 60_000L),
                "stale" to ActiveFocusPresence(uid = "stale", userName = "Meera", taskTitle = "Old session", mode = "FOCUS", startedAtMs = now - 4 * 3_600_000L)
            )
        )
        val activePeers = project.activeCoFocusPeers(nowMs = now)
        assertEquals(1, activePeers.size)
        assertEquals("Aarav", activePeers.first().userName)
    }
}
