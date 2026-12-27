package com.sekusarisu.nenami.di

import androidx.room.Room
import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.backup.ConfigBackupManager
import com.sekusarisu.nenami.data.local.NenamiDatabase
import com.sekusarisu.nenami.data.local.crypto.CryptoManager
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.data.remote.UpdateCheckService
import com.sekusarisu.nenami.data.repository.ClientRepositoryImpl
import com.sekusarisu.nenami.data.repository.NodeRepositoryImpl
import com.sekusarisu.nenami.data.repository.PingTaskRepositoryImpl
import com.sekusarisu.nenami.data.repository.ServerRepositoryImpl
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.NodeRepository
import com.sekusarisu.nenami.domain.repository.PingTaskRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.ui.screen.client.ClientEditViewModel
import com.sekusarisu.nenami.ui.screen.client.ClientManagementViewModel
import com.sekusarisu.nenami.ui.screen.client.PingTaskManagementViewModel
import com.sekusarisu.nenami.ui.screen.nodedetail.NodeDetailViewModel
import com.sekusarisu.nenami.ui.screen.nodelist.NodeListViewModel
import com.sekusarisu.nenami.ui.screen.server.AddServerViewModel
import com.sekusarisu.nenami.ui.screen.server.ServerReLoginViewModel
import com.sekusarisu.nenami.ui.screen.server.ServerListViewModel
import com.sekusarisu.nenami.ui.screen.settings.AboutViewModel
import com.sekusarisu.nenami.ui.screen.settings.SettingsViewModel
import com.sekusarisu.nenami.ui.screen.terminal.SshTerminalViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val appModule = module {

    single {
        HttpClient(OkHttp) {
            followRedirects = false
            install(WebSockets)
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
        }
    }

    // ─── Database ───
    single {
        Room.databaseBuilder(androidContext(), NenamiDatabase::class.java, "nezha_instances")
                .build()
    }

    single { get<NenamiDatabase>().serverInstanceDao() }

    // ─── Crypto ───
    single { CryptoManager() }

    // ─── Preferences ───
    single { UserPreferencesRepository(androidContext()) }
    single { ConfigBackupManager(androidContext(), get(), get()) }

    // ─── Remote Service ───
    single { NezhaApi(get()) }
    single { UpdateCheckService() }

    single<ServerRepository> { ServerRepositoryImpl(get(), get(), get()) }
    single<NodeRepository> { NodeRepositoryImpl(get()) }
    single<ClientRepository> { ClientRepositoryImpl(get()) }
    single<PingTaskRepository> { PingTaskRepositoryImpl(get()) }

    // ─── ScreenModels (Voyager) ───
    factory { ServerListViewModel(get(), androidContext()) }
    factory { (editServerId: Long?) -> AddServerViewModel(editServerId, get(), androidContext()) }
    factory { (serverId: Long) ->
        ServerReLoginViewModel(serverId, get(), androidContext())
    }
    factory { NodeListViewModel(get(), get(), androidContext()) }
    factory { ClientManagementViewModel(get(), get(), androidContext()) }
    factory { PingTaskManagementViewModel(get(), get(), get(), androidContext()) }
    factory { (uuid: String) -> ClientEditViewModel(uuid, get(), get(), androidContext()) }
    factory { SettingsViewModel(get(), get(), androidContext()) }
    factory { AboutViewModel(get()) }
    factory { (uuid: String) -> NodeDetailViewModel(uuid, get(), get(), androidContext()) }
    factory { (uuid: String) -> SshTerminalViewModel(uuid, get(), get(), get(), androidContext()) }
}
