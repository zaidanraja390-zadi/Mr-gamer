package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Paragliding
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.GameSoundEngine
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.SquadType
import com.example.data.model.SurvivorProfile
import com.example.data.prefs.GameSettings
import com.example.game.BattleRoyaleEngine
import com.example.game.GameHudState
import com.example.game.MatchPhase
import com.example.game.MatchSummary
import com.example.ui.theme.BlazeAmber
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.MedkitEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShieldBlue
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VictoryGold
import kotlin.math.roundToInt

@Composable
fun BattleArenaScreen(
    mode: GameMode,
    squadType: SquadType,
    profile: SurvivorProfile,
    settings: GameSettings,
    onMatchCompleted: (MatchSummary) -> Unit,
    onExitToLobby: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val soundEngine = remember { GameSoundEngine() }
    val engine = remember(mode, squadType) {
        BattleRoyaleEngine(
            mode = mode,
            squadType = squadType,
            profile = profile,
            settings = settings,
            soundEngine = soundEngine,
            onMatchFinished = onMatchCompleted,
        )
    }

    LaunchedEffect(engine) {
        engine.start(scope)
    }
    DisposableEffect(engine) {
        onDispose {
            engine.stop()
            soundEngine.shutdown()
        }
    }

    val state by engine.hudState.collectAsStateWithLifecycle()
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler {
        if (state.phase == MatchPhase.FINISHED) {
            onExitToLobby()
        } else {
            showExitConfirm = true
        }
    }

    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // World Tactical Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.phase == MatchPhase.PLANE_DROP) {
                    if (state.phase == MatchPhase.PLANE_DROP) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val worldTap = state.planePos + (down.position - center) / 0.45f
                            engine.setDropMarker(worldTap)
                        }
                    }
                }
        ) {
            drawBattleWorld(state, textMeasurer)
        }

        // Top HUD (Minimap, Killfeed, Match Info, Squad HP, Exit)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Top-Left: Minimap + Killfeed
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawTacticalMinimap(state)
                        }
                    }
                    state.killFeed.take(3).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (entry.involvesPlayer) BlazeOrange.copy(alpha = 0.85f)
                                    else Color(0xB310151C)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${entry.killerName} [${entry.weaponName}] ${entry.victimName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.involvesPlayer) ObsidianVoid else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Top-Center: Alive / Kills / Zone Timer or CS Scoreboard
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        color = GlassPanel,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (state.mode == GameMode.BR) {
                                StatChip("ALIVE", "${state.aliveCount}", BlazeAmber)
                                StatChip("KILLS", "${state.player.kills}", CrimsonDanger)
                                StatChip(
                                    if (state.zoneShrinking) "SHRINK" else "ZONE ${state.zonePhase}",
                                    "${state.zoneCountdown.roundToInt()}s",
                                    if (state.zoneShrinking) CrimsonDanger else ElectricCyan,
                                )
                            } else {
                                StatChip("YOU", "${state.csPlayerRoundsWon}", ElectricCyan)
                                StatChip("RND ${state.csRound}", "${state.csPlayerRoundsWon}-${state.csEnemyRoundsWon}", VictoryGold)
                                StatChip("ENEMY", "${state.csEnemyRoundsWon}", CrimsonDanger)
                                StatChip("KILLS", "${state.player.kills}", BlazeAmber)
                            }
                        }
                    }

                    AnimatedVisibility(visible = state.statusBanner != null) {
                        Surface(
                            color = BlazeOrange.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Text(
                                text = state.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianVoid,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                // Top-Right: Exit + Squad HP
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { showExitConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GlassPanel)
                            .border(1.dp, SteelBorder, CircleShape)
                            .testTag("exit_match_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Leave match",
                            tint = TextPrimary,
                        )
                    }
                    state.squadmates.forEach { ally ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(GlassPanel)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(ally.name, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ElevatedBunker)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((ally.hp / ally.maxHp).coerceIn(0f, 1f))
                                        .height(5.dp)
                                        .background(
                                            when {
                                                !ally.alive -> Color.Gray
                                                ally.knockedDown -> BlazeOrange
                                                else -> MedkitEmerald
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Plane Drop / Parachute Overlay CTA
        if (state.phase == MatchPhase.PLANE_DROP || state.phase == MatchPhase.PARACHUTING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 80.dp),
            ) {
                if (state.phase == MatchPhase.PLANE_DROP) {
                    Button(
                        onClick = { engine.ejectFromPlane() },
                        colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange, contentColor = ObsidianVoid),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("eject_plane_button"),
                    ) {
                        Icon(Icons.Filled.FlightTakeoff, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("EJECT & SKYDIVE", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Surface(
                        color = GlassPanel,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "ALT ${state.player.altitude.roundToInt()}m",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan,
                            )
                            Button(
                                onClick = { engine.toggleParachute() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.player.parachuteOpen) ElevatedBunker else BlazeOrange,
                                    contentColor = if (state.player.parachuteOpen) TextPrimary else ObsidianVoid,
                                ),
                                modifier = Modifier.testTag("toggle_chute_button"),
                            ) {
                                Icon(Icons.Filled.Paragliding, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.player.parachuteOpen) "CHUTE OPEN" else "OPEN CHUTE")
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls & HUD
        if (state.phase != MatchPhase.FINISHED && state.phase != MatchPhase.CS_BUY_PHASE) {
            BottomCombatHud(
                state = state,
                engine = engine,
                sensitivity = settings.sensitivity,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        // Clash Squad Buy Shop Overlay
        if (state.phase == MatchPhase.CS_BUY_PHASE) {
            ClashSquadBuyOverlay(
                state = state,
                onBuy = { engine.buyCsItem(it) },
                onReady = { engine.startCsRoundNow() },
            )
        }

        // BOOYAH! / Match Result Overlay
        if (state.phase == MatchPhase.FINISHED && state.summary != null) {
            MatchResultOverlay(
                summary = state.summary!!,
                onExitToLobby = onExitToLobby,
            )
        }

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                containerColor = TacticalSlate,
                title = { Text("LEAVE MATCH?", color = TextPrimary) },
                text = {
                    Text(
                        "Leaving now will record your current survival placement and stats.",
                        color = TextSecondary,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitConfirm = false
                            engine.forfeitAndExit()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger),
                    ) {
                        Text("FORFEIT & EXIT")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }) {
                        Text("STAY", color = ElectricCyan)
                    }
                },
            )
        }
    }
}

@Composable
private fun BottomCombatHud(
    state: GameHudState,
    engine: BattleRoyaleEngine,
    sensitivity: Float,
    modifier: Modifier = Modifier,
) {
    val player = state.player
    val charDef = GameCatalog.getCharacter(player.characterId)
    val weaponInst = player.currentWeapon()
    val weaponDef = weaponInst?.let { GameCatalog.getWeapon(it.weaponId) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Quick-Loot bar when standing over items
        if (state.nearbyLoot.isNotEmpty() && state.phase == MatchPhase.COMBAT) {
            Row(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.nearbyLoot.forEach { loot ->
                    Surface(
                        color = GlassPanel,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, loot.rarity.color),
                        modifier = Modifier
                            .clickable { engine.pickUpLootItem(loot.id) }
                            .testTag("loot_chip_${loot.id}"),
                    ) {
                        Text(
                            text = "+ ${loot.displayName()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = loot.rarity.color,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Channeling progress bar (Medkit / Reload / Revive)
        if (player.medkitChannelRemaining > 0f || player.isReloading || player.reviveProgress > 0f) {
            val (label, progress, color) = when {
                player.reviveProgress > 0f -> Triple("REVIVING...", player.reviveProgress, ElectricCyan)
                player.medkitChannelRemaining > 0f -> Triple("HEALING...", 1f - player.medkitChannelRemaining / 1.75f, MedkitEmerald)
                else -> Triple("RELOADING...", 1f - (player.reloadRemaining / (weaponDef?.reloadSeconds ?: 1.5f)).coerceIn(0f, 1f), BlazeAmber)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(180.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(GlassPanel)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = color)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = color,
                    trackColor = ElevatedBunker,
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // LEFT CLUSTER: Medkit / Gloo / Grenade + Movement Joystick
            Column(
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalActionButton(
                        icon = Icons.Filled.LocalHospital,
                        label = "${player.medkits}",
                        contentDesc = "Use Medkit",
                        accent = MedkitEmerald,
                        enabled = player.medkits > 0 && player.hp < player.maxHp,
                        testTag = "medkit_button",
                        onClick = { engine.triggerMedkit() },
                    )
                    TacticalActionButton(
                        icon = Icons.Filled.Shield,
                        label = "${player.glooWalls}",
                        contentDesc = "Deploy Gloo Wall",
                        accent = ElectricCyan,
                        enabled = player.glooWalls > 0,
                        testTag = "gloo_wall_button",
                        onClick = { engine.deployGlooWall() },
                    )
                    TacticalActionButton(
                        icon = Icons.Filled.Whatshot,
                        label = "${player.grenades}",
                        contentDesc = "Throw Frag Grenade",
                        accent = CrimsonDanger,
                        enabled = player.grenades > 0,
                        testTag = "grenade_button",
                        onClick = { engine.throwGrenade() },
                    )
                }

                VirtualJoystick(
                    sizeDp = 112.dp,
                    accentColor = ElectricCyan,
                    sensitivity = sensitivity,
                    testTag = "move_joystick",
                    onVectorChanged = { engine.moveStick = it },
                )
            }

            // CENTER CLUSTER: Weapon Slots + HP/EP + Armor Status
            Column(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Weapon Slot Switchers
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeaponSlotPill(
                        label = player.primary1?.let { GameCatalog.getWeapon(it.weaponId).name } ?: "EMPTY",
                        ammo = player.primary1?.ammoInMag,
                        selected = player.activeSlot == 0,
                        onClick = { engine.switchWeaponSlot(0) },
                    )
                    WeaponSlotPill(
                        label = player.primary2?.let { GameCatalog.getWeapon(it.weaponId).name } ?: "EMPTY",
                        ammo = player.primary2?.ammoInMag,
                        selected = player.activeSlot == 1,
                        onClick = { engine.switchWeaponSlot(1) },
                    )
                    WeaponSlotPill(
                        label = "DEAGLE",
                        ammo = player.sidearm?.ammoInMag,
                        selected = player.activeSlot == 2,
                        onClick = { engine.switchWeaponSlot(2) },
                    )
                }

                // HP & EP & Armor Card
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "HP ${player.hp.roundToInt()}/${player.maxHp.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (player.hp < 60f) CrimsonDanger else TextPrimary,
                            )
                            Text(
                                text = "V${player.vestLevel} H${player.helmetLevel} · AMMO ${player.reserveAmmo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (player.hp / player.maxHp).coerceIn(0f, 1f) },
                            color = if (player.knockedDown) BlazeOrange else if (player.hp < 60f) CrimsonDanger else MedkitEmerald,
                            trackColor = ElevatedBunker,
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        )
                        if (player.ep > 0f) {
                            LinearProgressIndicator(
                                progress = { (player.ep / 200f).coerceIn(0f, 1f) },
                                color = BlazeAmber,
                                trackColor = ElevatedBunker,
                                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }

            // RIGHT CLUSTER: Skill, ADS, Reload, Crouch + Aim/Fire Joystick + Fire Trigger
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Character Active Skill
                    val skillReady = player.skillCooldown <= 0f
                    TacticalActionButton(
                        icon = Icons.Filled.Bolt,
                        label = if (skillReady) "SKILL" else "${player.skillCooldown.roundToInt()}s",
                        contentDesc = "Activate ${charDef.activeSkillName}",
                        accent = charDef.accentColor,
                        enabled = skillReady,
                        testTag = "active_skill_button",
                        onClick = { engine.activateCharacterSkill() },
                    )
                    TacticalActionButton(
                        icon = Icons.Filled.CenterFocusStrong,
                        label = "${player.scopeLevel}x",
                        contentDesc = "Toggle Scope ADS",
                        accent = if (state.adsActive) BlazeOrange else TextSecondary,
                        enabled = true,
                        testTag = "ads_scope_button",
                        onClick = { engine.toggleAds() },
                    )
                    TacticalActionButton(
                        icon = Icons.Filled.Refresh,
                        label = weaponInst?.ammoInMag?.toString() ?: "0",
                        contentDesc = "Reload Weapon",
                        accent = BlazeAmber,
                        enabled = true,
                        testTag = "reload_button",
                        onClick = { engine.triggerReload() },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Dedicated Hold-to-Fire button (auto-aims with Aim Assist)
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(BlazeOrange.copy(alpha = 0.88f))
                            .border(2.dp, VictoryGold, CircleShape)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    engine.manualFireHeld = true
                                    try {
                                        do {
                                            val ev = awaitPointerEvent()
                                        } while (ev.changes.any { it.pressed })
                                    } finally {
                                        engine.manualFireHeld = false
                                    }
                                }
                            }
                            .testTag("fire_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GpsFixed,
                            contentDescription = "Fire Weapon",
                            tint = ObsidianVoid,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    // Twin-stick Aim & Fire Joystick
                    VirtualJoystick(
                        sizeDp = 112.dp,
                        accentColor = BlazeOrange,
                        sensitivity = sensitivity,
                        testTag = "aim_joystick",
                        onVectorChanged = { engine.aimStick = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeaponSlotPill(
    label: String,
    ammo: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) BlazeOrange.copy(alpha = 0.24f) else GlassPanel,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) BlazeOrange else SteelBorder,
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .height(34.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) BlazeAmber else TextSecondary,
                maxLines = 1,
            )
            if (ammo != null) {
                Text(
                    text = "$ammo",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun TacticalActionButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    accent: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(if (enabled) GlassPanel else Color(0x8810151C))
            .border(1.5.dp, if (enabled) accent else SteelBorder, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (enabled) accent else TextSecondary.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.45f),
        )
    }
}

@Composable
private fun VirtualJoystick(
    sizeDp: Dp,
    accentColor: Color,
    sensitivity: Float,
    testTag: String,
    onVectorChanged: (Offset) -> Unit,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .testTag(testTag)
            .pointerInput(sensitivity) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.width * 0.42f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var currentPos = down.position
                    var active = true
                    while (active) {
                        val raw = (currentPos - center) * sensitivity
                        val dist = raw.getDistance()
                        val clamped = if (dist > maxRadius && dist > 0.01f) raw * (maxRadius / dist) else raw
                        knobOffset = clamped
                        onVectorChanged(Offset(clamped.x / maxRadius, clamped.y / maxRadius))
                        val event = awaitPointerEvent()
                        val tracked = event.changes.firstOrNull { it.id == down.id }
                        if (tracked != null && tracked.pressed) {
                            currentPos = tracked.position
                        } else {
                            active = false
                        }
                    }
                    knobOffset = Offset.Zero
                    onVectorChanged(Offset.Zero)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
                color = Color(0x88101822),
                radius = r - 2f,
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.55f),
                radius = r - 2f,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.25f),
                radius = r * 0.42f,
                style = Stroke(width = 1.5f),
            )
            drawCircle(
                color = accentColor,
                radius = r * 0.34f,
                center = center + knobOffset,
            )
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ClashSquadBuyOverlay(
    state: GameHudState,
    onBuy: (String) -> Unit,
    onReady: () -> Unit,
) {
    val shopWeapons = GameCatalog.weapons.filter { it.id != "deagle" }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC0A0E14))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = TacticalSlate,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, BlazeOrange),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "CLASH SQUAD ARMORY · ROUND ${state.csRound}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Cash: $${state.csCash} · Starts in ${state.csBuySecondsLeft.roundToInt()}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = VictoryGold,
                        )
                    }
                    Button(
                        onClick = onReady,
                        colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange, contentColor = ObsidianVoid),
                    ) {
                        Text("READY")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onBuy("VEST_2") },
                        enabled = state.csCash >= 500 && state.player.vestLevel < 2,
                    ) {
                        Text("Lv.2 Armor $500")
                    }
                    OutlinedButton(
                        onClick = { onBuy("GLOO") },
                        enabled = state.csCash >= 300,
                    ) {
                        Text("Gloo Wall $300")
                    }
                    OutlinedButton(
                        onClick = { onBuy("MEDKIT") },
                        enabled = state.csCash >= 250,
                    ) {
                        Text("Medkit $250")
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(shopWeapons) { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElevatedBunker)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(w.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "${w.category.label} · DMG ${w.damage}${if (w.pellets > 1) "x${w.pellets}" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                            Button(
                                onClick = { onBuy(w.id) },
                                enabled = state.csCash >= w.csCost,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianVoid),
                            ) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("$${w.csCost}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchResultOverlay(
    summary: MatchSummary,
    onExitToLobby: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD080B10))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = TacticalSlate,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(
                2.dp,
                if (summary.booyah) VictoryGold else SteelBorder,
            ),
            modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (summary.booyah) "BOOYAH!" else "ELIMINATED · #${summary.placement}",
                    style = MaterialTheme.typography.displayMedium,
                    color = if (summary.booyah) VictoryGold else BlazeOrange,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (summary.mode == GameMode.BR) {
                        "${summary.mode.title} (${summary.squadType.label}) · Rank #${summary.placement}/${summary.totalTeamsOrPlayers}"
                    } else {
                        "${summary.mode.title} · Final Score ${summary.csPlayerRounds} - ${summary.csEnemyRounds}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ResultStatBox("KILLS", "${summary.kills}", CrimsonDanger)
                    ResultStatBox("DAMAGE", "${summary.damage}", BlazeAmber)
                    ResultStatBox("HEADSHOTS", "${summary.headshots}", ElectricCyan)
                    ResultStatBox("SURVIVED", "${summary.survivalSeconds}s", TextPrimary)
                }

                Surface(
                    color = ElevatedBunker,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        ResultStatBox(
                            "RANK RP",
                            "${if (summary.rpDelta >= 0) "+" else ""}${summary.rpDelta}",
                            if (summary.rpDelta >= 0) MedkitEmerald else CrimsonDanger,
                        )
                        ResultStatBox("GOLD", "+${summary.goldEarned}", VictoryGold)
                        ResultStatBox("PASS XP", "+${summary.xpEarned}", ElectricCyan)
                    }
                }

                Button(
                    onClick = onExitToLobby,
                    colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("return_to_lobby_button"),
                ) {
                    Text("RETURN TO LOBBY", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ResultStatBox(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
    }
}
