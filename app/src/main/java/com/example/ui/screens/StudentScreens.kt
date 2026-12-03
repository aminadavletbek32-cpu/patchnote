package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.RoleAccessGuard
import com.example.data.model.Ticket
import com.example.data.model.TicketKind
import com.example.data.model.TicketStatus
import com.example.ui.components.Base64PhotoPreview
import com.example.ui.components.KindBadge
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.TicketSummaryCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.KaznuBlue
import com.example.ui.theme.KaznuBlueSoft
import com.example.ui.viewmodel.PatchNoteDashboardState
import com.example.ui.viewmodel.PatchNoteViewModel

enum class StudentTab(val label: String) {
  MY_REQUESTS("Мои заявки"),
  SUBMIT("Подать"),
  NOTIFICATIONS("Уведомления"),
}

@Composable
fun StudentPortalContent(
  tab: StudentTab,
  state: PatchNoteDashboardState,
  viewModel: PatchNoteViewModel,
  onNavigateTab: (StudentTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!RoleAccessGuard.canAccessUserPortal(state.effectiveRole)) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      EmptyStateCard(
        title = "Доступ ограничен",
        subtitle = "Раздел недоступен для вашей текущей роли.",
      )
    }
    return
  }

  var selectedTicket by remember { mutableStateOf<Ticket?>(null) }

  Box(modifier = modifier.fillMaxSize()) {
    when (tab) {
      StudentTab.MY_REQUESTS -> StudentTicketsList(
        tickets = state.tickets,
        onSelectTicket = { selectedTicket = it },
        onCreateClick = { onNavigateTab(StudentTab.SUBMIT) },
      )
      StudentTab.SUBMIT -> StudentSubmitForm(
        isBusy = false,
        onSubmit = { kind, title, cat, loc, desc, sol, eff, photo ->
          viewModel.createTicket(kind, title, cat, loc, desc, sol, eff, photo) {
            onNavigateTab(StudentTab.MY_REQUESTS)
          }
        },
      )
      StudentTab.NOTIFICATIONS -> NotificationsListView(
        notifications = state.notifications.filter { it.targetRole == "USER" || it.targetRole == "ALL" },
        onMarkRead = { viewModel.markNotificationRead(it.id) },
      )
    }

    selectedTicket?.let { ticket ->
      val liveTicket = state.tickets.firstOrNull { it.id == ticket.id } ?: ticket
      StudentTicketDetailDialog(
        ticket = liveTicket,
        onDismiss = { selectedTicket = null },
        onConfirmWithRating = { stars, fb ->
          viewModel.confirmCompletionWithRating(liveTicket, stars, fb) {
            selectedTicket = null
          }
        },
        onReturnRework = { reason ->
          viewModel.returnForRework(liveTicket, reason) {
            selectedTicket = null
          }
        },
      )
    }
  }
}

@Composable
private fun StudentTicketsList(
  tickets: List<Ticket>,
  onSelectTicket: (Ticket) -> Unit,
  onCreateClick: () -> Unit,
) {
  var kindFilter by remember { mutableStateOf<TicketKind?>(null) }
  var onlyActionRequired by remember { mutableStateOf(false) }

  val filtered = remember(tickets, kindFilter, onlyActionRequired) {
    tickets.filter { t ->
      (kindFilter == null || t.kindEnum() == kindFilter) &&
        (!onlyActionRequired || t.statusEnum() == TicketStatus.ON_REVIEW)
    }
  }
  val onReviewCount = remember(tickets) { tickets.count { it.statusEnum() == TicketStatus.ON_REVIEW } }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Заявки и Kaizen-идеи", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text(
            "Отслеживайте решения по кампусу и оценивайте результат",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onCreateClick,
          modifier = Modifier.testTag("student_new_ticket_button"),
        ) {
          Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Новая")
        }
      }
    }

    item {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        FilterChip(
          selected = kindFilter == null && !onlyActionRequired,
          onClick = {
            kindFilter = null
            onlyActionRequired = false
          },
          label = { Text("Все (${tickets.size})") },
        )
        FilterChip(
          selected = kindFilter == TicketKind.PROBLEM,
          onClick = {
            kindFilter = if (kindFilter == TicketKind.PROBLEM) null else TicketKind.PROBLEM
          },
          label = { Text("Проблемы") },
        )
        FilterChip(
          selected = kindFilter == TicketKind.KAIZEN,
          onClick = {
            kindFilter = if (kindFilter == TicketKind.KAIZEN) null else TicketKind.KAIZEN
          },
          label = { Text("Kaizen-идеи") },
        )
        FilterChip(
          selected = onlyActionRequired,
          onClick = { onlyActionRequired = !onlyActionRequired },
          label = { Text("На проверке ($onReviewCount)") },
        )
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyStateCard(
          title = "Заявок пока нет",
          subtitle = "Нажмите «Новая», чтобы сообщить о проблеме или предложить Kaizen-улучшение в КазНУ.",
        )
      }
    } else {
      items(filtered, key = { it.id }) { ticket ->
        TicketSummaryCard(
          ticket = ticket,
          onClick = { onSelectTicket(ticket) },
          actionSlot = if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
            {
              Surface(color = KaznuBlueSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = "Отчёт «После» готов — нажмите, чтобы подтвердить и оценить 1–5 ★",
                  style = MaterialTheme.typography.labelLarge,
                  color = KaznuBlue,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          } else null,
        )
      }
    }
  }
}

@Composable
private fun StudentSubmitForm(
  isBusy: Boolean,
  onSubmit: (
    kind: TicketKind,
    title: String,
    category: String,
    location: String,
    description: String,
    proposedSolution: String,
    expectedEffect: String,
    photoBase64: String,
  ) -> Unit,
) {
  var kind by remember { mutableStateOf(TicketKind.PROBLEM) }
  var title by remember { mutableStateOf("") }
  val categories = listOf("Аудитории и техника", "Wi-Fi и Сеть", "Общежитие", "Библиотека", "Отопление и сантехника", "Цифровизация", "Кампус-сервис")
  var category by remember { mutableStateOf(categories.first()) }
  var location by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var proposedSolution by remember { mutableStateOf("") }
  var expectedEffect by remember { mutableStateOf("") }
  var photoBase64 by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
  ) {
    Text("Новое обращение", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(
        selected = kind == TicketKind.PROBLEM,
        onClick = { kind = TicketKind.PROBLEM },
        shape = SegmentedButtonDefaults.itemShape(0, 2),
        icon = { Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp)) },
      ) {
        Text("Проблема")
      }
      SegmentedButton(
        selected = kind == TicketKind.KAIZEN,
        onClick = { kind = TicketKind.KAIZEN },
        shape = SegmentedButtonDefaults.itemShape(1, 2),
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
      ) {
        Text("Kaizen-идея")
      }
    }

    OutlinedTextField(
      value = title,
      onValueChange = { title = it },
      label = { Text(if (kind == TicketKind.PROBLEM) "Название проблемы *" else "Название Kaizen-идеи *") },
      placeholder = { Text(if (kind == TicketKind.PROBLEM) "Например: Не работает розетка в ауд. 205" else "Например: Электронная очередь в деканате") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("submit_title_input"),
    )

    Text("Категория", style = MaterialTheme.typography.labelLarge)
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
    ) {
      categories.forEach { cat ->
        FilterChip(
          selected = category == cat,
          onClick = { category = cat },
          label = { Text(cat) },
        )
      }
    }

    OutlinedTextField(
      value = location,
      onValueChange = { location = it },
      label = { Text("Корпус / аудитория / общежитие *") },
      placeholder = { Text("ГУК, ауд. 314 или Общежитие №5") },
      singleLine = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("submit_location_input"),
    )

    OutlinedTextField(
      value = description,
      onValueChange = { description = it },
      label = { Text(if (kind == TicketKind.PROBLEM) "Подробное описание проблемы *" else "Суть проблемы / текущая ситуация *") },
      minLines = 3,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("submit_description_input"),
    )

    OutlinedTextField(
      value = proposedSolution,
      onValueChange = { proposedSolution = it },
      label = { Text(if (kind == TicketKind.PROBLEM) "Предлагаемое решение (необязательно)" else "Способ реализации *") },
      minLines = 2,
      modifier = Modifier.fillMaxWidth(),
    )

    if (kind == TicketKind.KAIZEN) {
      OutlinedTextField(
        value = expectedEffect,
        onValueChange = { expectedEffect = it },
        label = { Text("Ожидаемый эффект для КазНУ *") },
        placeholder = { Text("Экономия времени, ресурсов, повышение комфорта...") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    PhotoPickerField(
      label = "Прикрепить фото «До»",
      photoBase64 = photoBase64,
      onPhotoPicked = { photoBase64 = it },
    )

    if (validationError != null) {
      Text(validationError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }

    Button(
      onClick = {
        when {
          title.trim().length < 2 -> validationError = "Введите название (минимум 2 символа)"
          location.trim().length < 2 -> validationError = "Укажите корпус и аудиторию"
          description.trim().length < 2 -> validationError = "Добавьте описание"
          kind == TicketKind.KAIZEN && proposedSolution.trim().length < 2 -> validationError = "Укажите способ реализации Kaizen-идеи"
          kind == TicketKind.KAIZEN && expectedEffect.trim().length < 2 -> validationError = "Укажите ожидаемый эффект"
          else -> {
            validationError = null
            onSubmit(kind, title, category, location, description, proposedSolution, expectedEffect, photoBase64)
          }
        }
      },
      enabled = !isBusy,
      colors = ButtonDefaults.buttonColors(
        containerColor = if (kind == TicketKind.KAIZEN) AccentViolet else KaznuBlue,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .testTag("submit_ticket_button"),
    ) {
      Text(
        text = if (kind == TicketKind.PROBLEM) "Отправить заявку в КазНУ" else "Отправить Kaizen-предложение",
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun StudentTicketDetailDialog(
  ticket: Ticket,
  onDismiss: () -> Unit,
  onConfirmWithRating: (Int, String) -> Unit,
  onReturnRework: (String) -> Unit,
) {
  var rating by remember { mutableIntStateOf(5) }
  var feedback by remember { mutableStateOf("") }
  var reworkMode by remember { mutableStateOf(false) }
  var reworkReason by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          KindBadge(ticket.kindEnum())
          StatusBadge(ticket.statusEnum())
          PriorityBadge(ticket.priorityEnum())
        }
        Spacer(Modifier.height(8.dp))
        Text(ticket.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        Text("Локация: ${ticket.location}", style = MaterialTheme.typography.labelLarge)
        Text("Автор: ${ticket.authorName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(ticket.description, style = MaterialTheme.typography.bodyMedium)

        if (ticket.proposedSolution.isNotBlank()) {
          Text("Предложенное решение: ${ticket.proposedSolution}", style = MaterialTheme.typography.bodyMedium)
        }
        if (ticket.expectedEffect.isNotBlank()) {
          Text("Ожидаемый эффект: ${ticket.expectedEffect}", style = MaterialTheme.typography.bodyMedium, color = AccentViolet)
        }
        if (ticket.assigneeName.isNotBlank()) {
          Text("Исполнитель: ${ticket.assigneeName} (${ticket.assigneeDepartment})", style = MaterialTheme.typography.bodyMedium)
        }
        if (ticket.delayReason.isNotBlank()) {
          Text("Причина задержки: ${ticket.delayReason}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB45309))
        }
        if (ticket.completionComment.isNotBlank()) {
          Text("Отчёт исполнителя: ${ticket.completionComment}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF047857))
        }
        if (ticket.rejectionReason.isNotBlank()) {
          Text("Причина отклонения: ${ticket.rejectionReason}", style = MaterialTheme.typography.bodyMedium, color = AccentCoral)
        }

        Base64PhotoPreview("Фото «До»", ticket.beforePhotoBase64)
        Base64PhotoPreview("Фото-отчёт «После»", ticket.afterPhotoBase64)

        if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
          Spacer(Modifier.height(6.dp))
          if (!reworkMode) {
            Text("Оцените выполнение (1–5 ★):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
              for (star in 1..5) {
                IconButton(onClick = { rating = star }) {
                  Icon(
                    imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "$star звезд",
                    tint = AccentAmber,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
            }
            OutlinedTextField(
              value = feedback,
              onValueChange = { feedback = it },
              label = { Text("Отзыв о качестве работы") },
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            OutlinedTextField(
              value = reworkReason,
              onValueChange = { reworkReason = it },
              label = { Text("Что нужно доработать? *") },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    },
    confirmButton = {
      if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
        if (!reworkMode) {
          Button(
            onClick = { onConfirmWithRating(rating, feedback) },
            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
            modifier = Modifier.testTag("confirm_rating_button"),
          ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Подтвердить ($rating ★)")
          }
        } else {
          Button(
            onClick = { if (reworkReason.trim().length >= 2) onReturnRework(reworkReason) },
            colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
          ) {
            Text("Вернуть на доработку")
          }
        }
      } else {
        TextButton(onClick = onDismiss) { Text("Закрыть") }
      }
    },
    dismissButton = {
      if (ticket.statusEnum() == TicketStatus.ON_REVIEW) {
        Row {
          OutlinedButton(onClick = { reworkMode = !reworkMode }) {
            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (reworkMode) "Назад к оценке" else "На доработку")
          }
          Spacer(Modifier.width(6.dp))
          TextButton(onClick = onDismiss) { Text("Отмена") }
        }
      }
    },
  )
}

@Composable
fun NotificationsListView(
  notifications: List<AppNotification>,
  onMarkRead: (AppNotification) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Text("Уведомления", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
    if (notifications.isEmpty()) {
      item {
        EmptyStateCard(
          title = "Новых уведомлений нет",
          subtitle = "Здесь появятся оповещения о смене статуса заявок, сроках и Kaizen-решениях.",
        )
      }
    } else {
      items(notifications, key = { it.id }) { notif ->
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (notif.unread) KaznuBlueSoft else MaterialTheme.colorScheme.surface
          ),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onMarkRead(notif) },
        ) {
          Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Rounded.Notifications,
              contentDescription = null,
              tint = if (notif.unread) KaznuBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Spacer(Modifier.height(3.dp))
              Text(notif.message, style = MaterialTheme.typography.bodyMedium)
            }
            if (notif.unread) {
              Surface(color = KaznuBlue, shape = RoundedCornerShape(6.dp)) {
                Text("Новое", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun EmptyStateCard(title: String, subtitle: String) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(6.dp))
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
