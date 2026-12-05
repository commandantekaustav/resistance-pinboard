package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ProjectRepository
import com.example.data.github.GitHubIssueDto
import com.example.data.github.GitHubRepository
import com.example.data.github.GitHubWorkspaceData
import com.example.data.local.NetworkMonitor
import com.example.data.local.PreferencesRepository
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
import com.example.data.model.LocalSettings
import com.example.data.model.MilestoneEmailDraft
import com.example.data.model.Project
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectRole
import com.example.data.model.SprintTask
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.canCompleteTask
import com.example.data.model.effectiveDurationMinutes
import com.example.data.model.resolveActiveFocusTask
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.WidgetConfig
import com.example.domain.SprintForecast
import com.example.domain.SprintForecastEngine
import com.example.domain.StartupOpsEngine
import com.example.domain.StartupOpsSummary
import com.example.notifications.MilestoneNotifier
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class FocusTimerState(
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val running: Boolean = false,
    val isIgnitionMode: Boolean = false,
    val completedSessions: Int = 0
) {
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat())

    val remainingFraction: Float
        get() = if (totalSeconds <= 0) 1f else (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    val formattedClock: String
        get() = String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
}

internal class FocusTimerSelectionTracker {
    var lastSyncedKey: String? = null
        private set

    fun onSelectionSnapshot(
        current: FocusTimerState,
        tasks: List<SprintTask>?,
        energyFilter: EnergyLevel?,
        defaultFocusMinutes: Int
    ): FocusTimerState {
        if (current.running || current.isIgnitionMode) return current

        val safeDefault = defaultFocusMinutes.coerceIn(5, 90)
        if (tasks == null) {
            val loadingKey = "loading:$safeDefault"
            if (loadingKey == lastSyncedKey) return current
            lastSyncedKey = loadingKey
            val sec = safeDefault * 60
            return current.copy(totalSeconds = sec, remainingSeconds = sec)
        }

        val activeTask = tasks.resolveActiveFocusTask(energyFilter)
        val targetMinutes = activeTask?.effectiveDurationMinutes(safeDefault) ?: safeDefault
        val key = if (activeTask != null) {
            "task:${activeTask.id}:$targetMinutes"
        } else {
            "default:$safeDefault"
        }
        if (key == lastSyncedKey) return current
        lastSyncedKey = key
        val targetSeconds = targetMinutes * 60
        return current.copy(totalSeconds = targetSeconds, remainingSeconds = targetSeconds)
    }

    fun onExplicitTaskPinned(
        current: FocusTimerState,
        task: SprintTask,
        defaultFocusMinutes: Int
    ): FocusTimerState {
        if (current.running || current.isIgnitionMode) return current
        val safeDefault = defaultFocusMinutes.coerceIn(5, 90)
        val targetMinutes = task.effectiveDurationMinutes(safeDefault)
        lastSyncedKey = "task:${task.id}:$targetMinutes"
        val targetSeconds = targetMinutes * 60
        return current.copy(totalSeconds = targetSeconds, remainingSeconds = targetSeconds)
    }

    fun recordResetOrCompletion(activeTask: SprintTask?, appliedMinutes: Int) {
        lastSyncedKey = if (activeTask != null) {
            "task:${activeTask.id}:$appliedMinutes"
        } else {
            "default:$appliedMinutes"
        }
    }
}

data class RoleCapabilities(
    val role: ProjectRole = ProjectRole.VIEWER,
    val customRole: CustomRole = CustomRole.forBaseRole(ProjectRole.VIEWER),
    val rank: Int = ProjectRole.VIEWER.defaultRank,
    val canEditContent: Boolean = false,
    val canDeleteAnyTask: Boolean = false,
    val canManageAllTasks: Boolean = false,
    val canManageFiles: Boolean = false,
    val canManageOps: Boolean = false,
    val canManageMembers: Boolean = false,
    val canManageSettings: Boolean = false,
    val canManageRoles: Boolean = false,
    val canDeleteProject: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ClearSprintViewModel(
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    private val projectRepository: ProjectRepository,
    private val gitHubRepository: GitHubRepository,
    private val preferencesRepository: PreferencesRepository,
    networkMonitor: NetworkMonitor,
    private val onWidgetRefresh: () -> Unit,
    private val onMilestoneNotification: (String, String) -> Unit,
    private val onReminderSchedule: (Int, String) -> Unit
) : ViewModel() {

    val localSettings: StateFlow<LocalSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalSettings())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val _selectedProjectId = MutableStateFlow<String?>(null)

    private val _selectedEnergyFilter = MutableStateFlow<EnergyLevel?>(null)
    val selectedEnergyFilter: StateFlow<EnergyLevel?> = _selectedEnergyFilter.asStateFlow()

    val projectsState: StateFlow<UiState<List<Project>>> = projectRepository.observeProjects(currentUserId)
        .map<List<Project>, UiState<List<Project>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing projects", root)
            emit(UiState.Error(root.message ?: "Unable to sync workspaces right now."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeProject: StateFlow<Project?> = combine(
        projectsState,
        _selectedProjectId,
        localSettings
    ) { state, explicitId, prefs ->
        val list = (state as? UiState.Success)?.data ?: return@combine null
        list.firstOrNull { it.id == explicitId }
            ?: list.firstOrNull { it.id == prefs.lastActiveProjectId }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val capabilities: StateFlow<RoleCapabilities> = activeProject.map { project ->
        if (project == null) {
            RoleCapabilities()
        } else {
            val customRole = project.customRoleFor(currentUserId)
            val role = customRole.tier
            val isOwner = currentUserId == project.ownerId
            val isAdminOrOwner = isOwner || role == ProjectRole.ADMIN
            RoleCapabilities(
                role = role,
                customRole = customRole,
                rank = customRole.rank,
                canEditContent = isOwner || (customRole.canEditTasks && role != ProjectRole.VIEWER),
                canDeleteAnyTask = isOwner || customRole.canDeleteAnyTask,
                canManageAllTasks = isOwner || (customRole.canManageAllTasks && role != ProjectRole.VIEWER),
                canManageFiles = isOwner || (customRole.canManageFiles && role != ProjectRole.VIEWER),
                canManageOps = isOwner || (customRole.canManageOps && role != ProjectRole.VIEWER),
                canManageMembers = isOwner || (isAdminOrOwner && customRole.canManageMembers),
                canManageSettings = isOwner || (isAdminOrOwner && customRole.canManageSettings),
                canManageRoles = isOwner || (isAdminOrOwner && customRole.canManageRoles),
                canDeleteProject = isOwner
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RoleCapabilities())

    val tasksState: StateFlow<UiState<List<SprintTask>>> = activeProject
        .flatMapLatest { project ->
            if (project == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                projectRepository.observeTasks(project.id, currentUserId)
                    .map<List<SprintTask>, UiState<List<SprintTask>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing tasks", root)
                        emit(UiState.Error(root.message ?: "Unable to sync sprint tasks."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val filesState: StateFlow<UiState<List<ProjectFile>>> = activeProject
        .flatMapLatest { project ->
            if (project == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                projectRepository.observeProjectFiles(project.id, currentUserId)
                    .map<List<ProjectFile>, UiState<List<ProjectFile>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing files", root)
                        emit(UiState.Error(root.message ?: "Unable to sync project files."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ledgerState: StateFlow<UiState<List<LedgerEntry>>> = activeProject
        .flatMapLatest { project ->
            if (project == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                projectRepository.observeLedger(project.id, currentUserId)
                    .map<List<LedgerEntry>, UiState<List<LedgerEntry>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing ledger", root)
                        emit(UiState.Error(root.message ?: "Unable to sync runway ledger."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val complianceState: StateFlow<UiState<List<ComplianceItem>>> = activeProject
        .flatMapLatest { project ->
            if (project == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                projectRepository.observeCompliance(project.id, currentUserId)
                    .map<List<ComplianceItem>, UiState<List<ComplianceItem>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing compliance", root)
                        emit(UiState.Error(root.message ?: "Unable to sync compliance vault."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val brainDumpsState: StateFlow<UiState<List<BrainDumpItem>>> = activeProject
        .flatMapLatest { project ->
            if (project == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                projectRepository.observeBrainDumps(project.id, currentUserId)
                    .map<List<BrainDumpItem>, UiState<List<BrainDumpItem>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing brain dumps", root)
                        emit(UiState.Error(root.message ?: "Unable to sync brain-dump inbox."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sprintForecast: StateFlow<SprintForecast> = combine(
        activeProject,
        tasksState,
        localSettings
    ) { project, tState, prefs ->
        val tasks = (tState as? UiState.Success)?.data.orEmpty()
        SprintForecastEngine.compute(
            project = project,
            tasks = tasks,
            focusBlockMinutes = prefs.focusDurationMinutes
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SprintForecast())

    val startupOpsSummary: StateFlow<StartupOpsSummary> = combine(
        activeProject,
        ledgerState,
        complianceState
    ) { project, lState, cState ->
        val ledger = (lState as? UiState.Success)?.data.orEmpty()
        val compliance = (cState as? UiState.Success)?.data.orEmpty()
        StartupOpsEngine.compute(
            project = project,
            ledger = ledger,
            compliance = compliance
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StartupOpsSummary())

    private val _githubData = MutableStateFlow(GitHubWorkspaceData())
    val githubData: StateFlow<GitHubWorkspaceData> = _githubData.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingMilestoneEmail = MutableStateFlow<MilestoneEmailDraft?>(null)
    val pendingMilestoneEmail: StateFlow<MilestoneEmailDraft?> = _pendingMilestoneEmail.asStateFlow()

    private var timerJob: Job? = null
    private val timerSelectionTracker = FocusTimerSelectionTracker()
    private var lastSyncedRepoKey: String? = null

    init {
        viewModelScope.launch {
            projectRepository.ensureUserProfile()
        }

        // Sync widget snapshot + invite self-healing + subcollection membership across all 5 subcollections
        viewModelScope.launch {
            combine(
                combine(activeProject, tasksState, filesState) { p, t, f -> Triple(p, t, f) },
                combine(ledgerState, complianceState, brainDumpsState) { l, c, b -> Triple(l, c, b) }
            ) { (project, tState, fState), (lState, cState, bState) ->
                WorkspaceSyncBundle(
                    project = project,
                    tasks = (tState as? UiState.Success)?.data.orEmpty(),
                    files = (fState as? UiState.Success)?.data.orEmpty(),
                    ledger = (lState as? UiState.Success)?.data.orEmpty(),
                    compliance = (cState as? UiState.Success)?.data.orEmpty(),
                    brainDumps = (bState as? UiState.Success)?.data.orEmpty()
                )
            }.collect { bundle ->
                val project = bundle.project
                if (project != null) {
                    syncWidgetAndMembership(bundle)
                    val repoKey = "${project.githubOwner}/${project.githubRepo}"
                    if (project.hasGitHubRepo() && repoKey != lastSyncedRepoKey) {
                        lastSyncedRepoKey = repoKey
                        refreshGitHubRepo(project.githubOwner, project.githubRepo)
                    } else if (!project.hasGitHubRepo() && lastSyncedRepoKey != null) {
                        lastSyncedRepoKey = null
                        _githubData.value = GitHubWorkspaceData()
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(tasksState, _selectedEnergyFilter, localSettings) { tState, energyFilter, settings ->
                Triple((tState as? UiState.Success)?.data, energyFilter, settings)
            }.collect { (tasks, energyFilter, settings) ->
                _timerState.update { current ->
                    timerSelectionTracker.onSelectionSnapshot(
                        current = current,
                        tasks = tasks,
                        energyFilter = energyFilter,
                        defaultFocusMinutes = settings.focusDurationMinutes
                    )
                }
            }
        }
    }

    private data class WorkspaceSyncBundle(
        val project: Project?,
        val tasks: List<SprintTask>,
        val files: List<ProjectFile>,
        val ledger: List<LedgerEntry>,
        val compliance: List<ComplianceItem>,
        val brainDumps: List<BrainDumpItem>
    )

    private fun syncWidgetAndMembership(bundle: WorkspaceSyncBundle) {
        val project = bundle.project ?: return
        val tasks = bundle.tasks
        val doneCount = tasks.count { it.taskStatus == TaskStatus.DONE }
        val pct = if (tasks.isEmpty()) 0 else (doneCount * 100) / tasks.size
        val openTasks = tasks.filter { it.taskStatus != TaskStatus.DONE }
        val focusTask = openTasks.firstOrNull { it.focused } ?: openTasks.firstOrNull()
        val secondary = openTasks.filter { it.id != focusTask?.id }
            .take(2)
            .joinToString("\n") { "• ${it.title}" }
        val deadlineStr = formatDeadlineCountdown(project.sprintDeadlineMs)

        preferencesRepository.saveWidgetSnapshot(
            projectName = project.name,
            sprintLabel = project.sprintName,
            deadlineText = deadlineStr,
            focusTaskTitle = focusTask?.title ?: "All sprint tasks shipped!",
            secondaryLines = secondary,
            progressPercent = pct
        )
        onWidgetRefresh()

        val role = project.roleFor(currentUserId)
        if (role == ProjectRole.OWNER || role == ProjectRole.ADMIN) {
            viewModelScope.launch {
                projectRepository.ensureProjectInviteSynced(project)
                projectRepository.syncSubcollectionMemberUids(
                    project = project,
                    tasks = bundle.tasks,
                    files = bundle.files,
                    ledger = bundle.ledger,
                    compliance = bundle.compliance,
                    brainDumps = bundle.brainDumps
                )
            }
        }
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
        viewModelScope.launch {
            preferencesRepository.setLastActiveProjectId(projectId)
        }
    }

    fun setEnergyFilter(level: EnergyLevel?) {
        _selectedEnergyFilter.value = if (_selectedEnergyFilter.value == level) null else level
    }

    fun createProject(
        name: String,
        description: String,
        sprintName: String,
        daysUntilDeadline: Int,
        githubOwner: String,
        githubRepo: String,
        milestoneEmailsRaw: String
    ) {
        viewModelScope.launch {
            val deadlineMs = System.currentTimeMillis() + max(1, daysUntilDeadline) * 86_400_000L
            val emails = milestoneEmailsRaw.split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.contains("@") }
            val result = projectRepository.createProject(
                name = name,
                description = description,
                sprintName = sprintName,
                sprintDeadlineMs = deadlineMs,
                githubOwner = githubOwner,
                githubRepo = githubRepo,
                milestoneEmails = emails
            )
            result.onSuccess { newId ->
                selectProject(newId)
                _statusBanner.value = "Atisa workspace created and synced."
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not create workspace."
            }
        }
    }

    fun joinProjectByCode(code: String) {
        viewModelScope.launch {
            val existing = (projectsState.value as? UiState.Success)?.data.orEmpty()
            val result = projectRepository.joinProjectByInviteCode(code, existing)
            result.onSuccess { (joinedId, roleNote) ->
                selectProject(joinedId)
                _statusBanner.value = if (roleNote == "Already a member") {
                    "You're already in this workspace — switched to it."
                } else {
                    "Joined Atisa workspace."
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Unable to join with that invite code."
            }
        }
    }

    fun regenerateInviteCode() {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageSettings) {
            _statusBanner.value = "Only Owners and Admins can refresh invite codes."
            return
        }
        viewModelScope.launch {
            projectRepository.regenerateInviteCode(project)
                .onSuccess { newCode -> _statusBanner.value = "New invite code active: $newCode" }
                .onFailure { _statusBanner.value = it.message ?: "Could not refresh invite code." }
        }
    }

    fun updateActiveProjectSettings(
        name: String,
        description: String,
        sprintName: String,
        sprintDeadlineMs: Long,
        githubOwner: String,
        githubRepo: String,
        webhookUrl: String,
        milestoneEmailsRaw: String
    ) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageSettings) {
            _statusBanner.value = "Only Owners and Admins can change workspace settings."
            return
        }
        viewModelScope.launch {
            val emails = milestoneEmailsRaw.split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.contains("@") }
            val result = projectRepository.updateProjectSettings(
                projectId = project.id,
                name = name,
                description = description,
                sprintName = sprintName,
                sprintDeadlineMs = sprintDeadlineMs,
                githubOwner = githubOwner,
                githubRepo = githubRepo,
                webhookUrl = webhookUrl,
                milestoneEmails = emails
            )
            result.onSuccess {
                _statusBanner.value = "Workspace settings saved."
                if (githubOwner.isNotBlank() && githubRepo.isNotBlank()) {
                    lastSyncedRepoKey = "${githubOwner.trim()}/${githubRepo.trim()}"
                    refreshGitHubRepo(githubOwner, githubRepo)
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to update settings."
            }
        }
    }

    // --- Custom Roles & Dual Hierarchy ---
    fun updateMemberCustomRole(targetUid: String, role: CustomRole) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageMembers) {
            _statusBanner.value = "You don't have permission to change member roles."
            return
        }
        if (!project.canOutrank(currentUserId, targetUid)) {
            _statusBanner.value = "You can only change roles for teammates ranked below you."
            return
        }
        viewModelScope.launch {
            projectRepository.updateMemberCustomRole(project, targetUid, role)
                .onSuccess { _statusBanner.value = "Updated role to ${role.name} (R${role.rank})." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to update role." }
        }
    }

    fun saveCustomRole(role: CustomRole) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageRoles) {
            _statusBanner.value = "You don't have permission to manage custom roles."
            return
        }
        viewModelScope.launch {
            projectRepository.saveCustomRole(project, role)
                .onSuccess { _statusBanner.value = "Saved role \"${role.name}\" (R${role.rank})." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save custom role." }
        }
    }

    fun deleteCustomRole(roleId: String) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageRoles) {
            _statusBanner.value = "You don't have permission to delete custom roles."
            return
        }
        viewModelScope.launch {
            projectRepository.deleteCustomRole(project, roleId)
                .onSuccess { _statusBanner.value = "Custom role deleted." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to delete custom role." }
        }
    }

    fun updateMemberSupervisor(targetUid: String, supervisorUid: String?) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageMembers) {
            _statusBanner.value = "You don't have permission to edit the reporting hierarchy."
            return
        }
        viewModelScope.launch {
            projectRepository.updateMemberSupervisor(project, targetUid, supervisorUid)
                .onSuccess {
                    val label = supervisorUid?.let { project.memberNames[it] } ?: "Top level"
                    _statusBanner.value = "Reporting line updated ($label)."
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to update reporting line." }
        }
    }

    fun updateDefaultJoinRole(role: CustomRole) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageRoles && !capabilities.value.canManageSettings) {
            _statusBanner.value = "Only Owners and Admins can change the default invite role."
            return
        }
        viewModelScope.launch {
            projectRepository.updateDefaultJoinRole(project, role)
                .onSuccess { _statusBanner.value = "New invitees will join as ${role.name}." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to update default join role." }
        }
    }

    fun removeMember(targetUid: String) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageMembers) return
        if (!project.canOutrank(currentUserId, targetUid)) {
            _statusBanner.value = "You can only remove teammates ranked below you."
            return
        }
        viewModelScope.launch {
            projectRepository.removeMember(project, targetUid)
                .onSuccess { _statusBanner.value = "Teammate removed from workspace." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to remove member." }
        }
    }

    // --- Tasks, Energy Routing & Implementation Intentions ---
    fun createTask(
        title: String,
        description: String,
        priority: TaskPriority,
        energyLevel: EnergyLevel = EnergyLevel.FLOW,
        ifStuckPlan: String = "",
        assigneeUid: String,
        assigneeName: String,
        daysUntilDue: Int,
        estimateMinutes: Int,
        milestone: Boolean,
        focused: Boolean,
        substepsRaw: String,
        githubIssueNumber: Long = 0L
    ) {
        val title = title.trim()
        if (title.length < 2) {
            _statusBanner.value = "Task title must be at least 2 characters."
            return
        }
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) {
            _statusBanner.value = "Your role cannot create tasks."
            return
        }
        if (!project.canAssignTaskTo(currentUserId, assigneeUid)) {
            _statusBanner.value = "You can only assign tasks to yourself or teammates ranked at or below you."
            return
        }
        viewModelScope.launch {
            val dueMs = if (daysUntilDue > 0) {
                System.currentTimeMillis() + daysUntilDue * 86_400_000L
            } else {
                project.sprintDeadlineMs
            }
            val substeps = substepsRaw.lines()
                .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                .filter { it.isNotEmpty() }
                .take(10)
            projectRepository.createTask(
                project = project,
                title = title,
                description = description,
                priority = priority,
                energyLevel = energyLevel,
                ifStuckPlan = ifStuckPlan,
                assigneeUid = assigneeUid,
                assigneeName = assigneeName,
                dueDateMs = dueMs,
                estimateMinutes = estimateMinutes,
                milestone = milestone,
                focused = focused,
                substeps = substeps,
                githubIssueNumber = githubIssueNumber
            ).onSuccess {
                _statusBanner.value = if (milestone) "Milestone added to sprint." else "Task added."
            }.onFailure {
                _statusBanner.value = it.message ?: "Could not add task."
            }
        }
    }

    fun importGitHubIssueAsTask(issue: GitHubIssueDto) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) {
            _statusBanner.value = "Your role cannot import issues."
            return
        }
        createTask(
            title = "#${issue.number} ${issue.title}".take(120),
            description = (issue.body ?: "Imported from GitHub issue #${issue.number}\n${issue.htmlUrl}").take(900),
            priority = TaskPriority.MEDIUM,
            energyLevel = EnergyLevel.FLOW,
            ifStuckPlan = "Reproduce minimal case in test before refactoring",
            assigneeUid = currentUserId,
            assigneeName = project.memberNames[currentUserId] ?: currentUserName,
            daysUntilDue = 3,
            estimateMinutes = 25,
            milestone = false,
            focused = false,
            substepsRaw = "Inspect issue scope\nImplement minimal fix\nVerify & close PR",
            githubIssueNumber = issue.number.toLong()
        )
    }

    fun updateTaskStatus(task: SprintTask, newStatus: TaskStatus) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) {
            _statusBanner.value = "Read-only role cannot update tasks."
            return
        }
        if (!project.canCompleteTask(currentUserId, task)) {
            _statusBanner.value = "Only the assigned member or Workspace Owner can complete this task."
            return
        }
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>("status" to newStatus.name)
            if (newStatus == TaskStatus.DONE && task.focused) {
                updates["focused"] = false
            }
            projectRepository.updateTask(project.id, task.id, updates)
                .onSuccess {
                    if (newStatus == TaskStatus.DONE) {
                        projectRepository.setFocusPresence(
                            projectId = project.id,
                            taskTitle = if (_timerState.value.running) "Next sprint step" else null,
                            incrementMomentum = true
                        )
                        if (task.milestone) {
                            triggerMilestoneEmailFlow(project, task.title)
                        }
                    }
                }
                .onFailure {
                    _statusBanner.value = it.message ?: "Unable to update task."
                }
        }
    }

    fun toggleSubstep(task: SprintTask, step: String) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        if (!project.canModifyTask(currentUserId, task)) return
        val updated = task.completedSubsteps.toMutableList()
        val checkingOff = step !in updated
        if (!checkingOff) updated.remove(step) else updated.add(step)
        viewModelScope.launch {
            projectRepository.updateTask(
                project.id,
                task.id,
                mapOf("completedSubsteps" to updated.take(10))
            )
            if (checkingOff) {
                // Every completed micro-step banks non-punitive momentum
                projectRepository.setFocusPresence(
                    projectId = project.id,
                    taskTitle = if (_timerState.value.running) task.title else null,
                    mode = if (_timerState.value.isIgnitionMode) "IGNITION_2M" else "FOCUS",
                    incrementMomentum = true
                )
            }
        }
    }

    fun addSubstep(task: SprintTask, rawStep: String) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) {
            _statusBanner.value = "Read-only role cannot add microsteps."
            return
        }
        if (!project.canModifyTask(currentUserId, task)) {
            _statusBanner.value = "You can only update tasks you own, are assigned to, or supervise."
            return
        }
        val cleanStep = rawStep.trim().take(140)
        if (cleanStep.isBlank()) return
        if (task.substeps.size >= 10) {
            _statusBanner.value = "Maximum 10 microsteps per task."
            return
        }
        if (task.substeps.any { it.equals(cleanStep, ignoreCase = true) }) {
            _statusBanner.value = "That microstep already exists."
            return
        }
        val updated = (task.substeps + cleanStep).take(10)
        viewModelScope.launch {
            projectRepository.updateTask(
                project.id,
                task.id,
                mapOf("substeps" to updated)
            ).onFailure {
                _statusBanner.value = it.message ?: "Unable to add microstep."
            }
        }
    }

    fun pinFocusTask(task: SprintTask) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        if (!project.canModifyTask(currentUserId, task)) return
        _timerState.update { current ->
            timerSelectionTracker.onExplicitTaskPinned(
                current = current,
                task = task,
                defaultFocusMinutes = localSettings.value.focusDurationMinutes
            )
        }
        val currentTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            currentTasks.filter { it.focused && it.id != task.id }.forEach { other ->
                projectRepository.updateTask(project.id, other.id, mapOf("focused" to false))
            }
            projectRepository.updateTask(
                project.id,
                task.id,
                mapOf(
                    "focused" to true,
                    "status" to if (task.taskStatus == TaskStatus.TODO) TaskStatus.IN_PROGRESS.name else task.status
                )
            ).onSuccess {
                _statusBanner.value = "Locked \"${task.title}\" into Focus Now."
            }
        }
    }

    fun deleteTask(task: SprintTask) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        if (!project.canDeleteTask(currentUserId, task.creatorId)) {
            _statusBanner.value = "Only the task creator or a higher-ranked role with delete permission can remove this task."
            return
        }
        viewModelScope.launch {
            projectRepository.deleteTask(project.id, task.id)
                .onSuccess { _statusBanner.value = "Task removed." }
                .onFailure { _statusBanner.value = it.message ?: "Unable to delete task." }
        }
    }

    // --- Neurodivergent Brain-Dump Capture & 1-Tap Triage ---
    fun captureBrainDump(text: String) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) {
            _statusBanner.value = "Read-only role cannot add parking lot notes."
            return
        }
        viewModelScope.launch {
            projectRepository.addBrainDump(project, text)
                .onSuccess { _statusBanner.value = "Thought parked safely — stay in focus." }
                .onFailure { _statusBanner.value = it.message ?: "Could not park note." }
        }
    }

    fun triageBrainDumpToTask(dump: BrainDumpItem, energyLevel: EnergyLevel = EnergyLevel.QUICK_WIN) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        viewModelScope.launch {
            val est = if (energyLevel == EnergyLevel.QUICK_WIN) 10 else 25
            projectRepository.createTask(
                project = project,
                title = dump.text.take(120),
                description = "Triaged from Focus Parking Lot",
                priority = TaskPriority.MEDIUM,
                energyLevel = energyLevel,
                ifStuckPlan = "",
                assigneeUid = currentUserId,
                assigneeName = project.memberNames[currentUserId] ?: currentUserName,
                dueDateMs = project.sprintDeadlineMs,
                estimateMinutes = est,
                milestone = false,
                focused = false,
                substeps = emptyList()
            ).onSuccess {
                projectRepository.markBrainDumpTriaged(project.id, dump.id, "TASK")
                _statusBanner.value = "Converted parked note to ${energyLevel.label} task."
            }
        }
    }

    fun triageBrainDumpToCompliance(dump: BrainDumpItem) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        viewModelScope.launch {
            projectRepository.addComplianceItem(
                project = project,
                title = dump.text.take(140),
                pillar = CompliancePillar.DPDP_AI,
                mandatoryStage = "Triaged",
                dueDateMs = System.currentTimeMillis() + 14 * 86_400_000L,
                assigneeUid = currentUserId,
                assigneeName = project.memberNames[currentUserId] ?: currentUserName,
                evidenceUrl = "",
                notes = "Captured from Focus Parking Lot"
            ).onSuccess {
                projectRepository.markBrainDumpTriaged(project.id, dump.id, "COMPLIANCE")
                _statusBanner.value = "Moved parked note into Compliance Vault."
            }
        }
    }

    fun dismissBrainDump(dump: BrainDumpItem) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent) return
        viewModelScope.launch {
            projectRepository.markBrainDumpTriaged(project.id, dump.id, "DISMISSED")
        }
    }

    // --- Atisa Startup Ops: Treasury, Runway Ledger, Cloud Credits & India Compliance ---
    fun updateTreasury(cashReserveInr: Double, usdToInrRate: Double) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps) {
            _statusBanner.value = "Your role does not have Ops/Treasury permission."
            return
        }
        viewModelScope.launch {
            projectRepository.updateProjectTreasury(project.id, cashReserveInr, usdToInrRate)
                .onSuccess { _statusBanner.value = "Treasury & FX baseline updated." }
                .onFailure { _statusBanner.value = it.message ?: "Could not update treasury." }
        }
    }

    fun addLedgerEntry(
        title: String,
        category: LedgerCategory,
        amount: Double,
        currency: CurrencyCode,
        recurringMonthly: Boolean,
        creditRemaining: Double,
        daysUntilExpiry: Int,
        tdsApplicable: Boolean,
        tdsRatePercent: Double,
        gstIncluded: Boolean,
        msmeVendor: Boolean,
        paid: Boolean,
        notes: String
    ) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps) {
            _statusBanner.value = "Your role does not have Ops/Ledger permission."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val expiryMs = if (daysUntilExpiry > 0) now + daysUntilExpiry * 86_400_000L else 0L
            val invoiceMs = if (msmeVendor && !paid) now else 0L
            projectRepository.addLedgerEntry(
                project = project,
                title = title,
                category = category,
                amount = amount,
                currency = currency,
                recurringMonthly = recurringMonthly,
                creditRemaining = creditRemaining,
                expiryDateMs = expiryMs,
                tdsApplicable = tdsApplicable,
                tdsRatePercent = tdsRatePercent,
                gstIncluded = gstIncluded,
                msmeVendor = msmeVendor,
                vendorInvoiceMs = invoiceMs,
                paid = paid,
                notes = notes
            ).onSuccess {
                _statusBanner.value = if (category.isCreditPool) "Cloud credit pool tracked." else "Ledger entry recorded."
            }.onFailure {
                _statusBanner.value = it.message ?: "Failed to record ledger entry."
            }
        }
    }

    fun markLedgerEntryPaid(entry: LedgerEntry, paid: Boolean) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps) return
        viewModelScope.launch {
            projectRepository.updateLedgerEntry(project.id, entry.id, mapOf("paid" to paid))
                .onSuccess { _statusBanner.value = if (paid) "Marked vendor invoice paid." else "Marked invoice unpaid." }
        }
    }

    fun updateCreditPoolRemaining(entry: LedgerEntry, remaining: Double) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps) return
        viewModelScope.launch {
            projectRepository.updateLedgerEntry(
                project.id,
                entry.id,
                mapOf("creditRemaining" to remaining.coerceAtLeast(0.0))
            ).onSuccess {
                _statusBanner.value = "Updated remaining credit balance."
            }
        }
    }

    fun deleteLedgerEntry(entry: LedgerEntry) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps) return
        viewModelScope.launch {
            projectRepository.deleteLedgerEntry(project.id, entry.id)
                .onSuccess { _statusBanner.value = "Ledger entry removed." }
        }
    }

    fun seedIndiaCompliancePack() {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent && !capabilities.value.canManageOps) {
            _statusBanner.value = "Read-only role cannot seed compliance items."
            return
        }
        viewModelScope.launch {
            projectRepository.seedIndiaCompliancePack(project)
                .onSuccess { count -> _statusBanner.value = "Seeded $count India AI & statutory compliance items." }
                .onFailure { _statusBanner.value = it.message ?: "Unable to seed compliance pack." }
        }
    }

    fun addComplianceItem(
        title: String,
        pillar: CompliancePillar,
        mandatoryStage: String,
        daysUntilDue: Int,
        evidenceUrl: String,
        notes: String
    ) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent && !capabilities.value.canManageOps) {
            _statusBanner.value = "Read-only role cannot add compliance items."
            return
        }
        viewModelScope.launch {
            val dueMs = if (daysUntilDue > 0) System.currentTimeMillis() + daysUntilDue * 86_400_000L else 0L
            projectRepository.addComplianceItem(
                project = project,
                title = title,
                pillar = pillar,
                mandatoryStage = mandatoryStage,
                dueDateMs = dueMs,
                assigneeUid = currentUserId,
                assigneeName = project.memberNames[currentUserId] ?: currentUserName,
                evidenceUrl = evidenceUrl,
                notes = notes
            ).onSuccess {
                _statusBanner.value = "Compliance checkpoint added."
            }.onFailure {
                _statusBanner.value = it.message ?: "Failed to add compliance item."
            }
        }
    }

    fun cycleComplianceStatus(item: ComplianceItem) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canEditContent && !capabilities.value.canManageOps) return
        val next = when (item.complianceStatus) {
            ComplianceStatus.PENDING -> ComplianceStatus.IN_REVIEW
            ComplianceStatus.IN_REVIEW -> ComplianceStatus.COMPLIANT
            ComplianceStatus.COMPLIANT -> ComplianceStatus.PENDING
        }
        viewModelScope.launch {
            projectRepository.updateComplianceItem(project.id, item.id, mapOf("status" to next.name))
                .onSuccess {
                    if (next == ComplianceStatus.COMPLIANT) {
                        projectRepository.setFocusPresence(
                            projectId = project.id,
                            taskTitle = if (_timerState.value.running) "Active sprint step" else null,
                            incrementMomentum = true
                        )
                        _statusBanner.value = "Marked \"${item.title}\" compliant."
                    }
                }
        }
    }

    fun deleteComplianceItem(item: ComplianceItem) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageOps && item.creatorId != currentUserId) {
            _statusBanner.value = "Only Ops Managers or the creator can remove compliance checkpoints."
            return
        }
        viewModelScope.launch {
            projectRepository.deleteComplianceItem(project.id, item.id)
                .onSuccess { _statusBanner.value = "Compliance item removed." }
        }
    }

    // --- Project Files ---
    fun addProjectFile(
        name: String,
        path: String,
        category: FileCategory,
        url: String,
        notes: String,
        tagsRaw: String
    ) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageFiles) {
            _statusBanner.value = "Your role cannot add project files."
            return
        }
        viewModelScope.launch {
            val tags = tagsRaw.split(",", " ").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }
            projectRepository.createProjectFile(project, name, path, category, url, notes, tags)
                .onSuccess { _statusBanner.value = "File indexed for team search." }
                .onFailure { _statusBanner.value = it.message ?: "Unable to save file." }
        }
    }

    fun deleteProjectFile(file: ProjectFile) {
        val project = activeProject.value ?: return
        if (!capabilities.value.canManageFiles) return
        viewModelScope.launch {
            projectRepository.deleteProjectFile(project.id, file.id)
                .onSuccess { _statusBanner.value = "File removed." }
                .onFailure { _statusBanner.value = it.message ?: "Unable to delete file." }
        }
    }

    // --- GitHub Live Sync ---
    fun refreshGitHubRepo(owner: String? = null, repo: String? = null) {
        val project = activeProject.value
        val targetOwner = owner ?: project?.githubOwner.orEmpty()
        val targetRepo = repo ?: project?.githubRepo.orEmpty()
        if (targetOwner.isBlank() || targetRepo.isBlank()) return

        viewModelScope.launch {
            _githubData.update { it.copy(isLoading = true, errorMessage = null) }
            val result = gitHubRepository.fetchRepoWorkspace(
                owner = targetOwner,
                repo = targetRepo,
                personalAccessToken = localSettings.value.githubToken
            )
            result.onSuccess { data ->
                _githubData.value = data
            }.onFailure { err ->
                _githubData.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Could not load GitHub repository."
                    )
                }
            }
        }
    }

    // --- Milestone Email Notification Flow ---
    private fun triggerMilestoneEmailFlow(project: Project, milestoneTitle: String) {
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val doneCount = tasks.count { it.taskStatus == TaskStatus.DONE }
        val baseDraft = MilestoneNotifier.buildMilestoneDraft(
            project = project,
            milestoneTitle = milestoneTitle,
            completedCount = doneCount,
            totalCount = max(1, tasks.size),
            completedByName = currentUserName
        )
        onMilestoneNotification(project.name, milestoneTitle)

        viewModelScope.launch {
            if (project.webhookUrl.startsWith("https://")) {
                val (sent, note) = MilestoneNotifier.tryAutoDispatchWebhook(project.webhookUrl, baseDraft)
                _pendingMilestoneEmail.value = baseDraft.copy(
                    webhookDispatched = sent,
                    webhookStatusNote = note
                )
            } else {
                _pendingMilestoneEmail.value = baseDraft
            }
        }
    }

    fun triggerManualMilestoneDigest() {
        val project = activeProject.value ?: return
        triggerMilestoneEmailFlow(project, "${project.sprintName} Progress Check-In")
    }

    fun dismissMilestoneEmailSheet() {
        _pendingMilestoneEmail.value = null
    }

    // --- Neurodivergent Focus Timer + 2-Minute Micro-Start Ignition + Body-Doubling ---
    fun toggleTimer(activeTaskTitle: String = "Sprint execution") {
        if (_timerState.value.running) {
            pauseTimer()
        } else {
            startTimer(activeTaskTitle = activeTaskTitle, ignitionMode = _timerState.value.isIgnitionMode)
        }
    }

    fun startTwoMinuteIgnition(activeTaskTitle: String = "2-minute micro-start") {
        timerJob?.cancel()
        _timerState.update {
            it.copy(
                totalSeconds = 120,
                remainingSeconds = 120,
                running = false,
                isIgnitionMode = true
            )
        }
        startTimer(activeTaskTitle = activeTaskTitle, ignitionMode = true)
    }

    private fun startTimer(activeTaskTitle: String, ignitionMode: Boolean) {
        timerJob?.cancel()
        _timerState.update { it.copy(running = true, isIgnitionMode = ignitionMode) }
        val projectId = activeProject.value?.id.orEmpty()
        if (projectId.isNotBlank() && capabilities.value.canEditContent) {
            viewModelScope.launch {
                projectRepository.setFocusPresence(
                    projectId = projectId,
                    taskTitle = activeTaskTitle,
                    mode = if (ignitionMode) "IGNITION_2M" else "FOCUS"
                )
            }
        }

        timerJob = viewModelScope.launch {
            while (_timerState.value.running && _timerState.value.remainingSeconds > 0) {
                delay(1000L)
                _timerState.update { state ->
                    val next = (state.remainingSeconds - 1).coerceAtLeast(0)
                    state.copy(remainingSeconds = next)
                }
            }
            if (_timerState.value.remainingSeconds == 0) {
                val wasIgnition = _timerState.value.isIgnitionMode
                val activeTask = currentActiveFocusTask()
                val targetMins = currentTargetDurationMinutes()
                val fullBlockSec = targetMins * 60
                timerSelectionTracker.recordResetOrCompletion(activeTask, targetMins)
                _timerState.update {
                    it.copy(
                        running = false,
                        isIgnitionMode = false,
                        totalSeconds = fullBlockSec,
                        remainingSeconds = fullBlockSec,
                        completedSessions = it.completedSessions + 1
                    )
                }
                if (projectId.isNotBlank() && capabilities.value.canEditContent) {
                    projectRepository.setFocusPresence(
                        projectId = projectId,
                        taskTitle = null,
                        incrementMomentum = true
                    )
                }
                _statusBanner.value = if (wasIgnition) {
                    "2-minute ignition complete (+1 Momentum). Friction broken — tap Start Focus to continue or rest."
                } else {
                    "Focus block complete (+1 Momentum). Step away for a 5-minute sensory reset."
                }
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        _timerState.update { it.copy(running = false) }
        val projectId = activeProject.value?.id.orEmpty()
        if (projectId.isNotBlank() && capabilities.value.canEditContent) {
            viewModelScope.launch {
                projectRepository.setFocusPresence(projectId = projectId, taskTitle = null)
            }
        }
    }

    private fun currentActiveFocusTask(): SprintTask? {
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        return tasks.resolveActiveFocusTask(_selectedEnergyFilter.value)
    }

    private fun currentTargetDurationMinutes(): Int {
        val fallback = localSettings.value.focusDurationMinutes.coerceIn(5, 90)
        return currentActiveFocusTask()?.effectiveDurationMinutes(fallback) ?: fallback
    }

    fun resetTimer(minutes: Int = currentTargetDurationMinutes()) {
        timerJob?.cancel()
        val clampedMins = minutes.coerceIn(1, 240)
        val sec = clampedMins * 60
        timerSelectionTracker.recordResetOrCompletion(currentActiveFocusTask(), clampedMins)
        _timerState.value = _timerState.value.copy(
            totalSeconds = sec,
            remainingSeconds = sec,
            running = false,
            isIgnitionMode = false
        )
        val projectId = activeProject.value?.id.orEmpty()
        if (projectId.isNotBlank() && capabilities.value.canEditContent) {
            viewModelScope.launch {
                projectRepository.setFocusPresence(projectId = projectId, taskTitle = null)
            }
        }
    }

    // --- Preferences, Dark Mode, Reminders & Widget ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setCalmMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCalmMode(enabled)
            projectRepository.updateUserFocusSettings(
                focusMinutes = localSettings.value.focusDurationMinutes,
                reminderIntervalMinutes = localSettings.value.reminderIntervalMinutes,
                calmModeEnabled = enabled
            )
        }
    }

    fun setFocusDuration(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setFocusDuration(minutes)
            if (currentActiveFocusTask() == null && !_timerState.value.running && !_timerState.value.isIgnitionMode) {
                resetTimer(minutes)
            }
            projectRepository.updateUserFocusSettings(
                focusMinutes = minutes,
                reminderIntervalMinutes = localSettings.value.reminderIntervalMinutes,
                calmModeEnabled = localSettings.value.calmModeEnabled
            )
        }
    }

    fun setReminderInterval(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setReminderInterval(minutes)
            val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
            val focusTitle = tasks.firstOrNull { it.focused && it.taskStatus != TaskStatus.DONE }?.title
                ?: tasks.firstOrNull { it.taskStatus != TaskStatus.DONE }?.title
                ?: "your next micro-step"
            onReminderSchedule(minutes, focusTitle)
            projectRepository.updateUserFocusSettings(
                focusMinutes = localSettings.value.focusDurationMinutes,
                reminderIntervalMinutes = minutes,
                calmModeEnabled = localSettings.value.calmModeEnabled
            )
            _statusBanner.value = if (minutes == 0) {
                "Gentle reminders paused."
            } else {
                "Gentle check-ins scheduled every $minutes min."
            }
        }
    }

    fun setGitHubToken(token: String) {
        viewModelScope.launch {
            preferencesRepository.setGitHubToken(token)
            _statusBanner.value = if (token.isBlank()) "Local GitHub token cleared." else "GitHub token saved on-device."
            refreshGitHubRepo()
        }
    }

    fun updateWidgetConfig(config: WidgetConfig) {
        viewModelScope.launch {
            preferencesRepository.updateWidgetConfig(config)
            onWidgetRefresh()
            _statusBanner.value = "Home screen widget updated."
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun formatDeadlineCountdown(deadlineMs: Long): String {
        if (deadlineMs <= 0L) return "No deadline"
        val diffMs = deadlineMs - System.currentTimeMillis()
        val days = (diffMs / 86_400_000L).toInt()
        return when {
            days < 0 -> "${-days}d past target"
            days == 0 -> "Target: Today"
            days == 1 -> "1d remaining"
            days <= 14 -> "${days}d remaining"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(deadlineMs))
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "AtisaOSViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
