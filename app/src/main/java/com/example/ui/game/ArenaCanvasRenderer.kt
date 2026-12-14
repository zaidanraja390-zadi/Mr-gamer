package com.example.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.game.Combatant
import com.example.game.GameHudState
import com.example.game.LootType
import com.example.game.MatchPhase
import com.example.ui.theme.BlazeAmber
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MedkitEmerald
import com.example.ui.theme.ShieldBlue
import com.example.ui.theme.VictoryGold
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawBattleWorld(
    state: GameHudState,
    textMeasurer: TextMeasurer,
) {
    val map = state.map
    val cameraCenter = if (state.phase == MatchPhase.PLANE_DROP) state.planePos else state.player.pos
    val zoom = when {
        state.phase == MatchPhase.PLANE_DROP -> 0.45f
        state.phase == MatchPhase.PARACHUTING -> (0.52f + (1f - state.player.altitude / 1000f) * 0.45f)
        state.adsActive -> (0.85f - (state.player.scopeLevel - 1) * 0.12f).coerceAtLeast(0.58f)
        else -> 1.05f
    }

    val screenCenter = Offset(size.width / 2f, size.height / 2f)
    fun worldToScreen(w: Offset): Offset = screenCenter + (w - cameraCenter) * zoom

    // 1. Ocean backdrop
    drawRect(color = Color(0xFF0E344B), size = size)

    // 2. Island sand & lush tactical terrain
    val islandCenterS = worldToScreen(map.islandCenter)
    drawCircle(
        color = Color(0xFFD7BC82), // Beach sand
        radius = (map.islandRadius + 38f) * zoom,
        center = islandCenterS,
    )
    drawCircle(
        color = Color(0xFF28422B), // Jungle grass
        radius = map.islandRadius * zoom,
        center = islandCenterS,
    )

    // Subtle tactical grid lines
    val gridStep = 250f
    val gridColor = Color(0x14FFFFFF)
    var gx = 0f
    while (gx <= map.worldSize) {
        val sx = worldToScreen(Offset(gx, 0f)).x
        if (sx in -20f..size.width + 20f) {
            drawLine(gridColor, Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 1f)
        }
        val sy = worldToScreen(Offset(0f, gx)).y
        if (sy in -20f..size.height + 20f) {
            drawLine(gridColor, Offset(0f, sy), Offset(size.width, sy), strokeWidth = 1f)
        }
        gx += gridStep
    }

    // 3. River & Bridges (BR)
    if (state.mode == GameMode.BR) {
        drawLine(
            color = Color(0xFF175573),
            start = worldToScreen(map.riverStart),
            end = worldToScreen(map.riverEnd),
            strokeWidth = map.riverWidth * zoom,
            cap = StrokeCap.Round,
        )
        for (bridge in map.bridges) {
            val tl = worldToScreen(bridge.topLeft)
            drawRect(
                color = Color(0xFF5D5346),
                topLeft = tl,
                size = Size(bridge.width * zoom, bridge.height * zoom),
            )
        }
    }

    // 4. Buildings floor + Walls
    for (b in map.buildings) {
        val tl = worldToScreen(b.topLeft)
        if (tl.x > size.width + 80f || tl.y > size.height + 80f ||
            tl.x + b.width * zoom < -80f || tl.y + b.height * zoom < -80f
        ) continue
        drawRect(
            color = Color(0xFF3A4049),
            topLeft = tl,
            size = Size(b.width * zoom, b.height * zoom),
        )
    }

    for (w in map.walls) {
        val tl = worldToScreen(w.topLeft)
        if (tl.x > size.width + 40f || tl.y > size.height + 40f ||
            tl.x + w.width * zoom < -40f || tl.y + w.height * zoom < -40f
        ) continue
        drawRect(
            color = Color(0xFF68768A),
            topLeft = tl,
            size = Size(w.width * zoom, w.height * zoom),
        )
        drawRect(
            color = Color(0xFF9FB0C4),
            topLeft = tl,
            size = Size(w.width * zoom, w.height * zoom),
            style = Stroke(width = 1.5f),
        )
    }

    // 5. Trees & Boulders
    for (t in map.trees) {
        val c = worldToScreen(t.center)
        if (c.x < -60f || c.y < -60f || c.x > size.width + 60f || c.y > size.height + 60f) continue
        if (t.isRock) {
            drawCircle(Color(0xFF5B636E), t.radius * zoom, c)
            drawCircle(Color(0xFF838E9B), t.radius * 0.65f * zoom, c - Offset(3f, 3f) * zoom)
        } else {
            drawCircle(Color(0xFF1A2F1C), t.radius * 1.05f * zoom, c + Offset(4f, 5f) * zoom)
            drawCircle(Color(0xFF2D5E33), t.radius * zoom, c)
            drawCircle(Color(0xFF3D7D44), t.radius * 0.6f * zoom, c - Offset(3f, 3f) * zoom)
        }
    }

    // 6. Explosive Barrels
    for (barrel in state.barrels) {
        val c = worldToScreen(barrel.pos)
        drawCircle(CrimsonDanger, 13f * zoom, c)
        drawCircle(BlazeAmber, 6f * zoom, c)
    }

    // 7. Loot Items
    for (loot in state.lootItems) {
        val c = worldToScreen(loot.pos)
        if (c.x < -30f || c.y < -30f || c.x > size.width + 30f || c.y > size.height + 30f) continue
        drawCircle(loot.rarity.color.copy(alpha = 0.28f), 14f * zoom, c)
        drawCircle(loot.rarity.color, 9f * zoom, c, style = Stroke(width = 2f))
        val dotColor = when (loot.type) {
            LootType.WEAPON -> BlazeAmber
            LootType.MEDKIT -> MedkitEmerald
            LootType.GLOO_WALL -> ElectricCyan
            LootType.GRENADE -> CrimsonDanger
            LootType.VEST, LootType.HELMET -> ShieldBlue
            else -> Color.White
        }
        drawCircle(dotColor, 4.5f * zoom, c)
    }

    // 8. Airdrops & Red Zones
    for (drop in state.airdrops) {
        val c = worldToScreen(drop.pos)
        val scale = 1f + (1f - drop.dropProgress) * 1.4f
        drawCircle(VictoryGold.copy(alpha = 0.25f), 26f * zoom * scale, c)
        drawRoundRect(
            color = if (drop.looted) Color.Gray else CrimsonDanger,
            topLeft = c - Offset(14f * zoom, 14f * zoom),
            size = Size(28f * zoom, 28f * zoom),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = VictoryGold,
            topLeft = c - Offset(14f * zoom, 14f * zoom),
            size = Size(28f * zoom, 28f * zoom),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 2.5f),
        )
    }

    for (rz in state.redZones) {
        val c = worldToScreen(rz.center)
        drawCircle(CrimsonDanger.copy(alpha = 0.14f + rz.flashAlpha * 0.18f), rz.radius * zoom, c)
        drawCircle(CrimsonDanger, rz.radius * zoom, c, style = Stroke(width = 2.5f))
    }

    // 9. Gloo Walls
    for (g in state.glooWalls) {
        val s = worldToScreen(g.start)
        val e = worldToScreen(g.end)
        drawLine(Color(0xFF005B7F), s, e, strokeWidth = 14f * zoom, cap = StrokeCap.Round)
        drawLine(ElectricCyan, s, e, strokeWidth = 8f * zoom, cap = StrokeCap.Round)
    }

    // 10. Grenades & Explosions
    for (gr in state.grenades) {
        val c = worldToScreen(gr.pos)
        drawCircle(CrimsonDanger.copy(alpha = 0.45f), 14f * zoom, c)
        drawCircle(Color(0xFF37474F), 6f * zoom, c)
    }
    for (ex in state.explosions) {
        val c = worldToScreen(ex.pos)
        val p = 1f - (ex.life / 0.45f)
        drawCircle(BlazeOrange.copy(alpha = (1f - p) * 0.7f), ex.radius * p * zoom, c)
        drawCircle(VictoryGold.copy(alpha = (1f - p) * 0.85f), ex.radius * 0.5f * p * zoom, c)
    }

    // 11. Combatants
    for (c in state.visibleCombatants) {
        if (c.altitude > 10f && state.phase != MatchPhase.PARACHUTING && state.phase != MatchPhase.PLANE_DROP) {
            continue
        }
        val posS = worldToScreen(c.pos)
        if (posS.x < -50f || posS.y < -50f || posS.x > size.width + 50f || posS.y > size.height + 50f) continue
        drawCombatantEntity(c, posS, zoom)
    }

    // 12. Bullets & Tracers
    for (b in state.bullets) {
        drawLine(
            color = Color(b.colorHex),
            start = worldToScreen(b.prevPos),
            end = worldToScreen(b.pos),
            strokeWidth = if (b.isCritShot) 4.2f else 2.6f,
            cap = StrokeCap.Round,
        )
    }

    // 13. Safe Zone & Next Zone Rings
    val safeS = worldToScreen(state.safeZoneCenter)
    drawCircle(
        color = ElectricCyan.copy(alpha = 0.8f),
        radius = state.safeZoneRadius * zoom,
        center = safeS,
        style = Stroke(width = 3f),
    )
    val nextS = worldToScreen(state.nextZoneCenter)
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = state.nextZoneRadius * zoom,
        center = nextS,
        style = Stroke(
            width = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
        ),
    )

    // 14. Cargo Plane & Drop Marker
    if (state.phase == MatchPhase.PLANE_DROP) {
        val ps = worldToScreen(state.planeStart)
        val pe = worldToScreen(state.planeEnd)
        drawLine(
            color = BlazeAmber.copy(alpha = 0.65f),
            start = ps,
            end = pe,
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)),
        )
        val pPos = worldToScreen(state.planePos)
        val angleDeg = Math.toDegrees(
            kotlin.math.atan2((pe.y - ps.y).toDouble(), (pe.x - ps.x).toDouble())
        ).toFloat()
        rotate(degrees = angleDeg, pivot = pPos) {
            // C-130 silhouette
            drawLine(Color(0xFFCFD8DC), pPos - Offset(28f, 0f), pPos + Offset(28f, 0f), strokeWidth = 10f, cap = StrokeCap.Round)
            drawLine(Color(0xFFB0BEC5), pPos - Offset(2f, 34f), pPos + Offset(4f, 34f), strokeWidth = 7f, cap = StrokeCap.Round)
            drawLine(BlazeOrange, pPos - Offset(22f, 12f), pPos - Offset(22f, -12f), strokeWidth = 5f, cap = StrokeCap.Round)
        }
        state.dropMarker?.let { marker ->
            val ms = worldToScreen(marker)
            drawCircle(BlazeOrange, 16f, ms, style = Stroke(width = 3f))
            drawCircle(BlazeOrange, 5f, ms)
        }
    }

    // 15. POI Labels on map (when zoomed out or skydiving)
    if (state.phase == MatchPhase.PLANE_DROP || state.phase == MatchPhase.PARACHUTING) {
        for (poi in map.pois) {
            val ps = worldToScreen(poi.center)
            val measured = textMeasurer.measure(
                text = poi.name,
                style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            drawText(measured, topLeft = ps - Offset(measured.size.width / 2f, measured.size.height / 2f))
        }
    }

    // 16. Floating Damage Numbers
    for (popup in state.damagePopups) {
        val ps = worldToScreen(popup.pos)
        val color = if (popup.isHeadshot) CrimsonDanger else if (popup.amount == 0) ElectricCyan else VictoryGold
        val text = if (popup.amount == 0) "SHIELD" else popup.amount.toString()
        val measured = textMeasurer.measure(
            text = text,
            style = TextStyle(color = color, fontSize = if (popup.isHeadshot) 15.sp else 12.sp, fontWeight = FontWeight.Bold),
        )
        drawText(measured, topLeft = ps - Offset(measured.size.width / 2f, 0f))
    }

    // 17. Threat Direction Arcs around screen center
    for (ping in state.threatPings) {
        val r = minOf(size.width, size.height) * 0.22f
        val pt = screenCenter + Offset(cos(ping.angleFromPlayer) * r, sin(ping.angleFromPlayer) * r)
        drawCircle(CrimsonDanger.copy(alpha = ping.life), 7f, pt)
    }

    // 18. Hitmarker X at center when player hits an enemy
    if (state.hitmarkerTimer > 0f) {
        val hmColor = if (state.hitmarkerWasHeadshot) CrimsonDanger else Color.White
        val d = 14f
        drawLine(hmColor, screenCenter + Offset(-d, -d), screenCenter + Offset(-5f, -5f), strokeWidth = 3f)
        drawLine(hmColor, screenCenter + Offset(d, -d), screenCenter + Offset(5f, -5f), strokeWidth = 3f)
        drawLine(hmColor, screenCenter + Offset(-d, d), screenCenter + Offset(-5f, 5f), strokeWidth = 3f)
        drawLine(hmColor, screenCenter + Offset(d, d), screenCenter + Offset(5f, 5f), strokeWidth = 3f)
    }
}

private fun DrawScope.drawCombatantEntity(c: Combatant, posS: Offset, zoom: Float) {
    val charDef = GameCatalog.getCharacter(c.characterId)
    val isAlly = c.teamId == 0
    val cloakAlpha = if (c.characterId == "phantom" && c.skillActiveRemaining > 0f) 0.38f else 1f
    val altScale = if (c.altitude > 0f) 1f + (c.altitude / 1000f) * 0.45f else 1f
    val bodyRadius = (if (c.crouched) 11.5f else 13.5f) * zoom * altScale

    // Active Skill Aura
    if (c.skillActiveRemaining > 0f) {
        if (c.characterId == "aegis" && c.shieldRemainingHp > 0f) {
            drawCircle(ShieldBlue.copy(alpha = 0.25f), 26f * zoom, posS)
            drawCircle(ElectricCyan, 26f * zoom, posS, style = Stroke(width = 2.5f))
        } else if (c.characterId == "pulse") {
            drawCircle(MedkitEmerald.copy(alpha = 0.20f), 34f * zoom, posS)
            drawCircle(MedkitEmerald, 34f * zoom, posS, style = Stroke(width = 2f))
        } else if (c.characterId == "valkyrie") {
            drawCircle(ElectricCyan.copy(alpha = 0.35f), 20f * zoom, posS, style = Stroke(width = 2.5f))
        }
    }

    // Parachute canopy if descending
    if (c.altitude > 0f && c.parachuteOpen) {
        drawCircle(
            color = if (isAlly) BlazeOrange.copy(alpha = 0.85f) else Color(0xFFB0BEC5).copy(alpha = 0.8f),
            radius = 24f * zoom * altScale,
            center = posS - Offset(0f, 10f * zoom),
        )
    }

    // Aim weapon barrel
    if (!c.knockedDown && c.altitude <= 0f) {
        val dir = Offset(cos(c.aimAngle), sin(c.aimAngle))
        drawLine(
            color = Color(0xFFCFD8DC).copy(alpha = cloakAlpha),
            start = posS,
            end = posS + dir * (22f * zoom),
            strokeWidth = 4.5f * zoom,
            cap = StrokeCap.Round,
        )
    }

    // Body Circle
    val baseColor = when {
        c.isPlayer -> BlazeOrange
        isAlly -> ElectricCyan
        else -> Color(0xFFE53935)
    }
    drawCircle(
        color = Color(0xFF10151C).copy(alpha = cloakAlpha),
        radius = bodyRadius + 2f,
        center = posS,
    )
    drawCircle(
        color = (if (c.knockedDown) Color(0xFFFF9100) else baseColor).copy(alpha = cloakAlpha),
        radius = bodyRadius,
        center = posS,
    )
    drawCircle(
        color = charDef.secondaryColor.copy(alpha = cloakAlpha),
        radius = bodyRadius * 0.45f,
        center = posS,
    )

    // Armor Vest indicator ring
    if (c.vestLevel > 0) {
        drawCircle(
            color = if (c.vestLevel >= 3) VictoryGold else ShieldBlue,
            radius = bodyRadius + 3.5f,
            center = posS,
            style = Stroke(width = 1.6f),
        )
    }

    // Health bar above non-player or knocked combatants
    if (!c.isPlayer || c.knockedDown) {
        val barW = 28f * zoom
        val pct = (c.hp / c.maxHp).coerceIn(0f, 1f)
        val topLeft = posS + Offset(-barW / 2f, -bodyRadius - 10f)
        drawRect(Color(0xAA000000), topLeft, Size(barW, 4.5f))
        drawRect(
            color = if (isAlly) MedkitEmerald else CrimsonDanger,
            topLeft = topLeft,
            size = Size(barW * pct, 4.5f),
        )
    }
}

internal fun DrawScope.drawTacticalMinimap(state: GameHudState) {
    val mapSize = state.map.worldSize
    val scale = size.width / mapSize

    drawRoundRect(
        color = Color(0xD9101822),
        size = size,
        cornerRadius = CornerRadius(10f, 10f),
    )
    // Island circle
    drawCircle(
        color = Color(0xFF28422B),
        radius = state.map.islandRadius * scale,
        center = state.map.islandCenter * scale,
    )
    // Buildings
    for (b in state.map.buildings) {
        drawRect(
            color = Color(0xFF5A6575),
            topLeft = Offset(b.left * scale, b.top * scale),
            size = Size(b.width * scale, b.height * scale),
        )
    }
    // Safe Zone & Next Zone
    drawCircle(
        color = ElectricCyan,
        radius = state.safeZoneRadius * scale,
        center = state.safeZoneCenter * scale,
        style = Stroke(width = 1.5f),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.6f),
        radius = state.nextZoneRadius * scale,
        center = state.nextZoneCenter * scale,
        style = Stroke(width = 1f),
    )
    // Airdrops
    for (d in state.airdrops) {
        if (!d.looted) {
            drawCircle(VictoryGold, 3.2f, d.pos * scale)
        }
    }
    // Red zones
    for (rz in state.redZones) {
        drawCircle(CrimsonDanger.copy(alpha = 0.45f), rz.radius * scale, rz.center * scale)
    }
    // Squadmates
    for (ally in state.squadmates) {
        if (ally.alive) {
            drawCircle(ElectricCyan, 3f, ally.pos * scale)
        }
    }
    // Player dot
    drawCircle(BlazeOrange, 4.2f, state.player.pos * scale)
    drawCircle(Color.White, 4.2f, state.player.pos * scale, style = Stroke(width = 1.2f))
}
