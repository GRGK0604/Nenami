package com.sekusarisu.nenami.ui.screen.settings

import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState
import com.sekusarisu.nenami.ui.theme.ThemeColor
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** 设置页面 State */
data class SettingsState(
        val themeColor: ThemeColor = ThemeColor.DYNAMIC,
        val darkMode: String = "system",
        val fontScale: Float = 1.0f,
        val autoEnterNodeList: Boolean = false,
        val chartAnimationEnabled: Boolean = true,
        val biometricEnabled: Boolean = false
) : UiState

/** 设置页面 Events */
sealed interface SettingsEvent : UiEvent {
    data class SetThemeColor(val color: ThemeColor) : SettingsEvent
    data class SetDarkMode(val mode: String) : SettingsEvent
    data class SetFontScale(val scale: Float) : SettingsEvent
    data class SetAutoEnterNodeList(val enabled: Boolean) : SettingsEvent
    data class SetChartAnimation(val enabled: Boolean) : SettingsEvent
    data class SetBiometricEnabled(val enabled: Boolean) : SettingsEvent
}

class SettingsViewModel(private val prefsRepo: UserPreferencesRepository) :
        MviViewModel<SettingsState, SettingsEvent, Nothing>(SettingsState()) {

    init {
        prefsRepo
                .preferencesFlow
                .onEach { prefs ->
                    setState {
                        copy(
                                themeColor = ThemeColor.fromKey(prefs.themeColorKey),
                                darkMode = prefs.darkModeKey,
                                fontScale = prefs.fontScale,
                                autoEnterNodeList = prefs.autoEnterNodeList,
                                chartAnimationEnabled = prefs.chartAnimationEnabled,
                                biometricEnabled = prefs.biometricEnabled
                        )
                    }
                }
                .launchIn(screenModelScope)
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SetThemeColor -> {
                screenModelScope.launch { prefsRepo.setThemeColor(event.color.key) }
            }
            is SettingsEvent.SetDarkMode -> {
                screenModelScope.launch { prefsRepo.setDarkMode(event.mode) }
            }
            is SettingsEvent.SetFontScale -> {
                screenModelScope.launch { prefsRepo.setFontScale(event.scale) }
            }
            is SettingsEvent.SetAutoEnterNodeList -> {
                screenModelScope.launch { prefsRepo.setAutoEnterNodeList(event.enabled) }
            }
            is SettingsEvent.SetChartAnimation -> {
                screenModelScope.launch { prefsRepo.setChartAnimation(event.enabled) }
            }
            is SettingsEvent.SetBiometricEnabled -> {
                screenModelScope.launch { prefsRepo.setBiometricEnabled(event.enabled) }
            }
        }
    }
}
