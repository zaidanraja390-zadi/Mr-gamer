package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CharacterDef
import com.example.data.model.GameCatalog
import com.example.data.model.SurvivorProfile
import com.example.data.model.WeaponCategory
import com.example.data.model.WeaponDef
import com.example.data.model.WeaponSkinDef
import com.example.data.prefs.GameSettings
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VictoryGold
import kotlin.math.sin

@Composable
fun CurrencyBadgeRow(profile: SurvivorProfile, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CurrencyPill(
            icon = Icons.Filled.MonetizationOn,
            tint = VictoryGold,
            value = profile.gold.toString(),
        )
        CurrencyPill(
            icon = Icons.Filled.Diamond,
            tint = ElectricCyan,
            value = profile.diamonds.toString(),
        )
    }
}

@Composable
private fun CurrencyPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(TacticalSlate.copy(alpha = 0.9f))
            .border(1.dp, SteelBorder, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
        )
    }
}

@Composable
fun RankBadge(rankPoints: Long, modifier: Modifier = Modifier) {
    val tier = GameCatalog.getRankForRp(rankPoints)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tier.color.copy(alpha = 0.16f))
            .border(1.dp, tier.color.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Shield, contentDescription = null, tint = tier.color, modifier = Modifier.size(15.dp))
        Text(
            text = "${tier.name.uppercase()} · $rankPoints RP",
            style = MaterialTheme.typography.labelSmall,
            color = tier.color,
        )
    }
}

@Composable
fun TacticalOperatorCanvas(
    character: CharacterDef,
    weapon: WeaponDef,
    skin: WeaponSkinDef?,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "operator_breathe")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bob = sin(pulse) * (h * 0.014f)
        val cx = w * 0.5f

        // Hologram pedestal glow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(character.accentColor.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(cx, h * 0.88f),
                radius = w * 0.36f,
            ),
            topLeft = Offset(cx - w * 0.36f, h * 0.78f),
            size = Size(w * 0.72f, h * 0.18f),
        )
        drawOval(
            color = character.secondaryColor.copy(alpha = 0.65f),
            topLeft = Offset(cx - w * 0.25f, h * 0.84f),
            size = Size(w * 0.50f, h * 0.07f),
            style = Stroke(width = 2.5f),
        )

        // Tactical Legs
        val legColor = Color(0xFF1E2633)
        drawRoundRect(
            color = legColor,
            topLeft = Offset(cx - w * 0.13f, h * 0.56f + bob * 0.4f),
            size = Size(w * 0.10f, h * 0.29f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = legColor,
            topLeft = Offset(cx + w * 0.03f, h * 0.56f + bob * 0.4f),
            size = Size(w * 0.10f, h * 0.29f),
            cornerRadius = CornerRadius(12f, 12f),
        )

        // Armored Torso & Vest
        val torsoPath = Path().apply {
            moveTo(cx - w * 0.16f, h * 0.32f + bob)
            lineTo(cx + w * 0.16f, h * 0.32f + bob)
            lineTo(cx + w * 0.13f, h * 0.58f + bob)
            lineTo(cx - w * 0.13f, h * 0.58f + bob)
            close()
        }
        drawPath(
            path = torsoPath,
            brush = Brush.verticalGradient(
                listOf(Color(0xFF283344), Color(0xFF171E29))
            ),
        )
        // Tactical Chest Plate & Accent Stripes
        drawRoundRect(
            color = character.accentColor,
            topLeft = Offset(cx - w * 0.09f, h * 0.36f + bob),
            size = Size(w * 0.18f, h * 0.035f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
            color = character.secondaryColor.copy(alpha = 0.8f),
            topLeft = Offset(cx - w * 0.06f, h * 0.43f + bob),
            size = Size(w * 0.12f, h * 0.09f),
            cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(width = 3f),
        )

        // Helmet / Head + Visor
        val headY = h * 0.21f + bob
        drawCircle(
            color = Color(0xFF232D3D),
            radius = w * 0.105f,
            center = Offset(cx, headY),
        )
        // Glowing Tactical Visor
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(character.accentColor, character.secondaryColor)),
            topLeft = Offset(cx - w * 0.075f, headY - h * 0.015f),
            size = Size(w * 0.15f, h * 0.042f),
            cornerRadius = CornerRadius(10f, 10f),
        )

        // Equipped Weapon held across torso
        val gunColor = skin?.accentColor ?: weapon.baseColor
        val gunY = h * 0.45f + bob
        drawLine(
            color = Color(0xFF0E131B),
            start = Offset(cx - w * 0.19f, gunY + 6f),
            end = Offset(cx + w * 0.27f, gunY - 12f),
            strokeWidth = 14f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = gunColor,
            start = Offset(cx - w * 0.14f, gunY + 4f),
            end = Offset(cx + w * 0.22f, gunY - 10f),
            strokeWidth = 8f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun WeaponSilhouetteCanvas(
    weapon: WeaponDef,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.52f
        val bodyColor = Color(0xFF2B3647)

        when (weapon.category) {
            WeaponCategory.SNIPER -> {
                // Long barrel + scope
                drawLine(accentColor, Offset(w * 0.15f, cy), Offset(w * 0.92f, cy), strokeWidth = 7f, cap = StrokeCap.Round)
                drawRoundRect(bodyColor, Offset(w * 0.18f, cy - 10f), Size(w * 0.44f, 18f), CornerRadius(6f, 6f))
                drawRoundRect(accentColor, Offset(w * 0.34f, cy - 24f), Size(w * 0.22f, 10f), CornerRadius(5f, 5f))
                drawLine(bodyColor, Offset(w * 0.08f, cy + 8f), Offset(w * 0.22f, cy + 2f), strokeWidth = 12f, cap = StrokeCap.Round)
            }
            WeaponCategory.SHOTGUN -> {
                drawLine(accentColor, Offset(w * 0.25f, cy - 4f), Offset(w * 0.85f, cy - 4f), strokeWidth = 9f, cap = StrokeCap.Round)
                drawLine(bodyColor, Offset(w * 0.25f, cy + 6f), Offset(w * 0.78f, cy + 6f), strokeWidth = 8f, cap = StrokeCap.Round)
                drawLine(accentColor, Offset(w * 0.10f, cy + 12f), Offset(w * 0.30f, cy + 2f), strokeWidth = 12f, cap = StrokeCap.Round)
            }
            WeaponCategory.PISTOL -> {
                drawRoundRect(accentColor, Offset(w * 0.32f, cy - 12f), Size(w * 0.40f, 14f), CornerRadius(4f, 4f))
                drawRoundRect(bodyColor, Offset(w * 0.30f, cy + 2f), Size(w * 0.12f, 22f), CornerRadius(4f, 4f))
            }
            WeaponCategory.SMG -> {
                drawRoundRect(bodyColor, Offset(w * 0.22f, cy - 10f), Size(w * 0.45f, 18f), CornerRadius(6f, 6f))
                drawLine(accentColor, Offset(w * 0.65f, cy - 2f), Offset(w * 0.84f, cy - 2f), strokeWidth = 7f, cap = StrokeCap.Round)
                drawRoundRect(accentColor, Offset(w * 0.45f, cy + 8f), Size(w * 0.08f, 22f), CornerRadius(3f, 3f))
            }
            WeaponCategory.AR -> {
                drawRoundRect(bodyColor, Offset(w * 0.22f, cy - 10f), Size(w * 0.46f, 18f), CornerRadius(6f, 6f))
                drawLine(accentColor, Offset(w * 0.24f, cy - 2f), Offset(w * 0.88f, cy - 2f), strokeWidth = 7f, cap = StrokeCap.Round)
                drawLine(bodyColor, Offset(w * 0.10f, cy + 4f), Offset(w * 0.24f, cy - 2f), strokeWidth = 12f, cap = StrokeCap.Round)
                drawRoundRect(accentColor, Offset(w * 0.46f, cy + 8f), Size(w * 0.09f, 20f), CornerRadius(4f, 4f))
            }
        }
    }
}

@Composable
fun SettingsDialog(
    settings: GameSettings,
    onDismiss: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleAimAssist: (Boolean) -> Unit,
    onToggleAutoLoot: (Boolean) -> Unit,
    onToggleDamageNumbers: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacticalSlate,
        title = {
            Text("COMBAT SETTINGS", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingToggleRow("Tactical SFX Audio", settings.soundEnabled, onToggleSound)
                SettingToggleRow("Precision Aim Assist", settings.aimAssistEnabled, onToggleAimAssist)
                SettingToggleRow("Smart Auto-Loot", settings.autoLootEnabled, onToggleAutoLoot)
                SettingToggleRow("Floating Damage Numbers", settings.showDamageNumbers, onToggleDamageNumbers)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Aim Sensitivity: ${String.format("%.2fx", settings.sensitivity)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Slider(
                    value = settings.sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.5f..1.8f,
                    colors = SliderDefaults.colors(
                        thumbColor = BlazeOrange,
                        activeTrackColor = BlazeOrange,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = ElectricCyan, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ElevatedBunker)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = BlazeOrange,
            ),
        )
    }
}
