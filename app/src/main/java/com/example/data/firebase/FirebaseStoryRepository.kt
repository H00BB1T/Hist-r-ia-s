package com.example.data.firebase

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.domain.model.Story
import com.example.domain.service.StoryRepository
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

class FirebaseStoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : StoryRepository {

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Usuário precisa estar autenticado para acessar histórias.")
        }
        return uid
    }

    override fun observeStories(userId: String): Flow<List<Story>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/stories"
        emitAll(
            db.collection("users").document(userId).collection("stories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Story::class.java,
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

    override suspend fun saveStory(userId: String, story: Story): Result<String> {
        val path = "users/$userId/stories"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = if (story.id.isNotBlank()) {
                db.collection("users").document(uid).collection("stories").document(story.id)
            } else {
                db.collection("users").document(uid).collection("stories").document()
            }
            val payload = mapOf(
                "userId" to uid,
                "childId" to story.childId.ifBlank { "perfil_principal" }.take(128),
                "title" to story.title.trim().ifBlank { "Nova História" }.take(140),
                "summary" to story.summary.trim().ifBlank { "História infantil criada com IA." }.take(500),
                "prompt" to story.prompt.trim().ifBlank { "História infantil mágica" }.take(800),
                "ageGroup" to story.ageGroup,
                "genre" to story.genre.take(40),
                "length" to story.length,
                "visualStyle" to story.visualStyle.take(60),
                "characterNames" to story.characterNames.take(160),
                "moralTheme" to story.moralTheme.take(120),
                "chapters" to story.chapters.take(15).ifEmpty { listOf("Era uma vez...") },
                "imagePaths" to story.imagePaths.take(15),
                "coverImagePath" to story.coverImagePath.take(512),
                "published" to story.published,
                "publishedStoryId" to story.publishedStoryId.take(128),
                "favorite" to story.favorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateStory(userId: String, story: Story): Result<Unit> {
        val path = "users/$userId/stories/${story.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(story.id.isNotBlank()) { "Story ID inválido." }
            db.collection("users").document(uid).collection("stories").document(story.id)
                .update(
                    mapOf(
                        "childId" to story.childId.ifBlank { "perfil_principal" }.take(128),
                        "title" to story.title.trim().ifBlank { "História" }.take(140),
                        "summary" to story.summary.trim().ifBlank { "Resumo da história" }.take(500),
                        "prompt" to story.prompt.trim().ifBlank { "História infantil mágica" }.take(800),
                        "ageGroup" to story.ageGroup,
                        "genre" to story.genre.take(40),
                        "length" to story.length,
                        "visualStyle" to story.visualStyle.take(60),
                        "characterNames" to story.characterNames.take(160),
                        "moralTheme" to story.moralTheme.take(120),
                        "chapters" to story.chapters.take(15).ifEmpty { listOf("Era uma vez...") },
                        "imagePaths" to story.imagePaths.take(15),
                        "coverImagePath" to story.coverImagePath.take(512),
                        "published" to story.published,
                        "publishedStoryId" to story.publishedStoryId.take(128),
                        "favorite" to story.favorite,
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

    override suspend fun toggleFavorite(userId: String, storyId: String, favorite: Boolean): Result<Unit> {
        val path = "users/$userId/stories/$storyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("stories").document(storyId)
                .update(
                    mapOf(
                        "favorite" to favorite,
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

    override suspend fun attachIllustrationPath(
        userId: String,
        storyId: String,
        chapterIndex: Int,
        path: String
    ): Result<Unit> {
        val docPath = "users/$userId/stories/$storyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("stories").document(storyId)
            val snapshot = docRef.get().await()
            val story = snapshot.toObject(Story::class.java) ?: return Result.failure(IllegalStateException("História não encontrada"))
            val currentPaths = story.imagePaths.toMutableList()
            while (currentPaths.size <= chapterIndex) {
                currentPaths.add("")
            }
            currentPaths[chapterIndex] = path
            docRef.update(
                mapOf(
                    "imagePaths" to currentPaths.take(15),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun attachCoverPath(
        userId: String,
        storyId: String,
        path: String
    ): Result<Unit> {
        val docPath = "users/$userId/stories/$storyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("stories").document(storyId)
                .update(
                    mapOf(
                        "coverImagePath" to path.take(512),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteStory(userId: String, storyId: String): Result<Unit> {
        val path = "users/$userId/stories/$storyId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
