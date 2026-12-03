package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class AppRole(val labelRu: String, val shortRu: String) {
  USER("Пользователь", "Пользователь"),
  STAFF("Персонал / Исполнитель", "Персонал"),
  ADMIN("Администратор КазНУ", "Администратор");

  companion object {
    fun fromRaw(raw: String): AppRole = entries.firstOrNull { it.name == raw } ?: USER
  }
}

object RoleAccessGuard {
  const val CREATOR_ADMIN_EMAIL = "aminadavletbek32@gmail.com"

  fun isCreatorAdminEmail(email: String?, isEmailVerified: Boolean): Boolean {
    return isEmailVerified && email?.trim()?.lowercase(Locale.US) == CREATOR_ADMIN_EMAIL
  }

  fun resolveEffectiveRole(
    email: String?,
    isEmailVerified: Boolean,
    persistedRole: AppRole?,
    hasStaffInvite: Boolean,
  ): AppRole {
    if (isCreatorAdminEmail(email, isEmailVerified)) {
      return AppRole.ADMIN
    }
    if (persistedRole == AppRole.STAFF) {
      return AppRole.STAFF
    }
    if (persistedRole == null && hasStaffInvite) {
      return AppRole.STAFF
    }
    return AppRole.USER
  }

  fun canAccessUserPortal(role: AppRole): Boolean = role == AppRole.USER || role == AppRole.ADMIN
  fun canAccessStaffPortal(role: AppRole): Boolean = role == AppRole.STAFF || role == AppRole.ADMIN
  fun canAccessAdminPortal(role: AppRole): Boolean = role == AppRole.ADMIN
  fun canManageUsersAndRoles(role: AppRole): Boolean = role == AppRole.ADMIN
}

enum class TicketKind(val labelRu: String) {
  PROBLEM("Проблема"),
  KAIZEN("Kaizen-идея");

  companion object {
    fun fromRaw(raw: String): TicketKind = entries.firstOrNull { it.name == raw } ?: PROBLEM
  }
}

enum class TicketStatus(val labelRu: String) {
  NEW("Новая"),
  ASSIGNED("Назначена"),
  IN_PROGRESS("В работе"),
  ON_REVIEW("На проверке"),
  REWORK("На доработке"),
  COMPLETED("Выполнено"),
  REJECTED("Отклонено");

  companion object {
    fun fromRaw(raw: String): TicketStatus = entries.firstOrNull { it.name == raw } ?: NEW
  }
}

enum class TicketPriority(val labelRu: String) {
  LOW("Низкий"),
  MEDIUM("Средний"),
  HIGH("Высокий"),
  CRITICAL("Критический");

  companion object {
    fun fromRaw(raw: String): TicketPriority = entries.firstOrNull { it.name == raw } ?: MEDIUM
  }
}

enum class RiskLevel(val labelRu: String) {
  LOW("Низкий риск"),
  MEDIUM("Средний риск"),
  HIGH("Высокий риск");

  companion object {
    fun fromRaw(raw: String): RiskLevel = entries.firstOrNull { it.name == raw } ?: LOW
  }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
  @DocumentId val id: String = "",
  val userId: String = "",
  val email: String = "",
  val displayName: String = "",
  val role: String = AppRole.USER.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun roleEnum(): AppRole = AppRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class StaffInvite(
  @DocumentId val id: String = "",
  val email: String = "",
  val fullName: String = "",
  val department: String = "",
  val grantedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Ticket(
  @DocumentId val id: String = "",
  val authorUid: String = "",
  val kind: String = TicketKind.PROBLEM.name,
  val title: String = "",
  val category: String = "Аудитории",
  val location: String = "",
  val description: String = "",
  val proposedSolution: String = "",
  val expectedEffect: String = "",
  val status: String = TicketStatus.NEW.name,
  val priority: String = TicketPriority.MEDIUM.name,
  val assigneeName: String = "",
  val assigneeDepartment: String = "",
  val deadlineHours: Long = 48L,
  val dueAtMillis: Long = System.currentTimeMillis() + 48L * 3_600_000L,
  val reactionMinutes: Long = 0L,
  val resolutionMinutes: Long = 0L,
  val overdue: Boolean = false,
  val reopenedCount: Long = 0L,
  val delayReason: String = "",
  val completionComment: String = "",
  val rejectionReason: String = "",
  val feasibilityNote: String = "",
  val riskLevel: String = RiskLevel.LOW.name,
  val resourceEstimate: String = "",
  val beforePhotoBase64: String = "",
  val afterPhotoBase64: String = "",
  val rating: Long = 0L,
  val ratingFeedback: String = "",
  val authorName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun kindEnum(): TicketKind = TicketKind.fromRaw(kind)
  fun statusEnum(): TicketStatus = TicketStatus.fromRaw(status)
  fun priorityEnum(): TicketPriority = TicketPriority.fromRaw(priority)
  fun riskEnum(): RiskLevel = RiskLevel.fromRaw(riskLevel)

  fun isCurrentlyOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val st = statusEnum()
    if (st == TicketStatus.COMPLETED || st == TicketStatus.REJECTED) return false
    return overdue || (dueAtMillis > 0L && nowMillis > dueAtMillis)
  }
}

@Keep
@IgnoreExtraProperties
data class StaffMember(
  @DocumentId val id: String = "",
  val fullName: String = "",
  val department: String = "",
  val specialization: String = "",
  val phone: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HistoryEntry(
  @DocumentId val id: String = "",
  val actorUid: String = "",
  val ticketId: String = "",
  val ticketTitle: String = "",
  val actorRole: String = "SYSTEM",
  val actorName: String = "",
  val action: String = "",
  val details: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
  @DocumentId val id: String = "",
  val recipientUid: String = "",
  val ticketId: String = "",
  val targetRole: String = "USER",
  val title: String = "",
  val message: String = "",
  val unread: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class KpiMetrics(
  val totalProblems: Int,
  val totalKaizen: Int,
  val completedProblemsPct: String,
  val implementedKaizenPct: String,
  val avgReactionText: String,
  val avgResolutionText: String,
  val overduePct: String,
  val avgRatingText: String,
  val reopenedPct: String,
  val overdueCount: Int,
  val onReviewCount: Int,
  val categoryCounts: List<Pair<String, Int>>,
  val statusCounts: List<Pair<TicketStatus, Int>>,
) {
  companion object {
    private const val NO_DATA = "нет данных"

    fun compute(tickets: List<Ticket>, nowMillis: Long = System.currentTimeMillis()): KpiMetrics {
      val problems = tickets.filter { it.kindEnum() == TicketKind.PROBLEM }
      val kaizens = tickets.filter { it.kindEnum() == TicketKind.KAIZEN }

      val completedProblems = problems.count { it.statusEnum() == TicketStatus.COMPLETED }
      val implementedKaizen = kaizens.count { it.statusEnum() == TicketStatus.COMPLETED }

      val completedProblemsPct = if (problems.isEmpty()) NO_DATA
      else "${(completedProblems * 100.0 / problems.size).toInt()}%"

      val implementedKaizenPct = if (kaizens.isEmpty()) NO_DATA
      else "${(implementedKaizen * 100.0 / kaizens.size).toInt()}%"

      val reactionSamples = tickets.mapNotNull { it.reactionMinutes.takeIf { m -> m > 0L } }
      val avgReactionText = if (reactionSamples.isEmpty()) NO_DATA
      else formatMinutes(reactionSamples.average().toLong())

      val resolutionSamples = tickets.filter { it.statusEnum() == TicketStatus.COMPLETED }
        .mapNotNull { it.resolutionMinutes.takeIf { m -> m > 0L } }
      val avgResolutionText = if (resolutionSamples.isEmpty()) NO_DATA
      else formatMinutes(resolutionSamples.average().toLong())

      val overdueCount = tickets.count { it.isCurrentlyOverdue(nowMillis) }
      val overduePct = if (tickets.isEmpty()) NO_DATA
      else "${(overdueCount * 100.0 / tickets.size).toInt()}%"

      val ratings = tickets.mapNotNull { it.rating.takeIf { r -> r in 1L..5L } }
      val avgRatingText = if (ratings.isEmpty()) NO_DATA
      else String.format(Locale.US, "%.1f / 5", ratings.average())

      val reopenedTotal = tickets.count { it.reopenedCount > 0L || it.statusEnum() == TicketStatus.REWORK }
      val reopenedPct = if (tickets.isEmpty()) NO_DATA
      else "${(reopenedTotal * 100.0 / tickets.size).toInt()}%"

      val onReviewCount = tickets.count { it.statusEnum() == TicketStatus.ON_REVIEW }

      val categoryCounts = tickets.groupingBy { it.category.ifBlank { "Прочее" } }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }

      val statusCounts = TicketStatus.entries
        .map { status -> status to tickets.count { it.statusEnum() == status } }
        .filter { it.second > 0 }

      return KpiMetrics(
        totalProblems = problems.size,
        totalKaizen = kaizens.size,
        completedProblemsPct = completedProblemsPct,
        implementedKaizenPct = implementedKaizenPct,
        avgReactionText = avgReactionText,
        avgResolutionText = avgResolutionText,
        overduePct = overduePct,
        avgRatingText = avgRatingText,
        reopenedPct = reopenedPct,
        overdueCount = overdueCount,
        onReviewCount = onReviewCount,
        categoryCounts = categoryCounts,
        statusCounts = statusCounts,
      )
    }

    private fun formatMinutes(minutes: Long): String {
      return if (minutes < 60L) {
        "$minutes мин"
      } else {
        val hours = minutes / 60L
        val rem = minutes % 60L
        if (rem == 0L) "$hours ч" else "$hours ч $rem м"
      }
    }
  }
}
