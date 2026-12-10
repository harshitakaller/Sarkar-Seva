package com.sarkarseva.app

import android.app.Application
import com.sarkarseva.app.data.local.LocalSchemeEngine
import com.sarkarseva.app.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class SarkarSevaApplication : Application() {
    lateinit var container: AppContainer
        private set

    lateinit var localSchemeEngine: LocalSchemeEngine
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        localSchemeEngine = LocalSchemeEngine(this)

        // Pre-copy & index all 3,397 schemes on IO and silently wake Render API immediately
        appScope.launch {
            runCatching { localSchemeEngine.warmUp() }
        }
        appScope.launch {
            runCatching {
                val client = OkHttpClient.Builder()
                    .connectTimeout(25, TimeUnit.SECONDS)
                    .readTimeout(25, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder()
                    .url("${BuildConfig.API_BASE_URL}/capabilities")
                    .get()
                    .build()
                client.newCall(req).execute().close()
            }
        }
    }
}
