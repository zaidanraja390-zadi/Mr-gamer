package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.GameCatalog
import com.example.data.model.MatchRecord
import com.example.data.model.SurvivorProfile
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

class SurvivorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<SurvivorProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SurvivorProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentMatches(userId: String): Flow<List<MatchRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user list." }
        val path = "users/$uid/matches"
        emitAll(
            db.collection("users").document(uid).collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(userId: String, rawDisplayName: String?): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val cleanName = (rawDisplayName ?: "Survivor")
                    .replace(Regex("[^a-zA-Z0-9_ ]"), "")
                    .trim()
                    .take(20)
                    .ifBlank { "Survivor" }
                val finalCallsign = if (cleanName.length < 3) "Survivor_${uid.take(4)}" else cleanName
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to finalCallsign,
                    "rankPoints" to 1000L,
                    "gold" to 1500L,
                    "diamonds" to 120L,
                    "xp" to 0L,
                    "level" to 1L,
                    "equippedCharacterId" to "pulse",
                    "equippedWeaponId" to "m4a1",
                    "unlockedCharacters" to listOf("pulse"),
                    "unlockedSkins" to listOf("m4a1_blaze"),
                    "equippedSkins" to listOf("m4a1:m4a1_blaze"),
                    "totalMatches" to 0L,
                    "totalBooyahs" to 0L,
                    "totalKills" to 0L,
                    "totalDamage" to 0L,
                    "claimedPassTiers" to emptyList<Long>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCallsign(userId: String, callsign: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val trimmed = callsign.trim()
            require(trimmed.length in 3..20) { "Callsign must be 3 to 20 characters." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "callsign" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun equipCharacter(userId: String, characterId: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(characterId.length in 1..40) { "Invalid character ID." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "equippedCharacterId" to characterId,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun equipWeaponAndSkin(
        userId: String,
        weaponId: String,
        equippedSkins: List<String>,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(weaponId.length in 1..40) { "Invalid weapon ID." }
            require(equippedSkins.size <= 20) { "Too many equipped skins." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "equippedWeaponId" to weaponId,
                    "equippedSkins" to equippedSkins,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun unlockCharacter(
        userId: String,
        profile: SurvivorProfile,
        characterId: String,
        useDiamonds: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val charDef = GameCatalog.getCharacter(characterId)
            require(!profile.unlockedCharacters.contains(charDef.id)) { "Character already unlocked." }
            val newGold = if (!useDiamonds) profile.gold - charDef.unlockGold else profile.gold
            val newDiamonds = if (useDiamonds) profile.diamonds - charDef.unlockDiamonds else profile.diamonds
            require(newGold >= 0L && newDiamonds >= 0L) { "Insufficient currency." }
            val updatedChars = (profile.unlockedCharacters + charDef.id).distinct().take(20)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "gold" to newGold,
                    "diamonds" to newDiamonds,
                    "unlockedCharacters" to updatedChars,
                    "equippedCharacterId" to charDef.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun unlockSkin(
        userId: String,
        profile: SurvivorProfile,
        skinId: String,
        useDiamonds: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val skinDef = GameCatalog.getSkin(skinId) ?: error("Unknown skin ID: $skinId")
            require(!profile.unlockedSkins.contains(skinDef.id)) { "Skin already unlocked." }
            val newGold = if (!useDiamonds) profile.gold - skinDef.unlockGold else profile.gold
            val newDiamonds = if (useDiamonds) profile.diamonds - skinDef.unlockDiamonds else profile.diamonds
            require(newGold >= 0L && newDiamonds >= 0L) { "Insufficient currency." }
            val updatedUnlocked = (profile.unlockedSkins + skinDef.id).distinct().take(50)
            val updatedEquipped = profile.equippedSkins
                .filterNot { it.startsWith("${skinDef.weaponId}:") }
                .plus("${skinDef.weaponId}:${skinDef.id}")
                .take(20)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "gold" to newGold,
                    "diamonds" to newDiamonds,
                    "unlockedSkins" to updatedUnlocked,
                    "equippedWeaponId" to skinDef.weaponId,
                    "equippedSkins" to updatedEquipped,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun claimPassTier(
        userId: String,
        profile: SurvivorProfile,
        tierNumber: Int,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val tierDef = GameCatalog.passTiers.firstOrNull { it.tier == tierNumber }
                ?: error("Invalid pass tier $tierNumber")
            require(profile.xp >= tierDef.requiredXp) { "Not enough XP to claim tier $tierNumber." }
            require(!profile.claimedPassTiers.contains(tierNumber.toLong())) { "Tier already claimed." }
            val updatedSkins = if (tierDef.rewardSkinId != null && !profile.unlockedSkins.contains(tierDef.rewardSkinId)) {
                (profile.unlockedSkins + tierDef.rewardSkinId).take(50)
            } else {
                profile.unlockedSkins
            }
            val updatedTiers = (profile.claimedPassTiers + tierNumber.toLong()).distinct().take(50)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "gold" to (profile.gold + tierDef.rewardGold).coerceAtMost(10_000_000L),
                    "diamonds" to (profile.diamonds + tierDef.rewardDiamonds).coerceAtMost(10_000_000L),
                    "unlockedSkins" to updatedSkins,
                    "claimedPassTiers" to updatedTiers,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun recordMatchOutcome(
        userId: String,
        profile: SurvivorProfile,
        record: MatchRecord,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val safePlacement = record.placement.coerceIn(1L, 30L)
            val safeKills = record.kills.coerceIn(0L, 30L)
            val safeDamage = record.damage.coerceIn(0L, 50_000L)
            val safeDuration = record.survivalSeconds.coerceIn(0L, 3600L)
            val safeRpDelta = record.rpDelta.coerceIn(-100L, 200L)
            val safeGold = record.goldEarned.coerceIn(0L, 5000L)
            val safeXp = record.xpEarned.coerceIn(0L, 5000L)

            val matchRef = db.collection("users").document(uid).collection("matches").document()
            docPath = matchRef.path
            val matchPayload = mapOf(
                "mode" to record.mode,
                "squadType" to record.squadType,
                "characterId" to record.characterId.take(40),
                "placement" to safePlacement,
                "kills" to safeKills,
                "damage" to safeDamage,
                "survivalSeconds" to safeDuration,
                "rpDelta" to safeRpDelta,
                "goldEarned" to safeGold,
                "xpEarned" to safeXp,
                "booyah" to record.booyah,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            val userRef = db.collection("users").document(uid)
            val newRp = (profile.rankPoints + safeRpDelta).coerceIn(0L, 100_000L)
            val newXp = (profile.xp + safeXp).coerceIn(0L, 10_000_000L)
            val newLevel = ((newXp / 500L) + 1L).coerceIn(1L, 1000L)

            val batch = db.batch()
            batch.set(matchRef, matchPayload)
            batch.update(
                userRef,
                mapOf(
                    "rankPoints" to newRp,
                    "gold" to (profile.gold + safeGold).coerceAtMost(10_000_000L),
                    "xp" to newXp,
                    "level" to newLevel,
                    "totalMatches" to (profile.totalMatches + 1L).coerceAtMost(100_000L),
                    "totalBooyahs" to (profile.totalBooyahs + if (record.booyah) 1L else 0L).coerceAtMost(100_000L),
                    "totalKills" to (profile.totalKills + safeKills).coerceAtMost(1_000_000L),
                    "totalDamage" to (profile.totalDamage + safeDamage).coerceAtMost(100_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
