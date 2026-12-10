package com.sarkarseva.app.data.repository

import android.content.SharedPreferences
import com.sarkarseva.app.core.ApiException
import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.remote.AuthTokenResponseDto
import com.sarkarseva.app.data.remote.SaveProfileRequestDto
import com.sarkarseva.app.data.remote.SignInRequestDto
import com.sarkarseva.app.data.remote.SignUpRequestDto
import com.sarkarseva.app.domain.model.ProfileFacts
import com.sarkarseva.app.domain.model.UserAccount
import com.sarkarseva.app.domain.repository.AuthRepository

class AuthRepositoryImpl(
    private val authBaseUrl: String,
    private val http: ApiHttpClient,
    private val prefs: SharedPreferences,
) : AuthRepository {

    private var cachedToken: String?
        get() = prefs.getString(KEY_AUTH_TOKEN, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_AUTH_TOKEN)
                else putString(KEY_AUTH_TOKEN, value)
            }.apply()
        }

    override suspend fun restoreSession(): Result<UserAccount?> = runCatching {
        val token = cachedToken ?: return@runCatching null
        try {
            http.get<UserAccount>("$authBaseUrl/me", bearerToken = token)
        } catch (e: ApiException) {
            if (e.statusCode == 401) {
                cachedToken = null
                null
            } else {
                throw e
            }
        }
    }

    override suspend fun signIn(email: String, password: String): Result<UserAccount> = runCatching {
        val res = http.post<SignInRequestDto, AuthTokenResponseDto>(
            url = "$authBaseUrl/signin",
            payload = SignInRequestDto(email = email.trim(), password = password),
        )
        cachedToken = res.accessToken
        res.user
    }

    override suspend fun signUp(
        name: String,
        email: String,
        password: String,
    ): Result<UserAccount> = runCatching {
        val res = http.post<SignUpRequestDto, AuthTokenResponseDto>(
            url = "$authBaseUrl/signup",
            payload = SignUpRequestDto(
                name = name.trim(),
                email = email.trim(),
                password = password,
            ),
        )
        cachedToken = res.accessToken
        res.user
    }

    override suspend fun signOut(): Result<Unit> = runCatching {
        val token = cachedToken
        if (!token.isNullOrBlank()) {
            runCatching { http.postEmpty("$authBaseUrl/signout", bearerToken = token) }
        }
        cachedToken = null
    }

    override suspend fun saveProfileFacts(facts: ProfileFacts): Result<UserAccount> = runCatching {
        val token = cachedToken ?: throw ApiException("UNAUTHORIZED", "Sign in required", 401)
        http.put<SaveProfileRequestDto, UserAccount>(
            url = "$authBaseUrl/profile",
            payload = SaveProfileRequestDto(facts = facts),
            bearerToken = token,
        )
    }

    override suspend fun clearProfileFacts(): Result<UserAccount> = runCatching {
        val token = cachedToken ?: throw ApiException("UNAUTHORIZED", "Sign in required", 401)
        http.delete("$authBaseUrl/profile", bearerToken = token)
        http.get<UserAccount>("$authBaseUrl/me", bearerToken = token)
    }

    companion object {
        private const val KEY_AUTH_TOKEN = "sarkarseva_citizen_token"
    }
}
