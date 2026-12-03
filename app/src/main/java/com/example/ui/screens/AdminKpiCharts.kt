package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.KpiMetrics
import com.example.data.model.TicketStatus
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.KaznuBlue
import com.example.ui.theme.KaznuGold
import com.example.ui.theme.KaznuNavy

@Composable
fun AdminKpiChartsSection(
  kpi: KpiMetrics,
  isWide: Boolean,
  modifier: Modifier = Modifier,
) {
  if (isWide) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      modifier = modifier.fillMaxWidth(),
    ) {
      CategoryBarChartCard(kpi.categoryCounts, Modifier.weight(1f))
      StatusDonutChartCard(kpi.statusCounts, Modifier.weight(1f))
    }
  } else {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = modifier.fillMaxWidth(),
    ) {
      CategoryBarChartCard(kpi.categoryCounts, Modifier.fillMaxWidth())
      StatusDonutChartCard(kpi.statusCounts, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun CategoryBarChartCard(
  data: List<Pair<String, Int>>,
  modifier: Modifier = Modifier,
) {
  val barPalette = listOf(KaznuBlue, AccentViolet, AccentEmerald, KaznuGold, AccentCoral, KaznuNavy)
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text("Обращения по категориям", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(12.dp))
      if (data.isEmpty()) {
        Text("нет данных", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      } else {
        val maxVal = (data.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
        data.take(6).forEachIndexed { idx, (cat, count) ->
          val barColor = barPalette[idx % barPalette.size]
          val ratio = count.toFloat() / maxVal.toFloat()
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
          ) {
            Text(
              text = cat,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.width(120.dp),
            )
            Spacer(Modifier.width(8.dp))
            Canvas(
              modifier = Modifier
                .weight(1f)
                .height(14.dp)
            ) {
              drawRoundRect(
                color = barColor.copy(alpha = 0.14f),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(8f, 8f),
              )
              drawRoundRect(
                color = barColor,
                topLeft = Offset.Zero,
                size = Size(width = size.width * ratio.coerceIn(0.06f, 1f), height = size.height),
                cornerRadius = CornerRadius(8f, 8f),
              )
            }
            Spacer(Modifier.width(8.dp))
            Text(count.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun StatusDonutChartCard(
  data: List<Pair<TicketStatus, Int>>,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text("Статусы заявок и Kaizen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(12.dp))
      val total = data.sumOf { it.second }
      if (total == 0) {
        Text("нет данных", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(110.dp)) {
            Canvas(modifier = Modifier.size(104.dp)) {
              val stroke = 20f
              val inset = stroke / 2f
              val arcSize = Size(size.width - stroke, size.height - stroke)
              var startAngle = -90f
              data.forEach { (status, count) ->
                val sweep = (count.toFloat() / total.toFloat()) * 360f
                drawArc(
                  color = statusColor(status),
                  startAngle = startAngle,
                  sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                  useCenter = false,
                  topLeft = Offset(inset, inset),
                  size = arcSize,
                  style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                startAngle += sweep
              }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(total.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
              Text("всего", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            data.forEach { (status, count) ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .background(statusColor(status), CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = status.labelRu,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(count.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

private fun statusColor(status: TicketStatus): Color = when (status) {
  TicketStatus.NEW -> KaznuBlue
  TicketStatus.ASSIGNED -> AccentViolet
  TicketStatus.IN_PROGRESS -> AccentAmber
  TicketStatus.ON_REVIEW -> KaznuGold
  TicketStatus.REWORK -> AccentCoral
  TicketStatus.COMPLETED -> AccentEmerald
  TicketStatus.REJECTED -> Color(0xFF6B7280)
}
