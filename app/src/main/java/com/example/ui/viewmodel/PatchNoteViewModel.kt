package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.PatchNoteRepository
import com.example.data.model.AppNotification
import com.example.data.model.AppRole
import com.example.data.model.HistoryEntry
import com.example.data.model.KpiMetrics
import com.example.data.model.RiskLevel
import com.example.data.model.RoleAccessGuard
import com.example.data.model.StaffInvite
import com.example.data.model.StaffMember
import com.example.data.model.Ticket
import com.example.data.model.TicketKind
import com.example.data.model.TicketPriority
import com.example.data.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class PatchNoteDashboardState(
  val currentAccount: UserAccount?,
  val effectiveRole: AppRole,
  val tickets: List<Ticket>,
  val staff: List<StaffMember>,
  val history: List<HistoryEntry>,
  val notifications: List<AppNotification>,
  val userAccounts: List<UserAccount>,
  val staffInvites: List<StaffInvite>,
  val kpi: KpiMetrics,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PatchNoteViewModel(
  private val repository: PatchNoteRepository,
  private val currentUserId: String,
  private val currentUserName: String,
  private val currentUserEmail: String?,
  private val isEmailVerified: Boolean,
) : ViewModel() {

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _feedbackBanner = MutableStateFlow<String?>(null)
  val feedbackBanner: StateFlow<String?> = _feedbackBanner.asStateFlow()

  private val _registrationReady = MutableStateFlow(false)

  init {
    viewModelScope.launch {
      repository.registerOrSyncUserAccount()
        .onFailure { err -> Log.w(TAG, "Account registration warning", err) }
      _registrationReady.value = true
    }
  }

  private fun currentEffectiveRole(account: UserAccount?): AppRole {
    return RoleAccessGuard.resolveEffectiveRole(
      email = currentUserEmail,
      isEmailVerified = isEmailVerified,
      persistedRole = account?.roleEnum(),
      hasStaffInvite = false,
    )
  }

  val uiState: StateFlow<UiState<PatchNoteDashboardState>> = combine(
    _registrationReady,
    repository.observeCurrentUserAccount(),
  ) { ready, account -> ready to account }
    .flatMapLatest { (ready, account) ->
      if (!ready) {
        kotlinx.coroutines.flow.flowOf(UiState.Loading)
      } else {
        val role = currentEffectiveRole(account)
        combine(
          repository.observeTicketsForRole(role),
          repository.observeStaff(role),
          repository.observeHistory(role),
          repository.observeNotifications(role),
          repository.observeAllUserAccounts(role),
          repository.observeStaffInvites(role),
        ) { values ->
          @Suppress("UNCHECKED_CAST")
          val tickets = values[0] as List<Ticket>
          @Suppress("UNCHECKED_CAST")
          val staff = values[1] as List<StaffMember>
          @Suppress("UNCHECKED_CAST")
          val history = values[2] as List<HistoryEntry>
          @Suppress("UNCHECKED_CAST")
          val notifications = values[3] as List<AppNotification>
          @Suppress("UNCHECKED_CAST")
          val accounts = values[4] as List<UserAccount>
          @Suppress("UNCHECKED_CAST")
          val invites = values[5] as List<StaffInvite>

          UiState.Success(
            PatchNoteDashboardState(
              currentAccount = account,
              effectiveRole = role,
              tickets = tickets,
              staff = staff,
              history = history,
              notifications = notifications,
              userAccounts = accounts,
              staffInvites = invites,
              kpi = KpiMetrics.compute(tickets),
            )
          ) as UiState<PatchNoteDashboardState>
        }
      }
    }
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing PatchNote RBAC state", rootError)
      emit(UiState.Error(rootError.localizedMessage ?: "Ошибка загрузки данных из Firestore"))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Loading,
    )

  private fun activeRoleOrUser(): AppRole {
    return (uiState.value as? UiState.Success)?.data?.effectiveRole
      ?: RoleAccessGuard.resolveEffectiveRole(currentUserEmail, isEmailVerified, null, false)
  }

  fun clearFeedback() {
    _feedbackBanner.value = null
  }

  fun resetDemoData() {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: только Администратор может сбрасывать демо-данные"
      return
    }
    launchAction("Демо-данные КазНУ восстановлены") {
      repository.resetDemoData()
    }
  }

  fun setUserRole(targetAccount: UserAccount, newRole: AppRole) {
    if (!RoleAccessGuard.canManageUsersAndRoles(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: управление ролями доступно только Администратору"
      return
    }
    launchAction("Роль пользователя ${targetAccount.displayName} обновлена: ${newRole.shortRu}") {
      repository.setUserRoleByAdmin(targetAccount, newRole)
    }
  }

  fun grantStaffInvite(
    email: String,
    fullName: String,
    department: String,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canManageUsersAndRoles(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: назначение персонала доступно только Администратору"
      return
    }
    launchAction("Права «Персонал» выданы для $email", onDone) {
      repository.grantStaffInviteByEmail(email, fullName, department)
    }
  }

  fun revokeStaffInvite(emailKey: String) {
    if (!RoleAccessGuard.canManageUsersAndRoles(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён"
      return
    }
    launchAction("Приглашение $emailKey отозвано") {
      repository.revokeStaffInvite(emailKey)
    }
  }

  fun createTicket(
    kind: TicketKind,
    title: String,
    category: String,
    location: String,
    description: String,
    proposedSolution: String,
    expectedEffect: String,
    beforePhotoBase64: String,
    onDone: () -> Unit = {},
  ) {
    val role = activeRoleOrUser()
    if (!RoleAccessGuard.canAccessUserPortal(role)) {
      _feedbackBanner.value = "Доступ запрещён для текущей роли"
      return
    }
    launchAction(
      successMessage = if (kind == TicketKind.PROBLEM) "Заявка отправлена и синхронизирована!" else "Kaizen-идея отправлена на рассмотрение!",
      onSuccess = onDone,
    ) {
      repository.createTicket(
        kind = kind,
        title = title,
        category = category,
        location = location,
        description = description,
        proposedSolution = proposedSolution,
        expectedEffect = expectedEffect,
        authorName = currentUserName,
        beforePhotoBase64 = beforePhotoBase64,
        actorRole = role,
      )
    }
  }

  fun assignProblem(
    ticket: Ticket,
    priority: TicketPriority,
    assigneeName: String,
    assigneeDepartment: String,
    deadlineHours: Long,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: назначение доступно только Администратору"
      return
    }
    launchAction("Исполнитель $assigneeName назначен", onDone) {
      repository.assignProblem(ticket, priority, assigneeName, assigneeDepartment, deadlineHours)
    }
  }

  fun acceptTask(ticket: Ticket, staffName: String) {
    if (!RoleAccessGuard.canAccessStaffPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: действие доступно только Персоналу"
      return
    }
    launchAction("Задача принята в работу") {
      repository.acceptTaskByStaff(ticket, staffName)
    }
  }

  fun reportDelay(ticket: Ticket, reason: String, onDone: () -> Unit = {}) {
    if (!RoleAccessGuard.canAccessStaffPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: действие доступно только Персоналу"
      return
    }
    launchAction("Причина задержки зафиксирована", onDone) {
      repository.reportDelay(ticket, reason)
    }
  }

  fun submitCompletionReport(
    ticket: Ticket,
    comment: String,
    afterPhotoBase64: String,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canAccessStaffPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: действие доступно только Персоналу"
      return
    }
    launchAction("Отчёт «После» отправлен на проверку", onDone) {
      repository.submitCompletionReport(ticket, comment, afterPhotoBase64)
    }
  }

  fun confirmCompletionWithRating(
    ticket: Ticket,
    rating: Int,
    feedback: String,
    onDone: () -> Unit = {},
  ) {
    val role = activeRoleOrUser()
    if (role != AppRole.ADMIN && ticket.authorUid != currentUserId) {
      _feedbackBanner.value = "Доступ запрещён: вы можете подтверждать только свои заявки"
      return
    }
    launchAction("Выполнение подтверждено ($rating ★)", onDone) {
      repository.confirmCompletionWithRating(ticket, rating, feedback, role)
    }
  }

  fun returnForRework(
    ticket: Ticket,
    reason: String,
    onDone: () -> Unit = {},
  ) {
    val role = activeRoleOrUser()
    if (role != AppRole.ADMIN && ticket.authorUid != currentUserId) {
      _feedbackBanner.value = "Доступ запрещён: вы можете возвращать только свои заявки"
      return
    }
    launchAction("Заявка возвращена на доработку", onDone) {
      repository.returnForRework(ticket, reason, role)
    }
  }

  fun approveKaizen(
    ticket: Ticket,
    feasibilityNote: String,
    riskLevel: RiskLevel,
    resourceEstimate: String,
    assigneeName: String,
    assigneeDepartment: String,
    deadlineHours: Long,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: экспертиза Kaizen доступна только Администратору"
      return
    }
    launchAction("Kaizen-идея одобрена и назначена", onDone) {
      repository.approveKaizenAndAssign(
        ticket, feasibilityNote, riskLevel, resourceEstimate, assigneeName, assigneeDepartment, deadlineHours
      )
    }
  }

  fun rejectKaizen(
    ticket: Ticket,
    rejectionReason: String,
    feasibilityNote: String,
    riskLevel: RiskLevel,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён: экспертиза Kaizen доступна только Администратору"
      return
    }
    launchAction("Kaizen-идея мотивированно отклонена", onDone) {
      repository.rejectKaizen(ticket, rejectionReason, feasibilityNote, riskLevel)
    }
  }

  fun addStaffMember(
    fullName: String,
    department: String,
    specialization: String,
    phone: String,
    onDone: () -> Unit = {},
  ) {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён"
      return
    }
    launchAction("Сотрудник добавлен в штат", onDone) {
      repository.addStaffMember(fullName, department, specialization, phone)
    }
  }

  fun toggleStaffActive(staffId: String, active: Boolean) {
    if (!RoleAccessGuard.canAccessAdminPortal(activeRoleOrUser())) {
      _feedbackBanner.value = "Доступ запрещён"
      return
    }
    launchAction(if (active) "Сотрудник активирован" else "Сотрудник переведён в резерв") {
      repository.toggleStaffActive(staffId, active)
    }
  }

  fun markNotificationRead(notifId: String) {
    viewModelScope.launch {
      repository.markNotificationRead(notifId)
    }
  }

  private fun launchAction(
    successMessage: String,
    onSuccess: () -> Unit = {},
    block: suspend () -> Result<Unit>,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val result = block()
      _isBusy.value = false
      result.onSuccess {
        _feedbackBanner.value = successMessage
        onSuccess()
      }.onFailure { err ->
        _feedbackBanner.value = "Ошибка: ${err.localizedMessage ?: "операция не выполнена"}"
      }
    }
  }

  private companion object {
    const val TAG = "PatchNoteVM"
  }
}
