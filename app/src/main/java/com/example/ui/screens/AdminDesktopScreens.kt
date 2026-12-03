package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Reviews
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRole
import com.example.data.model.RiskLevel
import com.example.data.model.RoleAccessGuard
import com.example.data.model.StaffMember
import com.example.data.model.Ticket
import com.example.data.model.TicketKind
import com.example.data.model.TicketPriority
import com.example.data.model.TicketStatus
import com.example.data.model.UserAccount
import com.example.ui.components.Base64PhotoPreview
import com.example.ui.components.TicketSummaryCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCoralSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.KaznuBlue
import com.example.ui.theme.KaznuBlueSoft
import com.example.ui.theme.KaznuGold
import com.example.ui.theme.KaznuGoldSoft
import com.example.ui.theme.KaznuNavy
import com.example.ui.theme.KaznuNavyDeep
import com.example.ui.viewmodel.PatchNoteDashboardState
import com.example.ui.viewmodel.PatchNoteViewModel
import java.util.Locale

enum class AdminSection(val label: String, val icon: ImageVector) {
  KPI("Дашборд KPI", Icons.Rounded.Dashboard),
  PROBLEMS("Проблемы", Icons.Rounded.Build),
  KAIZEN("Kaizen-идеи", Icons.Rounded.AutoAwesome),
  STAFF("Персонал", Icons.Rounded.Groups),
  USERS("Пользователи", Icons.Rounded.ManageAccounts),
  DEADLINES("Сроки", Icons.Rounded.Schedule),
  FEEDBACK("Отзывы", Icons.Rounded.Reviews),
  HISTORY("История", Icons.Rounded.History),
}

@Composable
fun AdminDesktopPortal(
  state: PatchNoteDashboardState,
  viewModel: PatchNoteViewModel,
  modifier: Modifier = Modifier,
) {
  if (!RoleAccessGuard.canAccessAdminPortal(state.effectiveRole)) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      EmptyStateCard(
        title = "Доступ запрещён",
        subtitle = "Панель Администратора закреплена исключительно за создателем приложения.",
      )
    }
    return
  }

  var activeSection by remember { mutableStateOf(AdminSection.KPI) }
  var assignTarget by remember { mutableStateOf<Ticket?>(null) }
  var kaizenTarget by remember { mutableStateOf<Ticket?>(null) }
  var reviewTarget by remember { mutableStateOf<Ticket?>(null) }
  var showAddStaffDialog by remember { mutableStateOf(false) }
  var showInviteStaffDialog by remember { mutableStateOf(false) }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWide = maxWidth >= 720.dp

    if (isWide) {
      Row(modifier = Modifier.fillMaxSize()) {
        // Desktop-style Left Navigation Sidebar
        Column(
          modifier = Modifier
            .width(236.dp)
            .fillMaxHeight()
            .background(KaznuNavyDeep)
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        ) {
          Text(
            text = "АДМИН-ЦЕНТР КазНУ",
            style = MaterialTheme.typography.labelSmall,
            color = KaznuGold,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          )
          AdminSection.entries.forEach { sec ->
            val selected = sec == activeSection
            Surface(
              color = if (selected) KaznuBlue else Color.Transparent,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { activeSection = sec }
                .testTag("admin_nav_${sec.name.lowercase()}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              ) {
                Icon(
                  imageVector = sec.icon,
                  contentDescription = sec.label,
                  tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                  modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  text = sec.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.8f),
                )
              }
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          AdminSectionBody(
            section = activeSection,
            isWide = true,
            state = state,
            onAssignProblem = { assignTarget = it },
            onEvaluateKaizen = { kaizenTarget = it },
            onReviewTicket = { reviewTarget = it },
            onAddStaff = { showAddStaffDialog = true },
            onToggleStaff = { id, act -> viewModel.toggleStaffActive(id, act) },
            onOpenInviteStaff = { showInviteStaffDialog = true },
            onSetUserRole = { acc, role -> viewModel.setUserRole(acc, role) },
            onRevokeStaffInvite = { emailKey -> viewModel.revokeStaffInvite(emailKey) },
          )
        }
      }
    } else {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .background(KaznuNavyDeep)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          AdminSection.entries.forEach { sec ->
            val selected = sec == activeSection
            Surface(
              color = if (selected) KaznuGold else Color.White.copy(alpha = 0.12f),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable { activeSection = sec }
                .testTag("admin_nav_${sec.name.lowercase()}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Icon(
                  imageVector = sec.icon,
                  contentDescription = null,
                  tint = if (selected) KaznuNavy else Color.White,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = sec.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) KaznuNavy else Color.White,
                )
              }
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          AdminSectionBody(
            section = activeSection,
            isWide = false,
            state = state,
            onAssignProblem = { assignTarget = it },
            onEvaluateKaizen = { kaizenTarget = it },
            onReviewTicket = { reviewTarget = it },
            onAddStaff = { showAddStaffDialog = true },
            onToggleStaff = { id, act -> viewModel.toggleStaffActive(id, act) },
            onOpenInviteStaff = { showInviteStaffDialog = true },
            onSetUserRole = { acc, role -> viewModel.setUserRole(acc, role) },
            onRevokeStaffInvite = { emailKey -> viewModel.revokeStaffInvite(emailKey) },
          )
        }
      }
    }

    assignTarget?.let { ticket ->
      AdminAssignDialog(
        ticket = ticket,
        staffList = state.staff.filter { it.active },
        onDismiss = { assignTarget = null },
        onConfirm = { priority, staff, hours ->
          viewModel.assignProblem(ticket, priority, staff.fullName, staff.department, hours) {
            assignTarget = null
          }
        },
      )
    }

    kaizenTarget?.let { ticket ->
      AdminKaizenDialog(
        ticket = ticket,
        staffList = state.staff.filter { it.active },
        onDismiss = { kaizenTarget = null },
        onApprove = { note, risk, res, staff, hours ->
          viewModel.approveKaizen(ticket, note, risk, res, staff.fullName, staff.department, hours) {
            kaizenTarget = null
          }
        },
        onReject = { reason, note, risk ->
          viewModel.rejectKaizen(ticket, reason, note, risk) {
            kaizenTarget = null
          }
        },
      )
    }

    reviewTarget?.let { ticket ->
      AdminReviewDialog(
        ticket = ticket,
        onDismiss = { reviewTarget = null },
        onApprove = {
          viewModel.confirmCompletionWithRating(ticket, 5, "Проверено и принято администратором КазНУ") {
            reviewTarget = null
          }
        },
        onRework = { reason ->
          viewModel.returnForRework(ticket, reason) {
            reviewTarget = null
          }
        },
      )
    }

    if (showAddStaffDialog) {
      AddStaffDialog(
        onDismiss = { showAddStaffDialog = false },
        onAdd = { name, dept, spec, phone ->
          viewModel.addStaffMember(name, dept, spec, phone) {
            showAddStaffDialog = false
          }
        },
      )
    }

    if (showInviteStaffDialog) {
      GrantStaffInviteDialog(
        onDismiss = { showInviteStaffDialog = false },
        onGrant = { email, name, dept ->
          viewModel.grantStaffInvite(email, name, dept) {
            showInviteStaffDialog = false
          }
        },
      )
    }
  }
}

@Composable
private fun AdminSectionBody(
  section: AdminSection,
  isWide: Boolean,
  state: PatchNoteDashboardState,
  onAssignProblem: (Ticket) -> Unit,
  onEvaluateKaizen: (Ticket) -> Unit,
  onReviewTicket: (Ticket) -> Unit,
  onAddStaff: () -> Unit,
  onToggleStaff: (String, Boolean) -> Unit,
  onOpenInviteStaff: () -> Unit,
  onSetUserRole: (UserAccount, AppRole) -> Unit,
  onRevokeStaffInvite: (String) -> Unit,
) {
  when (section) {
    AdminSection.KPI -> {
      val kpi = state.kpi
      val itemsList = listOf(
        Triple("Проблемы (всего)", kpi.totalProblems.toString(), KaznuBlue),
        Triple("Kaizen-идеи", kpi.totalKaizen.toString(), AccentViolet),
        Triple("% выполненных", kpi.completedProblemsPct, AccentEmerald),
        Triple("% внедренных Kaizen", kpi.implementedKaizenPct, AccentViolet),
        Triple("Ср. время реакции", kpi.avgReactionText, KaznuNavy),
        Triple("Ср. время исполнения", kpi.avgResolutionText, KaznuBlue),
        Triple("% просроченных", kpi.overduePct, AccentCoral),
        Triple("Средняя оценка 1–5", kpi.avgRatingText, AccentAmber),
        Triple("% повторных обращений", kpi.reopenedPct, Color(0xFFDC2626)),
      )
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Column {
            Text("Аналитика и KPI КазНУ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
              "Автоматический расчёт показателей в реальном времени",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        val columns = if (isWide) 3 else 2
        val rows = itemsList.chunked(columns)
        items(rows) { rowItems ->
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            rowItems.forEach { (label, value, color) ->
              KpiMetricCard(label = label, value = value, accent = color, modifier = Modifier.weight(1f))
            }
            repeat(columns - rowItems.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
        item {
          AdminKpiChartsSection(kpi = kpi, isWide = isWide)
        }
      }
    }

    AdminSection.PROBLEMS -> {
      var filterStatus by remember { mutableStateOf<TicketStatus?>(null) }
      val problems = remember(state.tickets, filterStatus) {
        state.tickets.filter {
          it.kindEnum() == TicketKind.PROBLEM && (filterStatus == null || it.statusEnum() == filterStatus)
        }
      }
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Column {
            Text("Управление проблемами", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
              FilterChip(selected = filterStatus == null, onClick = { filterStatus = null }, label = { Text("Все") })
              TicketStatus.entries.forEach { st ->
                FilterChip(
                  selected = filterStatus == st,
                  onClick = { filterStatus = if (filterStatus == st) null else st },
                  label = { Text(st.labelRu) },
                )
              }
            }
          }
        }
        items(problems, key = { it.id }) { ticket ->
          TicketSummaryCard(
            ticket = ticket,
            onClick = {
              if (ticket.statusEnum() == TicketStatus.ON_REVIEW) onReviewTicket(ticket)
              else onAssignProblem(ticket)
            },
            actionSlot = {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                  onClick = { onAssignProblem(ticket) },
                  colors = ButtonDefaults.buttonColors(containerColor = KaznuBlue),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.AssignmentInd, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Назначить / Срок")
                }
                if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
                  Button(
                    onClick = { onReviewTicket(ticket) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    modifier = Modifier.weight(1f),
                  ) {
                    Text("Проверить отчёт")
                  }
                }
              }
            },
          )
        }
      }
    }

    AdminSection.KAIZEN -> {
      val kaizens = remember(state.tickets) {
        state.tickets.filter { it.kindEnum() == TicketKind.KAIZEN }
      }
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Text("Экспертиза Kaizen-предложений", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        items(kaizens, key = { it.id }) { ticket ->
          TicketSummaryCard(
            ticket = ticket,
            onClick = { onEvaluateKaizen(ticket) },
            actionSlot = {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (ticket.expectedEffect.isNotBlank()) {
                  Text("Эффект: ${ticket.expectedEffect}", style = MaterialTheme.typography.bodyMedium, color = AccentViolet)
                }
                if (ticket.feasibilityNote.isNotBlank()) {
                  Text("Экспертиза: ${ticket.feasibilityNote}", style = MaterialTheme.typography.labelLarge)
                }
                if (ticket.rejectionReason.isNotBlank()) {
                  Text("Отклонено: ${ticket.rejectionReason}", style = MaterialTheme.typography.bodyMedium, color = AccentCoral)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = { onEvaluateKaizen(ticket) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                    modifier = Modifier.weight(1f),
                  ) {
                    Text("Оценка и решение")
                  }
                  if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
                    Button(
                      onClick = { onReviewTicket(ticket) },
                      colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                      modifier = Modifier.weight(1f),
                    ) {
                      Text("Принять внедрение")
                    }
                  }
                }
              }
            },
          )
        }
      }
    }

    AdminSection.STAFF -> {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Персонал КазНУ (${state.staff.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Button(onClick = onAddStaff) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Добавить")
            }
          }
        }
        items(state.staff, key = { it.id }) { member ->
          val activeLoad = state.tickets.count {
            it.assigneeName == member.fullName &&
              it.statusEnum() != TicketStatus.COMPLETED &&
              it.statusEnum() != TicketStatus.REJECTED
          }
          Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(14.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(member.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${member.department} · ${member.specialization}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("В работе задач: $activeLoad · ${member.phone}", style = MaterialTheme.typography.labelLarge, color = KaznuBlue)
              }
              Switch(
                checked = member.active,
                onCheckedChange = { onToggleStaff(member.id, it) },
              )
            }
          }
        }
      }
    }

    AdminSection.USERS -> {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Пользователи и роли", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                  "Новые аккаунты получают роль «Пользователь». Роль «Персонал» выдаётся только здесь.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.width(8.dp))
              Button(
                onClick = onOpenInviteStaff,
                modifier = Modifier.testTag("grant_staff_invite_button"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Выдать Персонал")
              }
            }
          }
        }

        if (state.staffInvites.isNotEmpty()) {
          item {
            Text("Выданные приглашения Персонала (${state.staffInvites.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          }
          items(state.staffInvites, key = { "inv_${it.id}" }) { invite ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(invite.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text(invite.email, style = MaterialTheme.typography.bodyMedium, color = KaznuBlue)
                  Text(invite.department, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onRevokeStaffInvite(invite.id) }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Отозвать приглашение", tint = AccentCoral)
                }
              }
            }
          }
        }

        item {
          Text("Зарегистрированные аккаунты (${state.userAccounts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(state.userAccounts, key = { "acc_${it.userId}" }) { account ->
          val isCreator = account.email.lowercase(Locale.US) == RoleAccessGuard.CREATOR_ADMIN_EMAIL
          val role = if (isCreator) AppRole.ADMIN else account.roleEnum()
          val (chipBg, chipFg) = when (role) {
            AppRole.ADMIN -> KaznuGoldSoft to KaznuNavy
            AppRole.STAFF -> AccentEmeraldSoft to Color(0xFF047857)
            AppRole.USER -> KaznuBlueSoft to KaznuBlue
          }
          Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(account.displayName.ifBlank { "Пользователь" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Text(account.email.ifBlank { account.userId }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(color = chipBg, shape = RoundedCornerShape(8.dp)) {
                  Text(
                    text = role.shortRu,
                    style = MaterialTheme.typography.labelSmall,
                    color = chipFg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
              if (isCreator) {
                Text(
                  text = "Создатель системы — роль Администратора закреплена постоянно.",
                  style = MaterialTheme.typography.labelSmall,
                  color = KaznuGold,
                  fontWeight = FontWeight.Bold,
                )
              } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (role != AppRole.STAFF) {
                    Button(
                      onClick = { onSetUserRole(account, AppRole.STAFF) },
                      colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                      modifier = Modifier.testTag("promote_staff_${account.userId}"),
                    ) {
                      Text("Назначить Персоналом")
                    }
                  } else {
                    OutlinedButton(
                      onClick = { onSetUserRole(account, AppRole.USER) },
                      modifier = Modifier.testTag("demote_user_${account.userId}"),
                    ) {
                      Text("Вернуть в Пользователи", color = AccentCoral)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    AdminSection.DEADLINES -> {
      val sorted = remember(state.tickets) {
        state.tickets
          .filter { it.statusEnum() != TicketStatus.COMPLETED && it.statusEnum() != TicketStatus.REJECTED }
          .sortedByDescending { it.isCurrentlyOverdue() }
      }
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Text("Контроль сроков (SLA)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        items(sorted, key = { it.id }) { ticket ->
          TicketSummaryCard(
            ticket = ticket,
            onClick = { onAssignProblem(ticket) },
          )
        }
      }
    }

    AdminSection.FEEDBACK -> {
      val rated = remember(state.tickets) {
        state.tickets.filter { it.rating > 0L || it.ratingFeedback.isNotBlank() }
      }
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Text("Обратная связь и оценки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (rated.isEmpty()) {
          item { EmptyStateCard("Оценок пока нет", "Оценки 1–5 ★ появятся после подтверждения заявок.") }
        } else {
          items(rated, key = { it.id }) { ticket ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                  Icon(Icons.Rounded.Star, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("${ticket.rating}/5", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                Text("Автор: ${ticket.authorName} · Исполнитель: ${ticket.assigneeName.ifBlank { "—" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (ticket.ratingFeedback.isNotBlank()) {
                  Spacer(Modifier.height(6.dp))
                  Text("«${ticket.ratingFeedback}»", style = MaterialTheme.typography.bodyMedium)
                }
              }
            }
          }
        }
      }
    }

    AdminSection.HISTORY -> {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Text("История операций (${state.history.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        items(state.history, key = { it.id }) { entry ->
          Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(entry.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = KaznuBlue)
                Text(entry.actorName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text(entry.ticketTitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
              if (entry.details.isNotBlank()) {
                Text(entry.details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KpiMetricCard(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Box(
        modifier = Modifier
          .width(28.dp)
          .height(4.dp)
          .background(accent, RoundedCornerShape(4.dp))
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
        color = accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AdminAssignDialog(
  ticket: Ticket,
  staffList: List<StaffMember>,
  onDismiss: () -> Unit,
  onConfirm: (TicketPriority, StaffMember, Long) -> Unit,
) {
  var priority by remember { mutableStateOf(ticket.priorityEnum()) }
  var selectedStaff by remember {
    mutableStateOf(staffList.firstOrNull { it.fullName == ticket.assigneeName } ?: staffList.firstOrNull())
  }
  var deadlineHours by remember { mutableIntStateOf(ticket.deadlineHours.toInt().coerceIn(4, 168)) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Назначение исполнителя") },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Приоритет", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          TicketPriority.entries.forEach { p ->
            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.labelRu) })
          }
        }
        Text("Исполнитель", style = MaterialTheme.typography.labelLarge)
        staffList.forEach { st ->
          FilterChip(
            selected = selectedStaff?.id == st.id,
            onClick = { selectedStaff = st },
            label = { Text("${st.fullName} (${st.department})") },
          )
        }
        Text("Срок исполнения (часов)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(8, 24, 48, 72).forEach { hrs ->
            FilterChip(selected = deadlineHours == hrs, onClick = { deadlineHours = hrs }, label = { Text("${hrs}ч") })
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { selectedStaff?.let { onConfirm(priority, it, deadlineHours.toLong()) } },
        enabled = selectedStaff != null,
      ) { Text("Назначить") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}

@Composable
private fun AdminKaizenDialog(
  ticket: Ticket,
  staffList: List<StaffMember>,
  onDismiss: () -> Unit,
  onApprove: (String, RiskLevel, String, StaffMember, Long) -> Unit,
  onReject: (String, String, RiskLevel) -> Unit,
) {
  var feasibilityNote by remember { mutableStateOf(ticket.feasibilityNote.ifBlank { "Экономически целесообразно, высокий эффект для кампуса" }) }
  var resourceEstimate by remember { mutableStateOf(ticket.resourceEstimate.ifBlank { "Низкие затраты, штатные ресурсы" }) }
  var riskLevel by remember { mutableStateOf(ticket.riskEnum()) }
  var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }
  var rejectMode by remember { mutableStateOf(false) }
  var rejectionReason by remember { mutableStateOf(ticket.rejectionReason) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Экспертиза Kaizen") },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("Реализация: ${ticket.proposedSolution}", style = MaterialTheme.typography.bodyMedium)
        Text("Ожидаемый эффект: ${ticket.expectedEffect}", style = MaterialTheme.typography.bodyMedium, color = AccentViolet)

        OutlinedTextField(
          value = feasibilityNote,
          onValueChange = { feasibilityNote = it },
          label = { Text("Оценка целесообразности") },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = resourceEstimate,
          onValueChange = { resourceEstimate = it },
          label = { Text("Оценка ресурсов") },
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Уровень рисков", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          RiskLevel.entries.forEach { r ->
            FilterChip(selected = riskLevel == r, onClick = { riskLevel = r }, label = { Text(r.labelRu) })
          }
        }
        if (!rejectMode) {
          Text("Назначить ответственного", style = MaterialTheme.typography.labelLarge)
          staffList.take(4).forEach { st ->
            FilterChip(
              selected = selectedStaff?.id == st.id,
              onClick = { selectedStaff = st },
              label = { Text(st.fullName) },
            )
          }
        } else {
          OutlinedTextField(
            value = rejectionReason,
            onValueChange = { rejectionReason = it },
            label = { Text("Обязательная причина отклонения *") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      if (!rejectMode) {
        Button(
          onClick = {
            selectedStaff?.let { onApprove(feasibilityNote, riskLevel, resourceEstimate, it, 96L) }
          },
          enabled = selectedStaff != null,
          colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Одобрить и назначить")
        }
      } else {
        Button(
          onClick = {
            if (rejectionReason.trim().length >= 4) onReject(rejectionReason, feasibilityNote, riskLevel)
          },
          colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Отклонить")
        }
      }
    },
    dismissButton = {
      Row {
        OutlinedButton(onClick = { rejectMode = !rejectMode }) {
          Text(if (rejectMode) "К одобрению" else "Мотивированно отклонить")
        }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onDismiss) { Text("Отмена") }
      }
    },
  )
}

@Composable
private fun AdminReviewDialog(
  ticket: Ticket,
  onDismiss: () -> Unit,
  onApprove: () -> Unit,
  onRework: (String) -> Unit,
) {
  var reworkReason by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Проверка отчёта «После»") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(ticket.title, fontWeight = FontWeight.Bold)
        Text("Комментарий исполнителя: ${ticket.completionComment}")
        Base64PhotoPreview("Фото «После»", ticket.afterPhotoBase64)
        OutlinedTextField(
          value = reworkReason,
          onValueChange = { reworkReason = it },
          label = { Text("Причина возврата (если требуется доработка)") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = onApprove, colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)) {
        Text("Подтвердить")
      }
    },
    dismissButton = {
      Row {
        OutlinedButton(
          onClick = { if (reworkReason.trim().length >= 2) onRework(reworkReason) }
        ) { Text("На доработку") }
        TextButton(onClick = onDismiss) { Text("Отмена") }
      }
    },
  )
}

@Composable
private fun AddStaffDialog(
  onDismiss: () -> Unit,
  onAdd: (String, String, String, String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var dept by remember { mutableStateOf("") }
  var spec by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Новый сотрудник КазНУ") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("ФИО *") })
        OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Отдел / служба *") })
        OutlinedTextField(value = spec, onValueChange = { spec = it }, label = { Text("Специализация") })
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Телефон") })
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.trim().length >= 2 && dept.trim().length >= 2) onAdd(name, dept, spec, phone)
        }
      ) { Text("Добавить") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}

@Composable
private fun GrantStaffInviteDialog(
  onDismiss: () -> Unit,
  onGrant: (String, String, String) -> Unit,
) {
  var email by remember { mutableStateOf("") }
  var fullName by remember { mutableStateOf("") }
  var department by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Назначение роли «Персонал»") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Укажите Google Email сотрудника. При входе в приложение ему автоматически откроется интерфейс Персонала.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text("Google Email сотрудника *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("invite_staff_email_input"),
        )
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it },
          label = { Text("ФИО *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = department,
          onValueChange = { department = it },
          label = { Text("Подразделение / служба *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (email.trim().contains("@") && fullName.trim().length >= 2 && department.trim().length >= 2) {
            onGrant(email, fullName, department)
          }
        }
      ) { Text("Выдать права") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
  )
}
