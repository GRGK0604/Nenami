package com.sekusarisu.nenami.ui.screen.client

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.ui.screen.server.AddServerScreen
import com.sekusarisu.nenami.ui.screen.server.ServerListScreen
import com.sekusarisu.nenami.ui.screen.server.ServerReLoginScreen
import kotlinx.coroutines.flow.Flow

sealed interface ManagementEffect : UiEffect {
    data object NavigateBack : ManagementEffect
    data class ShowToast(val message: String) : ManagementEffect
    data class NavigateToServerRelogin(val serverId: Long) : ManagementEffect
    data class NavigateToServerEdit(val serverId: Long) : ManagementEffect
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
                is ManagementEffect.NavigateToServerRelogin -> {
                    navigator.replaceAll(ServerListScreen())
                    navigator.push(ServerReLoginScreen(effect.serverId))
                }
                is ManagementEffect.NavigateToServerEdit -> {
                    navigator.replaceAll(ServerListScreen())
                    navigator.push(AddServerScreen(editServerId = effect.serverId))
                }
            }
        }
    }
}
