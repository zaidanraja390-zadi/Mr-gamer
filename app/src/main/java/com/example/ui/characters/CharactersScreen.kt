package com.example.ui.characters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CharacterDef
import com.example.data.model.GameCatalog
import com.example.data.model.SurvivorProfile
import com.example.ui.components.CurrencyBadgeRow
import com.example.ui.components.TacticalOperatorCanvas
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.MedkitEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VictoryGold

@Composable
fun CharactersScreen(
    profile: SurvivorProfile,
    onEquip: (String) -> Unit,
    onUnlock: (String, Boolean) -> Unit,
) {
    val equippedWeapon = GameCatalog.getWeapon(profile.equippedWeaponId)
    val equippedSkin = profile.equippedSkinForWeapon(equippedWeapon.id)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("OPERATORS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text("Select active & passive combat skills", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            CurrencyBadgeRow(profile = profile)
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(GameCatalog.characters, key = { it.id }) { charDef ->
                val unlocked = profile.unlockedCharacters.contains(charDef.id)
                val equipped = profile.equippedCharacterId == charDef.id
                CharacterCard(
                    charDef = charDef,
                    weapon = equippedWeapon,
                    skin = equippedSkin,
                    unlocked = unlocked,
                    equipped = equipped,
                    canAffordGold = profile.gold >= charDef.unlockGold,
                    canAffordDiamonds = profile.diamonds >= charDef.unlockDiamonds,
                    onEquip = { onEquip(charDef.id) },
                    onUnlockGold = { onUnlock(charDef.id, false) },
                    onUnlockDiamonds = { onUnlock(charDef.id, true) },
                )
            }
        }
    }
}

@Composable
private fun CharacterCard(
    charDef: CharacterDef,
    weapon: com.example.data.model.WeaponDef,
    skin: com.example.data.model.WeaponSkinDef?,
    unlocked: Boolean,
    equipped: Boolean,
    canAffordGold: Boolean,
    canAffordDiamonds: Boolean,
    onEquip: () -> Unit,
    onUnlockGold: () -> Unit,
    onUnlockDiamonds: () -> Unit,
) {
    Surface(
        color = TacticalSlate,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, if (equipped) charDef.accentColor else SteelBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TacticalOperatorCanvas(
                    character = charDef,
                    weapon = weapon,
                    skin = skin,
                    modifier = Modifier.size(width = 88.dp, height = 128.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = charDef.codename,
                            style = MaterialTheme.typography.titleLarge,
                            color = charDef.accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                        if (equipped) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Equipped", tint = MedkitEmerald)
                        } else if (!unlocked) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = TextSecondary)
                        }
                    }
                    Text(
                        text = "${charDef.role} · Cooldown ${charDef.cooldownSeconds.toInt()}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    SkillLine(
                        icon = Icons.Filled.Bolt,
                        tint = charDef.accentColor,
                        title = "ACTIVE: ${charDef.activeSkillName}",
                        desc = charDef.activeSkillDesc,
                    )
                    SkillLine(
                        icon = Icons.Filled.Shield,
                        tint = charDef.secondaryColor,
                        title = "PASSIVE: ${charDef.passiveSkillName}",
                        desc = charDef.passiveSkillDesc,
                    )
                }
            }

            if (unlocked) {
                Button(
                    onClick = onEquip,
                    enabled = !equipped,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (equipped) ElevatedBunker else BlazeOrange,
                        contentColor = if (equipped) MedkitEmerald else ObsidianVoid,
                    ),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("equip_char_${charDef.id}"),
                ) {
                    Text(if (equipped) "EQUIPPED" else "EQUIP OPERATOR", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onUnlockGold,
                        enabled = canAffordGold,
                        colors = ButtonDefaults.buttonColors(containerColor = VictoryGold, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("unlock_gold_${charDef.id}"),
                    ) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${charDef.unlockGold}")
                    }
                    OutlinedButton(
                        onClick = onUnlockDiamonds,
                        enabled = canAffordDiamonds,
                        border = BorderStroke(1.dp, ElectricCyan),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("unlock_dia_${charDef.id}"),
                    ) {
                        Icon(Icons.Filled.Diamond, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${charDef.unlockDiamonds}", color = ElectricCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String,
    desc: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElevatedBunker, RoundedCornerShape(8.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelSmall, color = tint)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}
