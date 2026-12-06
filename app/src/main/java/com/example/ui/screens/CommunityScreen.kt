package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.*
import com.example.ui.CommunityViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale

private enum class CommunityTab(val label: String) {
  CHAT("Live Chat"),
  SUGGESTIONS("Suggestions"),
  ACCOUNT("Account"),
}

@Composable
fun CommunityScreen(
  isOnline: Boolean,
  localWatchlistTitles: List<String>,
  onAddSuggestionToWatchlist: (AnimeSuggestion) -> Unit,
  modifier: Modifier = Modifier,
) {
  val auth = remember { Firebase.auth }
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var authErrorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(isOnline) {
    if (isOnline && auth.currentUser == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = { authErrorMessage = null },
        onUnauthenticated = {},
        scope = scope,
      )
    }
  }

  Column(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!isOnline) {
      OfflineStatusBanner()
    }

    val user = currentUser
    if (user == null) {
      SignedOutCommunityCard(
        isOnline = isOnline,
        authErrorMessage = authErrorMessage,
        onAuthSuccess = { authErrorMessage = null },
        onAuthError = { authErrorMessage = it },
        onDismissError = { authErrorMessage = null },
      )
    } else {
      key(user.uid) {
        val communityViewModel: CommunityViewModel =
          viewModel(
            key = user.uid,
            factory =
              viewModelFactory {
                initializer {
                  val app =
                    checkNotNull(this[APPLICATION_KEY]) {
                      "APPLICATION_KEY missing from CreationExtras"
                    }
                  val dbId = app.getString(R.string.firestore_database_id)
                  val db = FirebaseFirestore.getInstance(dbId)
                  CommunityViewModel(
                    repository = CommunityRepository(db),
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "Anime Fan",
                  )
                }
              },
          )

        SignedInCommunityContent(
          user = user,
          isOnline = isOnline,
          viewModel = communityViewModel,
          localWatchlistTitles = localWatchlistTitles,
          onAddSuggestionToWatchlist = { suggestion ->
            onAddSuggestionToWatchlist(suggestion)
            communityViewModel.postFeedback("Added \"${suggestion.title}\" to your offline watchlist!")
          },
          onSignOut = {
            signOutUser(credentialManager = credentialManager, scope = scope)
          },
        )
      }
    }
  }
}

@Composable
private fun OfflineStatusBanner() {
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("community_offline_banner"),
    shape = RoundedCornerShape(16.dp),
    color = NeonAmber.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, NeonAmber.copy(alpha = 0.65f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = Icons.Filled.WifiOff,
        contentDescription = "Offline status",
        tint = NeonAmber,
        modifier = Modifier.size(22.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "You're Offline — Online Community Paused",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
        )
        Text(
          text =
            "Google Account sign-in, Real-Time Chat, and Anime Suggestions require an internet connection. Your Room Watchlist, Movies, Stats, and Phone Clone continue working 100% offline.",
          style = MaterialTheme.typography.bodySmall,
          color = SoftLavender,
        )
      }
    }
  }
}

@Composable
private fun SignedOutCommunityCard(
  isOnline: Boolean,
  authErrorMessage: String?,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  onDismissError: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
      shape = RoundedCornerShape(22.dp),
      color = PlumSurface,
      border = BorderStroke(1.dp, PlumBorder),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
          modifier = Modifier.size(64.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Forum,
              contentDescription = "Online Anime Community",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(30.dp),
            )
          }
        }

        Text(
          text = "Anime Community & Chat",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
        )
        Text(
          text =
            "Optional online space. Sign in with Google when connected to chat in real time, share anime recommendations, and save community picks straight to your offline watchlist.",
          style = MaterialTheme.typography.bodyMedium,
          color = MutedLavender,
        )

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = ObsidianBg,
          border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CommunityFeatureRow(Icons.AutoMirrored.Filled.Chat, "Real-time anime, movie & Coming Soon chat rooms")
            CommunityFeatureRow(Icons.Filled.Recommend, "Suggest titles & upvote community picks")
            CommunityFeatureRow(Icons.Filled.OfflinePin, "Local Room lists always work offline with no login")
          }
        }

        if (authErrorMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonRose.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = authErrorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = FrostWhite,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = NeonRose)
              }
            }
          }
        }

        GoogleSignInButton(
          enabled = isOnline,
          onAuthSuccess = onAuthSuccess,
          onAuthError = onAuthError,
          modifier = Modifier.fillMaxWidth(),
        )

        if (!isOnline) {
          Text(
            text = "Connect to Wi-Fi or mobile data to sign in with Google.",
            style = MaterialTheme.typography.labelMedium,
            color = NeonAmber,
          )
        }
      }
    }
  }
}

@Composable
private fun CommunityFeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = SoftLavender)
  }
}

@Composable
private fun SignedInCommunityContent(
  user: FirebaseUser,
  isOnline: Boolean,
  viewModel: CommunityViewModel,
  localWatchlistTitles: List<String>,
  onAddSuggestionToWatchlist: (AnimeSuggestion) -> Unit,
  onSignOut: () -> Unit,
) {
  var selectedTab by remember { mutableStateOf(CommunityTab.CHAT) }
  val selectedRoom by viewModel.selectedRoom.collectAsStateWithLifecycle()
  val sortByTopVotes by viewModel.sortByTopVotes.collectAsStateWithLifecycle()
  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
  val suggestionsState by viewModel.suggestionsState.collectAsStateWithLifecycle()
  val votedIds by viewModel.votedSuggestionIds.collectAsStateWithLifecycle()
  val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
  val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

  var showSuggestionDialog by remember { mutableStateOf(false) }
  var editingSuggestion by remember { mutableStateOf<AnimeSuggestion?>(null) }

  val profile = (profileState as? CommunityUiState.Success)?.data
  val displayName = profile?.displayName?.ifBlank { null } ?: user.displayName ?: "Anime Fan"

  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
  // Header + Account Chip
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = PlumSurface,
    border = BorderStroke(1.dp, PlumBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.size(42.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = displayName.take(2).uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = FrostWhite,
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = displayName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = user.email ?: "Signed in with Google",
          style = MaterialTheme.typography.bodySmall,
          color = MutedLavender,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (isOnline) NeonEmerald.copy(alpha = 0.16f) else NeonAmber.copy(alpha = 0.16f),
        border =
          BorderStroke(
            1.dp,
            if (isOnline) NeonEmerald.copy(alpha = 0.6f) else NeonAmber.copy(alpha = 0.6f),
          ),
      ) {
        Text(
          text = if (isOnline) "Online" else "Offline",
          style = MaterialTheme.typography.labelSmall,
          color = if (isOnline) NeonEmerald else NeonAmber,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }
  }

  // Feedback banner
  if (feedbackMessage != null) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = PlumSurfaceElevated,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = feedbackMessage ?: "",
          style = MaterialTheme.typography.bodySmall,
          color = SoftLavender,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = viewModel::clearFeedback, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Filled.Close, contentDescription = "Close notice", tint = MutedLavender)
        }
      }
    }
  }

  // Segmented Sub-tabs: Live Chat / Suggestions / Account
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    CommunityTab.entries.forEach { tab ->
      val selected = selectedTab == tab
      FilterChip(
        selected = selected,
        onClick = { selectedTab = tab },
        label = { Text(tab.label, maxLines = 1) },
        modifier = Modifier.weight(1f).testTag("community_tab_${tab.name.lowercase()}"),
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            containerColor = PlumSurface,
            labelColor = MutedLavender,
          ),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = PlumBorder,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
          ),
      )
    }
  }

  Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
    when (selectedTab) {
      CommunityTab.CHAT ->
        RealTimeChatPane(
          isOnline = isOnline,
          currentUserId = user.uid,
          selectedRoom = selectedRoom,
          messagesState = messagesState,
          localWatchlistTitles = localWatchlistTitles,
          isSubmitting = isSubmitting,
          onSelectRoom = viewModel::selectRoom,
          onSendMessage = viewModel::sendMessage,
          onDeleteMessage = viewModel::deleteMessage,
        )

      CommunityTab.SUGGESTIONS ->
        SuggestionsPane(
          isOnline = isOnline,
          currentUserId = user.uid,
          sortByTopVotes = sortByTopVotes,
          suggestionsState = suggestionsState,
          votedIds = votedIds,
          localWatchlistTitles = localWatchlistTitles,
          onToggleSort = viewModel::toggleSuggestionSort,
          onOpenNewSuggestion = {
            editingSuggestion = null
            showSuggestionDialog = true
          },
          onEditSuggestion = {
            editingSuggestion = it
            showSuggestionDialog = true
          },
          onDeleteSuggestion = viewModel::deleteSuggestion,
          onToggleVote = viewModel::toggleVote,
          onAddToWatchlist = onAddSuggestionToWatchlist,
        )

      CommunityTab.ACCOUNT ->
        AccountSettingsPane(
          isOnline = isOnline,
          user = user,
          profileState = profileState,
          isSubmitting = isSubmitting,
          onSaveProfile = viewModel::saveProfile,
          onSignOut = onSignOut,
        )
    }
  }
  }

  if (showSuggestionDialog) {
    AddEditSuggestionDialog(
      initialSuggestion = editingSuggestion,
      isOnline = isOnline,
      isSubmitting = isSubmitting,
      onDismiss = { showSuggestionDialog = false },
      onSave = { title, mediaType, genreTags, pitch, releaseHint ->
        viewModel.submitSuggestion(
          editingId = editingSuggestion?.id,
          title = title,
          mediaType = mediaType,
          genreTags = genreTags,
          pitch = pitch,
          releaseHint = releaseHint,
          onDone = { showSuggestionDialog = false },
        )
      },
    )
  }
}

@Composable
private fun RealTimeChatPane(
  isOnline: Boolean,
  currentUserId: String,
  selectedRoom: ChatRoom,
  messagesState: CommunityUiState<List<ChatMessage>>,
  localWatchlistTitles: List<String>,
  isSubmitting: Boolean,
  onSelectRoom: (ChatRoom) -> Unit,
  onSendMessage: (String, String?) -> Unit,
  onDeleteMessage: (String) -> Unit,
) {
  var draftText by remember { mutableStateOf("") }
  var selectedRefTitle by remember { mutableStateOf<String?>(null) }
  var showRefPicker by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Room Selector
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ChatRoom.entries.forEach { room ->
        val selected = room == selectedRoom
        FilterChip(
          selected = selected,
          onClick = { onSelectRoom(room) },
          label = { Text("#${room.label}") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
              selectedLabelColor = MaterialTheme.colorScheme.primary,
              containerColor = PlumSurface,
              labelColor = MutedLavender,
            ),
          border =
            FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = PlumBorder,
              selectedBorderColor = MaterialTheme.colorScheme.primary,
            ),
        )
      }
    }

    Text(
      text = selectedRoom.subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MutedLavender,
    )

    // Messages List
    Surface(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      color = ObsidianBg,
      border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.7f)),
    ) {
      when (messagesState) {
        is CommunityUiState.Loading ->
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }

        is CommunityUiState.Error ->
          Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = if (isOnline) Icons.Filled.ErrorOutline else Icons.Filled.WifiOff,
                contentDescription = null,
                tint = NeonAmber,
                modifier = Modifier.size(32.dp),
              )
              Text(
                text =
                  if (!isOnline) "Offline — cannot sync live chat messages right now."
                  else messagesState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = SoftLavender,
              )
            }
          }

        is CommunityUiState.Success -> {
          val messages = messagesState.data
          if (messages.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
              Text(
                text = "No messages in #${selectedRoom.label} yet. Start the conversation!",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLavender,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(messages, key = { it.id.ifEmpty { it.hashCode().toString() } }) { msg ->
                val isMine = msg.authorId == currentUserId
                ChatMessageBubble(
                  message = msg,
                  isMine = isMine,
                  onDelete = { if (isOnline && msg.id.isNotBlank()) onDeleteMessage(msg.id) },
                )
              }
            }
          }
        }
      }
    }

    // Optional attached anime ref tag
    if (selectedRefTitle != null) {
      Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Referencing: $selectedRefTitle",
            style = MaterialTheme.typography.labelSmall,
            color = SoftLavender,
          )
          Icon(
            Icons.Filled.Close,
            contentDescription = "Remove anime tag",
            tint = SoftLavender,
            modifier =
              Modifier.size(16.dp).clickable { selectedRefTitle = null },
          )
        }
      }
    }

    // Composer Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (localWatchlistTitles.isNotEmpty()) {
        Box {
          IconButton(
            onClick = { showRefPicker = true },
            enabled = isOnline,
            modifier = Modifier.testTag("chat_attach_anime_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.BookmarkAdd,
              contentDescription = "Tag an anime from my list",
              tint = if (isOnline) MaterialTheme.colorScheme.primary else DimSlate,
            )
          }
          DropdownMenu(
            expanded = showRefPicker,
            onDismissRequest = { showRefPicker = false },
            modifier = Modifier.background(PlumSurfaceElevated),
          ) {
            localWatchlistTitles.take(15).forEach { title ->
              DropdownMenuItem(
                text = { Text(title, color = FrostWhite, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                onClick = {
                  selectedRefTitle = title
                  showRefPicker = false
                },
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = draftText,
        onValueChange = { if (it.length <= 500) draftText = it },
        enabled = isOnline && !isSubmitting,
        placeholder = {
          Text(
            if (isOnline) "Message #${selectedRoom.label}..."
            else "Offline — chat paused"
          )
        },
        maxLines = 3,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).testTag("chat_message_input"),
        colors = darkTextFieldColors(),
      )

      FilledIconButton(
        onClick = {
          val toSend = draftText.trim()
          if (toSend.isNotEmpty()) {
            onSendMessage(toSend, selectedRefTitle)
            draftText = ""
            selectedRefTitle = null
          }
        },
        enabled = isOnline && !isSubmitting && draftText.isNotBlank(),
        colors =
          IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = VoidBlack,
          ),
        modifier = Modifier.size(50.dp).testTag("chat_send_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
      }
    }
  }
}

@Composable
private fun ChatMessageBubble(
  message: ChatMessage,
  isMine: Boolean,
  onDelete: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else PlumSurface,
      border =
        BorderStroke(
          1.dp,
          if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else PlumBorder,
        ),
      modifier = Modifier.widthIn(max = 320.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = if (isMine) "${message.authorName} (You)" else message.authorName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isMine) MaterialTheme.colorScheme.primary else SoftLavender,
          )
          Text(
            text = formatTimestampLabel(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MutedLavender,
          )
          if (isMine && message.id.isNotBlank()) {
            Spacer(Modifier.weight(1f))
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete message",
              tint = MutedLavender,
              modifier = Modifier.size(16.dp).clickable(onClick = onDelete),
            )
          }
        }

        if (message.animeRefTitle.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = ObsidianBg,
            border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.7f)),
          ) {
            Text(
              text = "Anime: ${message.animeRefTitle}",
              style = MaterialTheme.typography.labelSmall,
              color = NeonSky,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }

        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyMedium,
          color = FrostWhite,
        )
      }
    }
  }
}

@Composable
private fun SuggestionsPane(
  isOnline: Boolean,
  currentUserId: String,
  sortByTopVotes: Boolean,
  suggestionsState: CommunityUiState<List<AnimeSuggestion>>,
  votedIds: Set<String>,
  localWatchlistTitles: List<String>,
  onToggleSort: (Boolean) -> Unit,
  onOpenNewSuggestion: () -> Unit,
  onEditSuggestion: (AnimeSuggestion) -> Unit,
  onDeleteSuggestion: (String) -> Unit,
  onToggleVote: (String) -> Unit,
  onAddToWatchlist: (AnimeSuggestion) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
          selected = sortByTopVotes,
          onClick = { onToggleSort(true) },
          label = { Text("Top Voted") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
              selectedLabelColor = MaterialTheme.colorScheme.primary,
              containerColor = PlumSurface,
              labelColor = MutedLavender,
            ),
        )
        FilterChip(
          selected = !sortByTopVotes,
          onClick = { onToggleSort(false) },
          label = { Text("Newest") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
              selectedLabelColor = MaterialTheme.colorScheme.primary,
              containerColor = PlumSurface,
              labelColor = MutedLavender,
            ),
        )
      }

      Button(
        onClick = onOpenNewSuggestion,
        enabled = isOnline,
        shape = RoundedCornerShape(12.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = VoidBlack,
          ),
        modifier = Modifier.testTag("open_new_suggestion_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text("Suggest", fontWeight = FontWeight.Bold)
      }
    }

    when (suggestionsState) {
      is CommunityUiState.Loading ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }

      is CommunityUiState.Error ->
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
          Text(
            text =
              if (!isOnline) "Offline — connect to the internet to browse anime suggestions."
              else suggestionsState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = SoftLavender,
          )
        }

      is CommunityUiState.Success -> {
        val list = suggestionsState.data
        if (list.isEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
              )
              Text(
                text = "No Suggestions Yet",
                style = MaterialTheme.typography.titleMedium,
                color = FrostWhite,
              )
              Text(
                text = "Share a must-watch anime series or movie with the community!",
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(list, key = { it.id.ifEmpty { it.hashCode().toString() } }) { suggestion ->
              val isAuthor = suggestion.authorId == currentUserId
              val hasVoted = suggestion.id in votedIds
              val alreadyInLocalList =
                localWatchlistTitles.any { it.equals(suggestion.title.trim(), ignoreCase = true) }

              SuggestionCard(
                suggestion = suggestion,
                isAuthor = isAuthor,
                hasVoted = hasVoted,
                alreadyInLocalList = alreadyInLocalList,
                isOnline = isOnline,
                onToggleVote = { onToggleVote(suggestion.id) },
                onEdit = { onEditSuggestion(suggestion) },
                onDelete = { onDeleteSuggestion(suggestion.id) },
                onAddToWatchlist = { onAddToWatchlist(suggestion) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SuggestionCard(
  suggestion: AnimeSuggestion,
  isAuthor: Boolean,
  hasVoted: Boolean,
  alreadyInLocalList: Boolean,
  isOnline: Boolean,
  onToggleVote: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onAddToWatchlist: () -> Unit,
) {
  val accent = MaterialTheme.colorScheme.primary
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = PlumSurface,
    border =
      BorderStroke(
        1.dp,
        if (hasVoted) accent.copy(alpha = 0.7f) else PlumBorder.copy(alpha = 0.75f),
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = suggestion.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = FrostWhite,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(99.dp),
              color = accent.copy(alpha = 0.16f),
              border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
            ) {
              Text(
                text = suggestion.resolvedMediaType().shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
            if (suggestion.releaseHint.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(99.dp),
                color = NeonMagenta.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.45f)),
              ) {
                Text(
                  text = suggestion.releaseHint,
                  style = MaterialTheme.typography.labelSmall,
                  color = NeonMagenta,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
            if (suggestion.genreTags.isNotBlank()) {
              Text(
                text = suggestion.genreTags,
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Upvote Pill
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (hasVoted) accent.copy(alpha = 0.24f) else PlumSurfaceElevated,
          border = BorderStroke(1.dp, if (hasVoted) accent else PlumBorder),
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .clickable(enabled = isOnline && suggestion.id.isNotBlank(), onClick = onToggleVote),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = if (hasVoted) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
              contentDescription = "Upvote suggestion",
              tint = if (hasVoted) accent else SoftLavender,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = suggestion.voteCount.toString(),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = FrostWhite,
            )
          }
        }
      }

      Text(
        text = suggestion.pitch,
        style = MaterialTheme.typography.bodyMedium,
        color = SoftLavender,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "By ${suggestion.authorName}",
          style = MaterialTheme.typography.labelSmall,
          color = MutedLavender,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isAuthor && suggestion.id.isNotBlank()) {
            IconButton(
              onClick = onEdit,
              enabled = isOnline,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Edit suggestion", tint = SoftLavender, modifier = Modifier.size(18.dp))
            }
            IconButton(
              onClick = onDelete,
              enabled = isOnline,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete suggestion", tint = NeonRose, modifier = Modifier.size(18.dp))
            }
          }

          OutlinedButton(
            onClick = onAddToWatchlist,
            enabled = !alreadyInLocalList,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            border = BorderStroke(1.dp, if (alreadyInLocalList) NeonEmerald else accent),
          ) {
            Icon(
              imageVector = if (alreadyInLocalList) Icons.Filled.Check else Icons.AutoMirrored.Filled.PlaylistAdd,
              contentDescription = null,
              tint = if (alreadyInLocalList) NeonEmerald else accent,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (alreadyInLocalList) "In My List" else "Add to List",
              style = MaterialTheme.typography.labelSmall,
              color = if (alreadyInLocalList) NeonEmerald else FrostWhite,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AccountSettingsPane(
  isOnline: Boolean,
  user: FirebaseUser,
  profileState: CommunityUiState<CommunityUserProfile?>,
  isSubmitting: Boolean,
  onSaveProfile: (String, String, String) -> Unit,
  onSignOut: () -> Unit,
) {
  val loadedProfile = (profileState as? CommunityUiState.Success)?.data
  var displayName by remember(loadedProfile?.displayName, user.displayName) {
    mutableStateOf(loadedProfile?.displayName?.ifBlank { null } ?: user.displayName ?: "Anime Fan")
  }
  var bio by remember(loadedProfile?.bio) { mutableStateOf(loadedProfile?.bio ?: "") }
  var favoriteGenres by remember(loadedProfile?.favoriteGenres) {
    mutableStateOf(loadedProfile?.favoriteGenres ?: "")
  }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = PlumSurface,
      border = BorderStroke(1.dp, PlumBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Community Profile",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
        )

        OutlinedTextField(
          value = displayName,
          onValueChange = { if (it.length <= 40) displayName = it },
          label = { Text("Display Name (1–40 chars)") },
          enabled = isOnline && !isSubmitting,
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        OutlinedTextField(
          value = favoriteGenres,
          onValueChange = { if (it.length <= 120) favoriteGenres = it },
          label = { Text("Favorite Genres (e.g. Seinen, Sci-Fi)") },
          enabled = isOnline && !isSubmitting,
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        OutlinedTextField(
          value = bio,
          onValueChange = { if (it.length <= 200) bio = it },
          label = { Text("Short Anime Bio (max 200 chars)") },
          enabled = isOnline && !isSubmitting,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        Button(
          onClick = { onSaveProfile(displayName, bio, favoriteGenres) },
          enabled = isOnline && !isSubmitting && displayName.isNotBlank(),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = VoidBlack,
            ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = if (isOnline) "Save Online Profile" else "Offline — Connect to Save",
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color = PlumSurface,
      border = BorderStroke(1.dp, PlumBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Google Account & Offline Privacy",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
        )
        Text(
          text = "Signed in as: ${user.email ?: user.uid}",
          style = MaterialTheme.typography.bodySmall,
          color = SoftLavender,
        )
        Text(
          text =
            "Your personal anime watchlist, ratings, Coming Soon seasons, and movies stay stored offline on this device in Room. Signing out only disconnects online Community features.",
          style = MaterialTheme.typography.bodySmall,
          color = MutedLavender,
        )

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
          onClick = onSignOut,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.7f)),
          modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = NeonRose, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Sign out", color = NeonRose, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun AddEditSuggestionDialog(
  initialSuggestion: AnimeSuggestion?,
  isOnline: Boolean,
  isSubmitting: Boolean,
  onDismiss: () -> Unit,
  onSave: (title: String, mediaType: MediaType, genreTags: String, pitch: String, releaseHint: String) -> Unit,
) {
  var title by remember { mutableStateOf(initialSuggestion?.title ?: "") }
  var mediaType by remember { mutableStateOf(initialSuggestion?.resolvedMediaType() ?: MediaType.ANIME) }
  var genreTags by remember { mutableStateOf(initialSuggestion?.genreTags ?: "") }
  var releaseHint by remember { mutableStateOf(initialSuggestion?.releaseHint ?: "") }
  var pitch by remember { mutableStateOf(initialSuggestion?.pitch ?: "") }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().widthIn(max = 540.dp).padding(16.dp),
      shape = RoundedCornerShape(22.dp),
      color = PlumSurface,
      border = BorderStroke(1.dp, PlumBorder),
    ) {
      Column(
        modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = if (initialSuggestion == null) "Suggest an Anime or Movie" else "Edit Suggestion",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = FrostWhite,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MediaType.entries.forEach { type ->
            val selected = mediaType == type
            FilterChip(
              selected = selected,
              onClick = { mediaType = type },
              label = { Text(type.label) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                  selectedLabelColor = MaterialTheme.colorScheme.primary,
                  containerColor = ObsidianBg,
                  labelColor = MutedLavender,
                ),
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 120) title = it },
          label = { Text("Title *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        OutlinedTextField(
          value = genreTags,
          onValueChange = { if (it.length <= 120) genreTags = it },
          label = { Text("Genres (e.g. Action, Dark Fantasy)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        OutlinedTextField(
          value = releaseHint,
          onValueChange = { if (it.length <= 60) releaseHint = it },
          label = { Text("Seasons / Release Note (e.g. 2 Seasons or Coming 2027)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        OutlinedTextField(
          value = pitch,
          onValueChange = { if (it.length <= 500) pitch = it },
          label = { Text("Why watch it? * (max 500 chars)") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth(),
          colors = darkTextFieldColors(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel", color = MutedLavender)
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = { onSave(title, mediaType, genreTags, pitch, releaseHint) },
            enabled = isOnline && !isSubmitting && title.isNotBlank() && pitch.isNotBlank(),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = VoidBlack,
              ),
          ) {
            Text(if (isSubmitting) "Posting..." else "Share", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private fun formatTimestampLabel(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: return "Just now"
  return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(date)
}
