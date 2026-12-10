package com.sarkarseva.app.di

import android.content.Context
import android.content.SharedPreferences
import com.sarkarseva.app.BuildConfig
import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.repository.AuthRepositoryImpl
import com.sarkarseva.app.data.repository.MatchingRepositoryImpl
import com.sarkarseva.app.data.repository.SavedSchemesRepositoryImpl
import com.sarkarseva.app.data.repository.SchemeRepositoryImpl
import com.sarkarseva.app.domain.repository.AuthRepository
import com.sarkarseva.app.domain.repository.MatchingRepository
import com.sarkarseva.app.domain.repository.SavedSchemesRepository
import com.sarkarseva.app.domain.repository.SchemeRepository

class AppContainer(context: Context) {
    val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "sarkarseva_prefs",
        Context.MODE_PRIVATE,
    )

    private val httpClient = ApiHttpClient()

    val authRepository: AuthRepository = AuthRepositoryImpl(
        authBaseUrl = BuildConfig.AUTH_BASE_URL.trimEnd('/'),
        http = httpClient,
        prefs = prefs,
    )

    val schemeRepository: SchemeRepository = SchemeRepositoryImpl(
        apiBaseUrl = BuildConfig.API_BASE_URL.trimEnd('/'),
        http = httpClient,
    )

    val matchingRepository: MatchingRepository = MatchingRepositoryImpl(
        apiBaseUrl = BuildConfig.API_BASE_URL.trimEnd('/'),
        http = httpClient,
    )

    val savedSchemesRepository: SavedSchemesRepository = SavedSchemesRepositoryImpl(
        prefs = prefs,
        json = httpClient.json,
    )
}
