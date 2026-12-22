package com.example.data.firebase

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.preferences.CharacterVaultStore
import com.example.data.preferences.ReadingAchievementsRepository
import com.example.data.preferences.ReadingAchievementsStore
import com.example.data.preferences.StorySoundCuesStore
import com.example.domain.model.ChildAchievementProgress
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.SavedCharacter
import com.example.domain.model.StorySoundCue
import com.example.domain.service.CharacterVaultRepository
import com.example.domain.service.StorySoundCuesRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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
import java.security.MessageDigest

internal fun sanitizeFirestoreDocId(raw: String, fallback: String): String {
    val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    if (cleaned.isNotEmpty()) return cleaned
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    val hash = digest.joinToString("") { "%02x".format(it) }.take(24)
    return "${fallback}_$hash".take(128)
}

class SyncedCharacterVaultRepository(
    private val userId: String,
    private val db: FirebaseFirestore,
    private val local: CharacterVaultStore,
    private val auth: FirebaseAuth = Firebase.auth
) : CharacterVaultRepository {

    private fun collection() = db.collection("users").document(userId).collection("characters")

    private fun isSessionValid(): Boolean =
        userId.isNotBlank() && auth.currentUser?.uid == userId

    private suspend fun migrateLocalOnce() {
        if (!isSessionValid() || local.isCloudMigrated(userId)) return
        val existingLocal = local.getAllOnce()
        val path = "users/$userId/characters"
        try {
            existingLocal.forEach { character ->
                pushCharacterToCloud(character)
            }
            local.markCloudMigrated(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    override val characters: Flow<List<SavedCharacter>> = flow {
        if (!isSessionValid()) {
            emitAll(local.characters)
            return@flow
        }
        migrateLocalOnce()
        val path = "users/$userId/characters"
        emitAll(
            collection()
                .snapshots()
                .map { snapshot ->
                    val remote = snapshot.documents.mapNotNull { doc ->
                        val name = doc.getString("name")?.trim().orEmpty()
                        if (name.isEmpty()) return@mapNotNull null
                        SavedCharacter(
                            id = doc.id,
                            name = name,
                            speciesOrRole = doc.getString("speciesOrRole").orEmpty().trim(),
                            appearance = doc.getString("appearance").orEmpty().trim(),
                            personality = doc.getString("personality").orEmpty().trim(),
                            catchphrase = doc.getString("catchphrase").orEmpty().trim(),
                            createdAtEpochMs = (doc.get("createdAtEpochMs") as? Number)?.toLong() ?: 0L
                        )
                    }.sortedByDescending { it.createdAtEpochMs }
                    if (local.isCloudMigrated(userId) || remote.isNotEmpty()) {
                        local.replaceAll(remote)
                    }
                    remote
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (isSessionValid()) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    emitAll(local.characters)
                }
        )
    }

    override suspend fun upsertCharacter(character: SavedCharacter) {
        if (character.name.isBlank()) return
        val normalized = character.copy(
            id = sanitizeFirestoreDocId(character.id.ifBlank { "char_${System.currentTimeMillis()}" }, "char"),
            name = character.name.trim().take(80),
            speciesOrRole = character.speciesOrRole.trim().take(80),
            appearance = character.appearance.trim().take(300),
            personality = character.personality.trim().take(200),
            catchphrase = character.catchphrase.trim().take(160),
            createdAtEpochMs = character.createdAtEpochMs.coerceAtLeast(0L)
        )
        local.upsertCharacter(normalized)
        if (!isSessionValid()) return
        try {
            pushCharacterToCloud(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/characters/${normalized.id}")
        }
    }

    override suspend fun deleteCharacter(characterId: String) {
        if (characterId.isBlank()) return
        local.deleteCharacter(characterId)
        if (!isSessionValid()) return
        val docId = sanitizeFirestoreDocId(characterId, "char")
        try {
            collection().document(docId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/characters/$docId")
        }
    }

    private suspend fun pushCharacterToCloud(character: SavedCharacter) {
        val docId = sanitizeFirestoreDocId(character.id, "char")
        val payload = mapOf(
            "userId" to userId,
            "name" to character.name.trim().take(80),
            "speciesOrRole" to character.speciesOrRole.trim().take(80),
            "appearance" to character.appearance.trim().take(300),
            "personality" to character.personality.trim().take(200),
            "catchphrase" to character.catchphrase.trim().take(160),
            "createdAtEpochMs" to character.createdAtEpochMs.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        collection().document(docId).set(payload).await()
    }
}

class SyncedStorySoundCuesRepository(
    private val userId: String,
    private val db: FirebaseFirestore,
    private val local: StorySoundCuesStore,
    private val auth: FirebaseAuth = Firebase.auth
) : StorySoundCuesRepository {

    private fun collection() = db.collection("users").document(userId).collection("sound_cues")

    private fun isSessionValid(): Boolean =
        userId.isNotBlank() && auth.currentUser?.uid == userId

    private suspend fun migrateLocalOnce() {
        if (!isSessionValid() || local.isCloudMigrated(userId)) return
        val existingLocal = local.getAllOnce()
        val path = "users/$userId/sound_cues"
        try {
            existingLocal.forEach { (storyId, cues) ->
                if (cues.isNotEmpty()) {
                    pushStoryCuesToCloud(storyId, cues)
                }
            }
            local.markCloudMigrated(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    override val allSoundCues: Flow<Map<String, List<StorySoundCue>>> = flow {
        if (!isSessionValid()) {
            emitAll(local.allSoundCues)
            return@flow
        }
        migrateLocalOnce()
        val path = "users/$userId/sound_cues"
        emitAll(
            collection()
                .snapshots()
                .map { snapshot ->
                    val remote = mutableMapOf<String, List<StorySoundCue>>()
                    snapshot.documents.forEach { doc ->
                        val storyId = doc.getString("storyId").orEmpty().ifBlank { doc.id }
                        val rawList = doc.get("cues") as? List<*> ?: return@forEach
                        val parsed = rawList.mapNotNull { entry ->
                            val map = entry as? Map<*, *> ?: return@mapNotNull null
                            val id = (map["id"] as? String)?.trim().orEmpty()
                            val soundRaw = map["soundType"] as? String ?: return@mapNotNull null
                            val soundType = InteractiveSoundType.fromNameOrNull(soundRaw) ?: return@mapNotNull null
                            if (id.isEmpty()) return@mapNotNull null
                            StorySoundCue(
                                id = id,
                                storyId = (map["storyId"] as? String).orEmpty().ifBlank { storyId },
                                chapterIndex = (map["chapterIndex"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                                sentenceIndex = (map["sentenceIndex"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                                soundType = soundType,
                                label = (map["label"] as? String).orEmpty().ifBlank { soundType.labelPt },
                                triggerPhrase = (map["triggerPhrase"] as? String).orEmpty()
                            )
                        }.sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }, { it.id }))
                        if (parsed.isNotEmpty()) {
                            remote[storyId] = parsed
                        }
                    }
                    if (local.isCloudMigrated(userId) || remote.isNotEmpty()) {
                        local.replaceAll(remote)
                    }
                    remote.toMap()
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (isSessionValid()) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    emitAll(local.allSoundCues)
                }
        )
    }

    override suspend fun addCue(cue: StorySoundCue) {
        if (cue.storyId.isBlank()) return
        local.addCue(cue)
        val updated = local.getAllOnce()[cue.storyId].orEmpty()
        syncStory(cue.storyId, updated)
    }

    override suspend fun replaceForStory(storyId: String, cues: List<StorySoundCue>) {
        if (storyId.isBlank()) return
        local.replaceForStory(storyId, cues)
        syncStory(storyId, cues)
    }

    override suspend fun deleteCue(storyId: String, cueId: String) {
        if (storyId.isBlank() || cueId.isBlank()) return
        local.deleteCue(storyId, cueId)
        val updated = local.getAllOnce()[storyId].orEmpty()
        syncStory(storyId, updated)
    }

    override suspend fun clearForStory(storyId: String) {
        if (storyId.isBlank()) return
        local.clearForStory(storyId)
        syncStory(storyId, emptyList())
    }

    private suspend fun syncStory(storyId: String, cues: List<StorySoundCue>) {
        if (!isSessionValid()) return
        val docId = sanitizeFirestoreDocId(storyId, "story")
        try {
            if (cues.isEmpty()) {
                collection().document(docId).delete().await()
            } else {
                pushStoryCuesToCloud(storyId, cues)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/sound_cues/$docId")
        }
    }

    private suspend fun pushStoryCuesToCloud(storyId: String, cues: List<StorySoundCue>) {
        val docId = sanitizeFirestoreDocId(storyId, "story")
        val normalizedList = cues
            .sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }, { it.id }))
            .take(30)
            .map { cue ->
                mapOf(
                    "id" to cue.id.take(128),
                    "storyId" to storyId.take(128),
                    "chapterIndex" to cue.chapterIndex.coerceAtLeast(0),
                    "sentenceIndex" to cue.sentenceIndex.coerceAtLeast(0),
                    "soundType" to cue.soundType.name,
                    "label" to cue.label.take(80),
                    "triggerPhrase" to cue.triggerPhrase.take(160)
                )
            }
        val payload = mapOf(
            "userId" to userId,
            "storyId" to storyId.take(128),
            "cues" to normalizedList,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        collection().document(docId).set(payload).await()
    }
}

class SyncedReadingAchievementsRepository(
    private val userId: String,
    private val db: FirebaseFirestore,
    private val local: ReadingAchievementsStore,
    private val auth: FirebaseAuth = Firebase.auth
) : ReadingAchievementsRepository {

    private fun collection() = db.collection("users").document(userId).collection("achievements")

    private fun isSessionValid(): Boolean =
        userId.isNotBlank() && auth.currentUser?.uid == userId

    private suspend fun migrateLocalOnce() {
        if (!isSessionValid() || local.isCloudMigrated(userId)) return
        val existingLocal = local.getAllOnce()
        val path = "users/$userId/achievements"
        try {
            existingLocal.forEach { (childKey, progress) ->
                pushChildToCloud(childKey, progress)
            }
            local.markCloudMigrated(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    override val allProgress: Flow<Map<String, ChildAchievementProgress>> = flow {
        if (!isSessionValid()) {
            emitAll(local.allProgress)
            return@flow
        }
        migrateLocalOnce()
        val path = "users/$userId/achievements"
        emitAll(
            collection()
                .snapshots()
                .map { snapshot ->
                    val remote = mutableMapOf<String, ChildAchievementProgress>()
                    snapshot.documents.forEach { doc ->
                        val childKey = doc.getString("childKey").orEmpty().ifBlank { doc.id }
                        remote[childKey] = ChildAchievementProgress(
                            completedStoryIds = readStringList(doc.get("completedStoryIds")),
                            quizCompletedStoryIds = readStringList(doc.get("quizCompletedStoryIds")),
                            exploredWords = readStringList(doc.get("exploredWords")),
                            narrationSessionsCount = (doc.get("narrationSessionsCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                            sequelsCreatedCount = (doc.get("sequelsCreatedCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
                        )
                    }
                    if (local.isCloudMigrated(userId) || remote.isNotEmpty()) {
                        local.replaceAll(remote)
                    }
                    remote.toMap()
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (isSessionValid()) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    emitAll(local.allProgress)
                }
        )
    }

    override suspend fun markStoryCompleted(childKey: String, storyId: String) {
        if (storyId.isBlank()) return
        local.markStoryCompleted(childKey, storyId)
        syncChild(childKey)
    }

    override suspend fun markQuizCompleted(childKey: String, storyId: String) {
        if (storyId.isBlank()) return
        local.markQuizCompleted(childKey, storyId)
        syncChild(childKey)
    }

    override suspend fun recordExploredWord(childKey: String, word: String) {
        if (word.isBlank()) return
        local.recordExploredWord(childKey, word)
        syncChild(childKey)
    }

    override suspend fun incrementNarrationSession(childKey: String) {
        local.incrementNarrationSession(childKey)
        syncChild(childKey)
    }

    override suspend fun incrementSequelCreated(childKey: String) {
        local.incrementSequelCreated(childKey)
        syncChild(childKey)
    }

    private suspend fun syncChild(childKey: String) {
        if (!isSessionValid()) return
        val safeKey = childKey.ifBlank { "default_child" }
        val progress = local.getAllOnce()[safeKey] ?: return
        val docId = sanitizeFirestoreDocId(safeKey, "child")
        try {
            pushChildToCloud(safeKey, progress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/achievements/$docId")
        }
    }

    private suspend fun pushChildToCloud(childKey: String, progress: ChildAchievementProgress) {
        val docId = sanitizeFirestoreDocId(childKey, "child")
        val payload = mapOf(
            "userId" to userId,
            "childKey" to childKey.take(128),
            "completedStoryIds" to progress.completedStoryIds.take(500),
            "quizCompletedStoryIds" to progress.quizCompletedStoryIds.take(500),
            "exploredWords" to progress.exploredWords.take(500),
            "narrationSessionsCount" to progress.narrationSessionsCount.coerceIn(0, 100000),
            "sequelsCreatedCount" to progress.sequelsCreatedCount.coerceIn(0, 100000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        collection().document(docId).set(payload).await()
    }

    private fun readStringList(raw: Any?): Set<String> {
        val list = raw as? List<*> ?: return emptySet()
        return list.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.toSet()
    }
}
