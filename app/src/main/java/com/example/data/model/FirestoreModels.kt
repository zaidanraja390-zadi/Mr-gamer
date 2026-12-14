package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameMode(val code: String, val title: String, val subtitle: String) {
    BR("BR", "Battle Royale", "Bermuda Island · 30 Survivors"),
    CS("CS", "Clash Squad", "4v4 Tactical Arena · Best of 5"),
    LW("LW", "Lone Wolf", "1v1 Reflex Duel · Best of 5");

    companion object {
        fun fromCode(code: String): GameMode =
            entries.firstOrNull { it.code == code } ?: BR
    }
}

enum class SquadType(val code: String, val label: String, val teamSize: Int) {
    SOLO("SOLO", "Solo", 1),
    DUO("DUO", "Duo", 2),
    SQUAD("SQUAD", "Squad", 4);

    companion object {
        fun fromCode(code: String): SquadType =
            entries.firstOrNull { it.code == code } ?: SOLO
    }
}

@Keep
@IgnoreExtraProperties
data class SurvivorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Survivor",
    val rankPoints: Long = 1000L,
    val gold: Long = 1200L,
    val diamonds: Long = 100L,
    val xp: Long = 0L,
    val level: Long = 1L,
    val equippedCharacterId: String = "pulse",
    val equippedWeaponId: String = "m4a1",
    val unlockedCharacters: List<String> = listOf("pulse"),
    val unlockedSkins: List<String> = listOf("m4a1_blaze"),
    val equippedSkins: List<String> = listOf("m4a1:m4a1_blaze"),
    val totalMatches: Long = 0L,
    val totalBooyahs: Long = 0L,
    val totalKills: Long = 0L,
    val totalDamage: Long = 0L,
    val claimedPassTiers: List<Long> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun equippedSkinForWeapon(weaponId: String): WeaponSkinDef? {
        val entry = equippedSkins.firstOrNull { it.startsWith("$weaponId:") } ?: return null
        val skinId = entry.substringAfter(':')
        return GameCatalog.getSkin(skinId)
    }
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val mode: String = "BR",
    val squadType: String = "SOLO",
    val characterId: String = "pulse",
    val placement: Long = 1L,
    val kills: Long = 0L,
    val damage: Long = 0L,
    val survivalSeconds: Long = 0L,
    val rpDelta: Long = 0L,
    val goldEarned: Long = 0L,
    val xpEarned: Long = 0L,
    val booyah: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
