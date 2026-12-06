package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CommunityRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    val uid = auth.currentUser?.uid
    require(!uid.isNullOrBlank()) { "Sign in with Google to use online Community features." }
    return uid
  }

  // --- Account Profile ---

  fun observeUserProfile(userId: String): Flow<CommunityUserProfile?> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank" }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              CommunityUserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureProfileInitialized(fallbackDisplayName: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val cleanName = fallbackDisplayName.trim().ifEmpty { "Anime Fan" }.take(40)
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to cleanName,
            "bio" to "",
            "favoriteGenres" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateUserProfile(
    displayName: String,
    bio: String,
    favoriteGenres: String,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val cleanName = displayName.trim().take(40)
      require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
      val cleanBio = bio.trim().take(200)
      val cleanGenres = favoriteGenres.trim().take(120)

      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (!existing.exists()) {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "displayName" to cleanName,
              "bio" to cleanBio,
              "favoriteGenres" to cleanGenres,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .update(
            mapOf(
              "displayName" to cleanName,
              "bio" to cleanBio,
              "favoriteGenres" to cleanGenres,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  // --- Real-Time Chat ---

  fun observeChatMessages(room: ChatRoom): Flow<List<ChatMessage>> = flow {
    val uid = requireUserId()
    val path = "chat_rooms/${room.id}/messages"
    emitAll(
      db.collection("chat_rooms")
        .document(room.id)
        .collection("messages")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(100)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              ChatMessage::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun sendChatMessage(
    room: ChatRoom,
    authorName: String,
    text: String,
    animeRefTitle: String?,
  ): Result<Unit> {
    var docPath = "chat_rooms/${room.id}/messages"
    return try {
      val uid = requireUserId()
      val cleanText = text.trim()
      require(cleanText.isNotEmpty() && cleanText.length <= 500) {
        "Message must be 1 to 500 characters."
      }
      val cleanAuthor = authorName.trim().ifEmpty { "Anime Fan" }.take(40)
      val cleanRef = animeRefTitle?.trim()?.take(100)?.takeIf { it.isNotEmpty() }

      val docRef = db.collection("chat_rooms").document(room.id).collection("messages").document()
      docPath = docRef.path
      @Suppress("UNCHECKED_CAST")
      val payload =
        mapOf(
          "roomId" to room.id,
          "authorId" to uid,
          "authorName" to cleanAuthor,
          "text" to cleanText,
          "animeRefTitle" to cleanRef,
          "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteChatMessage(room: ChatRoom, messageId: String): Result<Unit> {
    val docPath = "chat_rooms/${room.id}/messages/$messageId"
    return try {
      requireUserId()
      require(messageId.isNotBlank()) { "Message ID cannot be blank" }
      db.document(docPath).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  // --- Anime Suggestions & Atomic Voting ---

  fun observeSuggestions(): Flow<List<AnimeSuggestion>> = flow {
    val uid = requireUserId()
    val path = "community_boards/global/suggestions"
    emitAll(
      db.collection("community_boards")
        .document("global")
        .collection("suggestions")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(100)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            AnimeSuggestion::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeUserVotes(userId: String): Flow<Set<String>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank" }
    val path = "suggestion_votes"
    emitAll(
      db.collection("suggestion_votes")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { it.getString("suggestionId") }.toSet()
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun createSuggestion(
    authorName: String,
    title: String,
    mediaType: MediaType,
    genreTags: String,
    pitch: String,
    releaseHint: String,
  ): Result<Unit> {
    var docPath = "community_boards/global/suggestions"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(120)
      val cleanPitch = pitch.trim().take(500)
      require(cleanTitle.isNotEmpty()) { "Title is required." }
      require(cleanPitch.isNotEmpty()) { "Recommendation pitch is required." }

      val cleanAuthor = authorName.trim().ifEmpty { "Anime Fan" }.take(40)
      val cleanGenres = genreTags.trim().take(120)
      val cleanReleaseHint = releaseHint.trim().take(60).takeIf { it.isNotEmpty() }

      val docRef =
        db.collection("community_boards").document("global").collection("suggestions").document()
      docPath = docRef.path

      @Suppress("UNCHECKED_CAST")
      val payload =
        mapOf(
          "authorId" to uid,
          "authorName" to cleanAuthor,
          "title" to cleanTitle,
          "mediaType" to mediaType.name,
          "genreTags" to cleanGenres,
          "pitch" to cleanPitch,
          "releaseHint" to cleanReleaseHint,
          "voteCount" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>

      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateSuggestion(
    suggestionId: String,
    title: String,
    mediaType: MediaType,
    genreTags: String,
    pitch: String,
    releaseHint: String,
  ): Result<Unit> {
    val docPath = "community_boards/global/suggestions/$suggestionId"
    return try {
      requireUserId()
      require(suggestionId.isNotBlank()) { "Suggestion ID cannot be blank" }
      val cleanTitle = title.trim().take(120)
      val cleanPitch = pitch.trim().take(500)
      require(cleanTitle.isNotEmpty()) { "Title is required." }
      require(cleanPitch.isNotEmpty()) { "Recommendation pitch is required." }

      db.document(docPath)
        .update(
          mapOf(
            "title" to cleanTitle,
            "mediaType" to mediaType.name,
            "genreTags" to genreTags.trim().take(120),
            "pitch" to cleanPitch,
            "releaseHint" to releaseHint.trim().take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteSuggestion(suggestionId: String): Result<Unit> {
    val docPath = "community_boards/global/suggestions/$suggestionId"
    return try {
      requireUserId()
      require(suggestionId.isNotBlank()) { "Suggestion ID cannot be blank" }
      db.document(docPath).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleSuggestionVote(
    suggestionId: String,
    currentlyVoted: Boolean,
  ): Result<Unit> {
    val suggPath = "community_boards/global/suggestions/$suggestionId"
    return try {
      val uid = requireUserId()
      require(suggestionId.isNotBlank()) { "Suggestion ID cannot be blank" }
      val voteDocId = "${suggestionId}_$uid"
      val voteRef = db.collection("suggestion_votes").document(voteDocId)
      val suggRef = db.document(suggPath)

      val batch = db.batch()
      if (!currentlyVoted) {
        batch.set(
          voteRef,
          mapOf(
            "userId" to uid,
            "suggestionId" to suggestionId,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.update(
          suggRef,
          mapOf(
            "voteCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.delete(voteRef)
        batch.update(
          suggRef,
          mapOf(
            "voteCount" to FieldValue.increment(-1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, suggPath)
      Result.failure(e)
    }
  }
}
