package com.example.ui.lobby

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.SquadType
import com.example.data.model.SurvivorProfile
import com.example.ui.components.CurrencyBadgeRow
import com.example.ui.components.RankBadge
import com.example.ui.components.TacticalOperatorCanvas
import com.example.ui.theme.BlazeAmber
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LobbyScreen(
    profile: SurvivorProfile,
    selectedMode: GameMode,
    selectedSquad: SquadType,
    onSelectMode: (GameMode) -> Unit,
    onSelectSquad: (SquadType) -> Unit,
    onUpdateCallsign: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    onStartMatch: () -> Unit,
) {
    val character = GameCatalog.getCharacter(profile.equippedCharacterId)
    val weapon = GameCatalog.getWeapon(profile.equippedWeaponId)
    val skin = profile.equippedSkinForWeapon(weapon.id)

    var showCallsignDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_lobby_backdrop),
            contentDescription = "Command lookout overlooking Bermuda island",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xB30A0E14),
                            Color(0x880A0E14),
                            ObsidianVoid.copy(alpha = 0.96f),
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Header: Callsign, Level, Rank, Currency, Settings, Sign Out
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassPanel)
                        .border(1.dp, SteelBorder, RoundedCornerShape(10.dp))
                        .clickable { showCallsignDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("edit_callsign_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(BlazeOrange),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${profile.level}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianVoid,
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = profile.callsign,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit callsign",
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Text(
                            text = "LVL ${profile.level} · ${profile.xp} XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GlassPanel)
                            .border(1.dp, SteelBorder, CircleShape)
                            .testTag("settings_button"),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GlassPanel)
                            .border(1.dp, SteelBorder, CircleShape)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = TextSecondary)
                    }
                }
            }

            // Rank & Currency strip
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RankBadge(rankPoints = profile.rankPoints)
                CurrencyBadgeRow(profile = profile)
            }

            // Center Operator Showcase
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TacticalOperatorCanvas(
                        character = character,
                        weapon = weapon,
                        skin = skin,
                        modifier = Modifier.size(width = 135.dp, height = 195.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = character.codename,
                            style = MaterialTheme.typography.headlineMedium,
                            color = character.accentColor,
                        )
                        Text(
                            text = "${character.role} · Equipped: ${weapon.name}" +
                                if (skin != null) " (${skin.name})" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Surface(
                            color = ElevatedBunker,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, character.accentColor.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = character.accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = character.activeSkillName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = character.accentColor,
                                    )
                                    Text(
                                        text = character.activeSkillDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mode Selection Cards
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "COMBAT MODE",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Surface(
                            color = if (active) BlazeOrange.copy(alpha = 0.2f) else TacticalSlate.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, if (active) BlazeOrange else SteelBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectMode(mode) }
                                .testTag("mode_card_${mode.code}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) BlazeAmber else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }

                // Squad Size selector (for Battle Royale)
                if (selectedMode == GameMode.BR) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "TEAM:",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        SquadType.entries.forEach { squad ->
                            val selected = squad == selectedSquad
                            Surface(
                                color = if (selected) ElectricCyan else ElevatedBunker,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { onSelectSquad(squad) }
                                    .testTag("squad_chip_${squad.code}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = squad.label.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianVoid else TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // START / DEPLOY CTA
            Button(
                onClick = onStartMatch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlazeOrange,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .height(58.dp)
                    .testTag("start_match_button"),
            ) {
                Icon(Icons.Filled.FlightTakeoff, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "DEPLOY · ${selectedMode.title.uppercase()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showCallsignDialog) {
        var draft by remember { mutableStateOf(profile.callsign) }
        AlertDialog(
            onDismissRequest = { showCallsignDialog = false },
            containerColor = TacticalSlate,
            title = { Text("UPDATE CALLSIGN", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 20) draft = it },
                    label = { Text("Survivor Callsign (3-20 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("callsign_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCallsign(draft)
                        showCallsignDialog = false
                    },
                    enabled = draft.trim().length in 3..20,
                    colors = ButtonDefaults.buttonColors(containerColor = BlazeOrange, contentColor = ObsidianVoid),
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCallsignDialog = false }) {
                    Text("CANCEL", color = TextSecondary)
                }
            },
        )
    }
}
