package com.sekusarisu.nenami.ui.screen.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.ui.screen.AdaptiveContentPane
import com.sekusarisu.nenami.ui.screen.isTabletLandscape
import com.sekusarisu.nenami.ui.screen.soundClick

class SettingsHubScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        val viewModel = koinScreenModel<SettingsViewModel>()
        val context = LocalContext.current
        val tabletLandscape = isTabletLandscape()

        LaunchedEffect(Unit) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is SettingsEffect.ShowToast -> {
                        Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        Scaffold(
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                topBar = {
                    LargeTopAppBar(
                            title = { Text(stringResource(R.string.settings_title)) },
                            scrollBehavior = scrollBehavior,
                            navigationIcon = {
                                IconButton(onClick = soundClick { navigator.pop() }) {
                                    Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription =
                                                    stringResource(R.string.action_back)
                                    )
                                }
                            }
                    )
                }
        ) { innerPadding ->
            AdaptiveContentPane(
                    modifier = Modifier.padding(innerPadding),
                    maxWidth = if (tabletLandscape) 900.dp else 840.dp
            ) {
                Column(
                        modifier =
                                Modifier.fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                ) {
                    PreferenceItems(viewModel)
                    BackupItems(viewModel)
                    SectionHeader(title = stringResource(R.string.settings_others))
                    SettingsNavItem(
                            icon = Icons.Default.Info,
                            title = stringResource(R.string.settings_about),
                            subtitle = stringResource(R.string.settings_about_desc),
                            onClick = soundClick { navigator.push(AboutScreen()) }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PreferenceItems(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow

    SectionHeader(title = stringResource(R.string.settings_general))
    SettingsToggleItem(
        icon = Icons.Default.RocketLaunch,
        title = stringResource(R.string.settings_auto_enter_nodelist),
        subtitle = stringResource(R.string.settings_auto_enter_nodelist_desc),
        checked = state.autoEnterNodeList,
        onCheckedChange = { viewModel.onEvent(SettingsEvent.SetAutoEnterNodeList(it)) }
    )

    SectionHeader(title = stringResource(R.string.settings_security))

    SettingsToggleItem(
        icon = Icons.Default.Fingerprint,
        title = stringResource(R.string.settings_biometric),
        subtitle = stringResource(R.string.settings_biometric_desc),
        checked = state.biometricEnabled,
        onCheckedChange = { newValue ->
            authenticateWithBiometric(
                activity = context as FragmentActivity,
                onSuccess = {
                    viewModel.onEvent(SettingsEvent.SetBiometricEnabled(newValue))
                }
            )
        }
    )

    SectionHeader(title = stringResource(R.string.settings_ui))

    SettingsToggleItem(
        icon = Icons.Default.Animation,
        title = stringResource(R.string.settings_chart_animation),
        subtitle = stringResource(R.string.settings_chart_animation_desc),
        checked = state.chartAnimationEnabled,
        onCheckedChange = { viewModel.onEvent(SettingsEvent.SetChartAnimation(it)) }
    )

    SettingsNavItem(
            icon = Icons.Default.Palette,
            title = stringResource(R.string.settings_visual_style),
            subtitle = stringResource(R.string.settings_visual_style_desc),
            onClick = soundClick { navigator.push(SettingsScreen()) }
    )
}

@Composable
private fun BackupItems(viewModel: SettingsViewModel) {
    val exportLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
                uri -> if (uri != null) viewModel.exportConfig(uri)
            }
    val importLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) viewModel.importConfig(uri)
            }

    SectionHeader(title = stringResource(R.string.settings_backup))

    SettingsNavItem(
            icon = Icons.Default.Upload,
            title = stringResource(R.string.settings_export_config),
            subtitle = stringResource(R.string.settings_export_config_desc),
            onClick = soundClick {
                exportLauncher.launch("nenami-config-backup.json")
            }
    )

    SettingsNavItem(
            icon = Icons.Default.Download,
            title = stringResource(R.string.settings_import_config),
            subtitle = stringResource(R.string.settings_import_config_desc),
            onClick = soundClick {
                importLauncher.launch(arrayOf("application/json", "text/plain"))
            }
    )
}

/** 导航/可点击设置项：图标 + 标题/副标题 */
@Composable
private fun SettingsNavItem(
        icon: ImageVector,
        title: String,
        subtitle: String,
        onClick: () -> Unit
) {
    Row(
            modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 分组标题：主题色文本 */
@Composable
private fun SectionHeader(title: String) {
    Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 56.dp, top = 24.dp, bottom = 8.dp)
    )
}

/**
 * 弹出生物识别/设备密码验证弹窗，成功后回调 [onSuccess]。
 * 若设备不支持任何认证方式，直接调用 [onSuccess]（降级放行）。
 */
private fun authenticateWithBiometric(
        activity: FragmentActivity,
        onSuccess: () -> Unit
) {
    val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        // 设备不支持或未注册凭据，直接放行
        onSuccess()
        return
    }
    val prompt =
            BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(
                                result: BiometricPrompt.AuthenticationResult
                        ) {
                            onSuccess()
                        }
                        // onAuthenticationError / onAuthenticationFailed → 不做任何操作，开关保持原值
                    }
            )
    prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                    .setTitle(activity.getString(R.string.biometric_prompt_title))
                    .setSubtitle(activity.getString(R.string.biometric_prompt_subtitle))
                    .setAllowedAuthenticators(authenticators)
                    .build()
    )
}

/** 开关设置项：图标 + 标题/描述 + Switch */@Composable
private fun SettingsToggleItem(
        icon: ImageVector,
        title: String,
        subtitle: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit
) {
    Row(
            modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onCheckedChange(!checked) }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Switch(
                checked = checked,
                onCheckedChange = null
        )
    }
}
