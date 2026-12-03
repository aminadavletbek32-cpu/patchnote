package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.ui.theme.AccentCoralSoft
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.KaznuBlue
import com.example.ui.theme.KaznuGold
import com.example.ui.theme.KaznuNavy

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(listOf(KaznuNavy, KaznuBlue, Color(0xFFF4F7FB)))
      )
      .safeDrawingPadding()
      .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .widthIn(max = 460.dp)
        .verticalScroll(rememberScrollState()),
    ) {
      Surface(
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 10.dp,
        modifier = Modifier
          .size(116.dp)
          .border(4.dp, KaznuGold, CircleShape),
      ) {
        Image(
          painter = painterResource(R.drawable.kaznu_crest),
          contentDescription = "Герб Казахского национального университета им. аль-Фараби",
          contentScale = ContentScale.Fit,
          modifier = Modifier.padding(12.dp),
        )
      }

      Spacer(Modifier.height(16.dp))

      Text(
        text = "PatchNote",
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "PatchNote — быстрые решения и Kaizen-идеи в КазНУ",
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.92f),
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(22.dp))

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(20.dp)) {
          Text(
            text = "Единая платформа кампуса КазНУ",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(12.dp))
          AuthFeatureRow(
            icon = Icons.Rounded.AutoAwesome,
            tint = AccentViolet,
            title = "Пользователи (по умолчанию при входе)",
            subtitle = "Подача проблем с фото, Kaizen-идеи и отслеживание своих заявок",
          )
          Spacer(Modifier.height(10.dp))
          AuthFeatureRow(
            icon = Icons.Rounded.Engineering,
            tint = KaznuBlue,
            title = "Персонал (по назначению администратора)",
            subtitle = "Приём задач, отчёт «После» и прозрачный контроль сроков",
          )
          Spacer(Modifier.height(10.dp))
          AuthFeatureRow(
            icon = Icons.Rounded.Insights,
            tint = AccentEmerald,
            title = "Администратор (создатель системы)",
            subtitle = "KPI, экспертиза Kaizen, управление пользователями и ролями",
          )

          Spacer(Modifier.height(20.dp))

          GoogleSignInButton(
            onAuthSuccess = onAuthSuccess,
            onAuthError = { errorMsg = it },
          )

          if (errorMsg != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
              color = AccentCoralSoft,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = errorMsg ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AuthFeatureRow(
  icon: ImageVector,
  tint: Color,
  title: String,
  subtitle: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Surface(
      color = tint.copy(alpha = 0.14f),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.size(38.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      }
    }
    Spacer(Modifier.width(12.dp))
    Column {
      Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
