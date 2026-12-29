package com.sekusarisu.nenami.ui.screen.client

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.ui.screen.SessionRecovery
import com.sekusarisu.nenami.ui.screen.recoverSession
import kotlinx.coroutines.flow.Flow

sealed interface ManagementEffect : UiEffect {
    data object NavigateBack : ManagementEffect
    data class ShowToast(val message: String) : ManagementEffect
    data class RecoverSession(val recovery: SessionRecovery) : ManagementEffect
}

@Composable
internal fun ManagementEffects(effects: Flow<ManagementEffect>) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is ManagementEffect.ShowToast ->
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                ManagementEffect.NavigateBack -> navigator.pop()
                is ManagementEffect.RecoverSession -> navigator.recoverSession(effect.recovery)
            }
        }
    }
}
