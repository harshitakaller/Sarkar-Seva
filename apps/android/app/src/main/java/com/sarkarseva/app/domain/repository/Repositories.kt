package com.sarkarseva.app.domain.repository

import com.sarkarseva.app.domain.model.AnswerResult
import com.sarkarseva.app.domain.model.AppCapabilities
import com.sarkarseva.app.domain.model.AssistantResponse
import com.sarkarseva.app.domain.model.CatalogueDetail
import com.sarkarseva.app.domain.model.CatalogueListing
import com.sarkarseva.app.domain.model.ExtractionResult
import com.sarkarseva.app.domain.model.GuidanceResponse
import com.sarkarseva.app.domain.model.MatchesResponse
import com.sarkarseva.app.domain.model.NextQuestion
import com.sarkarseva.app.domain.model.ProfileFacts
import com.sarkarseva.app.domain.model.ProfileSession
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.domain.model.UserAccount
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun restoreSession(): Result<UserAccount?>
    suspend fun signIn(email: String, password: String): Result<UserAccount>
    suspend fun signUp(name: String, email: String, password: String): Result<UserAccount>
    suspend fun signOut(): Result<Unit>
    suspend fun saveProfileFacts(facts: ProfileFacts): Result<UserAccount>
    suspend fun clearProfileFacts(): Result<UserAccount>
}

interface SchemeRepository {
    suspend fun getCapabilities(): Result<AppCapabilities>
    suspend fun listCatalogue(
        query: String = "",
        category: String? = null,
        governmentLevel: String? = null,
        offset: Int = 0,
        limit: Int = 20,
        lang: String = "en",
    ): Result<CatalogueListing>

    suspend fun getCatalogueDetail(slug: String, lang: String = "en"): Result<CatalogueDetail>
    suspend fun askAssistant(question: String, lang: String = "en"): Result<AssistantResponse>
    suspend fun getGuidance(schemeId: String, sessionId: String?): Result<GuidanceResponse>
}

interface MatchingRepository {
    suspend fun createSession(): Result<ProfileSession>
    suspend fun deleteSession(sessionId: String): Result<Unit>
    suspend fun extractProfile(text: String, lang: String): Result<ExtractionResult>
    suspend fun answerQuestion(sessionId: String, field: String, value: Any?): Result<AnswerResult>
    suspend fun fetchMatches(
        sessionId: String,
        facts: ProfileFacts,
        lang: String = "en",
        limit: Int = 10,
    ): Result<MatchesResponse>

    suspend fun nextQuestion(sessionId: String, runId: String): Result<NextQuestion>
}

interface SavedSchemesRepository {
    fun observeSavedSchemes(): Flow<List<SavedSchemeItem>>
    suspend fun saveScheme(item: SavedSchemeItem): Result<Unit>
    suspend fun removeScheme(idOrSlug: String): Result<Unit>
}
