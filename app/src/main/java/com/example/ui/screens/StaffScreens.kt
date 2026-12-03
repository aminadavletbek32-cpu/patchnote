package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RoleAccessGuard
import com.example.data.model.Ticket
import com.example.data.model.TicketStatus
import com.example.ui.components.Base64PhotoPreview
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.TicketSummaryCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.KaznuBlue
import com.example.ui.viewmodel.PatchNoteDashboardState
import com.example.ui.viewmodel.PatchNoteViewModel

enum class StaffTab(val label: String) {
  TASKS("Задачи"),
  ARCHIVE("На проверке"),
  NOTIFICATIONS("Уведомления"),
}

@Composable
fun StaffPortalContent(
  tab: StaffTab,
  state: PatchNoteDashboardState,
  viewModel: PatchNoteViewModel,
  modifier: Modifier = Modifier,
) {
  if (!RoleAccessGuard.canAccessStaffPortal(state.effectiveRole)) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      EmptyStateCard(
        title = "Доступ запрещён",
        subtitle = "Раздел исполнителя доступен только пользователям с ролью «Персонал», назначенной администратором.",
      )
    }
    return
  }

  var selectedExecutor by remember { mutableStateOf("Все") }
  var delayTarget by remember { mutableStateOf<Ticket?>(null) }
  var reportTarget by remember { mutableStateOf<Ticket?>(null) }
  var detailTarget by remember { mutableStateOf<Ticket?>(null) }

  val executorNames = remember(state.staff) {
    listOf("Все") + state.staff.filter { it.active }.map { it.fullName }
  }

  val activeTasks = remember(state.tickets, selectedExecutor) {
    state.tickets.filter { t ->
      val st = t.statusEnum()
      (st == TicketStatus.ASSIGNED || st == TicketStatus.IN_PROGRESS || st == TicketStatus.REWORK) &&
        (selectedExecutor == "Все" || t.assigneeName == selectedExecutor)
    }
  }

  val archiveTasks = remember(state.tickets, selectedExecutor) {
    state.tickets.filter { t ->
      val st = t.statusEnum()
      (st == TicketStatus.ON_REVIEW || st == TicketStatus.COMPLETED) &&
        (selectedExecutor == "Все" || t.assigneeName == selectedExecutor)
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    when (tab) {
      StaffTab.TASKS -> {
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          item {
            Column {
              Text("Задачи исполнителя", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
              Text(
                "Принимайте заявки в работу, отмечайте задержки и отправляйте фото «После»",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(10.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
              ) {
                executorNames.forEach { name ->
                  FilterChip(
                    selected = selectedExecutor == name,
                    onClick = { selectedExecutor = name },
                    label = { Text(name) },
                  )
                }
              }
            }
          }

          if (activeTasks.isEmpty()) {
            item {
              EmptyStateCard(
                title = "Активных задач нет",
                subtitle = "Когда администратор назначит заявку или Kaizen-задачу, она сразу появится здесь.",
              )
            }
          } else {
            items(activeTasks, key = { it.id }) { ticket ->
              val currentStaff = if (selectedExecutor != "Все") selectedExecutor
              else ticket.assigneeName.ifBlank { state.staff.firstOrNull()?.fullName ?: "Исполнитель КазНУ" }

              TicketSummaryCard(
                ticket = ticket,
                onClick = { detailTarget = ticket },
                actionSlot = {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                      if (ticket.statusEnum() == TicketStatus.ASSIGNED || ticket.statusEnum() == TicketStatus.REWORK) {
                        Button(
                          onClick = { viewModel.acceptTask(ticket, currentStaff) },
                          colors = ButtonDefaults.buttonColors(containerColor = KaznuBlue),
                          modifier = Modifier
                            .weight(1f)
                            .testTag("accept_task_button_${ticket.id}"),
                        ) {
                          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(4.dp))
                          Text("Принять в работу")
                        }
                      }
                      OutlinedButton(
                        onClick = { delayTarget = ticket },
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentAmber)
                        Spacer(Modifier.width(4.dp))
                        Text("Задержка")
                      }
                    }
                    Button(
                      onClick = { reportTarget = ticket },
                      colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_report_button_${ticket.id}"),
                    ) {
                      Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Отчёт «После» с фото")
                    }
                  }
                },
              )
            }
          }
        }
      }

      StaffTab.ARCHIVE -> {
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          item {
            Text("На проверке и выполненные", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          }
          if (archiveTasks.isEmpty()) {
            item {
              EmptyStateCard("Архив пуст", "Отправленные отчёты и завершённые задачи отобразятся здесь.")
            }
          } else {
            items(archiveTasks, key = { it.id }) { ticket ->
              TicketSummaryCard(ticket = ticket, onClick = { detailTarget = ticket })
            }
          }
        }
      }

      StaffTab.NOTIFICATIONS -> NotificationsListView(
        notifications = state.notifications.filter { it.targetRole == "STAFF" || it.targetRole == "ALL" },
        onMarkRead = { viewModel.markNotificationRead(it.id) },
      )
    }

    delayTarget?.let { ticket ->
      var reason by remember { mutableStateOf(ticket.delayReason) }
      AlertDialog(
        onDismissRequest = { delayTarget = null },
        title = { Text("Причина задержки") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ticket.title, style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
              value = reason,
              onValueChange = { reason = it },
              label = { Text("Укажите причину задержки *") },
              placeholder = { Text("Например: ожидание запчасти со склада") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (reason.trim().length >= 2) {
                viewModel.reportDelay(ticket, reason) { delayTarget = null }
              }
            },
          ) { Text("Сохранить") }
        },
        dismissButton = {
          TextButton(onClick = { delayTarget = null }) { Text("Отмена") }
        },
      )
    }

    reportTarget?.let { ticket ->
      var comment by remember { mutableStateOf(ticket.completionComment) }
      var afterPhotoBase64 by remember { mutableStateOf(ticket.afterPhotoBase64) }
      AlertDialog(
        onDismissRequest = { reportTarget = null },
        title = { Text("Отчёт «После»") },
        text = {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()),
          ) {
            Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
              value = comment,
              onValueChange = { comment = it },
              label = { Text("Комментарий о выполненной работе *") },
              placeholder = { Text("Опишите, что заменено или исправлено") },
              minLines = 3,
              modifier = Modifier.fillMaxWidth(),
            )
            PhotoPickerField(
              label = "Прикрепить фото «После»",
              photoBase64 = afterPhotoBase64,
              onPhotoPicked = { afterPhotoBase64 = it },
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (comment.trim().length >= 2) {
                viewModel.submitCompletionReport(ticket, comment, afterPhotoBase64) {
                  reportTarget = null
                }
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
          ) {
            Icon(Icons.Rounded.AssignmentTurnedIn, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Отправить отчёт")
          }
        },
        dismissButton = {
          TextButton(onClick = { reportTarget = null }) { Text("Отмена") }
        },
      )
    }

    detailTarget?.let { ticket ->
      AlertDialog(
        onDismissRequest = { detailTarget = null },
        title = { Text(ticket.title, fontWeight = FontWeight.Bold) },
        text = {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()),
          ) {
            Text("Локация: ${ticket.location}")
            Text("Статус: ${ticket.statusEnum().labelRu} · Приоритет: ${ticket.priorityEnum().labelRu}")
            Text(ticket.description)
            if (ticket.proposedSolution.isNotBlank()) {
              Text("Предложение: ${ticket.proposedSolution}")
            }
            Base64PhotoPreview("Фото «До»", ticket.beforePhotoBase64)
            Base64PhotoPreview("Фото «После»", ticket.afterPhotoBase64)
          }
        },
        confirmButton = {
          TextButton(onClick = { detailTarget = null }) { Text("Закрыть") }
        },
      )
    }
  }
}
