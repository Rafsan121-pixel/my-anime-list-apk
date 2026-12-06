package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChatRoom(
  val id: String,
  val label: String,
  val subtitle: String,
) {
  GENERAL("general", "General", "Chat about episodes, series & favorites"),
  RECOMMENDATIONS("recommendations", "Picks", "Ask for & share anime recommendations"),
  MOVIES("movies", "Movies", "Discuss anime films & canon arcs"),
  UPCOMING("upcoming", "Coming Soon", "Talk upcoming seasons & trailers");

  companion object {
    fun fromId(id: String): ChatRoom = entries.firstOrNull { it.id == id } ?: GENERAL
  }
}

@Keep
@IgnoreExtraProperties
data class CommunityUserProfile(
  val userId: String = "",
  val displayName: String = "",
  val bio: String = "",
  val favoriteGenres: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val roomId: String = ChatRoom.GENERAL.id,
  val authorId: String = "",
  val authorName: String = "",
  val text: String = "",
  val animeRefTitle: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnimeSuggestion(
  @DocumentId val id: String = "",
  val authorId: String = "",
  val authorName: String = "",
  val title: String = "",
  val mediaType: String = MediaType.ANIME.name,
  val genreTags: String = "",
  val pitch: String = "",
  val releaseHint: String = "",
  val voteCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedMediaType(): MediaType = MediaType.fromName(mediaType)
}

@Keep
@IgnoreExtraProperties
data class SuggestionVote(
  @DocumentId val id: String = "",
  val userId: String = "",
  val suggestionId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface CommunityUiState<out T> {
  data object Loading : CommunityUiState<Nothing>

  data class Success<T>(val data: T) : CommunityUiState<T>

  data class Error(val message: String) : CommunityUiState<Nothing>
}
