package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AppRole
import com.example.data.model.HistoryEntry
import com.example.data.model.RiskLevel
import com.example.data.model.RoleAccessGuard
import com.example.data.model.StaffInvite
import com.example.data.model.StaffMember
import com.example.data.model.Ticket
import com.example.data.model.TicketKind
import com.example.data.model.TicketPriority
import com.example.data.model.TicketStatus
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class PatchNoteRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Для доступа к PatchNote необходимо войти через Google.")
  }

  private fun requireVerifiedAdmin(): String {
    val user = auth.currentUser
      ?: throw SecurityException("Требуется авторизация")
    if (!RoleAccessGuard.isCreatorAdminEmail(user.email, user.isEmailVerified)) {
      throw SecurityException("Доступ запрещён: права Администратора закреплены только за создателем системы.")
    }
    return user.uid
  }

  private suspend fun requireStaffOrAdmin(): Pair<String, AppRole> {
    val uid = requireUserId()
    val user = auth.currentUser!!
    if (RoleAccessGuard.isCreatorAdminEmail(user.email, user.isEmailVerified)) {
      return uid to AppRole.ADMIN
    }
    val snap = userAccountsCol().document(uid).get().await()
    val role = AppRole.fromRaw(snap.getString("role") ?: AppRole.USER.name)
    if (role != AppRole.STAFF) {
      throw SecurityException("Доступ запрещён: требуются права Персонала.")
    }
    return uid to role
  }

  private fun userAccountsCol() = db.collection("user_accounts")
  private fun staffInvitesCol() = db.collection("staff_invites")
  private fun campusTicketsCol() = db.collection("campus_tickets")
  private fun campusStaffCol() = db.collection("campus_staff")
  private fun campusHistoryCol() = db.collection("campus_history")
  private fun campusNotificationsCol() = db.collection("campus_notifications")

  fun observeCurrentUserAccount(): Flow<UserAccount?> = flow {
    val uid = requireUserId()
    val docRef = userAccountsCol().document(uid)
    emitAll(
      docRef.snapshots()
        .map { snap -> snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          logFlowError(error, OperationType.GET, docRef.path, uid)
          throw error
        }
    )
  }

  fun observeAllUserAccounts(role: AppRole): Flow<List<UserAccount>> {
    if (!RoleAccessGuard.canManageUsersAndRoles(role)) return flowOf(emptyList())
    return flow {
      val uid = requireUserId()
      val path = "user_accounts"
      emitAll(
        userAccountsCol().snapshots()
          .map { snap ->
            snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedBy { it.displayName }
          }
          .catch { error ->
            logFlowError(error, OperationType.LIST, path, uid)
            throw error
          }
      )
    }
  }

  fun observeStaffInvites(role: AppRole): Flow<List<StaffInvite>> {
    if (!RoleAccessGuard.canManageUsersAndRoles(role)) return flowOf(emptyList())
    return flow {
      val uid = requireUserId()
      val path = "staff_invites"
      emitAll(
        staffInvitesCol().snapshots()
          .map { snap ->
            snap.toObjects(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedBy { it.email }
          }
          .catch { error ->
            logFlowError(error, OperationType.LIST, path, uid)
            throw error
          }
      )
    }
  }

  fun observeTicketsForRole(role: AppRole): Flow<List<Ticket>> = flow {
    val uid = requireUserId()
    val path = "campus_tickets"
    val query = when (role) {
      AppRole.ADMIN, AppRole.STAFF -> campusTicketsCol()
      AppRole.USER -> campusTicketsCol().whereEqualTo("authorUid", uid)
    }
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(Ticket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeStaff(role: AppRole): Flow<List<StaffMember>> {
    if (!RoleAccessGuard.canAccessStaffPortal(role)) return flowOf(emptyList())
    return flow {
      val uid = requireUserId()
      val path = "campus_staff"
      emitAll(
        campusStaffCol().snapshots()
          .map { snapshot ->
            snapshot.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedBy { it.fullName }
          }
          .catch { error ->
            logFlowError(error, OperationType.LIST, path, uid)
            throw error
          }
      )
    }
  }

  fun observeHistory(role: AppRole): Flow<List<HistoryEntry>> {
    if (!RoleAccessGuard.canAccessAdminPortal(role)) return flowOf(emptyList())
    return flow {
      val uid = requireUserId()
      val path = "campus_history"
      emitAll(
        campusHistoryCol().snapshots()
          .map { snapshot ->
            snapshot.toObjects(HistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { error ->
            logFlowError(error, OperationType.LIST, path, uid)
            throw error
          }
      )
    }
  }

  fun observeNotifications(role: AppRole): Flow<List<AppNotification>> = flow {
    val uid = requireUserId()
    val path = "campus_notifications"
    val query = when (role) {
      AppRole.ADMIN -> campusNotificationsCol()
      AppRole.STAFF -> campusNotificationsCol().whereEqualTo("targetRole", "STAFF")
      AppRole.USER -> campusNotificationsCol().whereEqualTo("recipientUid", uid)
    }
    emitAll(
      query.snapshots()
        .map { snapshot ->
          snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, op, path)
    }
  }

  suspend fun registerOrSyncUserAccount(): Result<AppRole> {
    var path = "user_accounts/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user = auth.currentUser ?: throw IllegalStateException("Пользователь не авторизован")
      val uid = user.uid
      val email = user.email?.trim()?.lowercase(Locale.US) ?: ""
      val displayName = (user.displayName ?: email.ifBlank { "Пользователь КазНУ" }).take(100)
      val isCreatorAdmin = RoleAccessGuard.isCreatorAdminEmail(user.email, user.isEmailVerified)
      val accountRef = userAccountsCol().document(uid)
      path = accountRef.path
      val accountSnap = accountRef.get().await()

      val hasInvite = if (!isCreatorAdmin && email.isNotBlank() && user.isEmailVerified) {
        try {
          staffInvitesCol().document(email).get().await().exists()
        } catch (_: Exception) {
          false
        }
      } else {
        false
      }

      val resolvedRole: AppRole = if (!accountSnap.exists()) {
        val initialRole = RoleAccessGuard.resolveEffectiveRole(
          email = user.email,
          isEmailVerified = user.isEmailVerified,
          persistedRole = null,
          hasStaffInvite = hasInvite,
        )
        accountRef.set(
          mapOf(
            "userId" to uid,
            "email" to email.take(160),
            "displayName" to displayName,
            "role" to initialRole.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
        initialRole
      } else {
        val existingRole = AppRole.fromRaw(accountSnap.getString("role") ?: AppRole.USER.name)
        val safeRole = RoleAccessGuard.resolveEffectiveRole(
          email = user.email,
          isEmailVerified = user.isEmailVerified,
          persistedRole = if (existingRole == AppRole.ADMIN && !isCreatorAdmin) AppRole.USER else existingRole,
          hasStaffInvite = hasInvite,
        )
        if (isCreatorAdmin && existingRole != AppRole.ADMIN) {
          accountRef.update(
            mapOf(
              "role" to AppRole.ADMIN.name,
              "displayName" to displayName,
              "email" to email.take(160),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
        safeRole
      }

      if (resolvedRole == AppRole.ADMIN) {
        val existingTickets = campusTicketsCol().limit(1).get().await()
        if (existingTickets.isEmpty) {
          seedDemoCampusData(uid)
        }
      }

      Result.success(resolvedRole)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun resetDemoData(): Result<Unit> {
    var path = "campus_tickets"
    return try {
      val adminUid = requireVerifiedAdmin()
      val existingTickets = campusTicketsCol().get().await()
      val existingStaff = campusStaffCol().get().await()
      val existingHistory = campusHistoryCol().get().await()
      val existingNotifs = campusNotificationsCol().get().await()
      val delBatch = db.batch()
      existingTickets.documents.forEach { delBatch.delete(it.reference) }
      existingStaff.documents.forEach { delBatch.delete(it.reference) }
      existingHistory.documents.forEach { delBatch.delete(it.reference) }
      existingNotifs.documents.forEach { delBatch.delete(it.reference) }
      delBatch.commit().await()

      seedDemoCampusData(adminUid)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun seedDemoCampusData(adminUid: String) {
    val nowMillis = System.currentTimeMillis()
    val batch = db.batch()

    DemoSeedData.staffList.forEach { member ->
      batch.set(
        campusStaffCol().document(member.docId),
        mapOf(
          "fullName" to member.fullName,
          "department" to member.department,
          "specialization" to member.specialization,
          "phone" to member.phone,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
    }

    DemoSeedData.demoTickets(nowMillis).forEach { seedTicket ->
      batch.set(
        campusTicketsCol().document(seedTicket.docId),
        DemoSeedData.toTicketMap(adminUid, seedTicket, nowMillis)
      )
    }

    batch.set(
      campusHistoryCol().document("hist_seed_1"),
      mapOf(
        "actorUid" to adminUid,
        "ticketId" to "demo_ticket_4",
        "ticketTitle" to "Протечка крана радиатора в главном холле ГУК",
        "actorRole" to AppRole.USER.name,
        "actorName" to "Камила Б.",
        "action" to "Подтверждено выполнение (5 ★)",
        "details" to "Проблема устранена за 3 ч 30 мин",
        "createdAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      campusHistoryCol().document("hist_seed_2"),
      mapOf(
        "actorUid" to adminUid,
        "ticketId" to "demo_ticket_7",
        "ticketTitle" to "Станции быстрой зарядки Type-C и эко-урны в библиотеке",
        "actorRole" to AppRole.ADMIN.name,
        "actorName" to "Администратор КазНУ",
        "action" to "Kaizen-идея одобрена и внедрена",
        "details" to "Оценка пользователя: 5 ★",
        "createdAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      campusHistoryCol().document("hist_seed_3"),
      mapOf(
        "actorUid" to adminUid,
        "ticketId" to "demo_ticket_8",
        "ticketTitle" to "Размещение вендинговых принтеров на лестничных пролётах",
        "actorRole" to AppRole.ADMIN.name,
        "actorName" to "Администратор КазНУ",
        "action" to "Kaizen-идея мотивированно отклонена",
        "details" to "Несоответствие нормам пожарной эвакуации",
        "createdAt" to FieldValue.serverTimestamp(),
      )
    )

    batch.set(
      campusNotificationsCol().document("notif_seed_1"),
      mapOf(
        "recipientUid" to adminUid,
        "ticketId" to "demo_ticket_3",
        "targetRole" to "USER",
        "title" to "Ожидает подтверждения",
        "message" to "Марат Ахметов прикрепил фото-отчёт «После» по общ. №5 к. 412. Оцените работу!",
        "unread" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      campusNotificationsCol().document("notif_seed_2"),
      mapOf(
        "recipientUid" to "",
        "ticketId" to "demo_ticket_2",
        "targetRole" to "STAFF",
        "title" to "Срочно: просрочен дедлайн",
        "message" to "Заявка «Wi-Fi в Научной библиотеке» требует обновления статуса.",
        "unread" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )

    batch.commit().await()
  }

  suspend fun setUserRoleByAdmin(targetAccount: UserAccount, newRole: AppRole): Result<Unit> {
    var path = "user_accounts/${targetAccount.userId}"
    return try {
      requireVerifiedAdmin()
      if (newRole == AppRole.ADMIN) {
        throw SecurityException("Роль Администратора нельзя назначить другим пользователям.")
      }
      if (targetAccount.email.lowercase(Locale.US) == RoleAccessGuard.CREATOR_ADMIN_EMAIL) {
        throw SecurityException("Нельзя изменить роль создателя системы.")
      }
      val docRef = userAccountsCol().document(targetAccount.userId)
      path = docRef.path
      docRef.update(
        mapOf(
          "role" to newRole.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun grantStaffInviteByEmail(
    email: String,
    fullName: String,
    department: String,
  ): Result<Unit> {
    val cleanEmail = email.trim().lowercase(Locale.US)
    var path = "staff_invites/$cleanEmail"
    return try {
      val adminUid = requireVerifiedAdmin()
      require(cleanEmail.matches(Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
        "Введите корректный email сотрудника"
      }
      require(cleanEmail != RoleAccessGuard.CREATOR_ADMIN_EMAIL) {
        "Email администратора не может быть добавлен в приглашения персонала"
      }
      val cleanName = fullName.trim().take(100)
      val cleanDept = department.trim().take(100)
      require(cleanName.length >= 2) { "Укажите ФИО сотрудника" }
      require(cleanDept.length >= 2) { "Укажите подразделение" }

      val batch = db.batch()
      batch.set(
        staffInvitesCol().document(cleanEmail),
        mapOf(
          "email" to cleanEmail,
          "fullName" to cleanName,
          "department" to cleanDept,
          "grantedBy" to adminUid,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusStaffCol().document(),
        mapOf(
          "fullName" to cleanName,
          "department" to cleanDept,
          "specialization" to "Сотрудник службы КазНУ",
          "phone" to cleanEmail.take(40),
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()

      // If user already registered, promote their user_account immediately
      val existingAcc = userAccountsCol().whereEqualTo("email", cleanEmail).get().await()
      existingAcc.documents.forEach { doc ->
        doc.reference.update(
          mapOf("role" to AppRole.STAFF.name, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun revokeStaffInvite(emailKey: String): Result<Unit> {
    var path = "staff_invites/$emailKey"
    return try {
      requireVerifiedAdmin()
      staffInvitesCol().document(emailKey).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createTicket(
    kind: TicketKind,
    title: String,
    category: String,
    location: String,
    description: String,
    proposedSolution: String,
    expectedEffect: String,
    authorName: String,
    beforePhotoBase64: String,
    actorRole: AppRole,
  ): Result<Unit> {
    var docPath = "campus_tickets"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(140)
      val cleanCat = category.trim().take(60)
      val cleanLoc = location.trim().take(120)
      val cleanDesc = description.trim().take(1000)
      val cleanSolution = proposedSolution.trim().take(600)
      val cleanEffect = expectedEffect.trim().take(600)
      val cleanAuthor = authorName.trim().ifBlank { "Пользователь КазНУ" }.take(100)
      val cleanPhoto = beforePhotoBase64.take(58000)

      require(cleanTitle.length >= 2) { "Укажите название (минимум 2 символа)" }
      require(cleanLoc.length >= 2) { "Укажите корпус или аудиторию" }
      require(cleanDesc.length >= 2) { "Добавьте описание" }

      val docRef = campusTicketsCol().document()
      docPath = docRef.path
      val deadlineHours = if (kind == TicketKind.PROBLEM) 48L else 120L
      val dueAtMillis = System.currentTimeMillis() + deadlineHours * 3_600_000L

      val batch = db.batch()
      batch.set(
        docRef,
        mapOf(
          "authorUid" to uid,
          "kind" to kind.name,
          "title" to cleanTitle,
          "category" to cleanCat,
          "location" to cleanLoc,
          "description" to cleanDesc,
          "proposedSolution" to cleanSolution,
          "expectedEffect" to cleanEffect,
          "status" to TicketStatus.NEW.name,
          "priority" to TicketPriority.MEDIUM.name,
          "assigneeName" to "",
          "assigneeDepartment" to "",
          "deadlineHours" to deadlineHours,
          "dueAtMillis" to dueAtMillis,
          "reactionMinutes" to 0L,
          "resolutionMinutes" to 0L,
          "overdue" to false,
          "reopenedCount" to 0L,
          "delayReason" to "",
          "completionComment" to "",
          "rejectionReason" to "",
          "feasibilityNote" to "",
          "riskLevel" to RiskLevel.LOW.name,
          "resourceEstimate" to "",
          "beforePhotoBase64" to cleanPhoto,
          "afterPhotoBase64" to "",
          "rating" to 0L,
          "ratingFeedback" to "",
          "authorName" to cleanAuthor,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to docRef.id,
          "ticketTitle" to cleanTitle,
          "actorRole" to if (actorRole == AppRole.ADMIN) AppRole.ADMIN.name else AppRole.USER.name,
          "actorName" to cleanAuthor,
          "action" to if (kind == TicketKind.PROBLEM) "Подана заявка о проблеме" else "Предложена Kaizen-идея",
          "details" to cleanLoc,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun assignProblem(
    ticket: Ticket,
    priority: TicketPriority,
    assigneeName: String,
    assigneeDepartment: String,
    deadlineHours: Long,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val adminUid = requireVerifiedAdmin()
      require(ticket.id.isNotBlank()) { "ID заявки не может быть пустым" }
      require(assigneeName.isNotBlank()) { "Выберите исполнителя" }
      val safeHours = deadlineHours.coerceIn(1L, 720L)
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path

      val reactionMin = if (ticket.reactionMinutes > 0L) ticket.reactionMinutes else computeMinutesSince(ticket.createdAt, 15L)
      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.ASSIGNED.name,
          "priority" to priority.name,
          "assigneeName" to assigneeName.take(100),
          "assigneeDepartment" to assigneeDepartment.take(100),
          "deadlineHours" to safeHours,
          "dueAtMillis" to (System.currentTimeMillis() + safeHours * 3_600_000L),
          "overdue" to false,
          "reactionMinutes" to reactionMin,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to adminUid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to AppRole.ADMIN.name,
          "actorName" to "Администратор КазНУ",
          "action" to "Назначен исполнитель (${priority.labelRu})",
          "details" to "$assigneeName · срок ${safeHours}ч",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to "",
          "ticketId" to ticket.id,
          "targetRole" to "STAFF",
          "title" to "Назначена задача",
          "message" to "«${ticket.title.take(60)}» назначена исполнителю $assigneeName (${safeHours}ч).",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun acceptTaskByStaff(ticket: Ticket, staffName: String): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val (uid, role) = requireStaffOrAdmin()
      require(ticket.id.isNotBlank())
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val reactionMin = if (ticket.reactionMinutes > 0L) ticket.reactionMinutes else computeMinutesSince(ticket.createdAt, 10L)
      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.IN_PROGRESS.name,
          "assigneeName" to ticket.assigneeName.ifBlank { staffName }.take(100),
          "reactionMinutes" to reactionMin,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to role.name,
          "actorName" to staffName.ifBlank { "Исполнитель" }.take(100),
          "action" to "Принято в работу",
          "details" to ticket.location.take(200),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to ticket.authorUid,
          "ticketId" to ticket.id,
          "targetRole" to "USER",
          "title" to "Исполнитель приступил к работе",
          "message" to "По заявке «${ticket.title.take(60)}» начаты работы.",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun reportDelay(ticket: Ticket, delayReason: String): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val (uid, role) = requireStaffOrAdmin()
      val cleanReason = delayReason.trim().take(400)
      require(cleanReason.length >= 2) { "Укажите причину задержки" }
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "delayReason" to cleanReason,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to role.name,
          "actorName" to ticket.assigneeName.ifBlank { "Персонал" }.take(100),
          "action" to "Указана причина задержки",
          "details" to cleanReason,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to ticket.authorUid,
          "ticketId" to ticket.id,
          "targetRole" to "USER",
          "title" to "Обновление по срокам",
          "message" to "Задержка по заявке «${ticket.title.take(50)}»: $cleanReason",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun submitCompletionReport(
    ticket: Ticket,
    comment: String,
    afterPhotoBase64: String,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val (uid, role) = requireStaffOrAdmin()
      val cleanComment = comment.trim().take(600)
      require(cleanComment.length >= 2) { "Добавьте комментарий к отчёту «После»" }
      val cleanPhoto = afterPhotoBase64.take(58000)
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path

      val resolutionMin = computeMinutesSince(ticket.createdAt, 120L)
      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.ON_REVIEW.name,
          "completionComment" to cleanComment,
          "afterPhotoBase64" to cleanPhoto,
          "resolutionMinutes" to resolutionMin,
          "overdue" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to role.name,
          "actorName" to ticket.assigneeName.ifBlank { "Исполнитель" }.take(100),
          "action" to "Отправлен отчёт «После» на проверку",
          "details" to cleanComment.take(200),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to ticket.authorUid,
          "ticketId" to ticket.id,
          "targetRole" to "USER",
          "title" to "Работа выполнена — проверьте!",
          "message" to "Подтвердите выполнение заявки «${ticket.title.take(55)}» и поставьте оценку 1–5 ★.",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun confirmCompletionWithRating(
    ticket: Ticket,
    rating: Int,
    feedback: String,
    actorRole: AppRole,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val uid = requireUserId()
      if (actorRole == AppRole.ADMIN) {
        requireVerifiedAdmin()
      } else if (ticket.authorUid != uid) {
        throw SecurityException("Вы можете подтверждать только свои заявки.")
      }
      val safeRating = rating.coerceIn(1, 5).toLong()
      val cleanFeedback = feedback.trim().take(400)
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val resolutionMin = if (ticket.resolutionMinutes > 0L) ticket.resolutionMinutes else computeMinutesSince(ticket.createdAt, 150L)

      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.COMPLETED.name,
          "rating" to safeRating,
          "ratingFeedback" to cleanFeedback,
          "resolutionMinutes" to resolutionMin,
          "overdue" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to if (actorRole == AppRole.ADMIN) AppRole.ADMIN.name else AppRole.USER.name,
          "actorName" to if (actorRole == AppRole.ADMIN) "Администратор КазНУ" else ticket.authorName.take(100),
          "action" to "Подтверждено выполнение ($safeRating ★)",
          "details" to cleanFeedback.ifBlank { "Заявка закрыта успешно" },
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun returnForRework(
    ticket: Ticket,
    reason: String,
    actorRole: AppRole,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val uid = requireUserId()
      if (actorRole == AppRole.ADMIN) {
        requireVerifiedAdmin()
      } else if (ticket.authorUid != uid) {
        throw SecurityException("Вы можете вернуть на доработку только свои заявки.")
      }
      val cleanReason = reason.trim().take(400)
      require(cleanReason.length >= 2) { "Укажите причину возврата на доработку" }
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val newReopened = (ticket.reopenedCount + 1L).coerceAtMost(100L)

      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.REWORK.name,
          "reopenedCount" to newReopened,
          "ratingFeedback" to cleanReason,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to uid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to if (actorRole == AppRole.ADMIN) AppRole.ADMIN.name else AppRole.USER.name,
          "actorName" to if (actorRole == AppRole.ADMIN) "Администратор КазНУ" else ticket.authorName.take(100),
          "action" to "Возвращено на доработку",
          "details" to cleanReason,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to "",
          "ticketId" to ticket.id,
          "targetRole" to "STAFF",
          "title" to "Возврат на доработку",
          "message" to "«${ticket.title.take(50)}»: $cleanReason",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun approveKaizenAndAssign(
    ticket: Ticket,
    feasibilityNote: String,
    riskLevel: RiskLevel,
    resourceEstimate: String,
    assigneeName: String,
    assigneeDepartment: String,
    deadlineHours: Long,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val adminUid = requireVerifiedAdmin()
      require(assigneeName.isNotBlank()) { "Выберите ответственного за внедрение" }
      val safeHours = deadlineHours.coerceIn(1L, 720L)
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val reactionMin = if (ticket.reactionMinutes > 0L) ticket.reactionMinutes else computeMinutesSince(ticket.createdAt, 20L)

      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.ASSIGNED.name,
          "feasibilityNote" to feasibilityNote.trim().take(400),
          "riskLevel" to riskLevel.name,
          "resourceEstimate" to resourceEstimate.trim().take(200),
          "assigneeName" to assigneeName.take(100),
          "assigneeDepartment" to assigneeDepartment.take(100),
          "deadlineHours" to safeHours,
          "dueAtMillis" to (System.currentTimeMillis() + safeHours * 3_600_000L),
          "reactionMinutes" to reactionMin,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to adminUid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to AppRole.ADMIN.name,
          "actorName" to "Администратор КазНУ",
          "action" to "Kaizen-идея одобрена и назначена",
          "details" to "$assigneeName · ${riskLevel.labelRu}",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to ticket.authorUid,
          "ticketId" to ticket.id,
          "targetRole" to "USER",
          "title" to "Kaizen-идея одобрена!",
          "message" to "Ваша идея «${ticket.title.take(50)}» принята к внедрению ($assigneeName).",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun rejectKaizen(
    ticket: Ticket,
    rejectionReason: String,
    feasibilityNote: String,
    riskLevel: RiskLevel,
  ): Result<Unit> {
    var docPath = "campus_tickets/${ticket.id}"
    return try {
      val adminUid = requireVerifiedAdmin()
      val cleanReason = rejectionReason.trim().take(600)
      require(cleanReason.length >= 4) { "Укажите мотивированную причину отклонения" }
      val docRef = campusTicketsCol().document(ticket.id)
      docPath = docRef.path
      val reactionMin = if (ticket.reactionMinutes > 0L) ticket.reactionMinutes else computeMinutesSince(ticket.createdAt, 25L)

      val batch = db.batch()
      batch.update(
        docRef,
        mapOf(
          "status" to TicketStatus.REJECTED.name,
          "rejectionReason" to cleanReason,
          "feasibilityNote" to feasibilityNote.trim().take(400),
          "riskLevel" to riskLevel.name,
          "reactionMinutes" to reactionMin,
          "overdue" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusHistoryCol().document(),
        mapOf(
          "actorUid" to adminUid,
          "ticketId" to ticket.id,
          "ticketTitle" to ticket.title.take(140),
          "actorRole" to AppRole.ADMIN.name,
          "actorName" to "Администратор КазНУ",
          "action" to "Kaizen-идея мотивированно отклонена",
          "details" to cleanReason.take(200),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        campusNotificationsCol().document(),
        mapOf(
          "recipientUid" to ticket.authorUid,
          "ticketId" to ticket.id,
          "targetRole" to "USER",
          "title" to "Ответ по Kaizen-идее",
          "message" to "Идея «${ticket.title.take(45)}» отклонена: $cleanReason",
          "unread" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun addStaffMember(
    fullName: String,
    department: String,
    specialization: String,
    phone: String,
  ): Result<Unit> {
    var docPath = "campus_staff"
    return try {
      requireVerifiedAdmin()
      val cleanName = fullName.trim().take(100)
      val cleanDept = department.trim().take(100)
      val cleanSpec = specialization.trim().take(100)
      val cleanPhone = phone.trim().take(40)
      require(cleanName.length >= 2) { "Укажите ФИО сотрудника" }
      require(cleanDept.length >= 2) { "Укажите подразделение" }
      val docRef = campusStaffCol().document()
      docPath = docRef.path
      docRef.set(
        mapOf(
          "fullName" to cleanName,
          "department" to cleanDept,
          "specialization" to cleanSpec.ifBlank { "Универсальный специалист" },
          "phone" to cleanPhone,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleStaffActive(staffId: String, active: Boolean): Result<Unit> {
    var docPath = "campus_staff/$staffId"
    return try {
      requireVerifiedAdmin()
      val docRef = campusStaffCol().document(staffId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "active" to active,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun markNotificationRead(notifId: String): Result<Unit> {
    var docPath = "campus_notifications/$notifId"
    return try {
      requireUserId()
      val docRef = campusNotificationsCol().document(notifId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "unread" to false,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  private fun computeMinutesSince(createdAt: Timestamp?, fallbackMinutes: Long): Long {
    val startMs = createdAt?.toDate()?.time ?: return fallbackMinutes
    val diffMin = ((System.currentTimeMillis() - startMs) / 60_000L).coerceIn(1L, 100_000L)
    return diffMin
  }
}
