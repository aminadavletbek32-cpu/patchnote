package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.firebase.PatchNoteRepository
import com.example.data.model.AppRole
import com.example.data.model.RoleAccessGuard
import com.example.ui.components.KaznuBrandHeader
import com.example.ui.screens.AdminDesktopPortal
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EmptyStateCard
import com.example.ui.screens.StaffPortalContent
import com.example.ui.screens.StaffTab
import com.example.ui.screens.StudentPortalContent
import com.example.ui.screens.StudentTab
import com.example.ui.theme.PatchNoteTheme
import com.example.ui.viewmodel.PatchNoteViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PatchNoteTheme {
        PatchNoteAppRoot()
      }
    }
  }
}

@Composable
fun PatchNoteAppRoot() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var checkedAutoSignIn by remember { mutableStateOf(currentUser != null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          currentUser = Firebase.auth.currentUser
          checkedAutoSignIn = true
        },
        onUnauthenticated = {
          checkedAutoSignIn = true
        },
        scope = scope,
      )
    }
  }

  val user = currentUser
  if (!checkedAutoSignIn && user == null) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
  } else if (user == null) {
    AuthScreen(
      onAuthSuccess = {
        currentUser = Firebase.auth.currentUser
      }
    )
  } else {
    val uid = user.uid
    val displayName = user.displayName ?: user.email ?: "Пользователь КазНУ"
    key(uid) {
      AuthenticatedPatchNoteScreen(
        currentUserId = uid,
        currentUserName = displayName,
        currentUserEmail = user.email,
        isEmailVerified = user.isEmailVerified,
        onSignOut = {
          signOutUser(credentialManager, scope) {
            currentUser = null
          }
        },
      )
    }
  }
}

@Composable
fun AuthenticatedPatchNoteScreen(
  currentUserId: String,
  currentUserName: String,
  currentUserEmail: String?,
  isEmailVerified: Boolean,
  onSignOut: () -> Unit,
) {
  val viewModel: PatchNoteViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        PatchNoteViewModel(
          repository = PatchNoteRepository(db),
          currentUserId = currentUserId,
          currentUserName = currentUserName,
          currentUserEmail = currentUserEmail,
          isEmailVerified = isEmailVerified,
        )
      }
    },
  )

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val bannerMessage by viewModel.feedbackBanner.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var studentTab by rememberSaveable { mutableStateOf(StudentTab.MY_REQUESTS) }
  var staffTab by rememberSaveable { mutableStateOf(StaffTab.TASKS) }

  LaunchedEffect(bannerMessage) {
    bannerMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }

  val currentState = (uiState as? UiState.Success)?.data
  val resolvedRole = currentState?.effectiveRole
    ?: RoleAccessGuard.resolveEffectiveRole(currentUserEmail, isEmailVerified, null, false)

  if (resolvedRole == AppRole.USER && studentTab != StudentTab.MY_REQUESTS) {
    BackHandler { studentTab = StudentTab.MY_REQUESTS }
  }
  if (resolvedRole == AppRole.STAFF && staffTab != StaffTab.TASKS) {
    BackHandler { staffTab = StaffTab.TASKS }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.navigationBars,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      KaznuBrandHeader(
        activeRole = resolvedRole,
        userDisplayName = currentUserName,
        onResetDemo = if (RoleAccessGuard.canAccessAdminPortal(resolvedRole)) {
          { viewModel.resetDemoData() }
        } else {
          null
        },
        onSignOut = onSignOut,
      )
    },
    bottomBar = {
      if (currentState != null) {
        when (currentState.effectiveRole) {
          AppRole.USER -> {
            val unreadUser = currentState.notifications.count {
              it.unread && (it.targetRole == "USER" || it.targetRole == "ALL")
            }
            NavigationBar {
              NavigationBarItem(
                selected = studentTab == StudentTab.MY_REQUESTS,
                onClick = { studentTab = StudentTab.MY_REQUESTS },
                icon = { Icon(Icons.Rounded.Assignment, contentDescription = null) },
                label = { Text(StudentTab.MY_REQUESTS.label) },
              )
              NavigationBarItem(
                selected = studentTab == StudentTab.SUBMIT,
                onClick = { studentTab = StudentTab.SUBMIT },
                icon = { Icon(Icons.Rounded.AddCircle, contentDescription = null) },
                label = { Text(StudentTab.SUBMIT.label) },
              )
              NavigationBarItem(
                selected = studentTab == StudentTab.NOTIFICATIONS,
                onClick = { studentTab = StudentTab.NOTIFICATIONS },
                icon = {
                  BadgedBox(
                    badge = {
                      if (unreadUser > 0) Badge { Text(unreadUser.toString()) }
                    }
                  ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null)
                  }
                },
                label = { Text(StudentTab.NOTIFICATIONS.label) },
              )
            }
          }

          AppRole.STAFF -> {
            val unreadStaff = currentState.notifications.count {
              it.unread && (it.targetRole == "STAFF" || it.targetRole == "ALL")
            }
            NavigationBar {
              NavigationBarItem(
                selected = staffTab == StaffTab.TASKS,
                onClick = { staffTab = StaffTab.TASKS },
                icon = { Icon(Icons.Rounded.Engineering, contentDescription = null) },
                label = { Text(StaffTab.TASKS.label) },
              )
              NavigationBarItem(
                selected = staffTab == StaffTab.ARCHIVE,
                onClick = { staffTab = StaffTab.ARCHIVE },
                icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                label = { Text(StaffTab.ARCHIVE.label) },
              )
              NavigationBarItem(
                selected = staffTab == StaffTab.NOTIFICATIONS,
                onClick = { staffTab = StaffTab.NOTIFICATIONS },
                icon = {
                  BadgedBox(
                    badge = {
                      if (unreadStaff > 0) Badge { Text(unreadStaff.toString()) }
                    }
                  ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null)
                  }
                },
                label = { Text(StaffTab.NOTIFICATIONS.label) },
              )
            }
          }

          AppRole.ADMIN -> {
            // Admin uses its adaptive NavigationRail / top bar inside AdminDesktopPortal
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      when (val state = uiState) {
        is UiState.Loading -> {
          Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text("Синхронизация с облачной базой КазНУ...", style = MaterialTheme.typography.bodyMedium)
          }
        }

        is UiState.Error -> {
          Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxSize()
              .padding(24.dp),
          ) {
            Text("Не удалось загрузить данные", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(state.message, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onSignOut) {
              Text("Сменить аккаунт")
            }
          }
        }

        is UiState.Success -> {
          when (state.data.effectiveRole) {
            AppRole.USER -> StudentPortalContent(
              tab = studentTab,
              state = state.data,
              viewModel = viewModel,
              onNavigateTab = { studentTab = it },
            )
            AppRole.STAFF -> if (RoleAccessGuard.canAccessStaffPortal(state.data.effectiveRole)) {
              StaffPortalContent(
                tab = staffTab,
                state = state.data,
                viewModel = viewModel,
              )
            } else {
              EmptyStateCard("Доступ запрещён", "Недостаточно прав для раздела Персонала.")
            }
            AppRole.ADMIN -> if (RoleAccessGuard.canAccessAdminPortal(state.data.effectiveRole)) {
              AdminDesktopPortal(
                state = state.data,
                viewModel = viewModel,
              )
            } else {
              EmptyStateCard("Доступ запрещён", "Недостаточно прав для панели Администратора.")
            }
          }
        }
      }
    }
  }
}
