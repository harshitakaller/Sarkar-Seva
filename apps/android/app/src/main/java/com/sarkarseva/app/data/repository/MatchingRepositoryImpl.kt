package com.sarkarseva.app.data.repository

import com.sarkarseva.app.data.remote.AnswerRequestDto
import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.remote.ExtractRequestDto
import com.sarkarseva.app.data.remote.MatchesRequestDto
import com.sarkarseva.app.data.remote.NextQuestionRequestDto
import com.sarkarseva.app.data.remote.toJsonValue
import com.sarkarseva.app.domain.model.AnswerResult
import com.sarkarseva.app.domain.model.ExtractionResult
import com.sarkarseva.app.domain.model.MatchesResponse
import com.sarkarseva.app.domain.model.NextQuestion
import com.sarkarseva.app.domain.model.ProfileFacts
import com.sarkarseva.app.domain.model.ProfileSession
import com.sarkarseva.app.domain.repository.MatchingRepository
import kotlinx.serialization.encodeToString

class MatchingRepositoryImpl(
    private val apiBaseUrl: String,
    private val http: ApiHttpClient,
) : MatchingRepository {

    override suspend fun createSession(): Result<ProfileSession> = runCatching {
        val raw = http.postEmpty("$apiBaseUrl/profiles/sessions")
        http.json.decodeFromString(raw)
    }

    override suspend fun deleteSession(sessionId: String): Result<Unit> = runCatching {
        http.delete("$apiBaseUrl/profiles/sessions/$sessionId")
    }

    override suspend fun extractProfile(text: String, lang: String): Result<ExtractionResult> = runCatching {
        val localeTag = when (lang) {
            "hi" -> "hi-IN"
            "kn" -> "kn-IN"
            else -> "en-IN"
        }
        http.post(
            url = "$apiBaseUrl/profiles/extract",
            payload = ExtractRequestDto(text = text.trim(), locale = localeTag),
        )
    }

    override suspend fun answerQuestion(
        sessionId: String,
        field: String,
        value: Any?,
    ): Result<AnswerResult> = runCatching {
        http.post(
            url = "$apiBaseUrl/profiles/answers",
            payload = AnswerRequestDto(
                sessionId = sessionId,
                field = field,
                value = toJsonValue(value),
            ),
        )
    }

    override suspend fun fetchMatches(
        sessionId: String,
        facts: ProfileFacts,
        lang: String,
        limit: Int,
    ): Result<MatchesResponse> = runCatching {
        http.post(
            url = "$apiBaseUrl/matches",
            payload = MatchesRequestDto(
                sessionId = sessionId,
                facts = facts,
                limit = limit,
                lang = if (lang in listOf("en", "hi", "kn")) lang else "en",
            ),
        )
    }

    override suspend fun nextQuestion(sessionId: String, runId: String): Result<NextQuestion> = runCatching {
        http.post(
            url = "$apiBaseUrl/questions/next",
            payload = NextQuestionRequestDto(sessionId = sessionId, runId = runId),
        )
    }
}
