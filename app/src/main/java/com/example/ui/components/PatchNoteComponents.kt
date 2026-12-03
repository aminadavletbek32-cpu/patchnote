package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppRole
import com.example.data.model.Ticket
import com.example.data.model.TicketKind
import com.example.data.model.TicketPriority
import com.example.data.model.TicketStatus
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentCoralSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentEmeraldSoft
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.AccentVioletSoft
import com.example.ui.theme.KaznuBlue
import com.example.ui.theme.KaznuBlueSoft
import com.example.ui.theme.KaznuGold
import com.example.ui.theme.KaznuGoldSoft
import com.example.ui.theme.KaznuNavy
import com.example.util.PhotoUtils

@Composable
fun KaznuBrandHeader(
  activeRole: AppRole,
  userDisplayName: String,
  onResetDemo: (() -> Unit)?,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.horizontalGradient(listOf(KaznuNavy, KaznuBlue))
      )
      .statusBarsPadding()
      .padding(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Surface(
        shape = CircleShape,
        color = Color.White,
        modifier = Modifier
          .size(44.dp)
          .border(2.dp, KaznuGold, CircleShape),
      ) {
        Image(
          painter = painterResource(R.drawable.kaznu_crest),
          contentDescription = "Герб КазНУ им. аль-Фараби",
          contentScale = ContentScale.Fit,
          modifier = Modifier.padding(4.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "PatchNote",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
          )
          Spacer(Modifier.width(8.dp))
          Surface(
            color = KaznuGold,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = "КазНУ 1934",
              style = MaterialTheme.typography.labelSmall,
              color = KaznuNavy,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = "Быстрые решения и Kaizen-идеи в КазНУ",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (activeRole == AppRole.ADMIN && onResetDemo != null) {
        IconButton(
          onClick = onResetDemo,
          modifier = Modifier.testTag("reset_demo_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Восстановить демо-данные КазНУ",
            tint = Color.White,
          )
        }
      }
      IconButton(
        onClick = onSignOut,
        modifier = Modifier.testTag("sign_out_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Logout,
          contentDescription = "Выйти из аккаунта",
          tint = Color.White,
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      val badgeBg = when (activeRole) {
        AppRole.ADMIN -> KaznuGold
        AppRole.STAFF -> AccentEmerald
        AppRole.USER -> Color.White.copy(alpha = 0.2f)
      }
      val badgeFg = when (activeRole) {
        AppRole.ADMIN -> KaznuNavy
        AppRole.STAFF -> Color.White
        AppRole.USER -> Color.White
      }
      Surface(
        color = badgeBg,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("active_role_badge_${activeRole.name.lowercase()}"),
      ) {
        Text(
          text = "Роль: ${activeRole.shortRu}",
          style = MaterialTheme.typography.labelLarge,
          color = badgeFg,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
      }
      Text(
        text = userDisplayName,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
fun StatusBadge(status: TicketStatus, modifier: Modifier = Modifier) {
  val (bg, fg) = when (status) {
    TicketStatus.NEW -> KaznuBlueSoft to KaznuBlue
    TicketStatus.ASSIGNED -> AccentVioletSoft to AccentViolet
    TicketStatus.IN_PROGRESS -> AccentAmberSoft to Color(0xFFB45309)
    TicketStatus.ON_REVIEW -> KaznuGoldSoft to Color(0xFF92550A)
    TicketStatus.REWORK -> AccentCoralSoft to AccentCoral
    TicketStatus.COMPLETED -> AccentEmeraldSoft to Color(0xFF047857)
    TicketStatus.REJECTED -> Color(0xFFE5E7EB) to Color(0xFF4B5563)
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier,
  ) {
    Text(
      text = status.labelRu,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun PriorityBadge(priority: TicketPriority, modifier: Modifier = Modifier) {
  val (bg, fg) = when (priority) {
    TicketPriority.LOW -> Color(0xFFE8EEF7) to KaznuNavy
    TicketPriority.MEDIUM -> KaznuBlueSoft to KaznuBlue
    TicketPriority.HIGH -> AccentAmberSoft to Color(0xFFB45309)
    TicketPriority.CRITICAL -> AccentCoralSoft to AccentCoral
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier,
  ) {
    Text(
      text = priority.labelRu,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun KindBadge(kind: TicketKind, modifier: Modifier = Modifier) {
  val isKaizen = kind == TicketKind.KAIZEN
  Surface(
    color = if (isKaizen) AccentVioletSoft else KaznuNavy.copy(alpha = 0.1f),
    shape = RoundedCornerShape(8.dp),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Icon(
        imageVector = if (isKaizen) Icons.Rounded.AutoAwesome else Icons.Rounded.Build,
        contentDescription = null,
        tint = if (isKaizen) AccentViolet else KaznuNavy,
        modifier = Modifier.size(12.dp),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = kind.labelRu,
        style = MaterialTheme.typography.labelSmall,
        color = if (isKaizen) AccentViolet else KaznuNavy,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun TicketSummaryCard(
  ticket: Ticket,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  actionSlot: (@Composable () -> Unit)? = null,
) {
  val isOverdue = ticket.isCurrentlyOverdue()
  Card(
    onClick = onClick,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .fillMaxWidth()
      .testTag("ticket_card_${ticket.id}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
      ) {
        KindBadge(ticket.kindEnum())
        StatusBadge(ticket.statusEnum())
        PriorityBadge(ticket.priorityEnum())
        if (isOverdue) {
          Surface(color = AccentCoral, shape = RoundedCornerShape(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
              Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
              Spacer(Modifier.width(3.dp))
              Text("Просрочено", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      Text(
        text = ticket.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.height(6.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.LocationOn,
          contentDescription = null,
          tint = KaznuBlue,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = "${ticket.location} · ${ticket.category}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(Modifier.height(6.dp))

      Text(
        text = ticket.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(Modifier.height(10.dp))

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = ticket.assigneeName.ifBlank { "Не назначен" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (ticket.rating in 1L..5L) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(2.dp))
            Text("${ticket.rating}/5", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
          }
          Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(3.dp))
          Text(
            text = "${ticket.deadlineHours} ч",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (ticket.delayReason.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Surface(color = AccentAmberSoft, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Задержка: ${ticket.delayReason}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF92400E),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
          )
        }
      }

      if (actionSlot != null) {
        Spacer(Modifier.height(10.dp))
        actionSlot()
      }
    }
  }
}

@Composable
fun PhotoPickerField(
  label: String,
  photoBase64: String,
  onPhotoPicked: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val pickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      val encoded = PhotoUtils.uriToCompactBase64(context, uri)
      if (encoded.isNotBlank()) onPhotoPicked(encoded)
    }
  }
  val bitmap = remember(photoBase64) { PhotoUtils.base64ToImageBitmap(photoBase64) }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = {
          pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        modifier = Modifier.testTag("photo_picker_button"),
      ) {
        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (bitmap == null) label else "Заменить фото")
      }
      if (bitmap != null) {
        AssistChip(
          onClick = { onPhotoPicked("") },
          label = { Text("Убрать") },
          colors = AssistChipDefaults.assistChipColors(containerColor = AccentCoralSoft),
        )
      }
    }
    if (bitmap != null) {
      Spacer(Modifier.height(8.dp))
      Image(
        bitmap = bitmap,
        contentDescription = label,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxWidth()
          .height(130.dp)
          .clip(RoundedCornerShape(12.dp)),
      )
    }
  }
}

@Composable
fun Base64PhotoPreview(
  title: String,
  base64: String,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(base64) { PhotoUtils.base64ToImageBitmap(base64) } ?: return
  Column(modifier = modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    Image(
      bitmap = bitmap,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth()
        .height(140.dp)
        .clip(RoundedCornerShape(12.dp)),
    )
  }
}
