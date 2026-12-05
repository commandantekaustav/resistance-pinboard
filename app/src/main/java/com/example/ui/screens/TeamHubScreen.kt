package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.github.GitHubIssueDto
import com.example.data.github.GitHubWorkspaceData
import com.example.data.model.CustomRole
import com.example.data.model.LocalSettings
import com.example.data.model.Project
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode
import com.example.data.model.WidgetConfig
import com.example.ui.components.CustomRoleDialog
import com.example.ui.components.FocusAndWidgetPanel
import com.example.ui.theme.AtisaHairlineCard
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.RoleCapabilities

/** Masks an email for on-screen display, e.g. "kaustav@gmail.com" -> "k•••••@gmail.com". */
internal fun maskEmail(email: String): String {
    val trimmed = email.trim()
    val at = trimmed.indexOf('@')
    if (at <= 0) return if (trimmed.isEmpty()) "" else "•••••"
    return "${trimmed.first()}•••••${trimmed.substring(at)}"
}

private enum class HubSection(val label: String) {
    WORKSPACE("Team"),
    GITHUB("GitHub"),
    FOCUS_WIDGET("Widget")
}

@Composable
fun TeamHubScreen(
    projects: List<Project>,
    activeProject: Project?,
    tasks: List<SprintTask>,
    capabilities: RoleCapabilities,
    githubData: GitHubWorkspaceData,
    settings: LocalSettings,
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    formatDeadline: (Long) -> String,
    onSelectProject: (String) -> Unit,
    onCreateProjectClick: () -> Unit,
    onJoinProjectClick: () -> Unit,
    onEditSettingsClick: () -> Unit,
    onRegenerateInviteCode: () -> Unit,
    onUpdateDefaultJoinRole: (CustomRole) -> Unit,
    onSaveCustomRole: (CustomRole) -> Unit,
    onDeleteCustomRole: (String) -> Unit,
    onUpdateMemberCustomRole: (String, CustomRole) -> Unit,
    onUpdateMemberSupervisor: (String, String?) -> Unit,
    onRemoveMember: (String) -> Unit,
    onRefreshGitHub: () -> Unit,
    onImportIssue: (GitHubIssueDto) -> Unit,
    onSaveGitHubToken: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onFocusDurationChange: (Int) -> Unit,
    onReminderIntervalChange: (Int) -> Unit,
    onUpdateWidgetConfig: (WidgetConfig) -> Unit,
    onSendMilestoneDigest: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOutClick: () -> Unit
) {
    var section by remember { mutableStateOf(HubSection.WORKSPACE) }

    val doneCount = tasks.count { it.taskStatus == TaskStatus.DONE }
    val progressPct = if (tasks.isEmpty()) 0 else (doneCount * 100) / tasks.size
    val openTasks = tasks.filter { it.taskStatus != TaskStatus.DONE }
    val focusTaskTitle = openTasks.firstOrNull { it.focused }?.title
        ?: openTasks.firstOrNull()?.title
        ?: "All sprint steps complete"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Team & Controls", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                text = listOf(currentUserName, maskEmail(currentUserEmail))
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        HubSection.entries.forEachIndexed { idx, item ->
                            SegmentedButton(
                                selected = section == item,
                                onClick = { section = item },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = HubSection.entries.size
                                ),
                                modifier = Modifier.testTag("hub_tab_${item.name.lowercase()}")
                            ) {
                                Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            when (section) {
                HubSection.WORKSPACE -> {
                    item {
                        WorkspaceAndRbacSection(
                            projects = projects,
                            activeProject = activeProject,
                            currentUserId = currentUserId,
                            capabilities = capabilities,
                            onSelectProject = onSelectProject,
                            onCreateProjectClick = onCreateProjectClick,
                            onJoinProjectClick = onJoinProjectClick,
                            onEditSettingsClick = onEditSettingsClick,
                            onRegenerateInviteCode = onRegenerateInviteCode,
                            onUpdateDefaultJoinRole = onUpdateDefaultJoinRole,
                            onSaveCustomRole = onSaveCustomRole,
                            onDeleteCustomRole = onDeleteCustomRole,
                            onUpdateMemberCustomRole = onUpdateMemberCustomRole,
                            onUpdateMemberSupervisor = onUpdateMemberSupervisor,
                            onRemoveMember = onRemoveMember,
                            onShowMessage = onShowMessage
                        )
                    }
                }
                HubSection.GITHUB -> {
                    item {
                        GitHubIntegrationSection(
                            project = activeProject,
                            githubData = githubData,
                            canEditContent = capabilities.canEditContent,
                            canManageSettings = capabilities.canManageSettings,
                            savedToken = settings.githubToken,
                            onEditSettingsClick = onEditSettingsClick,
                            onRefreshGitHub = onRefreshGitHub,
                            onImportIssue = onImportIssue,
                            onSaveToken = onSaveGitHubToken
                        )
                    }
                }
                HubSection.FOCUS_WIDGET -> {
                    item {
                        FocusAndWidgetPanel(
                            project = activeProject,
                            settings = settings,
                            focusTaskTitle = focusTaskTitle,
                            sprintProgressPct = progressPct,
                            deadlineLabel = activeProject?.let { formatDeadline(it.sprintDeadlineMs) } ?: "No deadline",
                            onThemeModeChange = onThemeModeChange,
                            onFocusDurationChange = onFocusDurationChange,
                            onReminderIntervalChange = onReminderIntervalChange,
                            onUpdateWidgetConfig = onUpdateWidgetConfig,
                            onSendMilestoneDigest = onSendMilestoneDigest,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun WorkspaceAndRbacSection(
    projects: List<Project>,
    activeProject: Project?,
    currentUserId: String,
    capabilities: RoleCapabilities,
    onSelectProject: (String) -> Unit,
    onCreateProjectClick: () -> Unit,
    onJoinProjectClick: () -> Unit,
    onEditSettingsClick: () -> Unit,
    onRegenerateInviteCode: () -> Unit,
    onUpdateDefaultJoinRole: (CustomRole) -> Unit,
    onSaveCustomRole: (CustomRole) -> Unit,
    onDeleteCustomRole: (String) -> Unit,
    onUpdateMemberCustomRole: (String, CustomRole) -> Unit,
    onUpdateMemberSupervisor: (String, String?) -> Unit,
    onRemoveMember: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showCreateRoleDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<CustomRole?>(null) }
    var defaultJoinMenuOpen by remember { mutableStateOf(false) }
    var inviteCodeRevealed by remember(activeProject?.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Project switcher + Create/Join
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Workspaces", style = MaterialTheme.typography.titleMedium)
                    if (activeProject != null && capabilities.canManageSettings) {
                        IconButton(
                            onClick = onEditSettingsClick,
                            modifier = Modifier.testTag("edit_project_settings_button")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Workspace settings")
                        }
                    }
                }

                if (projects.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.forEach { proj ->
                            val selected = proj.id == activeProject?.id
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectProject(proj.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = proj.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = "${proj.sprintName} · ${proj.memberUids.size} members",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreateProjectClick,
                        modifier = Modifier.weight(1f).testTag("create_project_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Project")
                    }
                    OutlinedButton(
                        onClick = onJoinProjectClick,
                        modifier = Modifier.weight(1f).testTag("join_project_button")
                    ) {
                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join Code")
                    }
                }
            }
        }

        // Team Invite Code + Custom Roles & Dual Hierarchy
        if (activeProject != null) {
            var expandedRoleId by remember { mutableStateOf<String?>(null) }
            var inspectingRole by remember { mutableStateOf<CustomRole?>(null) }
            val allRoles = remember(activeProject) { activeProject.effectiveCustomRoles() }
            val defaultJoinRole = remember(activeProject) { activeProject.defaultJoinRole() }
            val joinEligibleRoles = remember(allRoles) {
                allRoles.filter { it.tier in setOf(ProjectRole.EDITOR, ProjectRole.VIEWER) }
            }
            val sortedMembers = remember(activeProject) {
                activeProject.memberUids.sortedByDescending { activeProject.rankFor(it) }
            }

            AtisaHairlineCard(
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Team Hierarchy & Roles", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(activeProject.inviteCode))
                                        onShowMessage("Invite code copied!")
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (inviteCodeRevealed) activeProject.inviteCode else "••••••",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy invite code", modifier = Modifier.size(14.dp))
                                }
                            }
                            IconButton(
                                onClick = { inviteCodeRevealed = !inviteCodeRevealed },
                                modifier = Modifier.size(32.dp).testTag("toggle_invite_code_visibility")
                            ) {
                                Icon(
                                    imageVector = if (inviteCodeRevealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (inviteCodeRevealed) "Hide invite code" else "Show invite code",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (capabilities.canManageSettings) {
                                IconButton(
                                    onClick = onRegenerateInviteCode,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Refresh,
                                        contentDescription = "Generate new invite code",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Default Invite Role Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "New invitees join as:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box {
                            FilterChip(
                                selected = true,
                                onClick = {
                                    if (capabilities.canManageRoles || capabilities.canManageSettings) {
                                        defaultJoinMenuOpen = true
                                    }
                                },
                                label = { Text("${defaultJoinRole.name} (Rank ${defaultJoinRole.rank})") }
                            )
                            DropdownMenu(
                                expanded = defaultJoinMenuOpen,
                                onDismissRequest = { defaultJoinMenuOpen = false }
                            ) {
                                joinEligibleRoles.forEach { role ->
                                    DropdownMenuItem(
                                        text = { Text("${role.name} · Rank ${role.rank} (${role.tier.label})") },
                                        onClick = {
                                            defaultJoinMenuOpen = false
                                            onUpdateDefaultJoinRole(role)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Members & Org-Chart Reporting Tree (sorted by hierarchy rank)
                    sortedMembers.forEach { memberUid ->
                        val memberName = activeProject.memberNames[memberUid] ?: "Teammate"
                        val customRole = activeProject.customRoleFor(memberUid)
                        val isOwner = memberUid == activeProject.ownerId
                        val supervisorUid = activeProject.reportsTo[memberUid]
                        val supervisorName = supervisorUid?.let { activeProject.memberNames[it] }
                        val canManageTarget = capabilities.canManageMembers && activeProject.canOutrank(currentUserId, memberUid)
                        var menuOpen by remember(memberUid) { mutableStateOf(false) }
                        var supervisorMenuOpen by remember(memberUid) { mutableStateOf(false) }

                        val assignableRoles = remember(allRoles, currentUserId, activeProject) {
                            val actorRank = activeProject.rankFor(currentUserId)
                            allRoles.filter { r ->
                                r.tier != ProjectRole.OWNER &&
                                    (currentUserId == activeProject.ownerId || r.rank < actorRank)
                            }
                        }
                        val eligibleSupervisors = remember(activeProject, memberUid) {
                            activeProject.memberUids.filter { candidateUid ->
                                candidateUid != memberUid &&
                                    !activeProject.wouldCreateReportingCycle(memberUid, candidateUid) &&
                                    activeProject.rankFor(candidateUid) >= activeProject.rankFor(memberUid)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = memberName.take(2).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = memberName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = "R${customRole.rank}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = if (supervisorName != null) {
                                        "Reports to $supervisorName · ${customRole.description}"
                                    } else if (isOwner) {
                                        "Top of hierarchy · ${customRole.description}"
                                    } else {
                                        customRole.description
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box {
                                FilterChip(
                                    selected = isOwner,
                                    onClick = {
                                        if (canManageTarget) {
                                            menuOpen = true
                                        } else {
                                            inspectingRole = customRole
                                        }
                                    },
                                    label = { Text(customRole.name) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.ExpandMore,
                                            contentDescription = "View or change role",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("View role permissions", color = MaterialTheme.colorScheme.primary) },
                                        onClick = {
                                            menuOpen = false
                                            inspectingRole = customRole
                                        }
                                    )
                                    assignableRoles.forEach { r ->
                                        DropdownMenuItem(
                                            text = { Text("${r.name} (Rank ${r.rank}) — ${r.tier.label}") },
                                            onClick = {
                                                menuOpen = false
                                                onUpdateMemberCustomRole(memberUid, r)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Set supervisor / Reports to…", color = MaterialTheme.colorScheme.primary) },
                                        onClick = {
                                            menuOpen = false
                                            supervisorMenuOpen = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Remove member", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuOpen = false
                                            onRemoveMember(memberUid)
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = supervisorMenuOpen,
                                    onDismissRequest = { supervisorMenuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("No supervisor (Top level)") },
                                        onClick = {
                                            supervisorMenuOpen = false
                                            onUpdateMemberSupervisor(memberUid, null)
                                        }
                                    )
                                    eligibleSupervisors.forEach { supUid ->
                                        val supName = activeProject.memberNames[supUid] ?: "Teammate"
                                        val supRank = activeProject.rankFor(supUid)
                                        DropdownMenuItem(
                                            text = { Text("$supName (Rank $supRank)") },
                                            onClick = {
                                                supervisorMenuOpen = false
                                                onUpdateMemberSupervisor(memberUid, supUid)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Custom Roles Ladder Card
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Roles & Rank Ladder", style = MaterialTheme.typography.titleMedium)
                        if (capabilities.canManageRoles) {
                            FilledTonalButton(
                                onClick = { showCreateRoleDialog = true },
                                modifier = Modifier.testTag("add_custom_role_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Role")
                            }
                        }
                    }

                    allRoles.forEach { role ->
                        val isExpanded = expandedRoleId == role.id
                        val canEditThisRole = capabilities.canManageRoles &&
                            role.id != ProjectRole.OWNER.name &&
                            (currentUserId == activeProject.ownerId || role.rank < capabilities.rank)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    expandedRoleId = if (isExpanded) null else role.id
                                }
                                .testTag("role_card_${role.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                            Text(role.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "Rank ${role.rank} · ${role.tier.label}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = role.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (isExpanded) Int.MAX_VALUE else 1,
                                            overflow = if (isExpanded) TextOverflow.Clip else TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (canEditThisRole) {
                                            TextButton(
                                                onClick = { editingRole = role },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "Edit",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isExpanded) "Hide" else "Details",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isExpanded) {
                                    val perms = rolePermissionLabels(role)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "PERMISSIONS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (perms.isEmpty()) {
                                            Text(
                                                text = "• Read-only workspace visibility",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            perms.forEach { perm ->
                                                Text(
                                                    text = "• $perm",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            inspectingRole?.let { role ->
                val perms = rolePermissionLabels(role)
                AlertDialog(
                    onDismissRequest = { inspectingRole = null },
                    title = { Text(role.name) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Rank ${role.rank} · Base Tier: ${role.tier.label}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = role.description,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "PERMISSIONS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (perms.isEmpty()) {
                                Text(
                                    text = "• Read-only workspace visibility",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                perms.forEach { perm ->
                                    Text(
                                        text = "• $perm",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { inspectingRole = null }) {
                            Text("Close")
                        }
                    }
                )
            }
        }
    }

    if (activeProject != null && (showCreateRoleDialog || editingRole != null)) {
        val maxRank = if (currentUserId == activeProject.ownerId) 99 else (capabilities.rank - 1).coerceAtLeast(1)
        CustomRoleDialog(
            existingRole = editingRole,
            maxAllowedRank = maxRank,
            onDismiss = {
                showCreateRoleDialog = false
                editingRole = null
            },
            onSave = onSaveCustomRole,
            onDelete = onDeleteCustomRole
        )
    }
}

@Composable
private fun GitHubIntegrationSection(
    project: Project?,
    githubData: GitHubWorkspaceData,
    canEditContent: Boolean,
    canManageSettings: Boolean,
    savedToken: String,
    onEditSettingsClick: () -> Unit,
    onRefreshGitHub: () -> Unit,
    onImportIssue: (GitHubIssueDto) -> Unit,
    onSaveToken: (String) -> Unit
) {
    val context = LocalContext.current
    var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("GitHub Repository", style = MaterialTheme.typography.titleMedium)
                    }
                    if (project != null && project.hasGitHubRepo()) {
                        IconButton(onClick = onRefreshGitHub, modifier = Modifier.testTag("refresh_github_button")) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh GitHub")
                        }
                    }
                }

                if (project == null || !project.hasGitHubRepo()) {
                    Text(
                        text = "Connect a public or private GitHub repository to track live commits, open issues, and search repository files for free.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (project != null && canManageSettings) {
                        FilledTonalButton(onClick = onEditSettingsClick) {
                            Text("Connect GitHub Repository")
                        }
                    }
                } else {
                    Text(
                        text = "${project.githubOwner}/${project.githubRepo}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (githubData.isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Syncing repository…", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    githubData.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    githubData.repo?.let { repo ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Branch: ${repo.defaultBranch}", style = MaterialTheme.typography.labelSmall)
                            Text("Open Issues: ${repo.openIssues}", style = MaterialTheme.typography.labelSmall)
                            repo.language?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                        }
                        if (!repo.description.isNullOrBlank()) {
                            Text(
                                text = repo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo.htmlUrl)))
                                }
                            }
                        ) {
                            Text("Open on GitHub")
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Recent Commits
        if (githubData.commits.isNotEmpty()) {
            AtisaHairlineCard(
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Recent Commits", style = MaterialTheme.typography.titleMedium)
                    githubData.commits.take(6).forEach { item ->
                        val firstLine = item.commit.message.lineSequence().firstOrNull().orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.htmlUrl)))
                                    }
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.sha.take(7),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = firstLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.commit.author?.name ?: "Contributor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Open Issues -> One-tap Import to Sprint Board
        if (githubData.issues.isNotEmpty()) {
            AtisaHairlineCard(
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Open Issues & PRs", style = MaterialTheme.typography.titleMedium)
                    githubData.issues.take(8).forEach { issue ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${issue.number} ${issue.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (issue.pullRequest != null) "Pull Request" else "Issue",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEditContent) {
                                FilledTonalButton(onClick = { onImportIssue(issue) }) {
                                    Text("Import")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional local GitHub PAT (stored strictly on-device in DataStore)
        AtisaHairlineCard(
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Optional GitHub Token (On-Device Only)", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Public repos work with zero setup. Add a personal token locally only for private repos or higher API limits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    placeholder = { Text("ghp_… (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onSaveToken(tokenInput) }) {
                        Text("Save Token")
                    }
                    if (savedToken.isNotBlank()) {
                        TextButton(onClick = {
                            tokenInput = ""
                            onSaveToken("")
                        }) {
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}

private fun rolePermissionLabels(role: CustomRole): List<String> = buildList {
    if (role.canEditTasks) add("Create & update assigned tasks")
    if (role.canManageAllTasks) add("Manage tasks at or below rank")
    if (role.canDeleteAnyTask) add("Delete any task at or below rank")
    if (role.canManageFiles) add("Manage workspace files & specs")
    if (role.canManageOps) add("Manage Ops runway, ledger & compliance")
    if (role.canManageMembers) add("Manage members & supervisors")
    if (role.canManageRoles) add("Create & edit custom roles")
    if (role.canManageSettings) add("Manage workspace settings")
}
