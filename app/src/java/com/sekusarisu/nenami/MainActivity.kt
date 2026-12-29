package com.sekusarisu.nenami

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.sekusarisu.nenami.data.local.preferences.UserPreferences
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.data.remote.UpdateCheckService
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.ui.screen.nodelist.NodeListScreen
import com.sekusarisu.nenami.ui.screen.server.ServerListScreen
import com.sekusarisu.nenami.ui.theme.ThemeColor
import com.sekusarisu.nenami.ui.theme.NenamiTheme
import java.util.Locale
import kotlinx.coroutines.flow.first
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {

    private val prefsRepo: UserPreferencesRepository by inject()
    private val serverRepo: ServerRepository by inject()
    private val updateCheckService: UpdateCheckService by inject()

    override fun attachBaseContext(newBase: Context) {
        // 让依赖库的界面文案也使用简体中文，避免回退到默认英文。
        val config = Configuration().apply { setLocale(Locale.SIMPLIFIED_CHINESE) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = UserPreferences())

            val themeColor = ThemeColor.fromKey(prefs.themeColorKey)
            val darkTheme =
                    when (prefs.darkModeKey) {
                        "light" -> false
                        "dark" -> true
                        else -> isSystemInDarkTheme()
                    }

            var initialScreens by remember { mutableStateOf<List<Screen>?>(null) }
            var authReady by remember { mutableStateOf(false) }
            val authenticate = rememberAuthentication(onError = { finish() }) { authReady = true }

            LaunchedEffect(Unit) {
                val initPrefs = prefsRepo.preferencesFlow.first()
                if (initPrefs.biometricEnabled) authenticate() else authReady = true
            }
            LaunchedEffect(authReady) {
                if (!authReady) return@LaunchedEffect
                val autoEnter = prefsRepo.preferencesFlow.first().autoEnterNodeList
                initialScreens = buildList {
                    add(ServerListScreen())
                    if (autoEnter && serverRepo.getActive() != null) add(NodeListScreen())
                }
                // 静默检查更新
                updateCheckService.checkForUpdateSilent(BuildConfig.VERSION_CODE)
            }

            NenamiTheme(themeColor = themeColor, darkTheme = darkTheme) {
                val currentDensity = LocalDensity.current
                val adjustedDensity = Density(
                        density = currentDensity.density,
                        fontScale = currentDensity.fontScale * prefs.fontScale
                )
                CompositionLocalProvider(LocalDensity provides adjustedDensity) {
                    val screens = initialScreens
                    if (screens != null && authReady) {
                        Navigator(screens) { navigator ->
                            SlideTransition(navigator)
                        }
                    }
                }
            }
        }
    }
}
