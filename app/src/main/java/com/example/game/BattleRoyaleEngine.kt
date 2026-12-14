package com.example.game

import androidx.compose.ui.geometry.Offset
import com.example.audio.GameSoundEngine
import com.example.audio.SoundEffect
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.Rarity
import com.example.data.model.SquadType
import com.example.data.model.SurvivorProfile
import com.example.data.prefs.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class BattleRoyaleEngine(
    private val mode: GameMode,
    private val squadType: SquadType,
    private val profile: SurvivorProfile,
    private val settings: GameSettings,
    private val soundEngine: GameSoundEngine,
    private val onMatchFinished: (MatchSummary) -> Unit,
) {
    private val rng = Random(System.currentTimeMillis().toInt())
    private val map = IslandMap.generate(mode, rng.nextInt())
    private var nextEntityId = 100

    private val combatants = mutableListOf<Combatant>()
    private val lootItems = mutableListOf<LootItem>()
    private val bullets = mutableListOf<BulletProjectile>()
    private val glooWalls = mutableListOf<GlooWallBarrier>()
    private val grenades = mutableListOf<FragGrenadeEntity>()
    private val airdrops = mutableListOf<AirdropCrate>()
    private val redZones = mutableListOf<RedZoneStrike>()
    private val barrels = mutableListOf<ExplosiveBarrel>()
    private val damagePopups = mutableListOf<DamagePopup>()
    private val explosions = mutableListOf<ExplosionFlash>()
    private val killFeed = mutableListOf<KillFeedEntry>()
    private val threatPings = mutableListOf<ThreatPing>()

    private var phase = MatchPhase.PLANE_DROP
    private var matchTimeSeconds = 0f
    private var planeStart = Offset.Zero
    private var planeEnd = Offset.Zero
    private var planePos = Offset.Zero
    private var planeProgress = 0f
    private var dropMarker: Offset? = null

    private var safeZoneCenter = map.islandCenter
    private var safeZoneRadius = if (mode == GameMode.BR) 1380f else map.worldSize * 0.72f
    private var nextZoneCenter = map.islandCenter
    private var nextZoneRadius = if (mode == GameMode.BR) 920f else map.worldSize * 0.55f
    private var zonePhase = 1
    private var zoneCountdown = 20f
    private var zoneShrinking = false
    private var zoneShrinkDuration = 16f
    private var zoneShrinkElapsed = 0f
    private var zoneStartCenter = safeZoneCenter
    private var zoneStartRadius = safeZoneRadius

    private var airdropTimer = 24f
    private var redZoneTimer = 20f
    private var statusBanner: String? = null
    private var statusBannerTimer = 0f

    // Clash Squad / Lone Wolf round state
    private var csRound = 1
    private var csPlayerRoundsWon = 0
    private var csEnemyRoundsWon = 0
    private var csCash = 800
    private var csBuySecondsLeft = 0f

    // Player live controls
    @Volatile var moveStick = Offset.Zero
    @Volatile var aimStick = Offset.Zero
    @Volatile var manualFireHeld = false
    @Volatile var adsActive = false
        private set
    private var hitmarkerTimer = 0f
    private var hitmarkerHeadshot = false
    private var summaryEmitted = false

    private val _hudState = MutableStateFlow(createInitialSnapshot())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private var loopJob: Job? = null

    init {
        soundEngine.enabled = settings.soundEnabled
        setupMatch()
    }

    private fun createInitialSnapshot(): GameHudState {
        val dummyPlayer = Combatant(
            id = 1,
            name = profile.callsign,
            teamId = 0,
            isPlayer = true,
            isBot = false,
            characterId = profile.equippedCharacterId,
            pos = map.islandCenter,
        )
        return GameHudState(mode = mode, squadType = squadType, map = map, player = dummyPlayer)
    }

    fun start(scope: CoroutineScope) {
        if (loopJob != null) return
        loopJob = scope.launch(Dispatchers.Default) {
            var lastNs = System.nanoTime()
            while (isActive && phase != MatchPhase.FINISHED) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                lastNs = now
                tick(dt)
                publishSnapshot()
                delay(16L)
            }
            publishSnapshot()
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    private fun setupMatch() {
        combatants.clear()
        lootItems.clear()
        bullets.clear()
        glooWalls.clear()
        grenades.clear()
        airdrops.clear()
        redZones.clear()
        barrels.clear()

        when (mode) {
            GameMode.BR -> setupBattleRoyale()
            GameMode.CS -> setupClashSquadRound()
            GameMode.LW -> setupLoneWolfRound()
        }
        publishSnapshot()
    }

    private fun setupBattleRoyale() {
        phase = MatchPhase.PLANE_DROP
        val edgeAngle = rng.nextFloat() * 2f * PI.toFloat()
        val oppAngle = edgeAngle + PI.toFloat() + (rng.nextFloat() - 0.5f) * 0.55f
        val r = map.worldSize * 0.46f
        planeStart = map.islandCenter + Offset(cos(edgeAngle) * r, sin(edgeAngle) * r)
        planeEnd = map.islandCenter + Offset(cos(oppAngle) * r, sin(oppAngle) * r)
        planePos = planeStart
        planeProgress = 0f

        safeZoneCenter = map.islandCenter
        safeZoneRadius = 1360f
        nextZoneCenter = map.islandCenter + Offset((rng.nextFloat() - 0.5f) * 280f, (rng.nextFloat() - 0.5f) * 280f)
        nextZoneRadius = 920f
        zonePhase = 1
        zoneCountdown = 20f
        zoneShrinking = false

        val teamSize = squadType.teamSize
        val totalSurvivors = 30
        var idCounter = 1

        val charDef = GameCatalog.getCharacter(profile.equippedCharacterId)
        val startEp = if (charDef.id == "pulse") 30f else 0f

        // Player team = teamId 0
        combatants.add(
            Combatant(
                id = idCounter++,
                name = profile.callsign,
                teamId = 0,
                isPlayer = true,
                isBot = false,
                characterId = profile.equippedCharacterId,
                pos = planeStart,
                ep = startEp,
                isInPlane = true,
                altitude = 1000f,
                sidearm = WeaponInstance("deagle", profile.equippedSkinForWeapon("deagle")?.id, 7),
                activeSlot = 2,
                reserveAmmo = 21,
                medkits = 1,
                glooWalls = 1,
                grenades = 1,
            )
        )
        for (s in 1 until teamSize) {
            combatants.add(
                createBot(
                    id = idCounter++,
                    name = "ALLY-${s}",
                    teamId = 0,
                    pos = planeStart,
                    inPlane = true,
                    withStarterRifle = false,
                )
            )
        }

        // Enemy bots
        var teamId = 1
        var created = teamSize
        while (created < totalSurvivors) {
            val countInTeam = minOf(teamSize, totalSurvivors - created)
            for (k in 0 until countInTeam) {
                val botName = BOT_NAMES[(idCounter + k) % BOT_NAMES.size] + "_${idCounter}"
                combatants.add(
                    createBot(
                        id = idCounter++,
                        name = botName,
                        teamId = teamId,
                        pos = planeStart,
                        inPlane = true,
                        withStarterRifle = false,
                    )
                )
            }
            teamId++
            created += countInTeam
        }

        spawnBrLootAndBarrels()
        showBanner("CARGO PLANE INBOUND · SELECT DROP POINT")
    }

    private fun setupClashSquadRound() {
        val playerExisting = combatants.firstOrNull { it.isPlayer }
        combatants.clear()
        bullets.clear()
        glooWalls.clear()
        grenades.clear()
        damagePopups.clear()
        explosions.clear()

        phase = MatchPhase.CS_BUY_PHASE
        csBuySecondsLeft = 10f
        safeZoneCenter = map.islandCenter
        safeZoneRadius = 640f
        nextZoneCenter = map.islandCenter
        nextZoneRadius = 240f
        zonePhase = 1
        zoneCountdown = 25f
        zoneShrinking = false

        val playerSpawnBase = Offset(220f, 700f)
        val enemySpawnBase = Offset(1180f, 700f)

        val starterWeapon = WeaponInstance("mp40", profile.equippedSkinForWeapon("mp40")?.id, 28)

        combatants.add(
            Combatant(
                id = 1,
                name = profile.callsign,
                teamId = 0,
                isPlayer = true,
                isBot = false,
                characterId = profile.equippedCharacterId,
                pos = playerSpawnBase,
                aimAngle = 0f,
                primary1 = playerExisting?.primary1 ?: starterWeapon,
                primary2 = playerExisting?.primary2,
                sidearm = WeaponInstance("deagle", profile.equippedSkinForWeapon("deagle")?.id, 7),
                activeSlot = 0,
                reserveAmmo = 180,
                medkits = 2,
                glooWalls = 2,
                grenades = 1,
                kills = playerExisting?.kills ?: 0,
                damageDealt = playerExisting?.damageDealt ?: 0,
                headshots = playerExisting?.headshots ?: 0,
            )
        )
        for (i in 1..3) {
            combatants.add(
                createBot(
                    id = 10 + i,
                    name = "SQUAD-$i",
                    teamId = 0,
                    pos = playerSpawnBase + Offset(0f, (i - 1.5f) * 60f),
                    inPlane = false,
                    withStarterRifle = true,
                ).copy(aimAngle = 0f, glooWalls = 2, medkits = 2, vestLevel = 1, vestDurability = 120f)
            )
        }
        for (i in 0..3) {
            combatants.add(
                createBot(
                    id = 20 + i,
                    name = "${BOT_NAMES[i]}_CS",
                    teamId = 1,
                    pos = enemySpawnBase + Offset(0f, (i - 1.5f) * 60f),
                    inPlane = false,
                    withStarterRifle = true,
                ).copy(aimAngle = PI.toFloat(), glooWalls = 2, medkits = 2, vestLevel = 1, vestDurability = 120f)
            )
        }
        showBanner("ROUND $csRound · BUY PHASE")
    }

    private fun setupLoneWolfRound() {
        val playerExisting = combatants.firstOrNull { it.isPlayer }
        combatants.clear()
        bullets.clear()
        glooWalls.clear()
        grenades.clear()
        damagePopups.clear()
        explosions.clear()

        phase = MatchPhase.COMBAT
        safeZoneCenter = map.islandCenter
        safeZoneRadius = 480f
        nextZoneCenter = map.islandCenter
        nextZoneRadius = 160f
        zonePhase = 1
        zoneCountdown = 20f
        zoneShrinking = false

        val loadoutWeapons = listOf("m1887", "mp40", "scar", "awm", "ak47")
        val wId = loadoutWeapons[(csRound - 1) % loadoutWeapons.size]
        val wDef = GameCatalog.getWeapon(wId)

        combatants.add(
            Combatant(
                id = 1,
                name = profile.callsign,
                teamId = 0,
                isPlayer = true,
                isBot = false,
                characterId = profile.equippedCharacterId,
                pos = Offset(220f, 525f),
                aimAngle = 0f,
                vestLevel = 2,
                vestDurability = 180f,
                helmetLevel = 2,
                helmetDurability = 140f,
                primary1 = WeaponInstance(wId, profile.equippedSkinForWeapon(wId)?.id, wDef.magSize),
                sidearm = WeaponInstance("deagle", profile.equippedSkinForWeapon("deagle")?.id, 7),
                activeSlot = 0,
                reserveAmmo = 180,
                medkits = 2,
                glooWalls = 3,
                grenades = 1,
                kills = playerExisting?.kills ?: 0,
                damageDealt = playerExisting?.damageDealt ?: 0,
                headshots = playerExisting?.headshots ?: 0,
            )
        )
        combatants.add(
            createBot(
                id = 20,
                name = "DUELIST_APEX",
                teamId = 1,
                pos = Offset(830f, 525f),
                inPlane = false,
                withStarterRifle = false,
            ).copy(
                aimAngle = PI.toFloat(),
                vestLevel = 2,
                vestDurability = 180f,
                helmetLevel = 2,
                helmetDurability = 140f,
                primary1 = WeaponInstance(wId, null, wDef.magSize),
                activeSlot = 0,
                reserveAmmo = 180,
                glooWalls = 3,
                medkits = 2,
            )
        )
        showBanner("LONE WOLF ROUND $csRound · ${wDef.name}")
    }

    private fun createBot(
        id: Int,
        name: String,
        teamId: Int,
        pos: Offset,
        inPlane: Boolean,
        withStarterRifle: Boolean,
    ): Combatant {
        val charId = GameCatalog.characters[id % GameCatalog.characters.size].id
        val weaponId = if (withStarterRifle) listOf("m4a1", "scar", "mp40", "ump")[id % 4] else "deagle"
        val wDef = GameCatalog.getWeapon(weaponId)
        return Combatant(
            id = id,
            name = name,
            teamId = teamId,
            isPlayer = false,
            isBot = true,
            characterId = charId,
            pos = pos,
            isInPlane = inPlane,
            altitude = if (inPlane) 1000f else 0f,
            primary1 = if (withStarterRifle) WeaponInstance(weaponId, null, wDef.magSize) else null,
            sidearm = WeaponInstance("deagle", null, 7),
            activeSlot = if (withStarterRifle) 0 else 2,
            reserveAmmo = 120,
        )
    }

    private fun spawnBrLootAndBarrels() {
        val weaponPool = listOf("m4a1", "ak47", "scar", "mp40", "ump", "m1887")
        for (pt in map.lootSpawnPoints) {
            val wId = weaponPool.random(rng)
            lootItems.add(
                LootItem(
                    id = nextEntityId++,
                    type = LootType.WEAPON,
                    pos = pt + Offset(rng.nextFloat() * 24f - 12f, rng.nextFloat() * 24f - 12f),
                    weaponId = wId,
                    rarity = if (wId == "scar" || wId == "m1887") Rarity.RARE else Rarity.UNCOMMON,
                )
            )
            lootItems.add(
                LootItem(
                    id = nextEntityId++,
                    type = LootType.AMMO,
                    pos = pt + Offset(20f, -14f),
                    amount = 30,
                    rarity = Rarity.COMMON,
                )
            )
            val roll = rng.nextFloat()
            when {
                roll < 0.30f -> lootItems.add(LootItem(nextEntityId++, LootType.MEDKIT, pt + Offset(-16f, 18f), rarity = Rarity.UNCOMMON))
                roll < 0.55f -> lootItems.add(LootItem(nextEntityId++, LootType.GLOO_WALL, pt + Offset(-16f, 18f), amount = 2, rarity = Rarity.RARE))
                roll < 0.75f -> lootItems.add(LootItem(nextEntityId++, LootType.VEST, pt + Offset(-16f, 18f), level = if (rng.nextFloat() < 0.35f) 2 else 1, rarity = Rarity.RARE))
                roll < 0.90f -> lootItems.add(LootItem(nextEntityId++, LootType.HELMET, pt + Offset(-16f, 18f), level = if (rng.nextFloat() < 0.35f) 2 else 1, rarity = Rarity.RARE))
                else -> lootItems.add(LootItem(nextEntityId++, LootType.SCOPE, pt + Offset(-16f, 18f), level = 2, rarity = Rarity.RARE))
            }
            if (rng.nextFloat() < 0.35f) {
                lootItems.add(LootItem(nextEntityId++, LootType.GRENADE, pt + Offset(12f, 20f), rarity = Rarity.UNCOMMON))
            }
            if (rng.nextFloat() < 0.40f) {
                lootItems.add(LootItem(nextEntityId++, LootType.INHALER, pt + Offset(-22f, -12f), amount = 25, rarity = Rarity.COMMON))
            }
        }
        for (poi in map.pois) {
            barrels.add(ExplosiveBarrel(nextEntityId++, poi.center + Offset(42f, -34f)))
            barrels.add(ExplosiveBarrel(nextEntityId++, poi.center + Offset(-48f, 38f)))
        }
    }

    // --- PLAYER ACTIONS ---

    fun setDropMarker(worldPos: Offset) {
        if (mode == GameMode.BR && phase == MatchPhase.PLANE_DROP) {
            dropMarker = Offset(
                worldPos.x.coerceIn(180f, map.worldSize - 180f),
                worldPos.y.coerceIn(180f, map.worldSize - 180f),
            )
        }
    }

    fun ejectFromPlane() {
        val playerIdx = combatants.indexOfFirst { it.isPlayer }
        if (playerIdx < 0) return
        val p = combatants[playerIdx]
        if (!p.isInPlane) return
        combatants[playerIdx] = p.copy(
            isInPlane = false,
            pos = planePos,
            altitude = 1000f,
            parachuteOpen = false,
        )
        // Also eject AI squadmates with the player!
        for (i in combatants.indices) {
            if (!combatants[i].isPlayer && combatants[i].teamId == 0 && combatants[i].isInPlane) {
                combatants[i] = combatants[i].copy(
                    isInPlane = false,
                    pos = planePos + Offset((i * 25f) - 25f, 20f),
                    altitude = 1000f,
                    parachuteOpen = true,
                )
            }
        }
        phase = MatchPhase.PARACHUTING
        showBanner("SKYDIVING · STEER TOWARD LANDING ZONE")
    }

    fun toggleParachute() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx < 0) return
        val p = combatants[idx]
        if (!p.isInPlane && p.altitude > 0f) {
            combatants[idx] = p.copy(parachuteOpen = !p.parachuteOpen)
        }
    }

    fun toggleAds() {
        adsActive = !adsActive
    }

    fun toggleCrouch() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx < 0) return
        combatants[idx] = combatants[idx].copy(crouched = !combatants[idx].crouched)
    }

    fun switchWeaponSlot(slot: Int) {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx < 0) return
        val p = combatants[idx]
        val hasSlot = when (slot) {
            0 -> p.primary1 != null
            1 -> p.primary2 != null
            else -> p.sidearm != null
        }
        if (hasSlot && p.activeSlot != slot) {
            combatants[idx] = p.copy(activeSlot = slot, isReloading = false, reloadRemaining = 0f)
        }
    }

    fun triggerReload() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx >= 0) startReload(idx)
    }

    fun triggerMedkit() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx >= 0) startMedkit(idx)
    }

    fun deployGlooWall() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx >= 0) spawnGlooWall(idx)
    }

    fun throwGrenade() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx < 0) return
        val p = combatants[idx]
        if (!p.alive || p.knockedDown || p.isInPlane || p.altitude > 0f || p.grenades <= 0) return
        val dir = Offset(cos(p.aimAngle), sin(p.aimAngle))
        grenades.add(
            FragGrenadeEntity(
                id = nextEntityId++,
                ownerId = p.id,
                ownerTeamId = p.teamId,
                pos = p.pos + dir * 24f,
                vel = dir * 320f,
                fuseRemaining = 1.6f,
            )
        )
        combatants[idx] = p.copy(grenades = p.grenades - 1)
    }

    fun activateCharacterSkill() {
        val idx = combatants.indexOfFirst { it.isPlayer }
        if (idx >= 0) triggerSkill(idx)
    }

    fun pickUpLootItem(lootId: Int) {
        val pIdx = combatants.indexOfFirst { it.isPlayer }
        val lIdx = lootItems.indexOfFirst { it.id == lootId }
        if (pIdx < 0 || lIdx < 0) return
        if ((combatants[pIdx].pos - lootItems[lIdx].pos).getDistance() <= 72f) {
            applyLootPickup(pIdx, lIdx, forceSwapWeapon = true)
        }
    }

    fun buyCsItem(itemCode: String) {
        if (phase != MatchPhase.CS_BUY_PHASE) return
        val pIdx = combatants.indexOfFirst { it.isPlayer }
        if (pIdx < 0) return
        val p = combatants[pIdx]
        when (itemCode) {
            "VEST_2" -> if (csCash >= 500 && p.vestLevel < 2) {
                csCash -= 500
                combatants[pIdx] = p.copy(vestLevel = 2, vestDurability = 180f, helmetLevel = 2, helmetDurability = 140f)
            }
            "GLOO" -> if (csCash >= 300 && p.glooWalls < 5) {
                csCash -= 300
                combatants[pIdx] = p.copy(glooWalls = p.glooWalls + 1)
            }
            "MEDKIT" -> if (csCash >= 250 && p.medkits < 5) {
                csCash -= 250
                combatants[pIdx] = p.copy(medkits = p.medkits + 1)
            }
            else -> {
                val weapon = GameCatalog.weapons.firstOrNull { it.id == itemCode } ?: return
                if (csCash >= weapon.csCost) {
                    csCash -= weapon.csCost
                    val skinId = profile.equippedSkinForWeapon(weapon.id)?.id
                    val instance = WeaponInstance(weapon.id, skinId, weapon.magSize)
                    combatants[pIdx] = if (p.primary1 == null || p.activeSlot == 0) {
                        p.copy(primary1 = instance, activeSlot = 0)
                    } else {
                        p.copy(primary2 = instance, activeSlot = 1)
                    }
                    soundEngine.play(SoundEffect.RELOAD)
                }
            }
        }
    }

    fun startCsRoundNow() {
        if (phase == MatchPhase.CS_BUY_PHASE) {
            phase = MatchPhase.COMBAT
            csBuySecondsLeft = 0f
            showBanner("FIGHT!")
        }
    }

    // --- SIMULATION TICK ---

    private fun tick(dt: Float) {
        if (phase == MatchPhase.FINISHED) return
        matchTimeSeconds += dt
        if (hitmarkerTimer > 0f) hitmarkerTimer = (hitmarkerTimer - dt).coerceAtLeast(0f)
        if (statusBannerTimer > 0f) {
            statusBannerTimer -= dt
            if (statusBannerTimer <= 0f) statusBanner = null
        }

        if (phase == MatchPhase.CS_BUY_PHASE) {
            csBuySecondsLeft -= dt
            if (csBuySecondsLeft <= 0f) {
                phase = MatchPhase.COMBAT
                showBanner("ROUND $csRound · ENGAGE!")
            }
            return
        }

        if (phase == MatchPhase.PLANE_DROP) {
            planeProgress += dt / 15.5f
            planePos = Offset(
                planeStart.x + (planeEnd.x - planeStart.x) * planeProgress.coerceIn(0f, 1f),
                planeStart.y + (planeEnd.y - planeStart.y) * planeProgress.coerceIn(0f, 1f),
            )
            for (i in combatants.indices) {
                val c = combatants[i]
                if (c.isInPlane) {
                    combatants[i] = c.copy(pos = planePos)
                    // Enemy bots eject between 15% and 88% along flight path
                    if (c.isBot && c.teamId != 0 && planeProgress > 0.14f + (c.id % 11) * 0.06f) {
                        combatants[i] = combatants[i].copy(
                            isInPlane = false,
                            pos = planePos,
                            altitude = 1000f,
                            parachuteOpen = true,
                            aiMoveTarget = map.pois.randomOrNull(rng)?.center ?: map.islandCenter,
                        )
                    }
                }
            }
            if (planeProgress >= 1f) {
                ejectFromPlane()
            }
        }

        // Update skydiving / parachuting combatants
        for (i in combatants.indices) {
            val c = combatants[i]
            if (!c.alive || c.isInPlane || c.altitude <= 0f) continue
            val dropRate = if (c.parachuteOpen) 165f else 290f
            val newAlt = (c.altitude - dropRate * dt).coerceAtLeast(0f)
            val autoChute = c.parachuteOpen || newAlt < 260f
            val glideSpeed = if (autoChute) 185f else 240f
            val dir = if (c.isPlayer) {
                if (moveStick.getDistance() > 0.05f) moveStick else Offset.Zero
            } else {
                val d = c.aiMoveTarget - c.pos
                if (d.getDistance() > 20f) d / d.getDistance() else Offset.Zero
            }
            val nextPos = Offset(
                (c.pos.x + dir.x * glideSpeed * dt).coerceIn(100f, map.worldSize - 100f),
                (c.pos.y + dir.y * glideSpeed * dt).coerceIn(100f, map.worldSize - 100f),
            )
            combatants[i] = c.copy(
                pos = nextPos,
                altitude = newAlt,
                parachuteOpen = autoChute && newAlt > 0f,
            )
            if (c.isPlayer && newAlt <= 0f && phase == MatchPhase.PARACHUTING) {
                phase = MatchPhase.COMBAT
                showBanner("LANDED · LOOT WEAPONS & SURVIVE!")
            }
        }

        // Combat & movement update
        for (i in combatants.indices) {
            updateCombatant(i, dt)
        }

        updateBullets(dt)
        updateGrenades(dt)
        updateZoneAndEvents(dt)
        cleanupVisualFx(dt)
        checkMatchOrRoundOutcome()
    }

    private fun updateCombatant(idx: Int, dt: Float) {
        var c = combatants[idx]
        if (!c.alive || c.isInPlane || c.altitude > 0f) return

        // Timers
        val newFireCd = (c.fireCooldown - dt).coerceAtLeast(0f)
        val newSkillCd = (c.skillCooldown - dt).coerceAtLeast(0f)
        val newSkillRem = (c.skillActiveRemaining - dt).coerceAtLeast(0f)
        val shieldHp = if (newSkillRem <= 0f) 0f else c.shieldRemainingHp
        c = c.copy(
            fireCooldown = newFireCd,
            skillCooldown = newSkillCd,
            skillActiveRemaining = newSkillRem,
            shieldRemainingHp = shieldHp,
        )

        // Pulse beat drop active heal + EP conversion
        var hp = c.hp
        var ep = c.ep
        if (!c.knockedDown) {
            if (c.characterId == "pulse" && c.skillActiveRemaining > 0f) {
                hp = (hp + 7f * dt).coerceAtMost(c.maxHp)
            }
            if (ep > 0f && hp < c.maxHp) {
                val rate = if (c.characterId == "pulse") 4.2f else 3.0f
                val convert = minOf(ep, rate * dt, c.maxHp - hp)
                ep -= convert
                hp += convert
            }
        } else {
            val bleed = c.bleedTimer - dt
            if (bleed <= 0f) {
                combatants[idx] = c.copy(hp = 0f, alive = false, knockedDown = false)
                return
            }
            c = c.copy(bleedTimer = bleed)
        }
        c = c.copy(hp = hp, ep = ep)

        // Reloading timer
        if (c.isReloading) {
            val rem = c.reloadRemaining - dt
            if (rem <= 0f) {
                c = finishReload(c)
            } else {
                c = c.copy(reloadRemaining = rem)
            }
        }

        // Medkit channel
        if (c.medkitChannelRemaining > 0f) {
            val rem = c.medkitChannelRemaining - dt
            if (rem <= 0f) {
                c = c.copy(
                    hp = (c.hp + 75f).coerceAtMost(c.maxHp),
                    medkits = (c.medkits - 1).coerceAtLeast(0),
                    medkitChannelRemaining = 0f,
                )
            } else {
                c = c.copy(medkitChannelRemaining = rem)
            }
        }

        combatants[idx] = c

        // Squad Revive check (non-knocked ally standing next to knocked ally)
        if (!c.knockedDown) {
            for (j in combatants.indices) {
                if (j == idx) continue
                val ally = combatants[j]
                if (ally.alive && ally.knockedDown && ally.teamId == c.teamId &&
                    (ally.pos - c.pos).getDistance() < 54f
                ) {
                    val prog = ally.reviveProgress + dt / 2.6f
                    if (prog >= 1f) {
                        combatants[j] = ally.copy(knockedDown = false, hp = 80f, reviveProgress = 0f, bleedTimer = 20f)
                        if (ally.isPlayer || c.isPlayer) showBanner("${ally.name} REVIVED!")
                    } else {
                        combatants[j] = ally.copy(reviveProgress = prog)
                    }
                }
            }
        }

        // Input / AI
        val moveDir: Offset
        val wantsFire: Boolean
        var aimAngle = c.aimAngle

        if (c.isPlayer) {
            moveDir = if (moveStick.getDistance() > 0.08f) moveStick else Offset.Zero
            val aimMag = aimStick.getDistance()
            if (aimMag > 0.18f) {
                aimAngle = atan2(aimStick.y, aimStick.x)
            } else if (settings.aimAssistEnabled && (manualFireHeld || aimMag > 0.1f)) {
                aimAngle = computeAimAssistAngle(c, aimAngle)
            }
            wantsFire = (manualFireHeld || aimMag > 0.42f) && !c.knockedDown
            if (wantsFire && settings.aimAssistEnabled && aimMag <= 0.42f) {
                aimAngle = computeAimAssistAngle(c, aimAngle)
            }
        } else {
            val decision = BotAiController.decide(
                bot = c,
                allCombatants = combatants,
                map = map,
                glooWalls = glooWalls,
                safeZoneCenter = safeZoneCenter,
                safeZoneRadius = safeZoneRadius,
                mode = mode,
                dt = dt,
                rng = rng,
            )
            moveDir = decision.moveDir
            aimAngle = decision.aimAngle
            wantsFire = decision.wantsFire && !c.knockedDown
            combatants[idx] = combatants[idx].copy(
                aiThinkTimer = decision.newThinkTimer,
                aiMoveTarget = decision.newMoveTarget,
                aiStrafeSign = decision.newStrafeSign,
            )
            if (decision.wantsReload) startReload(idx)
            if (decision.wantsMedkit) startMedkit(idx)
            if (decision.wantsGlooWall) spawnGlooWall(idx)
            if (decision.wantsSkill) triggerSkill(idx)
        }

        c = combatants[idx]
        var speed = 155f
        if (c.characterId == "valkyrie") speed *= 1.10f
        if (c.characterId == "pulse" && c.skillActiveRemaining > 0f) speed *= 1.20f
        if (c.characterId == "valkyrie" && c.skillActiveRemaining > 0f) speed *= 1.32f
        if (c.crouched) speed *= if (c.characterId == "phantom") 0.80f else 0.68f
        if (c.medkitChannelRemaining > 0f) speed *= 0.45f
        if (c.knockedDown) speed = 42f
        if (map.isInWater(c.pos)) speed *= 0.65f

        val desired = c.pos + moveDir * (speed * dt)
        val resolved = map.resolveMovement(c.pos, desired, 14f)
        // Also collide lightly against gloo walls
        val finalPos = resolveAgainstGlooWalls(resolved, 14f)
        combatants[idx] = c.copy(pos = finalPos, aimAngle = aimAngle)

        // Auto-loot check
        if (!c.knockedDown && mode == GameMode.BR) {
            if ((c.isPlayer && settings.autoLootEnabled) || c.isBot) {
                var lIdx = lootItems.size - 1
                while (lIdx >= 0) {
                    if ((finalPos - lootItems[lIdx].pos).getDistance() <= 38f) {
                        applyLootPickup(idx, lIdx, forceSwapWeapon = false)
                    }
                    lIdx--
                }
            }
            // Airdrop pickup
            for (aIdx in airdrops.indices) {
                val drop = airdrops[aIdx]
                if (!drop.looted && drop.dropProgress >= 1f && (finalPos - drop.pos).getDistance() <= 48f) {
                    grantAirdropLoot(idx, aIdx)
                }
            }
        }

        if (wantsFire) {
            fireWeapon(idx)
        }
    }

    private fun computeAimAssistAngle(player: Combatant, fallbackAngle: Float): Float {
        var bestAngle = fallbackAngle
        var bestDist = 560f
        for (other in combatants) {
            if (!other.alive || other.teamId == player.teamId || other.isInPlane || other.altitude > 10f) continue
            val delta = other.pos - player.pos
            val d = delta.getDistance()
            if (d < bestDist && map.hasLineOfSight(player.pos, other.pos, glooWalls)) {
                bestDist = d
                bestAngle = atan2(delta.y, delta.x)
            }
        }
        return bestAngle
    }

    private fun resolveAgainstGlooWalls(pos: Offset, radius: Float): Offset {
        var p = pos
        for (g in glooWalls) {
            if (g.hp <= 0f) continue
            val d = pointToSegmentDistance(p, g.start, g.end)
            if (d < radius + 6f) {
                val ab = g.end - g.start
                val lenSq = ab.x * ab.x + ab.y * ab.y
                if (lenSq > 0.01f) {
                    val t = (((p.x - g.start.x) * ab.x + (p.y - g.start.y) * ab.y) / lenSq).coerceIn(0f, 1f)
                    val closest = Offset(g.start.x + t * ab.x, g.start.y + t * ab.y)
                    val pushDir = p - closest
                    val dist = pushDir.getDistance()
                    if (dist > 0.01f) {
                        p = closest + (pushDir / dist) * (radius + 6f)
                    }
                }
            }
        }
        return p
    }

    private fun fireWeapon(idx: Int) {
        val c = combatants[idx]
        if (c.fireCooldown > 0f || c.isReloading) return
        val wInst = c.currentWeapon() ?: return
        val wDef = GameCatalog.getWeapon(wInst.weaponId)
        if (wInst.ammoInMag <= 0) {
            startReload(idx)
            return
        }

        val skin = wInst.skinId?.let { GameCatalog.getSkin(it) }
        val dmgMult = 1f + (skin?.damageBonusPct ?: 0f)
        val isCrit = c.characterId == "valkyrie" && c.skillActiveRemaining > 0f
        val critMult = if (isCrit) 1.35f else 1f
        val adsSpreadMult = if (c.isPlayer && adsActive) 0.45f else 1f
        val muzzle = c.pos + Offset(cos(c.aimAngle), sin(c.aimAngle)) * 18f

        for (p in 0 until wDef.pellets) {
            val spread = (rng.nextFloat() - 0.5f) * 2f * wDef.spreadRad * adsSpreadMult
            val shotAngle = c.aimAngle + spread
            val vel = Offset(cos(shotAngle), sin(shotAngle)) * wDef.projectileSpeed
            bullets.add(
                BulletProjectile(
                    id = nextEntityId++,
                    ownerId = c.id,
                    ownerTeamId = c.teamId,
                    pos = muzzle,
                    prevPos = c.pos,
                    vel = vel,
                    damage = wDef.damage * dmgMult * critMult,
                    headshotMult = wDef.headshotMultiplier,
                    remainingRange = wDef.range,
                    isCritShot = isCrit,
                    colorHex = if (c.isPlayer) 0xFFFFB300 else 0xFFFF5252,
                )
            )
        }

        val updatedInst = wInst.copy(ammoInMag = wInst.ammoInMag - 1)
        val updatedCombatant = when (c.activeSlot) {
            0 -> c.copy(primary1 = updatedInst)
            1 -> c.copy(primary2 = updatedInst)
            else -> c.copy(sidearm = updatedInst)
        }.copy(
            fireCooldown = 1f / wDef.fireRate,
            medkitChannelRemaining = 0f, // Firing cancels medkit
        )
        combatants[idx] = updatedCombatant

        if (c.isPlayer || (combatants.firstOrNull { it.isPlayer }?.pos?.let { (it - c.pos).getDistance() < 650f } == true)) {
            val sfx = when (wDef.category) {
                com.example.data.model.WeaponCategory.SHOTGUN -> SoundEffect.SHOTGUN_SHOT
                com.example.data.model.WeaponCategory.SNIPER -> SoundEffect.SNIPER_SHOT
                else -> SoundEffect.RIFLE_SHOT
            }
            if (c.isPlayer) soundEngine.play(sfx)
        }

        // Visual threat ping for player if enemy shot nearby
        if (!c.isPlayer && c.teamId != 0) {
            val player = combatants.firstOrNull { it.isPlayer }
            if (player != null && player.alive && (c.pos - player.pos).getDistance() < 620f) {
                val delta = c.pos - player.pos
                threatPings.add(ThreatPing(nextEntityId++, atan2(delta.y, delta.x)))
            }
        }
    }

    private fun startReload(idx: Int) {
        val c = combatants[idx]
        if (c.isReloading || c.reserveAmmo <= 0) return
        val wInst = c.currentWeapon() ?: return
        val wDef = GameCatalog.getWeapon(wInst.weaponId)
        if (wInst.ammoInMag >= wDef.magSize) return
        val skin = wInst.skinId?.let { GameCatalog.getSkin(it) }
        val reloadTime = wDef.reloadSeconds * (1f - (skin?.reloadBonusPct ?: 0f))
        combatants[idx] = c.copy(isReloading = true, reloadRemaining = reloadTime)
        if (c.isPlayer) soundEngine.play(SoundEffect.RELOAD)
    }

    private fun finishReload(c: Combatant): Combatant {
        val wInst = c.currentWeapon() ?: return c.copy(isReloading = false, reloadRemaining = 0f)
        val wDef = GameCatalog.getWeapon(wInst.weaponId)
        val needed = (wDef.magSize - wInst.ammoInMag).coerceAtLeast(0)
        val loaded = minOf(needed, c.reserveAmmo)
        val newInst = wInst.copy(ammoInMag = wInst.ammoInMag + loaded)
        val updated = when (c.activeSlot) {
            0 -> c.copy(primary1 = newInst)
            1 -> c.copy(primary2 = newInst)
            else -> c.copy(sidearm = newInst)
        }
        return updated.copy(
            reserveAmmo = c.reserveAmmo - loaded,
            isReloading = false,
            reloadRemaining = 0f,
        )
    }

    private fun startMedkit(idx: Int) {
        val c = combatants[idx]
        if (!c.alive || c.knockedDown || c.medkits <= 0 || c.hp >= c.maxHp || c.medkitChannelRemaining > 0f) return
        combatants[idx] = c.copy(medkitChannelRemaining = 1.75f, isReloading = false)
    }

    private fun spawnGlooWall(idx: Int) {
        val c = combatants[idx]
        if (!c.alive || c.knockedDown || c.isInPlane || c.altitude > 0f || c.glooWalls <= 0) return
        val forward = Offset(cos(c.aimAngle), sin(c.aimAngle))
        val right = Offset(-forward.y, forward.x)
        val center = c.pos + forward * 54f
        val start = center - right * 38f
        val end = center + right * 38f
        glooWalls.add(GlooWallBarrier(nextEntityId++, start, end))
        combatants[idx] = c.copy(glooWalls = c.glooWalls - 1)
        if (c.isPlayer) soundEngine.play(SoundEffect.GLOO_WALL)
    }

    private fun triggerSkill(idx: Int) {
        val c = combatants[idx]
        if (!c.alive || c.knockedDown || c.isInPlane || c.altitude > 0f || c.skillCooldown > 0f) return
        val def = GameCatalog.getCharacter(c.characterId)
        combatants[idx] = c.copy(
            skillCooldown = def.cooldownSeconds,
            skillActiveRemaining = def.durationSeconds,
            shieldRemainingHp = if (def.id == "aegis") 260f else 0f,
        )
        if (c.isPlayer) {
            soundEngine.play(SoundEffect.SKILL)
            showBanner("${def.activeSkillName.uppercase()} ACTIVATED!")
        }
    }

    private fun applyLootPickup(cIdx: Int, lIdx: Int, forceSwapWeapon: Boolean) {
        var c = combatants[cIdx]
        val loot = lootItems[lIdx]
        var consumed = false

        when (loot.type) {
            LootType.WEAPON -> {
                val wId = loot.weaponId ?: return
                val wDef = GameCatalog.getWeapon(wId)
                val skinId = if (c.isPlayer) profile.equippedSkinForWeapon(wId)?.id else null
                val inst = WeaponInstance(wId, skinId, wDef.magSize)
                if (c.primary1 == null) {
                    c = c.copy(primary1 = inst, activeSlot = 0, reserveAmmo = c.reserveAmmo + wDef.magSize)
                    consumed = true
                } else if (c.primary2 == null && c.primary1.weaponId != wId) {
                    c = c.copy(primary2 = inst, activeSlot = 1, reserveAmmo = c.reserveAmmo + wDef.magSize)
                    consumed = true
                } else if (forceSwapWeapon) {
                    if (c.activeSlot == 1) {
                        c = c.copy(primary2 = inst, reserveAmmo = c.reserveAmmo + wDef.magSize)
                    } else {
                        c = c.copy(primary1 = inst, activeSlot = 0, reserveAmmo = c.reserveAmmo + wDef.magSize)
                    }
                    consumed = true
                }
            }
            LootType.AMMO -> {
                if (c.reserveAmmo < 320) {
                    c = c.copy(reserveAmmo = (c.reserveAmmo + loot.amount).coerceAtMost(320))
                    consumed = true
                }
            }
            LootType.VEST -> {
                if (loot.level > c.vestLevel || (loot.level == c.vestLevel && c.vestDurability < loot.level * 70f)) {
                    c = c.copy(vestLevel = loot.level, vestDurability = loot.level * 85f)
                    consumed = true
                }
            }
            LootType.HELMET -> {
                if (loot.level > c.helmetLevel || (loot.level == c.helmetLevel && c.helmetDurability < loot.level * 55f)) {
                    c = c.copy(helmetLevel = loot.level, helmetDurability = loot.level * 65f)
                    consumed = true
                }
            }
            LootType.MEDKIT -> {
                if (c.medkits < 5) {
                    c = c.copy(medkits = c.medkits + 1)
                    consumed = true
                }
            }
            LootType.INHALER -> {
                if (c.ep < 200f) {
                    c = c.copy(ep = (c.ep + loot.amount).coerceAtMost(200f))
                    consumed = true
                }
            }
            LootType.GLOO_WALL -> {
                if (c.glooWalls < 5) {
                    c = c.copy(glooWalls = (c.glooWalls + loot.amount).coerceAtMost(5))
                    consumed = true
                }
            }
            LootType.GRENADE -> {
                if (c.grenades < 4) {
                    c = c.copy(grenades = c.grenades + 1)
                    consumed = true
                }
            }
            LootType.SCOPE -> {
                if (loot.level > c.scopeLevel) {
                    c = c.copy(scopeLevel = loot.level)
                    consumed = true
                }
            }
        }

        if (consumed) {
            combatants[cIdx] = c
            lootItems.removeAt(lIdx)
            if (c.isPlayer && loot.type == LootType.WEAPON) {
                soundEngine.play(SoundEffect.RELOAD)
            }
        }
    }

    private fun grantAirdropLoot(cIdx: Int, dropIdx: Int) {
        val c = combatants[cIdx]
        val wId = if (rng.nextBoolean()) "groza" else "awm"
        val wDef = GameCatalog.getWeapon(wId)
        val skinId = if (c.isPlayer) profile.equippedSkinForWeapon(wId)?.id else null
        val inst = WeaponInstance(wId, skinId, wDef.magSize)
        combatants[cIdx] = c.copy(
            primary1 = inst,
            activeSlot = 0,
            vestLevel = 3,
            vestDurability = 260f,
            helmetLevel = 3,
            helmetDurability = 200f,
            scopeLevel = 4,
            glooWalls = (c.glooWalls + 2).coerceAtMost(6),
            medkits = (c.medkits + 1).coerceAtMost(6),
            reserveAmmo = (c.reserveAmmo + 60).coerceAtMost(320),
        )
        airdrops[dropIdx] = airdrops[dropIdx].copy(looted = true)
        if (c.isPlayer) {
            soundEngine.play(SoundEffect.SKILL)
            showBanner("AIRDROP SECURED · ${wDef.name} + LV.3 ARMOR!")
        }
    }

    private fun updateBullets(dt: Float) {
        var bIdx = bullets.size - 1
        while (bIdx >= 0) {
            val b = bullets[bIdx]
            val nextPos = b.pos + b.vel * dt
            val stepDist = (nextPos - b.pos).getDistance()

            // 1. Check wall collision
            if (map.segmentHitsWall(b.pos, nextPos) != null) {
                bullets.removeAt(bIdx)
                bIdx--
                continue
            }

            // 2. Check Gloo Wall collision
            var hitGloo = false
            for (gIdx in glooWalls.indices) {
                val g = glooWalls[gIdx]
                if (g.hp > 0f && segmentIntersectsSegment(b.pos, nextPos, g.start, g.end)) {
                    val newHp = g.hp - b.damage
                    glooWalls[gIdx] = g.copy(hp = newHp)
                    hitGloo = true
                    break
                }
            }
            glooWalls.removeAll { it.hp <= 0f }
            if (hitGloo) {
                bullets.removeAt(bIdx)
                bIdx--
                continue
            }

            // 3. Check Explosive Barrels
            var hitBarrel = false
            for (rIdx in barrels.indices) {
                val barrel = barrels[rIdx]
                if (!barrel.exploded && segmentIntersectsCircle(b.pos, nextPos, barrel.pos, 16f)) {
                    val newHp = barrel.hp - b.damage
                    barrels[rIdx] = barrel.copy(hp = newHp)
                    if (newHp <= 0f) {
                        detonateAt(barrel.pos, 145f, b.ownerId, b.ownerTeamId, "Fuel Barrel")
                        barrels[rIdx] = barrel.copy(hp = 0f, exploded = true)
                    }
                    hitBarrel = true
                    break
                }
            }
            if (hitBarrel) {
                bullets.removeAt(bIdx)
                bIdx--
                continue
            }

            // 4. Check Combatant hits
            var hitTarget = false
            for (cIdx in combatants.indices) {
                val target = combatants[cIdx]
                if (!target.alive || target.teamId == b.ownerTeamId || target.isInPlane || target.altitude > 10f) continue
                val hitRadius = if (target.shieldRemainingHp > 0f) 24f else 15f
                if (segmentIntersectsCircle(b.pos, nextPos, target.pos, hitRadius)) {
                    val isHeadshot = !target.knockedDown && rng.nextFloat() < 0.19f
                    applyDamage(
                        targetIdx = cIdx,
                        rawDamage = b.damage * if (isHeadshot) b.headshotMult else 1f,
                        attackerId = b.ownerId,
                        isHeadshot = isHeadshot,
                        weaponLabel = null,
                    )
                    hitTarget = true
                    break
                }
            }

            if (hitTarget || b.remainingRange - stepDist <= 0f) {
                bullets.removeAt(bIdx)
            } else {
                bullets[bIdx] = b.copy(
                    prevPos = b.pos,
                    pos = nextPos,
                    remainingRange = b.remainingRange - stepDist,
                )
            }
            bIdx--
        }
    }

    private fun updateGrenades(dt: Float) {
        var i = grenades.size - 1
        while (i >= 0) {
            val g = grenades[i]
            val next = g.pos + g.vel * dt
            val blocked = map.segmentHitsWall(g.pos, next) != null
            val newVel = if (blocked) -g.vel * 0.35f else g.vel * 0.92f
            val newPos = if (blocked) g.pos else next
            val rem = g.fuseRemaining - dt
            if (rem <= 0f) {
                detonateAt(newPos, 165f, g.ownerId, g.ownerTeamId, "Frag Grenade")
                grenades.removeAt(i)
            } else {
                grenades[i] = g.copy(pos = newPos, vel = newVel, fuseRemaining = rem)
            }
            i--
        }
    }

    private fun detonateAt(center: Offset, radius: Float, ownerId: Int, ownerTeamId: Int, sourceLabel: String) {
        explosions.add(ExplosionFlash(nextEntityId++, center, radius))
        val playerPos = combatants.firstOrNull { it.isPlayer }?.pos
        if (playerPos != null && (playerPos - center).getDistance() < 750f) {
            soundEngine.play(SoundEffect.EXPLOSION)
        }
        for (cIdx in combatants.indices) {
            val c = combatants[cIdx]
            if (!c.alive || c.isInPlane || c.altitude > 10f) continue
            val dist = (c.pos - center).getDistance()
            if (dist <= radius) {
                val falloff = (1f - dist / radius).coerceIn(0.2f, 1f)
                val friendlyScale = if (c.teamId == ownerTeamId && c.id != ownerId) 0f else 1f
                if (friendlyScale > 0f) {
                    applyDamage(cIdx, 140f * falloff, ownerId, isHeadshot = false, weaponLabel = sourceLabel)
                }
            }
        }
    }

    private fun applyDamage(
        targetIdx: Int,
        rawDamage: Float,
        attackerId: Int,
        isHeadshot: Boolean,
        weaponLabel: String?,
    ) {
        var target = combatants[targetIdx]
        if (!target.alive) return

        // Aegis Time Dome absorption
        if (target.shieldRemainingHp > 0f) {
            val absorbed = minOf(target.shieldRemainingHp, rawDamage)
            target = target.copy(shieldRemainingHp = target.shieldRemainingHp - absorbed)
            val leftover = rawDamage - absorbed
            if (leftover <= 0.5f) {
                combatants[targetIdx] = target
                damagePopups.add(DamagePopup(nextEntityId++, target.pos + Offset(0f, -20f), 0, false))
                return
            }
        }

        // Armor reduction
        val passiveExtra = if (target.characterId == "aegis") 0.12f else 0f
        var finalDamage = rawDamage
        if (isHeadshot && target.helmetLevel > 0 && target.helmetDurability > 0f) {
            val blockPct = (target.helmetLevel * 0.15f + passiveExtra).coerceAtMost(0.55f)
            finalDamage *= (1f - blockPct)
            val newHelm = (target.helmetDurability - rawDamage * 0.45f).coerceAtLeast(0f)
            target = target.copy(
                helmetDurability = newHelm,
                helmetLevel = if (newHelm <= 0f) 0 else target.helmetLevel,
            )
        } else if (!isHeadshot && target.vestLevel > 0 && target.vestDurability > 0f) {
            val blockPct = (target.vestLevel * 0.14f + passiveExtra).coerceAtMost(0.52f)
            finalDamage *= (1f - blockPct)
            val newVest = (target.vestDurability - rawDamage * 0.45f).coerceAtLeast(0f)
            target = target.copy(
                vestDurability = newVest,
                vestLevel = if (newVest <= 0f) 0 else target.vestLevel,
            )
        }

        val dmgInt = finalDamage.toInt().coerceAtLeast(1)
        val newHp = (target.hp - finalDamage).coerceAtLeast(0f)

        val attackerIdx = combatants.indexOfFirst { it.id == attackerId }
        if (attackerIdx >= 0) {
            val att = combatants[attackerIdx]
            combatants[attackerIdx] = att.copy(damageDealt = att.damageDealt + dmgInt)
            if (att.isPlayer) {
                hitmarkerTimer = 0.22f
                hitmarkerHeadshot = isHeadshot
                soundEngine.play(if (isHeadshot) SoundEffect.HEADSHOT else SoundEffect.HITMARKER)
            }
        }

        if (settings.showDamageNumbers) {
            val playerPos = combatants.firstOrNull { it.isPlayer }?.pos
            if (playerPos != null && (playerPos - target.pos).getDistance() < 700f) {
                damagePopups.add(
                    DamagePopup(
                        id = nextEntityId++,
                        pos = target.pos + Offset((rng.nextFloat() - 0.5f) * 18f, -18f),
                        amount = dmgInt,
                        isHeadshot = isHeadshot,
                    )
                )
            }
        }

        if (newHp > 0f) {
            combatants[targetIdx] = target.copy(hp = newHp)
            return
        }

        // Check knock vs elimination (knockdown if living non-knocked teammate exists!)
        val hasStandingAlly = combatants.any {
            it.id != target.id && it.teamId == target.teamId && it.alive && !it.knockedDown
        }
        if (!target.knockedDown && hasStandingAlly) {
            combatants[targetIdx] = target.copy(
                hp = 100f,
                knockedDown = true,
                bleedTimer = 20f,
                reviveProgress = 0f,
                medkitChannelRemaining = 0f,
            )
            if (target.isPlayer) showBanner("KNOCKED DOWN · CRAWL TO TEAMMATE!")
            return
        }

        // Eliminated!
        combatants[targetIdx] = target.copy(hp = 0f, alive = false, knockedDown = false)

        if (attackerIdx >= 0) {
            val att = combatants[attackerIdx]
            val resetCooldown = if (att.characterId == "phantom") 0f else att.skillCooldown
            combatants[attackerIdx] = att.copy(
                kills = att.kills + 1,
                headshots = att.headshots + if (isHeadshot) 1 else 0,
                skillCooldown = resetCooldown,
            )
            val wName = weaponLabel ?: att.currentWeapon()?.let { GameCatalog.getWeapon(it.weaponId).name } ?: "Rifle"
            killFeed.add(
                0,
                KillFeedEntry(
                    id = nextEntityId++,
                    killerName = att.name,
                    victimName = target.name,
                    weaponName = wName,
                    isHeadshot = isHeadshot,
                    involvesPlayer = att.isPlayer || target.isPlayer,
                )
            )
            if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
        }

        // Drop deathbox loot in BR
        if (mode == GameMode.BR) {
            target.primary1?.let {
                lootItems.add(LootItem(nextEntityId++, LootType.WEAPON, target.pos + Offset(-14f, 8f), weaponId = it.weaponId, rarity = Rarity.RARE))
            }
            lootItems.add(LootItem(nextEntityId++, LootType.MEDKIT, target.pos + Offset(12f, -10f), rarity = Rarity.UNCOMMON))
            lootItems.add(LootItem(nextEntityId++, LootType.GLOO_WALL, target.pos + Offset(10f, 12f), amount = 2, rarity = Rarity.RARE))
            lootItems.add(LootItem(nextEntityId++, LootType.AMMO, target.pos + Offset(-10f, -10f), amount = 45, rarity = Rarity.COMMON))
        }
    }

    private fun updateZoneAndEvents(dt: Float) {
        if (phase != MatchPhase.COMBAT) return

        // Zone shrinking logic
        if (!zoneShrinking) {
            zoneCountdown -= dt
            if (zoneCountdown <= 0f) {
                zoneShrinking = true
                zoneShrinkElapsed = 0f
                zoneStartCenter = safeZoneCenter
                zoneStartRadius = safeZoneRadius
                zoneShrinkDuration = if (mode == GameMode.BR) 15f else 12f
                showBanner("SAFE ZONE SHRINKING!")
                soundEngine.play(SoundEffect.ZONE_WARN)
            }
        } else {
            zoneShrinkElapsed += dt
            val t = (zoneShrinkElapsed / zoneShrinkDuration).coerceIn(0f, 1f)
            safeZoneCenter = Offset(
                zoneStartCenter.x + (nextZoneCenter.x - zoneStartCenter.x) * t,
                zoneStartCenter.y + (nextZoneCenter.y - zoneStartCenter.y) * t,
            )
            safeZoneRadius = zoneStartRadius + (nextZoneRadius - zoneStartRadius) * t
            if (t >= 1f) {
                zoneShrinking = false
                zonePhase++
                zoneCountdown = if (mode == GameMode.BR) 18f else 10f
                val shrinkFactor = if (mode == GameMode.BR) 0.56f else 0.45f
                nextZoneRadius = (safeZoneRadius * shrinkFactor).coerceAtLeast(65f)
                val shift = (safeZoneRadius - nextZoneRadius) * 0.45f
                val ang = rng.nextFloat() * 2f * PI.toFloat()
                nextZoneCenter = safeZoneCenter + Offset(cos(ang) * shift, sin(ang) * shift)
            }
        }

        // Storm DPS outside Safe Zone
        val stormDps = (3.5f * zonePhase).coerceAtMost(24f)
        for (i in combatants.indices) {
            val c = combatants[i]
            if (!c.alive || c.isInPlane || c.altitude > 0f) continue
            if ((c.pos - safeZoneCenter).getDistance() > safeZoneRadius) {
                val hpAfter = c.hp - stormDps * dt
                if (hpAfter <= 0f) {
                    combatants[i] = c.copy(hp = 0f, alive = false, knockedDown = false)
                    killFeed.add(0, KillFeedEntry(nextEntityId++, "Safe Zone", c.name, "Storm", false, c.isPlayer))
                    if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
                } else {
                    combatants[i] = c.copy(hp = hpAfter)
                }
            }
        }

        if (mode == GameMode.BR) {
            // Airdrops
            airdropTimer -= dt
            if (airdropTimer <= 0f && airdrops.size < 4) {
                airdropTimer = 28f
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist = rng.nextFloat() * (safeZoneRadius * 0.65f)
                val dropPos = safeZoneCenter + Offset(cos(angle) * dist, sin(angle) * dist)
                airdrops.add(AirdropCrate(nextEntityId++, dropPos, dropProgress = 0f))
                showBanner("AIRDROP SUPPLY CRATE INBOUND!")
            }
            for (i in airdrops.indices) {
                if (airdrops[i].dropProgress < 1f) {
                    airdrops[i] = airdrops[i].copy(dropProgress = (airdrops[i].dropProgress + dt / 4f).coerceAtMost(1f))
                }
            }

            // Red Zones
            redZoneTimer -= dt
            if (redZoneTimer <= 0f) {
                redZoneTimer = 24f
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist = rng.nextFloat() * (safeZoneRadius * 0.75f)
                val center = safeZoneCenter + Offset(cos(angle) * dist, sin(angle) * dist)
                redZones.add(RedZoneStrike(nextEntityId++, center, radius = 175f, countdown = 4.5f))
                showBanner("WARNING · RED ZONE ARTILLERY")
            }
            var rIdx = redZones.size - 1
            while (rIdx >= 0) {
                val rz = redZones[rIdx]
                val cd = rz.countdown - dt
                if (cd <= 0f) {
                    detonateAt(rz.center, rz.radius, ownerId = -1, ownerTeamId = -1, sourceLabel = "Red Zone")
                    redZones.removeAt(rIdx)
                } else {
                    redZones[rIdx] = rz.copy(countdown = cd, flashAlpha = ((4.5f - cd) / 4.5f))
                }
                rIdx--
            }
        }
    }

    private fun cleanupVisualFx(dt: Float) {
        var i = damagePopups.size - 1
        while (i >= 0) {
            val d = damagePopups[i]
            val rem = d.life - dt
            if (rem <= 0f) damagePopups.removeAt(i)
            else damagePopups[i] = d.copy(pos = d.pos + Offset(0f, -26f * dt), life = rem)
            i--
        }
        i = explosions.size - 1
        while (i >= 0) {
            val e = explosions[i]
            val rem = e.life - dt
            if (rem <= 0f) explosions.removeAt(i)
            else explosions[i] = e.copy(life = rem)
            i--
        }
        i = killFeed.size - 1
        while (i >= 0) {
            val k = killFeed[i]
            val rem = k.timeLeft - dt
            if (rem <= 0f) killFeed.removeAt(i)
            else killFeed[i] = k.copy(timeLeft = rem)
            i--
        }
        i = threatPings.size - 1
        while (i >= 0) {
            val t = threatPings[i]
            val rem = t.life - dt
            if (rem <= 0f) threatPings.removeAt(i)
            else threatPings[i] = t.copy(life = rem)
            i--
        }
    }

    private fun checkMatchOrRoundOutcome() {
        val player = combatants.firstOrNull { it.isPlayer } ?: return
        val playerTeamAlive = combatants.any { it.teamId == 0 && it.alive }
        val livingTeams = combatants.filter { it.alive }.map { it.teamId }.distinct()

        if (mode == GameMode.BR) {
            if (!playerTeamAlive || (livingTeams.size == 1 && livingTeams.first() == 0)) {
                val booyah = playerTeamAlive && livingTeams.size == 1
                val placement = if (booyah) 1 else (livingTeams.size + 1).coerceIn(2, 30)
                finishMatch(booyah, placement, if (squadType == SquadType.SOLO) 30 else 15)
            }
            return
        }

        // Clash Squad or Lone Wolf (Best of 5 rounds -> first to 3)
        val enemyTeamAlive = combatants.any { it.teamId != 0 && it.alive }
        if (!playerTeamAlive || !enemyTeamAlive) {
            val playerWonRound = playerTeamAlive && !enemyTeamAlive
            if (playerWonRound) {
                csPlayerRoundsWon++
                csCash += 1750 + player.kills * 150
                soundEngine.play(SoundEffect.BOOYAH)
            } else {
                csEnemyRoundsWon++
                csCash += 1300 + player.kills * 100
            }

            if (csPlayerRoundsWon >= 3 || csEnemyRoundsWon >= 3) {
                val booyah = csPlayerRoundsWon >= 3
                finishMatch(booyah, if (booyah) 1 else 2, 2)
            } else {
                csRound++
                if (mode == GameMode.CS) setupClashSquadRound() else setupLoneWolfRound()
            }
        }
    }

    private fun finishMatch(booyah: Boolean, placement: Int, totalTeams: Int) {
        if (summaryEmitted) return
        summaryEmitted = true
        phase = MatchPhase.FINISHED
        if (booyah) soundEngine.play(SoundEffect.BOOYAH)

        val player = combatants.firstOrNull { it.isPlayer } ?: return
        val survivalSec = matchTimeSeconds.toInt().coerceAtLeast(1)
        val rpDelta = when {
            booyah -> 42 + player.kills * 6
            placement <= 5 -> 16 + player.kills * 4
            placement <= 12 -> 4 + player.kills * 3
            else -> (-12 + player.kills * 2).coerceAtMost(8)
        }
        val goldEarned = (if (booyah) 420 else 120) + player.kills * 35 + (totalTeams - placement) * 12
        val xpEarned = (if (booyah) 320 else 110) + player.kills * 30 + (survivalSec / 3)

        val summary = MatchSummary(
            mode = mode,
            squadType = squadType,
            characterId = profile.equippedCharacterId,
            placement = placement,
            totalTeamsOrPlayers = totalTeams,
            kills = player.kills,
            damage = player.damageDealt,
            headshots = player.headshots,
            survivalSeconds = survivalSec,
            booyah = booyah,
            rpDelta = rpDelta,
            goldEarned = goldEarned,
            xpEarned = xpEarned,
            csPlayerRounds = csPlayerRoundsWon,
            csEnemyRounds = csEnemyRoundsWon,
        )
        _hudState.value = _hudState.value.copy(phase = MatchPhase.FINISHED, summary = summary)
        onMatchFinished(summary)
    }

    fun forfeitAndExit() {
        if (phase != MatchPhase.FINISHED) {
            val livingTeams = combatants.filter { it.alive }.map { it.teamId }.distinct().size
            finishMatch(booyah = false, placement = livingTeams.coerceIn(2, 30), totalTeams = 30)
        }
    }

    private fun showBanner(text: String) {
        statusBanner = text
        statusBannerTimer = 2.6f
    }

    private fun publishSnapshot() {
        val player = combatants.firstOrNull { it.isPlayer } ?: return
        val squadmates = combatants.filter { !it.isPlayer && it.teamId == 0 }
        val nearbyLoot = if (player.alive && !player.isInPlane && player.altitude <= 0f) {
            lootItems.filter { (it.pos - player.pos).getDistance() <= 72f }.take(3)
        } else emptyList()

        _hudState.value = GameHudState(
            mode = mode,
            squadType = squadType,
            map = map,
            phase = phase,
            matchTimeSeconds = matchTimeSeconds,
            planeStart = planeStart,
            planeEnd = planeEnd,
            planePos = planePos,
            dropMarker = dropMarker,
            safeZoneCenter = safeZoneCenter,
            safeZoneRadius = safeZoneRadius,
            nextZoneCenter = nextZoneCenter,
            nextZoneRadius = nextZoneRadius,
            zonePhase = zonePhase,
            zoneCountdown = zoneCountdown.coerceAtLeast(0f),
            zoneShrinking = zoneShrinking,
            aliveCount = combatants.count { it.alive },
            squadAliveCount = combatants.count { it.teamId == 0 && it.alive },
            player = player,
            squadmates = squadmates,
            visibleCombatants = combatants.filter { it.alive && !it.isInPlane },
            lootItems = lootItems.toList(),
            nearbyLoot = nearbyLoot,
            bullets = bullets.toList(),
            glooWalls = glooWalls.toList(),
            grenades = grenades.toList(),
            airdrops = airdrops.toList(),
            redZones = redZones.toList(),
            barrels = barrels.filter { !it.exploded },
            damagePopups = damagePopups.toList(),
            explosions = explosions.toList(),
            killFeed = killFeed.toList(),
            threatPings = threatPings.toList(),
            adsActive = adsActive,
            hitmarkerTimer = hitmarkerTimer,
            hitmarkerWasHeadshot = hitmarkerHeadshot,
            csRound = csRound,
            csPlayerRoundsWon = csPlayerRoundsWon,
            csEnemyRoundsWon = csEnemyRoundsWon,
            csCash = csCash,
            csBuySecondsLeft = csBuySecondsLeft.coerceAtLeast(0f),
            statusBanner = statusBanner,
            summary = _hudState.value.summary,
        )
    }

    private companion object {
        val BOT_NAMES = listOf(
            "Viper", "Reaper", "Blaze", "Kobra", "Nova", "Titan", "Ghost",
            "Spectre", "Raptor", "Rogue", "Apex", "Fury", "Shadow", "Volt"
        )
    }
}
