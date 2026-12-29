package com.sekusarisu.nenami.ui.screen.server

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.ui.screen.nodelist.NodeListScreen
import com.sekusarisu.nenami.ui.screen.soundClick
import org.koin.core.parameter.parametersOf

/** 添加服务器实例页面 */
class AddServerScreen(private val editServerId: Long? = null) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<AddServerViewModel> { parametersOf(editServerId) }
        val state by viewModel.state.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val isEditMode = editServerId != null

        LaunchedEffect(Unit) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is ServerContract.AddEffect.ShowToast -> {
                        Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                    }
                    is ServerContract.AddEffect.ServerSaved -> {
                        Toast.makeText(
                                        context,
                                        R.string.add_server_saved,
                                        Toast.LENGTH_SHORT
                                )
                                .show()
                        navigator.replace(NodeListScreen())
                    }
                    is ServerContract.AddEffect.ServerUpdated -> {
                        Toast.makeText(
                                        context,
                                        R.string.server_updated,
                                        Toast.LENGTH_SHORT
                                )
                                .show()
                        navigator.pop()
                    }
                }
            }
        }

        AddServerContent(
            isEditMode = isEditMode,
            state = state,
            onEvent = viewModel::onEvent,
            onBack = { navigator.pop() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServerContent(
    isEditMode: Boolean,
    state: ServerContract.AddState,
    onEvent: (ServerContract.AddEvent) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (isEditMode) R.string.server_edit else R.string.server_add)) },
                navigationIcon = {
                    IconButton(onClick = soundClick(onBack)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                    value = state.name,
                    onValueChange = { onEvent(ServerContract.AddEvent.UpdateName(it)) },
                    label = { Text(stringResource(R.string.add_server_name_label)) },
                    placeholder = { Text(stringResource(R.string.add_server_name_hint)) },
                    leadingIcon = { Icon(Icons.Default.Storage, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                    value = state.baseUrl,
                    isError = state.baseUrl != "https://" && !state.validAddress,
                    onValueChange = {
                        onEvent(ServerContract.AddEvent.UpdateBaseUrl(it))
                    },
                    label = { Text(stringResource(R.string.add_server_url_label)) },
                    placeholder = { Text(stringResource(R.string.add_server_url_hint)) },
                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions =
                            KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Next
                            )
            )

            Spacer(modifier = Modifier.height(16.dp))

            ServerAuthSelector(state, onEvent)
            Spacer(modifier = Modifier.height(16.dp))
            ServerCredentials(state, onEvent)
            Spacer(modifier = Modifier.height(24.dp))
            ServerConnectionTest(state, onEvent)
            Spacer(modifier = Modifier.height(24.dp))
            SaveServerButton(state, onEvent)
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ServerAuthSelector(
    state: ServerContract.AddState,
    onEvent: (ServerContract.AddEvent) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        AuthType.entries.forEachIndexed { index, type ->
            val label = when (type) {
                AuthType.PASSWORD -> R.string.auth_type_password
                AuthType.PAT -> R.string.auth_type_pat
                AuthType.GUEST -> R.string.auth_type_guest
            }
            SegmentedButton(
                selected = state.authType == type,
                onClick = soundClick { onEvent(ServerContract.AddEvent.UpdateAuthType(type)) },
                shape = SegmentedButtonDefaults.itemShape(index, AuthType.entries.size)
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun ServerCredentials(
    state: ServerContract.AddState,
    onEvent: (ServerContract.AddEvent) -> Unit
) {
    AnimatedVisibility(visible = state.authType == AuthType.PASSWORD) {
        Column {
            OutlinedTextField(
                    value = state.username,
                    onValueChange = {
                        onEvent(ServerContract.AddEvent.UpdateUsername(it))
                    },
                    label = {
                        Text(stringResource(R.string.add_server_username_label))
                    },
                    placeholder = {
                        Text(stringResource(R.string.add_server_username_hint))
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                    value = state.password,
                    onValueChange = {
                        onEvent(ServerContract.AddEvent.UpdatePassword(it))
                    },
                    label = {
                        Text(stringResource(R.string.add_server_password_label))
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions =
                            KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                            )
            )
        }
    }

    AnimatedVisibility(visible = state.authType == AuthType.PAT) {
        OutlinedTextField(
                value = state.pat,
                onValueChange = {
                    onEvent(ServerContract.AddEvent.UpdatePat(it))
                },
                label = { Text(stringResource(R.string.add_server_pat_label)) },
                leadingIcon = {
                    Icon(Icons.Default.VpnKey, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions =
                        KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                        )
        )
    }
}

@Composable
private fun ServerConnectionTest(
    state: ServerContract.AddState,
    onEvent: (ServerContract.AddEvent) -> Unit
) {
    val testEnabled = !state.isSaving && !state.isTesting && state.hasCredentials()

    FilledTonalButton(
            onClick = soundClick { onEvent(ServerContract.AddEvent.TestConnection) },
            enabled = testEnabled,
            modifier = Modifier.fillMaxWidth()
    ) {
        if (state.isTesting) {
            CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
            )
        } else {
            Icon(Icons.Default.Wifi, contentDescription = null)
        }
        Spacer(modifier = Modifier.padding(horizontal = 8.dp))
        Text(stringResource(R.string.add_server_test_connection))
    }

    val message = state.testError ?: state.testResult ?: return
    val failed = state.testError != null
    val colors = MaterialTheme.colorScheme
    Spacer(modifier = Modifier.height(12.dp))
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (failed) colors.errorContainer else colors.primaryContainer
        )
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = if (failed) colors.onErrorContainer else colors.onPrimaryContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun SaveServerButton(
    state: ServerContract.AddState,
    onEvent: (ServerContract.AddEvent) -> Unit
) {
    val saveEnabled = !state.isSaving && state.name.isNotBlank() && state.hasCredentials()

    Button(
            onClick = soundClick { onEvent(ServerContract.AddEvent.SaveServer) },
            enabled = saveEnabled,
            modifier = Modifier.fillMaxWidth()
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    strokeWidth = 2.dp
            )
        } else {
            Icon(Icons.Default.Save, contentDescription = null)
        }
        Spacer(modifier = Modifier.padding(horizontal = 8.dp))
        Text(stringResource(R.string.action_save))
    }
}
