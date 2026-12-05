package com.example

import com.example.data.model.EnergyLevel
import com.example.data.model.SprintTask
import com.example.data.model.TaskStatus
import com.example.viewmodel.FocusTimerSelectionTracker
import com.example.viewmodel.FocusTimerState
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTimerSyncTest {

    @Test
    fun selectingTenMinuteTaskSyncsIdleTimerTo600SecondsInsteadOf15MinDefault() {
        val tracker = FocusTimerSelectionTracker()
        val initial = FocusTimerState(totalSeconds = 15 * 60, remainingSeconds = 15 * 60)
        val tenMinTask = SprintTask(
            id = "task-10m",
            title = "Quick triage",
            status = TaskStatus.TODO.name,
            energyLevel = EnergyLevel.QUICK_WIN.name,
            estimateMinutes = 10L,
            focused = true
        )

        val updated = tracker.onSelectionSnapshot(
            current = initial,
            tasks = listOf(tenMinTask),
            energyFilter = null,
            defaultFocusMinutes = 15
        )

        assertEquals(600, updated.totalSeconds)
        assertEquals(600, updated.remainingSeconds)
        assertEquals("10:00", updated.formattedClock)
    }

    @Test
    fun switchingActiveTaskByPinOrEnergyFilterSyncsTimerWhileIdle() {
        val tracker = FocusTimerSelectionTracker()
        val flowTask = SprintTask(
            id = "task-25m",
            title = "Flow feature",
            status = TaskStatus.IN_PROGRESS.name,
            energyLevel = EnergyLevel.FLOW.name,
            estimateMinutes = 25L,
            focused = true
        )
        val quickTask = SprintTask(
            id = "task-10m",
            title = "Quick win",
            status = TaskStatus.TODO.name,
            energyLevel = EnergyLevel.QUICK_WIN.name,
            estimateMinutes = 10L,
            focused = false
        )
        val deepTask = SprintTask(
            id = "task-60m",
            title = "Architecture review",
            status = TaskStatus.TODO.name,
            energyLevel = EnergyLevel.DEEP_WORK.name,
            estimateMinutes = 60L,
            focused = false
        )
        val tasks = listOf(flowTask, quickTask, deepTask)

        val state25 = tracker.onSelectionSnapshot(
            current = FocusTimerState(),
            tasks = tasks,
            energyFilter = null,
            defaultFocusMinutes = 15
        )
        assertEquals(1500, state25.totalSeconds)
        assertEquals("25:00", state25.formattedClock)

        val state10 = tracker.onSelectionSnapshot(
            current = state25,
            tasks = tasks,
            energyFilter = EnergyLevel.QUICK_WIN,
            defaultFocusMinutes = 15
        )
        assertEquals(600, state10.totalSeconds)
        assertEquals(600, state10.remainingSeconds)
        assertEquals("10:00", state10.formattedClock)

        val state60 = tracker.onExplicitTaskPinned(
            current = state10,
            task = deepTask,
            defaultFocusMinutes = 15
        )
        assertEquals(3600, state60.totalSeconds)
        assertEquals(3600, state60.remainingSeconds)
        assertEquals("60:00", state60.formattedClock)
    }

    @Test
    fun activeRunningTimerAndTwoMinuteIgnitionAreNotOverwrittenOnTaskSwitch() {
        val tracker = FocusTimerSelectionTracker()
        val tenMinTask = SprintTask(
            id = "task-10m",
            title = "Quick win",
            status = TaskStatus.TODO.name,
            estimateMinutes = 10L,
            focused = true
        )

        val runningState = FocusTimerState(
            totalSeconds = 1500,
            remainingSeconds = 1120,
            running = true,
            isIgnitionMode = false
        )
        val afterRunningSwitch = tracker.onSelectionSnapshot(
            current = runningState,
            tasks = listOf(tenMinTask),
            energyFilter = null,
            defaultFocusMinutes = 15
        )
        assertEquals(runningState, afterRunningSwitch)

        val ignitionState = FocusTimerState(
            totalSeconds = 120,
            remainingSeconds = 95,
            running = false,
            isIgnitionMode = true
        )
        val afterIgnitionPin = tracker.onExplicitTaskPinned(
            current = ignitionState,
            task = tenMinTask,
            defaultFocusMinutes = 15
        )
        assertEquals(ignitionState, afterIgnitionPin)
    }

    @Test
    fun sameTaskUpdatePreservesPausedProgressWhileSwitchingTaskResyncs() {
        val tracker = FocusTimerSelectionTracker()
        val taskA = SprintTask(id = "task-a", title = "Task A", estimateMinutes = 25L, focused = true)
        val taskB = SprintTask(id = "task-b", title = "Task B", estimateMinutes = 10L, focused = false)

        val syncedA = tracker.onSelectionSnapshot(
            current = FocusTimerState(),
            tasks = listOf(taskA, taskB),
            energyFilter = null,
            defaultFocusMinutes = 15
        )
        assertEquals(1500, syncedA.remainingSeconds)

        // User starts and pauses mid-task, then checks off a substep on the same task
        val pausedA = syncedA.copy(remainingSeconds = 1214, running = false)
        val afterSameTaskEdit = tracker.onSelectionSnapshot(
            current = pausedA,
            tasks = listOf(taskA.copy(completedSubsteps = listOf("step 1")), taskB),
            energyFilter = null,
            defaultFocusMinutes = 15
        )
        assertEquals(1214, afterSameTaskEdit.remainingSeconds)

        // Switching to a different 10m task while paused immediately syncs to 600s
        val afterSwitchToB = tracker.onExplicitTaskPinned(
            current = afterSameTaskEdit,
            task = taskB,
            defaultFocusMinutes = 15
        )
        assertEquals(600, afterSwitchToB.totalSeconds)
        assertEquals(600, afterSwitchToB.remainingSeconds)
        assertEquals("10:00", afterSwitchToB.formattedClock)
    }
}
