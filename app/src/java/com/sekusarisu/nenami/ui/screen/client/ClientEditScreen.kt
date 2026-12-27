package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.ui.screen.AdaptiveContentPane
import com.sekusarisu.nenami.ui.screen.soundClick
import org.koin.core.parameter.parametersOf

class ClientEditScreen(private val uuid: String) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<ClientEditViewModel> { parametersOf(uuid) }
        val state by viewModel.state.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        ManagementEffects(viewModel.effect)

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(state.clientName.ifBlank { stringResource(R.string.client_edit_title) }) },
                    navigationIcon = {
                        IconButton(onClick = soundClick { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                        }
                    }
                )
            }
        ) { padding ->
            val modifier = Modifier.padding(padding)
            if (state.isLoading) {
                LoadingPane(modifier)
            } else {
                AdaptiveContentPane(modifier = modifier, maxWidth = 840.dp) {
                    if (state.error != null) {
                        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            Text(state.error.orEmpty())
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = soundClick { viewModel.onEvent(ClientEditContract.Event.Retry) }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    } else {
                        ClientEditForm(state, viewModel::onEvent)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientEditForm(state: ClientEditContract.State, onEvent: (ClientEditContract.Event) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        EditTextField(stringResource(R.string.client_edit_name), state.draft.name) {
            onEvent(ClientEditContract.Event.TextChanged(ClientEditContract.TextField.NAME, it))
        }
        EditTextField(stringResource(R.string.client_edit_remark), state.draft.remark, singleLine = false) {
            onEvent(ClientEditContract.Event.TextChanged(ClientEditContract.TextField.REMARK, it))
        }
        EditTextField(stringResource(R.string.client_edit_public_remark), state.draft.publicRemark, singleLine = false) {
            onEvent(ClientEditContract.Event.TextChanged(ClientEditContract.TextField.PUBLIC_REMARK, it))
        }
        EditTextField(stringResource(R.string.client_edit_weight), state.draft.weight) {
            onEvent(ClientEditContract.Event.TextChanged(ClientEditContract.TextField.WEIGHT, it))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.client_edit_hidden))
            Switch(
                checked = state.draft.hidden,
                onCheckedChange = { onEvent(ClientEditContract.Event.HiddenChanged(it)) }
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = soundClick { onEvent(ClientEditContract.Event.Save) },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isSaving) CircularProgressIndicator(strokeWidth = 2.dp)
            else Icon(Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_save))
        }
    }
}

@Composable
private fun EditTextField(
        label: String,
        value: String,
        singleLine: Boolean = true,
        onValueChange: (String) -> Unit
) {
    OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = singleLine,
            modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(12.dp))
}
