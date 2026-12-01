package com.example

import com.example.data.model.Project
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import com.example.data.model.canCompleteTask
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectPermissionTest {

    private val ownerUid = "owner_1"
    private val creatorUid = "creator_2"
    private val assigneeUid = "assignee_3"
    private val otherEditorUid = "editor_4"

    private val project = Project(
        id = "proj_1",
        ownerId = ownerUid,
        memberUids = listOf(ownerUid, creatorUid, assigneeUid, otherEditorUid),
        roles = mapOf(
            ownerUid to ProjectRole.OWNER.name,
            creatorUid to ProjectRole.EDITOR.name,
            assigneeUid to ProjectRole.EDITOR.name,
            otherEditorUid to ProjectRole.EDITOR.name
        ),
        memberRanks = mapOf(
            ownerUid to 100,
            creatorUid to 65,
            assigneeUid to 50,
            otherEditorUid to 50
        ),
        reportsTo = mapOf(
            assigneeUid to creatorUid
        ),
        taskManagerUids = listOf(ownerUid, creatorUid)
    )

    @Test
    fun ownerAssigneeAndSubtreeRootCanCompleteAssignedTask_whileOutsideEditorsCannot() {
        val assignedTask = SprintTask(
            id = "t1",
            projectId = "proj_1",
            creatorId = creatorUid,
            assigneeUid = assigneeUid,
            title = "Ship feature"
        )

        assertTrue(project.canCompleteTask(ownerUid, assignedTask))
        assertTrue(project.canCompleteTask(assigneeUid, assignedTask))
        // Subtree root (direct supervisor in reportsTo) is unrestricted within their subtree
        assertTrue(project.canCompleteTask(creatorUid, assignedTask))
        // Outside editor in a different branch cannot complete
        assertFalse(project.canCompleteTask(otherEditorUid, assignedTask))
    }

    @Test
    fun unassignedTaskFallsBackToCanModifyTask() {
        val unassignedTask = SprintTask(
            id = "t2",
            projectId = "proj_1",
            creatorId = creatorUid,
            assigneeUid = "",
            title = "Unassigned step"
        )

        assertTrue(project.canCompleteTask(ownerUid, unassignedTask))
        assertTrue(project.canCompleteTask(creatorUid, unassignedTask))
        assertFalse(project.canCompleteTask(otherEditorUid, unassignedTask))
    }
}
