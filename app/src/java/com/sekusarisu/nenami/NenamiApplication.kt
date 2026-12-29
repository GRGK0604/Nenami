package com.sekusarisu.nenami

import android.app.Application
import com.sekusarisu.nenami.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

/**
 * Nenami Application
 *
 * 负责初始化 Koin 依赖注入框架。 在 AndroidManifest.xml 中通过 android:name 引用。
 */
class NenamiApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.DEBUG else Level.ERROR)
            androidContext(this@NenamiApplication)
            modules(appModule)
        }
    }
}
