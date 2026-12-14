package com.example.game

import androidx.compose.ui.geometry.Offset
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal data class BotDecision(
    val moveDir: Offset,
    val aimAngle: Float,
    val wantsFire: Boolean,
    val wantsReload: Boolean,
    val wantsMedkit: Boolean,
    val wantsGlooWall: Boolean,
    val wantsSkill: Boolean,
    val newThinkTimer: Float,
    val newMoveTarget: Offset,
    val newStrafeSign: Float,
)

internal object BotAiController {
    fun decide(
        bot: Combatant,
        allCombatants: List<Combatant>,
        map: IslandMap,
        glooWalls: List<GlooWallBarrier>,
        safeZoneCenter: Offset,
        safeZoneRadius: Float,
        mode: GameMode,
        dt: Float,
        rng: Random,
    ): BotDecision {
        if (bot.knockedDown) {
            val ally = allCombatants.firstOrNull {
                it.id != bot.id && it.teamId == bot.teamId && it.alive && !it.knockedDown
            }
            val dir = if (ally != null) {
                val delta = ally.pos - bot.pos
                val dist = delta.getDistance()
                if (dist > 25f) delta / dist else Offset.Zero
            } else Offset.Zero
            return BotDecision(
                moveDir = dir,
                aimAngle = bot.aimAngle,
                wantsFire = false,
                wantsReload = false,
                wantsMedkit = false,
                wantsGlooWall = false,
                wantsSkill = false,
                newThinkTimer = 0.2f,
                newMoveTarget = bot.aiMoveTarget,
                newStrafeSign = bot.aiStrafeSign,
            )
        }

        // Check if an ally is knocked nearby to rescue
        val knockedAlly = allCombatants.firstOrNull {
            it.id != bot.id && it.teamId == bot.teamId && it.alive && it.knockedDown &&
                (it.pos - bot.pos).getDistance() < 320f
        }

        // Find nearest visible enemy
        var nearestEnemy: Combatant? = null
        var nearestDist = Float.MAX_VALUE
        for (other in allCombatants) {
            if (!other.alive || other.teamId == bot.teamId || other.isInPlane || other.altitude > 10f) continue
            val d = (other.pos - bot.pos).getDistance()
            val cloakActive = other.characterId == "phantom" && other.skillActiveRemaining > 0f
            val detectLimit = if (cloakActive) 190f else 560f
            if (d < detectLimit && d < nearestDist && map.hasLineOfSight(bot.pos, other.pos, glooWalls)) {
                nearestDist = d
                nearestEnemy = other
            }
        }

        var thinkTimer = bot.aiThinkTimer - dt
        var moveTarget = bot.aiMoveTarget
        var strafeSign = bot.aiStrafeSign

        if (thinkTimer <= 0f) {
            thinkTimer = 0.7f + rng.nextFloat() * 0.9f
            if (rng.nextFloat() < 0.45f) strafeSign = -strafeSign

            val distFromZone = (bot.pos - safeZoneCenter).getDistance()
            if (mode == GameMode.BR && distFromZone > safeZoneRadius * 0.82f) {
                // Move inward toward safe zone
                val jitterAngle = rng.nextFloat() * 2f * Math.PI.toFloat()
                val inset = safeZoneRadius * 0.45f
                moveTarget = Offset(
                    (safeZoneCenter.x + cos(jitterAngle) * inset).coerceIn(140f, map.worldSize - 140f),
                    (safeZoneCenter.y + sin(jitterAngle) * inset).coerceIn(140f, map.worldSize - 140f),
                )
            } else if (knockedAlly != null) {
                moveTarget = knockedAlly.pos
            } else if (nearestEnemy == null) {
                val poi = map.pois.randomOrNull(rng)?.center ?: map.islandCenter
                val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
                val r = 60f + rng.nextFloat() * 190f
                moveTarget = Offset(
                    (poi.x + cos(angle) * r).coerceIn(140f, map.worldSize - 140f),
                    (poi.y + sin(angle) * r).coerceIn(140f, map.worldSize - 140f),
                )
            }
        }

        val weapon = bot.currentWeapon()?.let { GameCatalog.getWeapon(it.weaponId) }
        val inMag = bot.currentWeapon()?.ammoInMag ?: 0

        if (nearestEnemy != null && weapon != null) {
            val toEnemy = nearestEnemy.pos - bot.pos
            val exactAngle = atan2(toEnemy.y, toEnemy.x)
            val jitter = (rng.nextFloat() - 0.5f) * 0.19f
            val aimAngle = exactAngle + jitter

            val desiredRange = (weapon.range * 0.68f).coerceIn(140f, 430f)
            val approachDir = when {
                nearestDist > desiredRange -> toEnemy / nearestDist
                nearestDist < desiredRange * 0.55f -> -(toEnemy / nearestDist)
                else -> Offset.Zero
            }
            val perp = Offset(-toEnemy.y / nearestDist, toEnemy.x / nearestDist) * strafeSign
            val rawMove = approachDir * 0.65f + perp * 0.75f
            val moveLen = rawMove.getDistance()
            val moveDir = if (moveLen > 0.01f) rawMove / moveLen else Offset.Zero

            val wantsReload = inMag == 0 && !bot.isReloading && bot.reserveAmmo > 0
            val wantsMedkit = bot.hp < 75f && bot.medkits > 0 && nearestDist > 260f
            val wantsGlooWall = bot.hp < 85f && bot.glooWalls > 0 && rng.nextFloat() < 0.04f
            val wantsSkill = bot.skillCooldown <= 0f && (bot.hp < 140f || nearestDist < 340f)
            val wantsFire = !wantsMedkit && !bot.isReloading && inMag > 0 && nearestDist <= weapon.range * 0.95f

            return BotDecision(
                moveDir = moveDir,
                aimAngle = aimAngle,
                wantsFire = wantsFire,
                wantsReload = wantsReload,
                wantsMedkit = wantsMedkit,
                wantsGlooWall = wantsGlooWall,
                wantsSkill = wantsSkill,
                newThinkTimer = thinkTimer,
                newMoveTarget = moveTarget,
                newStrafeSign = strafeSign,
            )
        }

        // Roaming or following squad leader if player ally
        val effectiveTarget = if (bot.teamId == 0 && mode == GameMode.BR) {
            val leader = allCombatants.firstOrNull { it.isPlayer && it.alive && !it.isInPlane && it.altitude <= 5f }
            if (leader != null && (leader.pos - bot.pos).getDistance() > 210f && knockedAlly == null) {
                leader.pos + Offset(45f * strafeSign, 45f)
            } else moveTarget
        } else moveTarget

        val toTarget = effectiveTarget - bot.pos
        val dist = toTarget.getDistance()
        val moveDir = if (dist > 24f) toTarget / dist else Offset.Zero
        val aimAngle = if (dist > 24f) atan2(toTarget.y, toTarget.x) else bot.aimAngle

        return BotDecision(
            moveDir = moveDir,
            aimAngle = aimAngle,
            wantsFire = false,
            wantsReload = weapon != null && inMag < weapon.magSize && !bot.isReloading && bot.reserveAmmo > 0,
            wantsMedkit = bot.hp < 120f && bot.medkits > 0 && bot.medkitChannelRemaining <= 0f,
            wantsGlooWall = false,
            wantsSkill = false,
            newThinkTimer = thinkTimer,
            newMoveTarget = moveTarget,
            newStrafeSign = strafeSign,
        )
    }
}
