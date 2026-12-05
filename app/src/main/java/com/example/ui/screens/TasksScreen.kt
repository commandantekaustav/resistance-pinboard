package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BrainDumpItem
import com.example.data.model.EnergyLevel
import com.example.data.model.Project
import com.example.data.model.SprintTask
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.canCompleteTask
import com.example.ui.theme.AtisaHairlineCard
import com.example.viewmodel.RoleCapabilities

private enum class TaskFilter(val label: String) {
    ACTIVE("Active"),
    ALL("All"),
    QUICK_WINS("Quick ≤10m"),
    TODO("To Do"),
    IN_PROGRESS("Doing"),
    MILESTONES("Milestones"),
    DONE("Done")
}

@Composable
fun TasksScreen(
    project: Project?,
    tasks: List<SprintTask>,
    brainDumps: List<BrainDumpItem>,
    currentUserId: String,
    capabilities: RoleCapabilities,
    formatDeadline: (Long) -> String,
    onUpdateStatus: (SprintTask, TaskStatus) -> Unit,
    onToggleSubstep: (SprintTask, String) -> Unit,
    onAddSubstep: (SprintTask, String) -> Unit = { _, _ -> },
    onPinFocus: (SprintTask) -> Unit,
    onDeleteTask: (SprintTask) -> Unit,
    onTriageBrainDumpToTask: (BrainDumpItem, EnergyLevel) -> Unit,
    onTriageBrainDumpToCompliance: (BrainDumpItem) -> Unit,
    onDismissBrainDump: (BrainDumpItem) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(TaskFilter.ACTIVE) }
    var expandedTaskId by remember { mutableStateOf<String?>(null) }

    if (project == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "Create or join an Atisa workspace from Focus to manage tasks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val filtered = remember(tasks, selectedFilter) {
        when (selectedFilter) {
            TaskFilter.ACTIVE -> tasks.filter { it.taskStatus != TaskStatus.DONE }
            TaskFilter.ALL -> tasks
            TaskFilter.QUICK_WINS -> tasks.filter { it.taskEnergy == EnergyLevel.QUICK_WIN && it.taskStatus != TaskStatus.DONE }
            TaskFilter.TODO -> tasks.filter { it.taskStatus == TaskStatus.TODO }
            TaskFilter.IN_PROGRESS -> tasks.filter { it.taskStatus == TaskStatus.IN_PROGRESS }
            TaskFilter.MILESTONES -> tasks.filter { it.milestone }
            TaskFilter.DONE -> tasks.filter { it.taskStatus == TaskStatus.DONE }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Execution Board",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        if (!capabilities.canEditContent) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("Read-only", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("task_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Working-Memory Brain-Dump Triage Tray
            if (brainDumps.isNotEmpty() && capabilities.canEditContent) {
                item {
                    BrainDumpTriageTray(
                        dumps = brainDumps,
                        onConvertToTask = onTriageBrainDumpToTask,
                        onConvertToCompliance = onTriageBrainDumpToCompliance,
                        onDismiss = onDismissBrainDump
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    AtisaHairlineCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nothing in ${selectedFilter.label}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap + to scope one concrete, low-friction step with micro-actions and an if-stuck fallback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { task ->
                    val canComplete = project.canCompleteTask(currentUserId, task)
                    TaskItemCard(
                        task = task,
                        expanded = expandedTaskId == task.id,
                        deadlineLabel = formatDeadline(task.dueDateMs),
                        canEdit = capabilities.canEditContent,
                        canComplete = canComplete,
                        canDelete = capabilities.canEditContent && project.canDeleteTask(currentUserId, task.creatorId),
                        onToggleExpand = {
                            expandedTaskId = if (expandedTaskId == task.id) null else task.id
                        },
                        onCycleStatus = {
                            val next = when (task.taskStatus) {
                                TaskStatus.TODO -> TaskStatus.IN_PROGRESS
                                TaskStatus.IN_PROGRESS -> TaskStatus.DONE
                                TaskStatus.DONE -> TaskStatus.TODO
                            }
                            onUpdateStatus(task, next)
                        },
                        onToggleSubstep = { step -> onToggleSubstep(task, step) },
                        onAddSubstep = { step -> onAddSubstep(task, step) },
                        onPinFocus = { onPinFocus(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun BrainDumpTriageTray(
    dumps: List<BrainDumpItem>,
    onConvertToTask: (BrainDumpItem, EnergyLevel) -> Unit,
    onConvertToCompliance: (BrainDumpItem) -> Unit,
    onDismiss: (BrainDumpItem) -> Unit
) {
    AtisaHairlineCard(
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "PARKED THOUGHTS (${dumps.size}) — TRIAGE WITHOUT OVERWHELM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            dumps.take(5).forEachIndexed { idx, dump ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dump.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onDismiss(dump) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Dismiss parked thought", modifier = Modifier.size(16.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onConvertToTask(dump, EnergyLevel.QUICK_WIN) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("→ Quick ≤10m", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onConvertToTask(dump, EnergyLevel.FLOW) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("→ Flow Task", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onConvertToCompliance(dump) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("→ Compliance", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskItemCard(
    task: SprintTask,
    expanded: Boolean,
    deadlineLabel: String,
    canEdit: Boolean,
    canComplete: Boolean,
    canDelete: Boolean,
    onToggleExpand: () -> Unit,
    onCycleStatus: () -> Unit,
    onToggleSubstep: (String) -> Unit,
    onAddSubstep: (String) -> Unit,
    onPinFocus: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = task.taskStatus == TaskStatus.DONE
    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        containerColor = if (task.focused && !isDone) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = if (task.focused && !isDone) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onToggleExpand() }
            .testTag("task_item_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onCycleStatus,
                    enabled = canEdit && canComplete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    val icon = when (task.taskStatus) {
                        TaskStatus.DONE -> Icons.Filled.CheckCircle
                        TaskStatus.IN_PROGRESS -> Icons.Outlined.CheckCircleOutline
                        TaskStatus.TODO -> Icons.Outlined.RadioButtonUnchecked
                    }
                    val tint = when (task.taskStatus) {
                        TaskStatus.DONE -> MaterialTheme.colorScheme.primary
                        TaskStatus.IN_PROGRESS -> MaterialTheme.colorScheme.secondary
                        TaskStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Icon(icon, contentDescription = "Cycle status for ${task.title}", tint = tint)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (task.milestone) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "Milestone",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${task.taskEnergy.shortBadge} · ${task.taskStatus.label} · ${task.estimateMinutes}m · $deadlineLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (task.githubIssueNumber > 0L) {
                            Text(
                                text = "GH #${task.githubIssueNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    if (canEdit && !canComplete) {
                        Text(
                            text = "Only the assignee or Owner can complete this",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (canEdit && !isDone) {
                    IconButton(
                        onClick = onPinFocus,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CenterFocusStrong,
                            contentDescription = "Pin to Focus Now",
                            tint = if (task.focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (task.ifStuckPlan.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "IF BLOCKED → ${task.ifStuckPlan}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (task.assigneeName.isNotBlank()) {
                        Text(
                            text = "Owner: ${task.assigneeName} · Priority: ${task.taskPriority.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (task.substeps.isNotEmpty() || (canEdit && task.substeps.size < 10)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            task.substeps.forEach { step ->
                                val checked = step in task.completedSubsteps
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = canEdit) { onToggleSubstep(step) }
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = if (canEdit) { { onToggleSubstep(step) } } else null
                                    )
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                }
                            }
                            if (canEdit && task.substeps.size < 10) {
                                var newStepDraft by remember(task.id) { mutableStateOf("") }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newStepDraft,
                                        onValueChange = { newStepDraft = it.take(140) },
                                        placeholder = { Text("Add next microstep…") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("task_add_microstep_input")
                                    )
                                    IconButton(
                                        onClick = {
                                            val trimmed = newStepDraft.trim()
                                            if (trimmed.isNotBlank()) {
                                                onAddSubstep(trimmed)
                                                newStepDraft = ""
                                            }
                                        },
                                        enabled = newStepDraft.isNotBlank(),
                                        modifier = Modifier.testTag("task_add_microstep_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "Add microstep",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (canDelete) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDelete) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Remove", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateTaskDialog(
    project: Project,
    currentUserId: String,
    currentUserName: String,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        description: String,
        priority: TaskPriority,
        energyLevel: EnergyLevel,
        ifStuckPlan: String,
        assigneeUid: String,
        assigneeName: String,
        daysUntilDue: Int,
        estimateMinutes: Int,
        milestone: Boolean,
        focused: Boolean,
        substepsRaw: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var energyLevel by remember { mutableStateOf(EnergyLevel.FLOW) }
    var ifStuckPlan by remember { mutableStateOf("") }
    var estimateMinutes by remember { mutableStateOf(25) }
    var daysUntilDueText by remember { mutableStateOf("2") }
    var milestone by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var substepsRaw by remember { mutableStateOf("") }
    val assignableMembers = remember(project, currentUserId) {
        project.memberUids.filter { uid -> project.canAssignTaskTo(currentUserId, uid) }
            .ifEmpty { listOf(currentUserId) }
    }
    var selectedAssigneeUid by remember(project.id, currentUserId) { mutableStateOf(currentUserId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Execution Step", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Concrete action title") },
                    placeholder = { Text("Start with a verb, e.g. Wire DPDP consent check") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )

                Text("Cognitive Energy / Spoon State", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnergyLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = energyLevel == lvl,
                            onClick = {
                                energyLevel = lvl
                                if (lvl == EnergyLevel.QUICK_WIN) estimateMinutes = 10
                                else if (lvl == EnergyLevel.DEEP_WORK && estimateMinutes < 45) estimateMinutes = 45
                            },
                            label = { Text(lvl.shortBadge) }
                        )
                    }
                }

                OutlinedTextField(
                    value = substepsRaw,
                    onValueChange = { substepsRaw = it.take(600) },
                    label = { Text("Micro-steps (first line = 2m Ignition starter)") },
                    placeholder = { Text("Open file & stub interface\nAdd unit test\nVerify offline sync") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ifStuckPlan,
                    onValueChange = { ifStuckPlan = it.take(240) },
                    label = { Text("If-Stuck Plan (Implementation Intention)") },
                    placeholder = { Text("e.g. Ship hardcoded mock first or ping @Lead") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text("Context notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Effort block", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 25, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = estimateMinutes == mins,
                            onClick = { estimateMinutes = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                if (assignableMembers.size > 1) {
                    Text("Assign to (by hierarchy rank)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assignableMembers.forEach { uid ->
                            val memberName = project.memberNames[uid] ?: if (uid == currentUserId) currentUserName else "Teammate"
                            val memberRank = project.rankFor(uid)
                            FilterChip(
                                selected = selectedAssigneeUid == uid,
                                onClick = { selectedAssigneeUid = uid },
                                label = { Text("$memberName (R$memberRank)") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = daysUntilDueText,
                    onValueChange = { daysUntilDueText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Target window (days)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mark as Milestone", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Prepares automated team digest on completion",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = milestone,
                        onCheckedChange = { milestone = it },
                        modifier = Modifier.testTag("milestone_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lock into Focus Now", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = focused, onCheckedChange = { focused = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = daysUntilDueText.toIntOrNull()?.coerceIn(1, 365) ?: 2
                    val assigneeName = project.memberNames[selectedAssigneeUid]
                        ?: if (selectedAssigneeUid == currentUserId) currentUserName else "Teammate"
                    onCreate(
                        title.trim(),
                        description,
                        priority,
                        energyLevel,
                        ifStuckPlan,
                        selectedAssigneeUid,
                        assigneeName,
                        days,
                        estimateMinutes,
                        milestone,
                        focused,
                        substepsRaw
                    )
                    onDismiss()
                },
                enabled = title.trim().length >= 2,
                modifier = Modifier.testTag("confirm_create_task_button")
            ) {
                Text("Add Step")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
