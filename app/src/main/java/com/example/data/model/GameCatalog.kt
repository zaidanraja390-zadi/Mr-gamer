package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.BlazeAmber
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MedkitEmerald
import com.example.ui.theme.ShieldBlue
import com.example.ui.theme.StormViolet
import com.example.ui.theme.VictoryGold

enum class WeaponCategory(val label: String) {
    AR("Assault Rifle"),
    SMG("SMG"),
    SHOTGUN("Shotgun"),
    SNIPER("Sniper"),
    PISTOL("Sidearm"),
}

enum class Rarity(val label: String, val color: Color) {
    COMMON("Standard", Color(0xFF9BA7B8)),
    UNCOMMON("Tactical", Color(0xFF00E676)),
    RARE("Spec-Ops", Color(0xFF00E5FF)),
    EPIC("Overdrive", Color(0xFF9D4EDD)),
    LEGENDARY("Mythic", Color(0xFFFFD700)),
}

data class CharacterDef(
    val id: String,
    val codename: String,
    val role: String,
    val activeSkillName: String,
    val activeSkillDesc: String,
    val passiveSkillName: String,
    val passiveSkillDesc: String,
    val cooldownSeconds: Float,
    val durationSeconds: Float,
    val unlockGold: Long,
    val unlockDiamonds: Long,
    val accentColor: Color,
    val secondaryColor: Color,
)

data class WeaponDef(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val damage: Int,
    val fireRate: Float, // rounds per second
    val range: Float,
    val magSize: Int,
    val reloadSeconds: Float,
    val spreadRad: Float,
    val pellets: Int = 1,
    val headshotMultiplier: Float = 1.65f,
    val projectileSpeed: Float = 1450f,
    val airdropOnly: Boolean = false,
    val csCost: Int = 800,
    val baseColor: Color,
)

data class WeaponSkinDef(
    val id: String,
    val weaponId: String,
    val name: String,
    val rarity: Rarity,
    val perkLabel: String,
    val damageBonusPct: Float,
    val reloadBonusPct: Float,
    val accentColor: Color,
    val unlockGold: Long,
    val unlockDiamonds: Long,
)

data class RankTier(
    val name: String,
    val minRp: Int,
    val color: Color,
)

data class PassTierDef(
    val tier: Int,
    val requiredXp: Long,
    val title: String,
    val rewardGold: Long = 0L,
    val rewardDiamonds: Long = 0L,
    val rewardSkinId: String? = null,
)

object GameCatalog {
    val characters: List<CharacterDef> = listOf(
        CharacterDef(
            id = "pulse",
            codename = "KAEL // PULSE",
            role = "Combat Medic",
            activeSkillName = "Drop the Beat",
            activeSkillDesc = "Emits a sonic aura healing +35 HP over 5s and boosting movement speed by 20%.",
            passiveSkillName = "Adrenaline Sync",
            passiveSkillDesc = "Starts matches with +30 EP and converts EP to HP 40% faster.",
            cooldownSeconds = 24f,
            durationSeconds = 5f,
            unlockGold = 0L,
            unlockDiamonds = 0L,
            accentColor = BlazeOrange,
            secondaryColor = ElectricCyan,
        ),
        CharacterDef(
            id = "valkyrie",
            codename = "LYRA // VALKYRIE",
            role = "Rusher",
            activeSkillName = "Dash Surge",
            activeSkillDesc = "Surges +32% sprint speed for 4.5s; your first shot deals 135% crit damage.",
            passiveSkillName = "Swift Stride",
            passiveSkillDesc = "Permanent +10% base movement speed across all terrain.",
            cooldownSeconds = 20f,
            durationSeconds = 4.5f,
            unlockGold = 2500L,
            unlockDiamonds = 150L,
            accentColor = ElectricCyan,
            secondaryColor = BlazeAmber,
        ),
        CharacterDef(
            id = "aegis",
            codename = "VEX // AEGIS",
            role = "Vanguard",
            activeSkillName = "Time Dome",
            activeSkillDesc = "Deploys a 360° energy barrier absorbing up to 260 incoming damage for 4.5s.",
            passiveSkillName = "Reactive Plating",
            passiveSkillDesc = "Armor vests & helmets absorb +12% extra incoming bullet damage.",
            cooldownSeconds = 28f,
            durationSeconds = 4.5f,
            unlockGold = 4000L,
            unlockDiamonds = 250L,
            accentColor = ShieldBlue,
            secondaryColor = VictoryGold,
        ),
        CharacterDef(
            id = "phantom",
            codename = "KAGE // PHANTOM",
            role = "Stealth Assassin",
            activeSkillName = "Shadow Cloak",
            activeSkillDesc = "Activates tactical camo for 6s, cutting enemy detection radius by 70%. Resets on kill.",
            passiveSkillName = "Silent Step",
            passiveSkillDesc = "Suppresses footstep radar ping distance by 45%.",
            cooldownSeconds = 26f,
            durationSeconds = 6f,
            unlockGold = 5000L,
            unlockDiamonds = 320L,
            accentColor = StormViolet,
            secondaryColor = MedkitEmerald,
        ),
    )

    val weapons: List<WeaponDef> = listOf(
        WeaponDef(
            id = "m4a1",
            name = "M4A1",
            category = WeaponCategory.AR,
            damage = 26,
            fireRate = 8.8f,
            range = 560f,
            magSize = 30,
            reloadSeconds = 1.7f,
            spreadRad = 0.042f,
            csCost = 1200,
            baseColor = Color(0xFF90A4AE),
        ),
        WeaponDef(
            id = "ak47",
            name = "AK-47",
            category = WeaponCategory.AR,
            damage = 34,
            fireRate = 7.0f,
            range = 540f,
            magSize = 30,
            reloadSeconds = 1.9f,
            spreadRad = 0.072f,
            csCost = 1400,
            baseColor = Color(0xFFD7813A),
        ),
        WeaponDef(
            id = "scar",
            name = "SCAR",
            category = WeaponCategory.AR,
            damage = 28,
            fireRate = 8.5f,
            range = 550f,
            magSize = 30,
            reloadSeconds = 1.65f,
            spreadRad = 0.036f,
            csCost = 1350,
            baseColor = Color(0xFFE0B86A),
        ),
        WeaponDef(
            id = "mp40",
            name = "MP40",
            category = WeaponCategory.SMG,
            damage = 20,
            fireRate = 13.5f,
            range = 330f,
            magSize = 28,
            reloadSeconds = 1.35f,
            spreadRad = 0.085f,
            csCost = 1000,
            baseColor = Color(0xFF78909C),
        ),
        WeaponDef(
            id = "ump",
            name = "UMP",
            category = WeaponCategory.SMG,
            damage = 24,
            fireRate = 10.2f,
            range = 390f,
            magSize = 32,
            reloadSeconds = 1.45f,
            spreadRad = 0.055f,
            csCost = 1100,
            baseColor = Color(0xFF64B5F6),
        ),
        WeaponDef(
            id = "m1887",
            name = "M1887",
            category = WeaponCategory.SHOTGUN,
            damage = 21,
            fireRate = 1.4f,
            range = 230f,
            magSize = 2,
            reloadSeconds = 1.55f,
            spreadRad = 0.22f,
            pellets = 7,
            headshotMultiplier = 1.45f,
            projectileSpeed = 1250f,
            csCost = 1300,
            baseColor = Color(0xFF8D6E63),
        ),
        WeaponDef(
            id = "groza",
            name = "GROZA",
            category = WeaponCategory.AR,
            damage = 35,
            fireRate = 9.2f,
            range = 620f,
            magSize = 35,
            reloadSeconds = 1.75f,
            spreadRad = 0.032f,
            airdropOnly = true,
            csCost = 2000,
            baseColor = VictoryGold,
        ),
        WeaponDef(
            id = "awm",
            name = "AWM",
            category = WeaponCategory.SNIPER,
            damage = 122,
            fireRate = 0.78f,
            range = 920f,
            magSize = 5,
            reloadSeconds = 2.2f,
            spreadRad = 0.008f,
            headshotMultiplier = 2.0f,
            projectileSpeed = 2100f,
            airdropOnly = true,
            csCost = 2400,
            baseColor = MedkitEmerald,
        ),
        WeaponDef(
            id = "deagle",
            name = "Desert Eagle",
            category = WeaponCategory.PISTOL,
            damage = 44,
            fireRate = 3.2f,
            range = 430f,
            magSize = 7,
            reloadSeconds = 1.25f,
            spreadRad = 0.032f,
            csCost = 500,
            baseColor = Color(0xFFB0BEC5),
        ),
    )

    val weaponSkins: List<WeaponSkinDef> = listOf(
        WeaponSkinDef(
            id = "m4a1_blaze",
            weaponId = "m4a1",
            name = "Scorched Blaze",
            rarity = Rarity.RARE,
            perkLabel = "+6% Damage",
            damageBonusPct = 0.06f,
            reloadBonusPct = 0f,
            accentColor = BlazeOrange,
            unlockGold = 0L,
            unlockDiamonds = 0L,
        ),
        WeaponSkinDef(
            id = "ak47_dragon",
            weaponId = "ak47",
            name = "Blue Flame Draco",
            rarity = Rarity.LEGENDARY,
            perkLabel = "+10% Damage · +8% Reload",
            damageBonusPct = 0.10f,
            reloadBonusPct = 0.08f,
            accentColor = ElectricCyan,
            unlockGold = 3500L,
            unlockDiamonds = 200L,
        ),
        WeaponSkinDef(
            id = "scar_titan",
            weaponId = "scar",
            name = "Titan Cyber",
            rarity = Rarity.EPIC,
            perkLabel = "+8% Damage",
            damageBonusPct = 0.08f,
            reloadBonusPct = 0.05f,
            accentColor = StormViolet,
            unlockGold = 2400L,
            unlockDiamonds = 140L,
        ),
        WeaponSkinDef(
            id = "mp40_cobra",
            weaponId = "mp40",
            name = "Predator Cobra",
            rarity = Rarity.LEGENDARY,
            perkLabel = "+9% Damage · +12% Reload",
            damageBonusPct = 0.09f,
            reloadBonusPct = 0.12f,
            accentColor = CrimsonDanger,
            unlockGold = 3200L,
            unlockDiamonds = 180L,
        ),
        WeaponSkinDef(
            id = "ump_neon",
            weaponId = "ump",
            name = "Neon Pulse",
            rarity = Rarity.RARE,
            perkLabel = "+10% Reload",
            damageBonusPct = 0.03f,
            reloadBonusPct = 0.10f,
            accentColor = MedkitEmerald,
            unlockGold = 1500L,
            unlockDiamonds = 90L,
        ),
        WeaponSkinDef(
            id = "m1887_onetap",
            weaponId = "m1887",
            name = "Tropical Fury",
            rarity = Rarity.EPIC,
            perkLabel = "+8% Damage · +10% Reload",
            damageBonusPct = 0.08f,
            reloadBonusPct = 0.10f,
            accentColor = BlazeAmber,
            unlockGold = 2600L,
            unlockDiamonds = 150L,
        ),
        WeaponSkinDef(
            id = "groza_royal",
            weaponId = "groza",
            name = "Royal Gold",
            rarity = Rarity.LEGENDARY,
            perkLabel = "+10% Damage",
            damageBonusPct = 0.10f,
            reloadBonusPct = 0.06f,
            accentColor = VictoryGold,
            unlockGold = 4000L,
            unlockDiamonds = 240L,
        ),
        WeaponSkinDef(
            id = "awm_phantom",
            weaponId = "awm",
            name = "Apex Viper",
            rarity = Rarity.LEGENDARY,
            perkLabel = "+12% Damage",
            damageBonusPct = 0.12f,
            reloadBonusPct = 0.08f,
            accentColor = ElectricCyan,
            unlockGold = 4500L,
            unlockDiamonds = 280L,
        ),
        WeaponSkinDef(
            id = "deagle_chrome",
            weaponId = "deagle",
            name = "Cyber Chrome",
            rarity = Rarity.UNCOMMON,
            perkLabel = "+12% Reload",
            damageBonusPct = 0.04f,
            reloadBonusPct = 0.12f,
            accentColor = ShieldBlue,
            unlockGold = 1000L,
            unlockDiamonds = 50L,
        ),
    )

    val rankTiers: List<RankTier> = listOf(
        RankTier("Bronze", 0, Color(0xFFCD7F32)),
        RankTier("Silver", 1200, Color(0xFFC0C8D4)),
        RankTier("Gold", 1600, VictoryGold),
        RankTier("Platinum", 2100, ElectricCyan),
        RankTier("Diamond", 2700, Color(0xFF7B61FF)),
        RankTier("Heroic", 3400, CrimsonDanger),
        RankTier("Grandmaster", 4500, BlazeOrange),
    )

    val passTiers: List<PassTierDef> = (1..12).map { tier ->
        val xp = tier * 350L
        when (tier) {
            1 -> PassTierDef(tier, xp, "Drop Supply Pack", rewardGold = 500L)
            2 -> PassTierDef(tier, xp, "Tactical Cache", rewardGold = 750L, rewardDiamonds = 25L)
            3 -> PassTierDef(tier, xp, "Neon Pulse UMP Skin", rewardSkinId = "ump_neon")
            4 -> PassTierDef(tier, xp, "Combat Reserve", rewardGold = 1000L)
            5 -> PassTierDef(tier, xp, "Diamond Crate", rewardDiamonds = 60L)
            6 -> PassTierDef(tier, xp, "Titan Cyber SCAR Skin", rewardSkinId = "scar_titan")
            7 -> PassTierDef(tier, xp, "Survivor Bounty", rewardGold = 1500L)
            8 -> PassTierDef(tier, xp, "Elite Vault", rewardDiamonds = 90L)
            9 -> PassTierDef(tier, xp, "Tropical Fury M1887", rewardSkinId = "m1887_onetap")
            10 -> PassTierDef(tier, xp, "War Chest", rewardGold = 2000L, rewardDiamonds = 80L)
            11 -> PassTierDef(tier, xp, "Predator Cobra MP40", rewardSkinId = "mp40_cobra")
            else -> PassTierDef(tier, xp, "Grandmaster Treasury", rewardGold = 3000L, rewardDiamonds = 150L)
        }
    }

    fun getCharacter(id: String): CharacterDef =
        characters.firstOrNull { it.id == id } ?: characters.first()

    fun getWeapon(id: String): WeaponDef =
        weapons.firstOrNull { it.id == id } ?: weapons.first()

    fun getSkin(id: String): WeaponSkinDef? =
        weaponSkins.firstOrNull { it.id == id }

    fun getRankForRp(rp: Long): RankTier =
        rankTiers.lastOrNull { rp >= it.minRp } ?: rankTiers.first()
}
