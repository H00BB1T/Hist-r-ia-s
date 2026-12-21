package com.example.data.firebase

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.domain.model.ContentReport
import com.example.domain.model.ModerationStatus
import com.example.domain.model.PublicStory
import com.example.domain.model.ReportStatus
import com.example.domain.model.Story
import com.example.domain.model.StoryReaction
import com.example.domain.service.CommunityRepository
import com.example.domain.service.SafetyModerationPolicy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseCommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CommunityRepository {

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Usuário precisa estar autenticado.")
        }
        return uid
    }

    override fun observeApprovedPublicStories(): Flow<List<PublicStory>> = flow {
        val uid = requireUserId()
        if (uid.isBlank()) return@flow
        val path = "public_stories"
        emitAll(
            db.collection("public_stories")
                .whereEqualTo("moderationStatus", ModerationStatus.APPROVED.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicStory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observePendingModerationStories(isAdmin: Boolean): Flow<List<PublicStory>> = flow {
        if (!isAdmin) {
            emit(emptyList())
            return@flow
        }
        val path = "public_stories"
        emitAll(
            db.collection("public_stories")
                .whereEqualTo("moderationStatus", ModerationStatus.PENDING_REVIEW.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicStory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeUserReaction(storyId: String, userId: String): Flow<StoryReaction?> = flow {
        require(storyId.isNotBlank() && userId.isNotBlank())
        val path = "public_stories/$storyId/reactions/$userId"
        emitAll(
            db.collection("public_stories").document(storyId)
                .collection("reactions").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoryReaction::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeReports(userId: String, isAdmin: Boolean): Flow<List<ContentReport>> = flow {
        require(userId.isNotBlank())
        val path = "reports"
        val query = if (isAdmin) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterUid", userId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ContentReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun publishStory(
        userId: String,
        authorLabel: String,
        story: Story
    ): Result<String> {
        val path = "public_stories"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safety = SafetyModerationPolicy.validateForCommunityPublish(
                story.title, story.summary, story.chapters
            )
            val status = if (safety.allowed) {
                ModerationStatus.APPROVED.name
            } else {
                ModerationStatus.PENDING_REVIEW.name
            }
            val pubRef = db.collection("public_stories").document()
            val payload = mapOf(
                "authorUid" to uid,
                "authorLabel" to authorLabel.trim().ifBlank { "Família Criativa" }.take(50),
                "title" to story.title.trim().take(140),
                "summary" to story.summary.trim().take(500),
                "prompt" to story.prompt.trim().take(800),
                "ageGroup" to story.ageGroup,
                "genre" to story.genre.take(40),
                "visualStyle" to story.visualStyle.take(60),
                "chapters" to story.chapters.take(15).ifEmpty { listOf("Era uma vez...") },
                "likesCount" to 0L,
                "favoritesCount" to 0L,
                "ratingSum" to 0L,
                "ratingCount" to 0L,
                "moderationStatus" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pubRef.set(payload).await()

            if (story.id.isNotBlank()) {
                db.collection("users").document(uid)
                    .collection("stories").document(story.id)
                    .update(
                        mapOf(
                            "published" to true,
                            "publishedStoryId" to pubRef.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(pubRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePublishedStory(
        userId: String,
        publicStoryId: String,
        story: Story
    ): Result<Unit> {
        val path = "public_stories/$publicStoryId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(publicStoryId.isNotBlank())
            db.collection("public_stories").document(publicStoryId)
                .update(
                    mapOf(
                        "title" to story.title.trim().take(140),
                        "summary" to story.summary.trim().take(500),
                        "chapters" to story.chapters.take(15).ifEmpty { listOf("Era uma vez...") },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleLike(
        storyId: String,
        userId: String,
        currentlyLiked: Boolean
    ): Result<Unit> = updateReactionAndCounter(
        storyId = storyId,
        userId = userId,
        toggleLike = !currentlyLiked,
        toggleFav = null,
        newRating = null
    )

    override suspend fun toggleCommunityFavorite(
        storyId: String,
        userId: String,
        currentlyFavorited: Boolean
    ): Result<Unit> = updateReactionAndCounter(
        storyId = storyId,
        userId = userId,
        toggleLike = null,
        toggleFav = !currentlyFavorited,
        newRating = null
    )

    override suspend fun rateStory(storyId: String, userId: String, stars: Int): Result<Unit> =
        updateReactionAndCounter(
            storyId = storyId,
            userId = userId,
            toggleLike = null,
            toggleFav = null,
            newRating = stars.coerceIn(1, 5)
        )

    private suspend fun updateReactionAndCounter(
        storyId: String,
        userId: String,
        toggleLike: Boolean?,
        toggleFav: Boolean?,
        newRating: Int?
    ): Result<Unit> {
        val path = "public_stories/$storyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val storyRef = db.collection("public_stories").document(storyId)
            val reactionRef = storyRef.collection("reactions").document(uid)
            val currentSnap = reactionRef.get().await()
            val prev = if (currentSnap.exists()) {
                currentSnap.toObject(StoryReaction::class.java) ?: StoryReaction(userId = uid)
            } else {
                StoryReaction(userId = uid)
            }

            val nextLiked = toggleLike ?: prev.liked
            val nextFav = toggleFav ?: prev.favorited
            val nextRating = newRating?.toLong() ?: prev.rating

            reactionRef.set(
                mapOf(
                    "userId" to uid,
                    "liked" to nextLiked,
                    "favorited" to nextFav,
                    "rating" to nextRating,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val storyUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (toggleLike != null && toggleLike != prev.liked) {
                storyUpdates["likesCount"] = FieldValue.increment(if (toggleLike) 1L else -1L)
            }
            if (toggleFav != null && toggleFav != prev.favorited) {
                storyUpdates["favoritesCount"] = FieldValue.increment(if (toggleFav) 1L else -1L)
            }
            if (newRating != null) {
                val deltaSum = newRating.toLong() - prev.rating
                storyUpdates["ratingSum"] = FieldValue.increment(deltaSum)
                if (prev.rating == 0L) {
                    storyUpdates["ratingCount"] = FieldValue.increment(1L)
                }
            }
            storyRef.update(storyUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun reportStory(
        reporterUid: String,
        story: PublicStory,
        reason: String,
        details: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            check(uid == reporterUid)
            val docRef = db.collection("reports").document()
            docRef.set(
                mapOf(
                    "reporterUid" to uid,
                    "storyId" to story.id,
                    "storyTitle" to story.title.take(140),
                    "reason" to reason.trim().ifBlank { "Conteúdo inadequado" }.take(200),
                    "details" to details.trim().take(500),
                    "status" to ReportStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun moderatePublicStory(storyId: String, approve: Boolean): Result<Unit> {
        val path = "public_stories/$storyId"
        return try {
            requireUserId()
            val status = if (approve) ModerationStatus.APPROVED.name else ModerationStatus.REMOVED.name
            db.collection("public_stories").document(storyId).update(
                mapOf(
                    "moderationStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun resolveReport(reportId: String, newStatus: ReportStatus): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
