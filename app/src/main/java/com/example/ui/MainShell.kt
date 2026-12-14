package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.SurvivorRepository
import com.example.data.prefs.SettingsRepository
import com.example.ui.armory.ArmoryScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.career.CareerScreen
import com.example.ui.characters.CharactersScreen
import com.example.ui.components.SettingsDialog
import com.example.ui.game.BattleArenaScreen
import com.example.ui.lobby.LobbyScreen
import com.example.ui.theme.BlazeOrange
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElevatedBunker
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.BlazeZoneViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class HubTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    LOBBY("Lobby", Icons.Filled.Home, Icons.Outlined.Home),
    CHARACTERS("Operators", Icons.Filled.Person, Icons.Outlined.Person),
    ARMORY("Armory", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    CAREER("Career", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
}

@Composable
fun BlazeZoneAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedHub(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
            )
        }
    }
}

@Composable
private fun AuthenticatedHub(
    currentUserId: String,
    userDisplayName: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: BlazeZoneViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BlazeZoneViewModel(
                    repository = SurvivorRepository(db),
                    settingsRepository = SettingsRepository(app),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedSquad by viewModel.selectedSquad.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HubTab.LOBBY) }
    var inMatch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (inMatch && profileState is UiState.Success) {
        val profile = (profileState as UiState.Success).data
        BattleArenaScreen(
            mode = selectedMode,
            squadType = selectedSquad,
            profile = profile,
            settings = settings,
            onMatchCompleted = { summary -> viewModel.recordMatchOutcome(profile, summary) },
            onExitToLobby = { inMatch = false },
        )
        return
    }

    if (currentTab != HubTab.LOBBY) {
        BackHandler { currentTab = HubTab.LOBBY }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = TacticalSlate) {
                        HubTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = BlazeOrange,
                                    indicatorColor = BlazeOrange,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = TacticalSlate,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        HubTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = BlazeOrange,
                                    indicatorColor = BlazeOrange,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = profileState) {
                        UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(color = BlazeOrange)
                                Text(
                                    text = "SYNCING SURVIVOR PROFILE...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            }
                        }
                        is UiState.Error -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CrimsonDanger,
                                )
                                Button(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElevatedBunker),
                                    modifier = Modifier.padding(top = 12.dp),
                                ) {
                                    Text("SIGN OUT", color = TextPrimary)
                                }
                            }
                        }
                        is UiState.Success -> {
                            val profile = state.data
                            when (currentTab) {
                                HubTab.LOBBY -> LobbyScreen(
                                    profile = profile,
                                    selectedMode = selectedMode,
                                    selectedSquad = selectedSquad,
                                    onSelectMode = viewModel::selectMode,
                                    onSelectSquad = viewModel::selectSquad,
                                    onUpdateCallsign = viewModel::updateCallsign,
                                    onOpenSettings = { showSettings = true },
                                    onSignOut = { signOutUser(credentialManager, scope) },
                                    onStartMatch = { inMatch = true },
                                )
                                HubTab.CHARACTERS -> CharactersScreen(
                                    profile = profile,
                                    onEquip = viewModel::equipCharacter,
                                    onUnlock = { id, dia -> viewModel.unlockCharacter(profile, id, dia) },
                                )
                                HubTab.ARMORY -> ArmoryScreen(
                                    profile = profile,
                                    onEquipWeaponSkin = { wId, sId -> viewModel.equipWeaponAndSkin(profile, wId, sId) },
                                    onUnlockSkin = { sId, dia -> viewModel.unlockSkin(profile, sId, dia) },
                                )
                                HubTab.CAREER -> CareerScreen(
                                    profile = profile,
                                    matchesState = matchesState,
                                    onClaimPassTier = { tier -> viewModel.claimPassTier(profile, tier) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            onDismiss = { showSettings = false },
            onToggleSound = viewModel::setSoundEnabled,
            onToggleAimAssist = viewModel::setAimAssistEnabled,
            onToggleAutoLoot = viewModel::setAutoLootEnabled,
            onToggleDamageNumbers = viewModel::setShowDamageNumbers,
            onSensitivityChange = viewModel::setSensitivity,
        )
    }
}
