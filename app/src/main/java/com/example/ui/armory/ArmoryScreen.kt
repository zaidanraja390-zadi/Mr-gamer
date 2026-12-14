package com.example.ui.armory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.SurvivorProfile
import com.example.data.model.WeaponCategory
import com.example.data.model.WeaponDef
import com.example.ui.components.CurrencyBadgeRow
import com.example.ui.components.WeaponSilhouetteCanvas
import com.example.ui.theme.BlazeAmber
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
fun ArmoryScreen(
    profile: SurvivorProfile,
    onEquipWeaponSkin: (String, String?) -> Unit,
    onUnlockSkin: (String, Boolean) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    val weapons = remember(selectedCategory) {
        if (selectedCategory == null) GameCatalog.weapons
        else GameCatalog.weapons.filter { it.category == selectedCategory }
    }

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
                Text("ARMORY", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text("Weapon stats & reactive skin perks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            CurrencyBadgeRow(profile = profile)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryChip("ALL", selectedCategory == null) { selectedCategory = null }
            WeaponCategory.entries.forEach { cat ->
                CategoryChip(cat.label.uppercase(), selectedCategory == cat) { selectedCategory = cat }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(weapons, key = { it.id }) { weapon ->
                val skinDef = GameCatalog.weaponSkins.firstOrNull { it.weaponId == weapon.id }
                val skinUnlocked = skinDef != null && profile.unlockedSkins.contains(skinDef.id)
                val isEquippedLobby = profile.equippedWeaponId == weapon.id
                val isSkinEquipped = skinDef != null && profile.equippedSkins.contains("${weapon.id}:${skinDef.id}")
                val accent = if (skinDef != null && (skinUnlocked || isSkinEquipped)) skinDef.accentColor else weapon.baseColor

                WeaponCard(
                    weapon = weapon,
                    skin = skinDef,
                    accent = accent,
                    skinUnlocked = skinUnlocked,
                    isEquippedLobby = isEquippedLobby,
                    isSkinEquipped = isSkinEquipped,
                    canAffordGold = skinDef != null && profile.gold >= skinDef.unlockGold,
                    canAffordDiamonds = skinDef != null && profile.diamonds >= skinDef.unlockDiamonds,
                    onEquip = { onEquipWeaponSkin(weapon.id, if (skinUnlocked) skinDef?.id else null) },
                    onUnlockGold = { if (skinDef != null) onUnlockSkin(skinDef.id, false) },
                    onUnlockDiamonds = { if (skinDef != null) onUnlockSkin(skinDef.id, true) },
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) BlazeOrange else ElevatedBunker,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .height(38.dp)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianVoid else TextPrimary,
            )
        }
    }
}

@Composable
private fun WeaponCard(
    weapon: WeaponDef,
    skin: com.example.data.model.WeaponSkinDef?,
    accent: Color,
    skinUnlocked: Boolean,
    isEquippedLobby: Boolean,
    isSkinEquipped: Boolean,
    canAffordGold: Boolean,
    canAffordDiamonds: Boolean,
    onEquip: () -> Unit,
    onUnlockGold: () -> Unit,
    onUnlockDiamonds: () -> Unit,
) {
    Surface(
        color = TacticalSlate,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, if (isEquippedLobby) accent else SteelBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = weapon.name + if (weapon.airdropOnly) " · AIRDROP" else "",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = weapon.category.label + if (skin != null) " · ${skin.name}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = skin?.rarity?.color ?: TextSecondary,
                    )
                }
                WeaponSilhouetteCanvas(
                    weapon = weapon,
                    accentColor = accent,
                    modifier = Modifier.size(width = 130.dp, height = 54.dp),
                )
            }

            if (skin != null) {
                Surface(
                    color = ElevatedBunker,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, skin.rarity.color.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "SKIN PERK: ${skin.perkLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = skin.rarity.color,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBar("DMG", (weapon.damage * weapon.pellets) / 150f, BlazeOrange, Modifier.weight(1f))
                StatBar("RATE", weapon.fireRate / 14f, ElectricCyan, Modifier.weight(1f))
                StatBar("RNG", weapon.range / 950f, BlazeAmber, Modifier.weight(1f))
                StatBar("MAG", weapon.magSize / 35f, MedkitEmerald, Modifier.weight(1f))
            }

            if (skin == null || skinUnlocked) {
                Button(
                    onClick = onEquip,
                    enabled = !(isEquippedLobby && (skin == null || isSkinEquipped)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEquippedLobby) ElevatedBunker else BlazeOrange,
                        contentColor = if (isEquippedLobby) MedkitEmerald else ObsidianVoid,
                    ),
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("equip_weapon_${weapon.id}"),
                ) {
                    Text(
                        text = if (isEquippedLobby) "EQUIPPED IN LOBBY" else "EQUIP SHOWCASE & SKIN",
                        style = MaterialTheme.typography.labelLarge,
                    )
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
                        modifier = Modifier.weight(1f).height(44.dp).testTag("unlock_skin_gold_${skin.id}"),
                    ) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${skin.unlockGold}")
                    }
                    OutlinedButton(
                        onClick = onUnlockDiamonds,
                        enabled = canAffordDiamonds,
                        border = BorderStroke(1.dp, ElectricCyan),
                        modifier = Modifier.weight(1f).height(44.dp).testTag("unlock_skin_dia_${skin.id}"),
                    ) {
                        Icon(Icons.Filled.Diamond, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${skin.unlockDiamonds}", color = ElectricCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.08f, 1f) },
            color = color,
            trackColor = ElevatedBunker,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        )
    }
}
