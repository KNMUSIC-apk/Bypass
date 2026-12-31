package com.knmusic.bypass

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.data.database.BypassDatabase
import com.knmusic.bypass.data.preferences.SettingsRepository
import com.knmusic.bypass.data.repository.HistoryRepository
import com.knmusic.bypass.resolver.api.PluginRegistry
import com.knmusic.bypass.resolver.engine.ResolverOrchestrator
import com.knmusic.bypass.resolver.generic.GenericHttpResolver
import com.knmusic.bypass.resolver.plugins.link4m.Link4MResolver

/** DI thủ công: khởi tạo singleton một lần tại Application. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: BypassDatabase =
        Room.databaseBuilder(appContext, BypassDatabase::class.java, "bypass.db").build()

    val settingsRepository = SettingsRepository(appContext)
    val historyRepository = HistoryRepository(database.historyDao())

    val ssrfGuard = SsrfGuard()
    val httpClient = NetworkModule.createClient()
    val genericResolver = GenericHttpResolver(httpClient, ssrfGuard)

    val pluginRegistry = PluginRegistry().apply {
        register(Link4MResolver(httpClient, ssrfGuard))
    }

    val orchestrator = ResolverOrchestrator(pluginRegistry, genericResolver)
}

class BypassApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    companion object {
        lateinit var instance: BypassApplication
            private set
    }

    init {
        instance = this
    }
}
