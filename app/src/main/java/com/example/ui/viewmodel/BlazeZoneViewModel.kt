package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.SurvivorRepository
import com.example.data.model.GameMode
import com.example.data.model.MatchRecord
import com.example.data.model.SquadType
import com.example.data.model.SurvivorProfile
import com.example.data.prefs.GameSettings
import com.example.data.prefs.SettingsRepository
import com.example.game.MatchSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class BlazeZoneViewModel(
    private val repository: SurvivorRepository,
    private val settingsRepository: SettingsRepository,
    private val currentUserId: String,
    private val userDisplayName: String?,
) : ViewModel() {

    val profileState: StateFlow<UiState<SurvivorProfile>> = repository.observeProfile(currentUserId)
        .map<SurvivorProfile?, UiState<SurvivorProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load survivor profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val matchesState: StateFlow<UiState<List<MatchRecord>>> = repository.observeRecentMatches(currentUserId)
        .map<List<MatchRecord>, UiState<List<MatchRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing matches", root)
            emit(UiState.Error(root.message ?: "Failed to load match history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val settingsState: StateFlow<GameSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GameSettings(),
        )

    private val _selectedMode = MutableStateFlow(GameMode.BR)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedSquad = MutableStateFlow(SquadType.SQUAD)
    val selectedSquad: StateFlow<SquadType> = _selectedSquad.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, userDisplayName)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Profile initialization failed" }
        }
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
    }

    fun selectSquad(squad: SquadType) {
        _selectedSquad.value = squad
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateCallsign(callsign: String) {
        viewModelScope.launch {
            repository.updateCallsign(currentUserId, callsign)
                .onSuccess { _actionMessage.value = "Callsign updated" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update callsign" }
        }
    }

    fun equipCharacter(characterId: String) {
        viewModelScope.launch {
            repository.equipCharacter(currentUserId, characterId)
                .onSuccess { _actionMessage.value = "Operator equipped" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to equip operator" }
        }
    }

    fun unlockCharacter(profile: SurvivorProfile, characterId: String, useDiamonds: Boolean) {
        viewModelScope.launch {
            repository.unlockCharacter(currentUserId, profile, characterId, useDiamonds)
                .onSuccess { _actionMessage.value = "Operator unlocked and equipped!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Unlock failed" }
        }
    }

    fun equipWeaponAndSkin(profile: SurvivorProfile, weaponId: String, skinId: String?) {
        val updatedSkins = if (skinId != null) {
            profile.equippedSkins
                .filterNot { it.startsWith("$weaponId:") }
                .plus("$weaponId:$skinId")
                .take(20)
        } else {
            profile.equippedSkins
        }
        viewModelScope.launch {
            repository.equipWeaponAndSkin(currentUserId, weaponId, updatedSkins)
                .onSuccess { _actionMessage.value = "Armory loadout updated" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Loadout update failed" }
        }
    }

    fun unlockSkin(profile: SurvivorProfile, skinId: String, useDiamonds: Boolean) {
        viewModelScope.launch {
            repository.unlockSkin(currentUserId, profile, skinId, useDiamonds)
                .onSuccess { _actionMessage.value = "Weapon skin unlocked & equipped!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Skin unlock failed" }
        }
    }

    fun claimPassTier(profile: SurvivorProfile, tierNumber: Int) {
        viewModelScope.launch {
            repository.claimPassTier(currentUserId, profile, tierNumber)
                .onSuccess { _actionMessage.value = "Survivor Pass Tier $tierNumber claimed!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Claim failed" }
        }
    }

    fun recordMatchOutcome(profile: SurvivorProfile, summary: MatchSummary) {
        val record = MatchRecord(
            mode = summary.mode.code,
            squadType = if (summary.mode == GameMode.BR) summary.squadType.code else if (summary.mode == GameMode.CS) "SQUAD" else "SOLO",
            characterId = summary.characterId,
            placement = summary.placement.toLong(),
            kills = summary.kills.toLong(),
            damage = summary.damage.toLong(),
            survivalSeconds = summary.survivalSeconds.toLong(),
            rpDelta = summary.rpDelta.toLong(),
            goldEarned = summary.goldEarned.toLong(),
            xpEarned = summary.xpEarned.toLong(),
            booyah = summary.booyah,
        )
        viewModelScope.launch {
            repository.recordMatchOutcome(currentUserId, profile, record)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to sync match result" }
        }
    }

    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    fun setAimAssistEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAimAssistEnabled(enabled) }
    fun setAutoLootEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoLootEnabled(enabled) }
    fun setShowDamageNumbers(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowDamageNumbers(enabled) }
    fun setSensitivity(value: Float) = viewModelScope.launch { settingsRepository.setSensitivity(value) }

    private companion object {
        const val TAG = "BlazeZoneVM"
    }
}
