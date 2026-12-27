package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.sekusarisu.nenami.R

@Composable
internal fun InstallCommandDialog(serverBaseUrl: String, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.client_management_install_command_title)) },
        text = { Text(stringResource(R.string.client_install_guide)) },
        confirmButton = {
            TextButton(
                enabled = serverBaseUrl.isNotBlank(),
                onClick = {
                    uriHandler.openUri("${serverBaseUrl.trimEnd('/')}/dashboard/")
                    onDismiss()
                }
            ) { Text(stringResource(R.string.client_open_dashboard)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
