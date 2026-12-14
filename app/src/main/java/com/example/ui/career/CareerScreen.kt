package com.example.ui.career

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.MatchRecord
import com.example.data.model.PassTierDef
import com.example.data.model.SurvivorProfile
import com.example.ui.components.RankBadge
import com.example.ui.theme.BlazeAmber
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.MedkitEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VictoryGold
import com.example.ui.viewmodel.UiState

@Composable
fun CareerScreen(
    profile: SurvivorProfile,
    matchesState: UiState<List<MatchRecord>>,
    onClaimPassTier: (Int) -> Unit,
) {
    val kdRatio = if (profile.totalMatches > 0L) {
        val deaths = (profile.totalMatches - profile.totalBooyahs).coerceAtLeast(1L)
        String.format("%.2f", profile.totalKills.toDouble() / deaths.toDouble())
    } else "0.00"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("CAREER & PASS", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Survivor Pass progression & match logs", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                RankBadge(rankPoints = profile.rankPoints)
            }
        }

        // Career Stats Summary Card
        item {
            Surface(
                color = TacticalSlate,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SteelBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LIFETIME COMBAT STATS", style = MaterialTheme.typography.labelLarge, color = BlazeAmber)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        CareerStatCell("MATCHES", "${profile.totalMatches}", TextPrimary)
                        CareerStatCell("BOOYAHS", "${profile.totalBooyahs}", VictoryGold)
                        CareerStatCell("KILLS", "${profile.totalKills}", CrimsonDanger)
                        CareerStatCell("K/D RATIO", kdRatio, ElectricCyan)
                    }
                }
            }
        }

        // Survivor Pass Horizontal Track
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SURVIVOR PASS · ${profile.xp} XP", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Text("LVL ${profile.level}", style = MaterialTheme.typography.labelSmall, color = BlazeOrange)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(GameCatalog.passTiers, key = { it.tier }) { tier ->
                        val unlocked = profile.xp >= tier.requiredXp
                        val claimed = profile.claimedPassTiers.contains(tier.tier.toLong())
                        PassTierCard(
                            tier = tier,
                            currentXp = profile.xp,
                            unlocked = unlocked,
                            claimed = claimed,
                            onClaim = { onClaimPassTier(tier.tier) },
                        )
                    }
                }
            }
        }

        item {
            Text("RECENT MATCHES", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        }

        when (matchesState) {
            UiState.Loading -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(color = BlazeOrange)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = TacticalSlate,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CrimsonDanger),
                    ) {
                        Text(
                            text = matchesState.message,
                            color = CrimsonDanger,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (matchesState.data.isEmpty()) {
                    item {
                        Surface(
                            color = TacticalSlate,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MilitaryTech,
                                    contentDescription = null,
                                    tint = BlazeAmber,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text("NO DEPLOYMENTS YET", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "Drop into Bermuda, Clash Squad, or Lone Wolf to record your first match.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(matchesState.data, key = { it.id }) { match ->
                        MatchHistoryCard(match)
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerStatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PassTierCard(
    tier: PassTierDef,
    currentXp: Long,
    unlocked: Boolean,
    claimed: Boolean,
    onClaim: () -> Unit,
) {
    val rewardText = buildString {
        if (tier.rewardGold > 0) append("+${tier.rewardGold} Gold ")
        if (tier.rewardDiamonds > 0) append("+${tier.rewardDiamonds} Dia ")
        if (tier.rewardSkinId != null) append(GameCatalog.getSkin(tier.rewardSkinId)?.name ?: "Skin")
    }.trim()

    Surface(
        color = TacticalSlate,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (claimed) MedkitEmerald else if (unlocked) VictoryGold else SteelBorder),
        modifier = Modifier.width(178.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("TIER ${tier.tier}", style = MaterialTheme.typography.labelSmall, color = BlazeAmber)
                Text("${tier.requiredXp} XP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Text(tier.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
            Text(rewardText, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan, maxLines = 1)
            LinearProgressIndicator(
                progress = { (currentXp.toFloat() / tier.requiredXp.toFloat()).coerceIn(0f, 1f) },
                color = if (unlocked) VictoryGold else BlazeOrange,
                trackColor = ElevatedBunker,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            )
            Button(
                onClick = onClaim,
                enabled = unlocked && !claimed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (claimed) ElevatedBunker else VictoryGold,
                    contentColor = if (claimed) MedkitEmerald else ObsidianVoid,
                ),
                modifier = Modifier.fillMaxWidth().height(40.dp).testTag("claim_tier_${tier.tier}"),
            ) {
                Text(
                    text = if (claimed) "CLAIMED" else if (unlocked) "CLAIM" else "LOCKED",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun MatchHistoryCard(match: MatchRecord) {
    val charDef = GameCatalog.getCharacter(match.characterId)
    Surface(
        color = TacticalSlate,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (match.booyah) VictoryGold else SteelBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = if (match.booyah) VictoryGold else TextSecondary,
                    modifier = Modifier.size(26.dp),
                )
                Column {
                    Text(
                        text = if (match.booyah) "BOOYAH! #1 · ${match.mode}" else "RANK #${match.placement} · ${match.mode}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (match.booyah) VictoryGold else TextPrimary,
                    )
                    Text(
                        text = "${charDef.codename} · ${match.kills} Kills · ${match.damage} DMG",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (match.rpDelta >= 0) "+" else ""}${match.rpDelta} RP",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (match.rpDelta >= 0) MedkitEmerald else CrimsonDanger,
                )
                Text(
                    text = "+${match.goldEarned} G",
                    style = MaterialTheme.typography.labelSmall,
                    color = VictoryGold,
                )
            }
        }
    }
}
