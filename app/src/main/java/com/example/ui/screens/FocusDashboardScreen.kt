package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActiveFocusPresence
import com.example.data.model.EnergyLevel
import com.example.data.model.Project
import com.example.data.model.SprintTask
import com.example.data.model.TaskStatus
import com.example.data.model.canCompleteTask
import com.example.data.model.resolveActiveFocusTask
import com.example.domain.SprintForecast
import com.example.domain.StartupOpsEngine
import com.example.domain.StartupOpsSummary
import com.example.ui.components.SprintForecastCard
import com.example.ui.theme.AtisaHairlineCard
import com.example.ui.theme.asTabularMono
import com.example.ui.theme.horizonSemanticColor
import com.example.viewmodel.FocusTimerState
import com.example.viewmodel.RoleCapabilities
import java.util.Locale

@Composable
fun FocusDashboardScreen(
    project: Project?,
    tasks: List<SprintTask>,
    currentUserId: String = "",
    forecast: SprintForecast,
    opsSummary: StartupOpsSummary,
    untriagedBrainDumpCount: Int,
    selectedEnergyFilter: EnergyLevel?,
    capabilities: RoleCapabilities,
    calmModeEnabled: Boolean,
    timerState: FocusTimerState,
    formatDeadline: (Long) -> String,
    onSelectEnergyFilter: (EnergyLevel?) -> Unit,
    onToggleCalmMode: (Boolean) -> Unit,
    onToggleTimer: (String) -> Unit,
    onStartTwoMinuteIgnition: (String) -> Unit,
    onResetTimer: () -> Unit,
    onCaptureBrainDump: (String) -> Unit,
    onOpenTasksInbox: () -> Unit,
    onOpenOpsScreen: () -> Unit,
    onCompleteTask: (SprintTask) -> Unit,
    onToggleSubstep: (SprintTask, String) -> Unit,
    onAddSubstep: (SprintTask, String) -> Unit = { _, _ -> },
    onPinFocusTask: (SprintTask) -> Unit,
    onCreateProjectClick: () -> Unit,
    onJoinProjectClick: () -> Unit,
    onQuickAddTaskClick: () -> Unit
) {
    if (project == null) {
        EmptyWorkspaceHero(
            onCreateProjectClick = onCreateProjectClick,
            onJoinProjectClick = onJoinProjectClick
        )
        return
    }

    val openTasks = tasks.filter { it.taskStatus != TaskStatus.DONE }
    val energyFilteredOpen = if (selectedEnergyFilter == null) {
        openTasks
    } else {
        openTasks.filter { it.taskEnergy == selectedEnergyFilter }
    }
    val doneCount = tasks.count { it.taskStatus == TaskStatus.DONE }
    val milestoneDone = tasks.count { it.milestone && it.taskStatus == TaskStatus.DONE }
    val milestoneTotal = tasks.count { it.milestone }
    val progressFraction = if (tasks.isEmpty()) 0f else doneCount.toFloat() / tasks.size.toFloat()
    var showOnboardingTip by remember(project.id) { mutableStateOf(doneCount == 0 && tasks.size <= 3) }
    var showInsightsSection by remember(project.id) { mutableStateOf(false) }
    val focusTask = tasks.resolveActiveFocusTask(selectedEnergyFilter)
    val upcomingTasks = energyFilteredOpen.filter { it.id != focusTask?.id }.take(if (calmModeEnabled) 2 else 4)
    val coFocusPeers = remember(project) { project.activeCoFocusPeers() }

    val sprintRemainingFraction = remember(project.sprintDeadlineMs, project.createdAt) {
        if (project.sprintDeadlineMs <= 0L) 1f
        else {
            val now = System.currentTimeMillis()
            val start = project.createdAt?.toDate()?.time ?: (now - 7 * 86_400_000L)
            val totalSpan = (project.sprintDeadlineMs - start).coerceAtLeast(86_400_000L)
            ((project.sprintDeadlineMs - now).toFloat() / totalSpan.toFloat()).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Precision Header + Shipped Momentum + Calm Mode
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = project.sprintName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "· MOMENTUM ${project.shippedMomentumCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilterChip(
                        selected = calmModeEnabled,
                        onClick = { onToggleCalmMode(!calmModeEnabled) },
                        label = { Text("Calm") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.SelfImprovement,
                                contentDescription = "Toggle Calm Mode",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("calm_mode_toggle")
                    )
                }
            }

            // 1b. Quick-Start Onboarding Tip (dismissible)
            if (showOnboardingTip && !calmModeEnabled) {
                item {
                    AtisaHairlineCard(
                        shape = MaterialTheme.shapes.medium,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_tip_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "GETTING STARTED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Focus runs your active timer & next step. Use Tasks to plan work, Ops for cash & runway, and Team for roles.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = { showOnboardingTip = false },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Got it", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 2. Live Team Body-Doubling Strip (Ambient Co-Working Presence)
            if (coFocusPeers.isNotEmpty()) {
                item {
                    BodyDoublingPresenceStrip(peers = coFocusPeers)
                }
            }

            // 3. Cognitive Energy / Spoon State Router
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = selectedEnergyFilter == null,
                            onClick = { onSelectEnergyFilter(null) },
                            label = { Text("All States") }
                        )
                    }
                    items(EnergyLevel.entries) { level ->
                        FilterChip(
                            selected = selectedEnergyFilter == level,
                            onClick = { onSelectEnergyFilter(level) },
                            label = { Text(level.shortBadge) },
                            modifier = Modifier.testTag("energy_filter_${level.name.lowercase()}")
                        )
                    }
                }
            }

            // 4. Primary Focus Now Hero Card (2m Ignition + If-Stuck Plan + Spatial Time Depletion)
            item {
                FocusNowHeroCard(
                    focusTask = focusTask,
                    energyFilter = selectedEnergyFilter,
                    canEdit = capabilities.canEditContent,
                    canCompleteFocusTask = focusTask != null && project.canCompleteTask(currentUserId, focusTask),
                    timerState = timerState,
                    formatDeadline = formatDeadline,
                    onToggleTimer = { onToggleTimer(focusTask?.title ?: "Sprint focus") },
                    onStartTwoMinuteIgnition = { onStartTwoMinuteIgnition(focusTask?.title ?: "2m micro-start") },
                    onResetTimer = onResetTimer,
                    onCompleteTask = onCompleteTask,
                    onToggleSubstep = onToggleSubstep,
                    onAddSubstep = onAddSubstep,
                    onClearEnergyFilter = { onSelectEnergyFilter(null) },
                    onQuickAddTaskClick = onQuickAddTaskClick
                )
            }

            // 5. Working-Memory Brain-Dump Bar (<3s Thought Offload without context-switching)
            if (capabilities.canEditContent) {
                item {
                    QuickBrainDumpBar(
                        untriagedCount = untriagedBrainDumpCount,
                        onCapture = onCaptureBrainDump,
                        onOpenInbox = onOpenTasksInbox
                    )
                }
            }

            // 6. Collapsible Sprint Progress + Ops Pulse + Forecast (hidden in Calm Mode)
            if (!calmModeEnabled) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { showInsightsSection = !showInsightsSection }
                                .testTag("toggle_sprint_insights")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sprint Progress & Runway (${(progressFraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (showInsightsSection) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        AnimatedVisibility(visible = showInsightsSection) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                SprintProgressAndHorizonCard(
                                    progress = progressFraction,
                                    sprintRemainingFraction = sprintRemainingFraction,
                                    doneCount = doneCount,
                                    totalCount = tasks.size,
                                    milestoneDone = milestoneDone,
                                    milestoneTotal = milestoneTotal,
                                    deadlineLabel = formatDeadline(project.sprintDeadlineMs),
                                    roleLabel = "${capabilities.customRole.name} · R${capabilities.rank}"
                                )
                                StartupOpsPulseStrip(
                                    opsSummary = opsSummary,
                                    onOpenOps = onOpenOpsScreen
                                )
                                SprintForecastCard(
                                    forecast = forecast,
                                    canEdit = capabilities.canEditContent,
                                    onPinFocusTask = onPinFocusTask
                                )
                            }
                        }
                    }
                }
            }

            // 7. Capped Up Next Queue
            if (upcomingTasks.isNotEmpty()) {
                item {
                    Text(
                        text = if (calmModeEnabled) "NEXT TWO STEPS" else "UP NEXT IN QUEUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                items(upcomingTasks, key = { it.id }) { task ->
                    UpcomingTaskRow(
                        task = task,
                        deadlineText = formatDeadline(task.dueDateMs),
                        canEdit = capabilities.canEditContent,
                        canComplete = project.canCompleteTask(currentUserId, task),
                        onPinFocus = { onPinFocusTask(task) },
                        onMarkDone = { onCompleteTask(task) }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun BodyDoublingPresenceStrip(peers: List<ActiveFocusPresence>) {
    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "CO-FOCUS BODY DOUBLING · ${peers.size} ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            peers.take(3).forEach { p ->
                val modeTag = if (p.mode == "IGNITION_2M") "2M IGNITION" else "IN FOCUS"
                Text(
                    text = "${p.userName} [$modeTag] → ${p.taskTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickBrainDumpBar(
    untriagedCount: Int,
    onCapture: (String) -> Unit,
    onOpenInbox: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK NOTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (untriagedCount > 0) {
                    Text(
                        text = "$untriagedCount saved → Review",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onOpenInbox() }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(300) },
                    placeholder = { Text("Park intrusive idea or todo without losing focus…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (draft.isNotBlank()) {
                                onCapture(draft)
                                draft = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brain_dump_input")
                )
                FilledTonalButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onCapture(draft)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.testTag("park_thought_button")
                ) {
                    Text("Park")
                }
            }
        }
    }
}

@Composable
private fun StartupOpsPulseStrip(
    opsSummary: StartupOpsSummary,
    onOpenOps: () -> Unit
) {
    val runwayText = opsSummary.runwayMonths?.let {
        String.format(Locale.US, "%.1f mo", it)
    } ?: if (opsSummary.cashReserveInr > 0.0) "∞ Self-funded" else "Set cash"
    val creditsText = StartupOpsEngine.formatInrCompact(opsSummary.totalCloudCreditsRemainingInr)
    val complianceText = if (opsSummary.totalComplianceCount == 0) {
        "Seed 12"
    } else {
        "${opsSummary.complianceScorePct}% (${opsSummary.compliantCount}/${opsSummary.totalComplianceCount})"
    }

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onOpenOps() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulseMetricColumn(label = "RUNWAY", value = runwayText, modifier = Modifier.weight(1f))
            PulseMetricColumn(label = "CREDITS", value = creditsText, modifier = Modifier.weight(1f))
            PulseMetricColumn(label = "COMPLIANCE", value = complianceText, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PulseMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.asTabularMono(FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FocusNowHeroCard(
    focusTask: SprintTask?,
    energyFilter: EnergyLevel?,
    canEdit: Boolean,
    canCompleteFocusTask: Boolean,
    timerState: FocusTimerState,
    formatDeadline: (Long) -> String,
    onToggleTimer: () -> Unit,
    onStartTwoMinuteIgnition: () -> Unit,
    onResetTimer: () -> Unit,
    onCompleteTask: (SprintTask) -> Unit,
    onToggleSubstep: (SprintTask, String) -> Unit,
    onAddSubstep: (SprintTask, String) -> Unit,
    onClearEnergyFilter: () -> Unit,
    onQuickAddTaskClick: () -> Unit
) {
    val animatedTimerRemaining by animateFloatAsState(
        targetValue = timerState.remainingFraction,
        animationSpec = spring(),
        label = "timerRemaining"
    )
    val formattedClock = timerState.formattedClock
    val timerBarColor = horizonSemanticColor(animatedTimerRemaining)

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = if (timerState.running) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (timerState.isIgnitionMode) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = if (timerState.isIgnitionMode) "2M IGNITION ACTIVE" else "FOCUS NOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (timerState.isIgnitionMode) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (focusTask != null) {
                    Text(
                        text = "${focusTask.taskEnergy.shortBadge} · ${focusTask.estimateMinutes}m · ${formatDeadline(focusTask.dueDateMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (focusTask == null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = if (energyFilter != null) {
                            "No open ${energyFilter.label} tasks."
                        } else {
                            "Clear slate — zero open blockers."
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (energyFilter != null) {
                            "Switch back to All States or add a ${energyFilter.label} micro-step."
                        } else {
                            "Define one concrete, low-friction step to start your next execution block."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (energyFilter != null) {
                            OutlinedButton(onClick = onClearEnergyFilter) {
                                Text("Show All States")
                            }
                        }
                        if (canEdit) {
                            Button(
                                onClick = onQuickAddTaskClick,
                                modifier = Modifier.testTag("empty_focus_add_task_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Focus Step")
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (focusTask.milestone) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = "Milestone",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = focusTask.title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (focusTask.description.isNotBlank()) {
                            Text(
                                text = focusTask.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Tabular Depleting Clock Box
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = formattedClock,
                                style = MaterialTheme.typography.headlineSmall.asTabularMono(FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (timerState.isIgnitionMode) "STARTER" else "REMAINING",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Spatial Time-Blindness Depletion Bar (shrinking physical block like a Time Timer)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedTimerRemaining)
                                .fillMaxHeight()
                                .background(timerBarColor)
                        )
                    }
                }

                // Implementation Intention ("If-Then" Obstacle Shield)
                if (focusTask.ifStuckPlan.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "IF BLOCKED → ${focusTask.ifStuckPlan}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Micro-steps (highlights next physical action during 2m Ignition)
                if (focusTask.substeps.isNotEmpty() || (canEdit && focusTask.substeps.size < 10)) {
                    val visibleSteps = if (timerState.isIgnitionMode) {
                        listOfNotNull(focusTask.nextMicroStep)
                    } else {
                        focusTask.substeps
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        visibleSteps.forEach { step ->
                            val isChecked = step in focusTask.completedSubsteps
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(enabled = canEdit) { onToggleSubstep(focusTask, step) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = if (canEdit) {
                                        { onToggleSubstep(focusTask, step) }
                                    } else null
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (canEdit && focusTask.substeps.size < 10) {
                            var newStepDraft by remember(focusTask.id) { mutableStateOf("") }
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
                                        .testTag("focus_add_microstep_input")
                                )
                                FilledTonalIconButton(
                                    onClick = {
                                        val trimmed = newStepDraft.trim()
                                        if (trimmed.isNotBlank()) {
                                            onAddSubstep(focusTask, trimmed)
                                            newStepDraft = ""
                                        }
                                    },
                                    enabled = newStepDraft.isNotBlank(),
                                    modifier = Modifier.testTag("focus_add_microstep_button")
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

                // Execution Controls: Start Focus + 2m Ignition + Reset + Ship
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onToggleTimer,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("focus_timer_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (timerState.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (timerState.running) "Pause timer" else "Start focus timer",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (timerState.running) "Pause" else "Start Focus",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!timerState.running) {
                        OutlinedButton(
                            onClick = onStartTwoMinuteIgnition,
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("two_minute_ignition_button")
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("2m Start")
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onResetTimer,
                        modifier = Modifier.size(46.dp).testTag("focus_timer_reset_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Reset focus timer")
                    }
                    if (canEdit && canCompleteFocusTask) {
                        FilledTonalButton(
                            onClick = { onCompleteTask(focusTask) },
                            modifier = Modifier
                                .height(46.dp)
                                .widthIn(min = 88.dp)
                                .testTag("complete_focus_task_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Ship",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SprintProgressAndHorizonCard(
    progress: Float,
    sprintRemainingFraction: Float,
    doneCount: Int,
    totalCount: Int,
    milestoneDone: Int,
    milestoneTotal: Int,
    deadlineLabel: String,
    roleLabel: String
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(),
        label = "sprintArc"
    )
    val pct = (progress * 100).toInt()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val horizonColor = horizonSemanticColor(sprintRemainingFraction)

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(68.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 6.dp.toPx()
                        val diameter = size.minDimension - stroke
                        val offset = Offset(stroke / 2f, stroke / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = offset,
                            size = Size(diameter, diameter),
                            style = Stroke(width = stroke)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = (animatedProgress * 360f).coerceIn(0f, 360f),
                            useCenter = false,
                            topLeft = offset,
                            size = Size(diameter, diameter),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleMedium.asTabularMono(FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Sprint Progress",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$doneCount/$totalCount tasks · $milestoneDone/$milestoneTotal milestones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$roleLabel · $deadlineLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Spatial Sprint Time-Horizon Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SPRINT TIME REMAINING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(sprintRemainingFraction * 100).toInt()}% window left",
                        style = MaterialTheme.typography.labelSmall,
                        color = horizonColor
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(sprintRemainingFraction)
                            .fillMaxHeight()
                            .background(horizonColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingTaskRow(
    task: SprintTask,
    deadlineText: String,
    canEdit: Boolean,
    canComplete: Boolean,
    onPinFocus: () -> Unit,
    onMarkDone: () -> Unit
) {
    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = canEdit) { onPinFocus() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onMarkDone,
                enabled = canEdit && canComplete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircleOutline,
                    contentDescription = "Complete ${task.title}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${task.taskEnergy.shortBadge} · ${task.estimateMinutes}m · $deadlineText" +
                        if (task.assigneeName.isNotBlank()) " · ${task.assigneeName}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canEdit) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "Focus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyWorkspaceHero(
    onCreateProjectClick: () -> Unit,
    onJoinProjectClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AtisaHairlineCard(
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "ATISA // WORKSPACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Initialize your execution & runway workspace",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Create an internal Atisa project or enter a teammate's 6-character invite code to sync tasks, custom hierarchies, INR/USD burn, and India AI compliance in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onCreateProjectClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_create_project_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Create Atisa Workspace")
                }
                OutlinedButton(
                    onClick = onJoinProjectClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_join_project_button")
                ) {
                    Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Join with Invite Code")
                }
            }
        }
    }
}
