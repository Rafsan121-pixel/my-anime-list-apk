package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModel(
  private val repository: CommunityRepository,
  val currentUserId: String,
  private val initialDisplayName: String,
) : ViewModel() {

  private val _selectedRoom = MutableStateFlow(ChatRoom.GENERAL)
  val selectedRoom: StateFlow<ChatRoom> = _selectedRoom.asStateFlow()

  private val _sortByTopVotes = MutableStateFlow(true)
  val sortByTopVotes: StateFlow<Boolean> = _sortByTopVotes.asStateFlow()

  private val _isSubmitting = MutableStateFlow(false)
  val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  init {
    viewModelScope.launch { repository.ensureProfileInitialized(initialDisplayName) }
  }

  val profileState: StateFlow<CommunityUiState<CommunityUserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .map<CommunityUserProfile?, CommunityUiState<CommunityUserProfile?>> {
        CommunityUiState.Success(it)
      }
      .catch { error -> emit(unwrapFirestoreError(error, "Failed to load account profile")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CommunityUiState.Loading,
      )

  val messagesState: StateFlow<CommunityUiState<List<ChatMessage>>> =
    _selectedRoom
      .flatMapLatest { room ->
        repository
          .observeChatMessages(room)
          .map<List<ChatMessage>, CommunityUiState<List<ChatMessage>>> {
            CommunityUiState.Success(it)
          }
          .catch { error -> emit(unwrapFirestoreError(error, "Failed to load chat messages")) }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CommunityUiState.Loading,
      )

  val suggestionsState: StateFlow<CommunityUiState<List<AnimeSuggestion>>> =
    combine(repository.observeSuggestions(), _sortByTopVotes) { list, byVotes ->
        val sorted =
          if (byVotes) {
            list.sortedWith(
              compareByDescending<AnimeSuggestion> { it.voteCount }
                .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
          } else {
            list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
          }
        CommunityUiState.Success(sorted) as CommunityUiState<List<AnimeSuggestion>>
      }
      .catch { error -> emit(unwrapFirestoreError(error, "Failed to load anime suggestions")) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CommunityUiState.Loading,
      )

  val votedSuggestionIds: StateFlow<Set<String>> =
    repository
      .observeUserVotes(currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Failed to observe user votes", firestoreError ?: error)
        emit(emptySet())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  private fun unwrapFirestoreError(
    error: Throwable,
    fallback: String,
  ): CommunityUiState.Error {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val root = firestoreError ?: error
    Log.w(TAG, fallback, root)
    val msg =
      if (firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
        "Offline or unreachable. Check your internet connection."
      } else {
        root.localizedMessage ?: root.message ?: fallback
      }
    return CommunityUiState.Error(msg)
  }

  fun selectRoom(room: ChatRoom) {
    _selectedRoom.value = room
  }

  fun toggleSuggestionSort(topVotes: Boolean) {
    _sortByTopVotes.value = topVotes
  }

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  fun postFeedback(message: String) {
    _feedbackMessage.value = message
  }

  private fun resolvedAuthorName(): String {
    val profileName =
      (profileState.value as? CommunityUiState.Success)?.data?.displayName?.trim().orEmpty()
    return profileName.ifEmpty { initialDisplayName.trim().ifEmpty { "Anime Fan" } }
  }

  fun saveProfile(displayName: String, bio: String, favoriteGenres: String) {
    if (displayName.isBlank()) {
      _feedbackMessage.value = "Display name cannot be empty."
      return
    }
    viewModelScope.launch {
      _isSubmitting.value = true
      repository
        .updateUserProfile(displayName, bio, favoriteGenres)
        .fold(
          onSuccess = { _feedbackMessage.value = "Account profile saved." },
          onFailure = { e ->
            _feedbackMessage.value = e.localizedMessage ?: "Failed to save profile."
          },
        )
      _isSubmitting.value = false
    }
  }

  fun sendMessage(text: String, animeRefTitle: String?) {
    if (text.isBlank()) return
    viewModelScope.launch {
      _isSubmitting.value = true
      repository
        .sendChatMessage(
          room = _selectedRoom.value,
          authorName = resolvedAuthorName(),
          text = text,
          animeRefTitle = animeRefTitle,
        )
        .onFailure { e ->
          _feedbackMessage.value = e.localizedMessage ?: "Could not send message."
        }
      _isSubmitting.value = false
    }
  }

  fun deleteMessage(messageId: String) {
    viewModelScope.launch {
      repository
        .deleteChatMessage(_selectedRoom.value, messageId)
        .onFailure { e ->
          _feedbackMessage.value = e.localizedMessage ?: "Could not delete message."
        }
    }
  }

  fun submitSuggestion(
    editingId: String?,
    title: String,
    mediaType: MediaType,
    genreTags: String,
    pitch: String,
    releaseHint: String,
    onDone: () -> Unit,
  ) {
    if (title.isBlank() || pitch.isBlank()) {
      _feedbackMessage.value = "Title and pitch are required."
      return
    }
    viewModelScope.launch {
      _isSubmitting.value = true
      val result =
        if (editingId.isNullOrBlank()) {
          repository.createSuggestion(
            authorName = resolvedAuthorName(),
            title = title,
            mediaType = mediaType,
            genreTags = genreTags,
            pitch = pitch,
            releaseHint = releaseHint,
          )
        } else {
          repository.updateSuggestion(
            suggestionId = editingId,
            title = title,
            mediaType = mediaType,
            genreTags = genreTags,
            pitch = pitch,
            releaseHint = releaseHint,
          )
        }
      result.fold(
        onSuccess = {
          _feedbackMessage.value =
            if (editingId.isNullOrBlank()) "Suggestion shared with the community!"
            else "Suggestion updated."
          onDone()
        },
        onFailure = { e ->
          _feedbackMessage.value = e.localizedMessage ?: "Failed to save suggestion."
        },
      )
      _isSubmitting.value = false
    }
  }

  fun deleteSuggestion(suggestionId: String) {
    viewModelScope.launch {
      repository
        .deleteSuggestion(suggestionId)
        .fold(
          onSuccess = { _feedbackMessage.value = "Suggestion deleted." },
          onFailure = { e ->
            _feedbackMessage.value = e.localizedMessage ?: "Could not delete suggestion."
          },
        )
    }
  }

  fun toggleVote(suggestionId: String) {
    val alreadyVoted = suggestionId in votedSuggestionIds.value
    viewModelScope.launch {
      repository
        .toggleSuggestionVote(suggestionId, currentlyVoted = alreadyVoted)
        .onFailure { e ->
          _feedbackMessage.value = e.localizedMessage ?: "Vote failed. Check connection."
        }
    }
  }

  private companion object {
    const val TAG = "CommunityVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
