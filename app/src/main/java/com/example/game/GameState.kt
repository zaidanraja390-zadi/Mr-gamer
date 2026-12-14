package com.example.game

import androidx.compose.ui.geometry.Offset
import com.example.data.model.GameMode
import com.example.data.model.Rarity
import com.example.data.model.SquadType

enum class MatchPhase {
    PLANE_DROP,
    PARACHUTING,
    CS_BUY_PHASE,
    COMBAT,
    FINISHED,
}

data class WeaponInstance(
    val weaponId: String,
    val skinId: String? = null,
    val ammoInMag: Int,
)

enum class LootType {
    WEAPON,
    AMMO,
    VEST,
    HELMET,
    MEDKIT,
    INHALER,
    GLOO_WALL,
    GRENADE,
    SCOPE,
}

data class LootItem(
    val id: Int,
    val type: LootType,
    val pos: Offset,
    val weaponId: String? = null,
    val level: Int = 1,
    val amount: Int = 1,
    val rarity: Rarity = Rarity.COMMON,
) {
    fun displayName(): String = when (type) {
        LootType.WEAPON -> weaponId?.uppercase() ?: "WEAPON"
        LootType.AMMO -> "+$amount Ammo"
        LootType.VEST -> "Lv.$level Armor Vest"
        LootType.HELMET -> "Lv.$level Helmet"
        LootType.MEDKIT -> "Medkit"
        LootType.INHALER -> "EP Mushroom"
        LootType.GLOO_WALL -> "Gloo Wall x$amount"
        LootType.GRENADE -> "Frag Grenade"
        LootType.SCOPE -> "${level}x Scope"
    }
}

data class Combatant(
    val id: Int,
    val name: String,
    val teamId: Int,
    val isPlayer: Boolean,
    val isBot: Boolean,
    val characterId: String,
    val pos: Offset,
    val aimAngle: Float = 0f,
    val hp: Float = 200f,
    val maxHp: Float = 200f,
    val ep: Float = 0f,
    val vestLevel: Int = 0,
    val vestDurability: Float = 0f,
    val helmetLevel: Int = 0,
    val helmetDurability: Float = 0f,
    val knockedDown: Boolean = false,
    val bleedTimer: Float = 20f,
    val reviveProgress: Float = 0f,
    val alive: Boolean = true,
    val isInPlane: Boolean = false,
    val altitude: Float = 0f, // 0 = landed, 1..1000 = skydiving
    val parachuteOpen: Boolean = false,
    val primary1: WeaponInstance? = null,
    val primary2: WeaponInstance? = null,
    val sidearm: WeaponInstance? = null,
    val activeSlot: Int = 0, // 0=primary1, 1=primary2, 2=sidearm
    val reserveAmmo: Int = 60,
    val medkits: Int = 1,
    val glooWalls: Int = 1,
    val grenades: Int = 1,
    val scopeLevel: Int = 1,
    val isReloading: Boolean = false,
    val reloadRemaining: Float = 0f,
    val fireCooldown: Float = 0f,
    val skillCooldown: Float = 0f,
    val skillActiveRemaining: Float = 0f,
    val shieldRemainingHp: Float = 0f,
    val medkitChannelRemaining: Float = 0f,
    val crouched: Boolean = false,
    val kills: Int = 0,
    val damageDealt: Int = 0,
    val headshots: Int = 0,
    val aiMoveTarget: Offset = pos,
    val aiThinkTimer: Float = 0f,
    val aiStrafeSign: Float = 1f,
) {
    fun currentWeapon(): WeaponInstance? = when (activeSlot) {
        0 -> primary1 ?: primary2 ?: sidearm
        1 -> primary2 ?: primary1 ?: sidearm
        else -> sidearm ?: primary1 ?: primary2
    }
}

data class BulletProjectile(
    val id: Int,
    val ownerId: Int,
    val ownerTeamId: Int,
    val pos: Offset,
    val prevPos: Offset,
    val vel: Offset,
    val damage: Float,
    val headshotMult: Float,
    val remainingRange: Float,
    val isCritShot: Boolean = false,
    val colorHex: Long = 0xFFFFB300,
)

data class GlooWallBarrier(
    val id: Int,
    val start: Offset,
    val end: Offset,
    val hp: Float = 260f,
    val maxHp: Float = 260f,
)

data class FragGrenadeEntity(
    val id: Int,
    val ownerId: Int,
    val ownerTeamId: Int,
    val pos: Offset,
    val vel: Offset,
    val fuseRemaining: Float,
)

data class AirdropCrate(
    val id: Int,
    val pos: Offset,
    val dropProgress: Float, // 0 -> 1 landed
    val looted: Boolean = false,
)

data class RedZoneStrike(
    val id: Int,
    val center: Offset,
    val radius: Float,
    val countdown: Float,
    val flashAlpha: Float = 0f,
)

data class DamagePopup(
    val id: Int,
    val pos: Offset,
    val amount: Int,
    val isHeadshot: Boolean,
    val life: Float = 0.75f,
)

data class ExplosionFlash(
    val id: Int,
    val pos: Offset,
    val radius: Float,
    val life: Float = 0.45f,
)

data class KillFeedEntry(
    val id: Int,
    val killerName: String,
    val victimName: String,
    val weaponName: String,
    val isHeadshot: Boolean,
    val involvesPlayer: Boolean,
    val timeLeft: Float = 4.5f,
)

data class ThreatPing(
    val id: Int,
    val angleFromPlayer: Float,
    val life: Float = 0.9f,
)

data class MatchSummary(
    val mode: GameMode,
    val squadType: SquadType,
    val characterId: String,
    val placement: Int,
    val totalTeamsOrPlayers: Int,
    val kills: Int,
    val damage: Int,
    val headshots: Int,
    val survivalSeconds: Int,
    val booyah: Boolean,
    val rpDelta: Int,
    val goldEarned: Int,
    val xpEarned: Int,
    val csPlayerRounds: Int = 0,
    val csEnemyRounds: Int = 0,
)

data class GameHudState(
    val mode: GameMode = GameMode.BR,
    val squadType: SquadType = SquadType.SOLO,
    val map: IslandMap,
    val phase: MatchPhase = MatchPhase.PLANE_DROP,
    val matchTimeSeconds: Float = 0f,
    val planeStart: Offset = Offset.Zero,
    val planeEnd: Offset = Offset.Zero,
    val planePos: Offset = Offset.Zero,
    val dropMarker: Offset? = null,
    val safeZoneCenter: Offset = Offset.Zero,
    val safeZoneRadius: Float = 1300f,
    val nextZoneCenter: Offset = Offset.Zero,
    val nextZoneRadius: Float = 950f,
    val zonePhase: Int = 1,
    val zoneCountdown: Float = 22f,
    val zoneShrinking: Boolean = false,
    val aliveCount: Int = 30,
    val squadAliveCount: Int = 1,
    val player: Combatant,
    val squadmates: List<Combatant> = emptyList(),
    val visibleCombatants: List<Combatant> = emptyList(),
    val lootItems: List<LootItem> = emptyList(),
    val nearbyLoot: List<LootItem> = emptyList(),
    val bullets: List<BulletProjectile> = emptyList(),
    val glooWalls: List<GlooWallBarrier> = emptyList(),
    val grenades: List<FragGrenadeEntity> = emptyList(),
    val airdrops: List<AirdropCrate> = emptyList(),
    val redZones: List<RedZoneStrike> = emptyList(),
    val barrels: List<ExplosiveBarrel> = emptyList(),
    val damagePopups: List<DamagePopup> = emptyList(),
    val explosions: List<ExplosionFlash> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val threatPings: List<ThreatPing> = emptyList(),
    val adsActive: Boolean = false,
    val hitmarkerTimer: Float = 0f,
    val hitmarkerWasHeadshot: Boolean = false,
    val csRound: Int = 1,
    val csPlayerRoundsWon: Int = 0,
    val csEnemyRoundsWon: Int = 0,
    val csCash: Int = 800,
    val csBuySecondsLeft: Float = 0f,
    val statusBanner: String? = null,
    val summary: MatchSummary? = null,
)
