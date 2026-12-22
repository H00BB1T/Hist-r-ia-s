package com.example.data.firebase

import android.util.Log
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.domain.model.AccountTransaction
import com.example.domain.model.AgeGroup
import com.example.domain.model.ChildProfile
import com.example.domain.model.PlanTier
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.StoryGenre
import com.example.domain.model.TransactionType
import com.example.domain.model.UserAccount
import com.example.domain.service.AccountRepository
import com.example.domain.service.QuotaAndPlanPolicy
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
import java.security.MessageDigest

class FirebaseAccountRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AccountRepository {

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Responsável precisa estar autenticado com Google.")
        }
        return uid
    }

    override fun observeAccount(userId: String): Flow<UserAccount?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserAccount::class.java,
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

    override fun observeChildren(userId: String): Flow<List<ChildProfile>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/children"
        emitAll(
            db.collection("users").document(userId).collection("children")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChildProfile::class.java,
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

    override fun observeTransactions(userId: String): Flow<List<AccountTransaction>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/transactions"
        emitAll(
            db.collection("users").document(userId).collection("transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AccountTransaction::class.java,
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

    override fun observeRemotePlanConfig(): Flow<RemotePlanConfig> = flow {
        val path = "app_config/plans"
        emitAll(
            db.collection("app_config").document("plans")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            RemotePlanConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: RemotePlanConfig()
                    } else {
                        RemotePlanConfig()
                    }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("AccountRepo", "Using default plan config fallback: ${error.message}")
                    emit(RemotePlanConfig())
                }
        )
    }

    override suspend fun ensureAccountInitialized(
        userId: String,
        displayName: String,
        email: String
    ): Result<UserAccount> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Usuário autenticado divergente." }
            val nowMs = System.currentTimeMillis()
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()

            if (!snap.exists()) {
                val safeDisplay = displayName.ifBlank { "Responsável" }.take(80)
                val safeEmail = email.take(120)
                val defaultChildId = "perfil_principal"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplay,
                    "email" to safeEmail,
                    "planTier" to PlanTier.FREE.name,
                    "weeklyStoriesUsed" to 0L,
                    "weeklyImagesUsed" to 0L,
                    "weeklyNarrationsUsed" to 0L,
                    "weeklyExportsUsed" to 0L,
                    "extraImageCredits" to 0L,
                    "weekResetEpochMs" to nowMs,
                    "allowCommunityPublishing" to true,
                    "allowChildPublicBrowsing" to true,
                    "lgpdConsentAccepted" to true,
                    "activeChildId" to defaultChildId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()

                val childPayload = mapOf(
                    "userId" to uid,
                    "name" to "Pequeno Leitor",
                    "ageGroup" to AgeGroup.AGE_6_8.name,
                    "avatarColor" to "#3D3483",
                    "favoriteGenre" to StoryGenre.FANTASIA.labelPt,
                    "safeModeStrict" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.collection("children").document(defaultChildId).set(childPayload).await()

                val created = userRef.get().await().toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(userId = uid, displayName = safeDisplay, email = safeEmail, activeChildId = defaultChildId)
                Result.success(created)
            } else {
                val existing = snap.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(userId = uid)
                if (QuotaAndPlanPolicy.shouldResetWeeklyUsage(existing, nowMs)) {
                    userRef.update(
                        mapOf(
                            "weeklyStoriesUsed" to 0L,
                            "weeklyImagesUsed" to 0L,
                            "weeklyNarrationsUsed" to 0L,
                            "weeklyExportsUsed" to 0L,
                            "weekResetEpochMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    override suspend fun updateActiveChild(userId: String, childId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "activeChildId" to childId.take(128),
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

    override suspend fun addChildProfile(
        userId: String,
        name: String,
        ageGroup: String,
        avatarColor: String,
        favoriteGenre: String
    ): Result<String> {
        val path = "users/$userId/children"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Informe o nome ou apelido da criança." }
            val docRef = db.collection("users").document(uid).collection("children").document()
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "ageGroup" to ageGroup,
                "avatarColor" to avatarColor.take(20),
                "favoriteGenre" to favoriteGenre.take(40),
                "safeModeStrict" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            updateActiveChild(uid, docRef.id)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateChildProfile(userId: String, child: ChildProfile): Result<Unit> {
        val path = "users/$userId/children/${child.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = child.name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Informe o nome ou apelido da criança." }
            db.collection("users").document(uid).collection("children").document(child.id)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "ageGroup" to child.ageGroup,
                        "avatarColor" to child.avatarColor.take(20),
                        "favoriteGenre" to child.favoriteGenre.take(40),
                        "safeModeStrict" to child.safeModeStrict,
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

    override suspend fun deleteChildProfile(userId: String, childId: String): Result<Unit> {
        val path = "users/$userId/children/$childId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val childrenCol = db.collection("users").document(uid).collection("children")
            val allChildren = childrenCol.get().await().documents
            require(allChildren.size > 1) { "É necessário manter pelo menos um perfil infantil." }
            childrenCol.document(childId).delete().await()
            val fallbackId = allChildren.firstOrNull { it.id != childId }?.id
            if (!fallbackId.isNullOrBlank()) {
                val userSnap = db.collection("users").document(uid).get().await()
                if (userSnap.getString("activeChildId") == childId) {
                    updateActiveChild(uid, fallbackId)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateParentalSettings(
        userId: String,
        allowCommunityPublishing: Boolean,
        allowChildPublicBrowsing: Boolean,
        lgpdConsentAccepted: Boolean,
        parentalPinHash: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = mutableMapOf<String, Any>(
                "allowCommunityPublishing" to allowCommunityPublishing,
                "allowChildPublicBrowsing" to allowChildPublicBrowsing,
                "lgpdConsentAccepted" to lgpdConsentAccepted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (parentalPinHash != null) {
                updates["parentalPinHash"] = parentalPinHash.take(128)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordStoryConsumed(userId: String): Result<Unit> =
        incrementUsageField(userId, "weeklyStoriesUsed", 1L)

    override suspend fun recordImageConsumed(userId: String, usedExtraCredit: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = if (usedExtraCredit) {
                mapOf(
                    "extraImageCredits" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "weeklyImagesUsed" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordNarrationConsumed(userId: String): Result<Unit> =
        incrementUsageField(userId, "weeklyNarrationsUsed", 1L)

    override suspend fun recordExportConsumed(userId: String): Result<Unit> =
        incrementUsageField(userId, "weeklyExportsUsed", 1L)

    private suspend fun incrementUsageField(userId: String, field: String, delta: Long): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    field to FieldValue.increment(delta),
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

    override suspend fun changePlanTier(
        userId: String,
        newTier: PlanTier,
        annualBilling: Boolean,
        purchaseToken: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val oldTier = PlanTier.fromRaw(snap.getString("planTier"))

            val txRef = if (purchaseToken.isNotBlank()) {
                userRef.collection("transactions").document(tokenDocId("play_sub", "${purchaseToken}_${newTier.name}"))
            } else {
                userRef.collection("transactions").document()
            }
            if (purchaseToken.isNotBlank() && oldTier == newTier && txRef.get().await().exists()) {
                return Result.success(Unit)
            }

            val txType = when {
                newTier == PlanTier.FREE && oldTier != PlanTier.FREE -> TransactionType.PLAN_CANCEL
                newTier.ordinal > oldTier.ordinal -> TransactionType.PLAN_UPGRADE
                else -> TransactionType.PLAN_DOWNGRADE
            }
            val price = if (annualBilling) newTier.annualPriceBrl else newTier.monthlyPriceBrl
            val cycleLabel = if (annualBilling) "Anual" else "Mensal"
            val desc = when (txType) {
                TransactionType.PLAN_CANCEL -> "Assinatura encerrada — retorno ao Plano Gratuito"
                TransactionType.PLAN_UPGRADE -> "Assinatura Google Play: ${newTier.displayName} ($cycleLabel)"
                else -> "Alteração Google Play: ${newTier.displayName} ($cycleLabel)"
            }

            if (oldTier != newTier) {
                userRef.update(
                    mapOf(
                        "planTier" to newTier.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (purchaseToken.isBlank() || !txRef.get().await().exists()) {
                val txPayload = mapOf(
                    "userId" to uid,
                    "type" to txType.name,
                    "description" to desc.take(160),
                    "amountBrl" to price,
                    "creditsDelta" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                txRef.set(txPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun purchaseCreditPack(
        userId: String,
        credits: Int,
        priceBrl: Double,
        title: String,
        purchaseToken: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val txRef = if (purchaseToken.isNotBlank()) {
                userRef.collection("transactions").document(tokenDocId("play_inapp", purchaseToken))
            } else {
                userRef.collection("transactions").document()
            }
            if (purchaseToken.isNotBlank() && txRef.get().await().exists()) {
                return Result.success(Unit)
            }

            userRef.update(
                mapOf(
                    "extraImageCredits" to FieldValue.increment(credits.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val txPayload = mapOf(
                "userId" to uid,
                "type" to TransactionType.CREDIT_PACK.name,
                "description" to "$title (+$credits ilustrações)".take(160),
                "amountBrl" to priceBrl,
                "creditsDelta" to credits.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            txRef.set(txPayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordRewardedImagePack(
        userId: String,
        creditsGranted: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeCredits = creditsGranted.coerceIn(1, 100)
            val userRef = db.collection("users").document(uid)
            userRef.update(
                mapOf(
                    "extraImageCredits" to FieldValue.increment(safeCredits.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val txPayload = mapOf(
                "userId" to uid,
                "type" to TransactionType.REWARDED_CREDIT.name,
                "description" to "Desbloqueio de $safeCredits ilustração(ões) via anúncio".take(160),
                "amountBrl" to 0.0,
                "creditsDelta" to safeCredits.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            userRef.collection("transactions").document().set(txPayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateRemotePlanConfig(config: RemotePlanConfig): Result<Unit> {
        val path = "app_config/plans"
        return try {
            requireUserId()
            val payload = mapOf(
                "freeWeeklyStories" to config.freeWeeklyStories,
                "freeWeeklyImages" to config.freeWeeklyImages,
                "freeWeeklyNarrations" to config.freeWeeklyNarrations,
                "freeWeeklyExports" to config.freeWeeklyExports,
                "premiumWeeklyStories" to config.premiumWeeklyStories,
                "premiumWeeklyImages" to config.premiumWeeklyImages,
                "premiumWeeklyNarrations" to config.premiumWeeklyNarrations,
                "premiumPlusWeeklyStories" to config.premiumPlusWeeklyStories,
                "premiumPlusWeeklyImages" to config.premiumPlusWeeklyImages,
                "premiumPlusWeeklyNarrations" to config.premiumPlusWeeklyNarrations,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("plans").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccountAndAllData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)

            val subCollections = listOf(
                "children",
                "stories",
                "transactions",
                "characters",
                "sound_cues",
                "achievements"
            )
            for (sub in subCollections) {
                val docs = userRef.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun tokenDocId(prefix: String, raw: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            val hex = bytes.joinToString("") { "%02x".format(it) }.take(36)
            return "${prefix}_$hex"
        }
    }
}
