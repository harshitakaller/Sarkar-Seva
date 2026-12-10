package com.sarkarseva.app.data.remote

import com.sarkarseva.app.domain.model.ProfileFacts
import com.sarkarseva.app.domain.model.UserAccount
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ErrorDetailDto(
    val detail: String? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class SignUpRequestDto(
    val name: String,
    val email: String,
    val password: String,
)

@Serializable
data class SignInRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class AuthTokenResponseDto(
    @SerialName("access_token") val accessToken: String,
    val user: UserAccount,
)

@Serializable
data class SaveProfileRequestDto(
    val facts: ProfileFacts,
)

@Serializable
data class ExtractRequestDto(
    val text: String,
    val locale: String = "en-IN",
)

@Serializable
data class AnswerRequestDto(
    @SerialName("session_id") val sessionId: String,
    val field: String,
    val value: JsonElement,
)

@Serializable
data class MatchesRequestDto(
    @SerialName("session_id") val sessionId: String,
    val facts: ProfileFacts,
    val limit: Int = 10,
    val lang: String = "en",
)

@Serializable
data class NextQuestionRequestDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("run_id") val runId: String,
)

@Serializable
data class AssistantRequestDto(
    val question: String,
    val lang: String = "en",
)

fun toJsonValue(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Boolean -> JsonPrimitive(value)
    is Int -> JsonPrimitive(value)
    is Long -> JsonPrimitive(value)
    is Double -> JsonPrimitive(value)
    is Float -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is List<*> -> JsonArray(value.map { JsonPrimitive(it.toString()) })
    else -> JsonPrimitive(value.toString())
}
