package com.sarkarseva.app.data.repository

import com.sarkarseva.app.data.remote.ApiHttpClient
import com.sarkarseva.app.data.remote.AssistantRequestDto
import com.sarkarseva.app.domain.model.AppCapabilities
import com.sarkarseva.app.domain.model.AssistantResponse
import com.sarkarseva.app.domain.model.CatalogueDetail
import com.sarkarseva.app.domain.model.CatalogueListing
import com.sarkarseva.app.domain.model.GuidanceResponse
import com.sarkarseva.app.domain.repository.SchemeRepository
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.net.URLEncoder

class SchemeRepositoryImpl(
    private val apiBaseUrl: String,
    private val http: ApiHttpClient,
) : SchemeRepository {

    override suspend fun getCapabilities(): Result<AppCapabilities> = runCatching {
        http.get("$apiBaseUrl/capabilities")
    }

    override suspend fun listCatalogue(
        query: String,
        category: String?,
        governmentLevel: String?,
        offset: Int,
        limit: Int,
        lang: String,
    ): Result<CatalogueListing> = runCatching {
        val builder = "${apiBaseUrl.trimEnd('/')}/catalogue".toHttpUrl().newBuilder()
            .addQueryParameter("offset", offset.toString())
            .addQueryParameter("limit", limit.toString())
        if (query.isNotBlank()) builder.addQueryParameter("q", query.trim())
        if (!category.isNullOrBlank()) builder.addQueryParameter("category", category)
        if (!governmentLevel.isNullOrBlank()) builder.addQueryParameter("government_level", governmentLevel)
        if (lang != "en") builder.addQueryParameter("lang", lang)
        http.get(builder.build().toString())
    }

    override suspend fun getCatalogueDetail(slug: String, lang: String): Result<CatalogueDetail> = runCatching {
        val encodedSlug = URLEncoder.encode(slug, "UTF-8").replace("+", "%20")
        val builder = "${apiBaseUrl.trimEnd('/')}/catalogue/$encodedSlug".toHttpUrl().newBuilder()
        if (lang != "en") builder.addQueryParameter("lang", lang)
        http.get(builder.build().toString())
    }

    override suspend fun askAssistant(question: String, lang: String): Result<AssistantResponse> = runCatching {
        http.post(
            url = "${apiBaseUrl.trimEnd('/')}/assistant",
            payload = AssistantRequestDto(question = question.trim(), lang = lang),
        )
    }

    override suspend fun getGuidance(schemeId: String, sessionId: String?): Result<GuidanceResponse> = runCatching {
        val encodedId = URLEncoder.encode(schemeId, "UTF-8").replace("+", "%20")
        val builder = "${apiBaseUrl.trimEnd('/')}/guidance/$encodedId".toHttpUrl().newBuilder()
        if (!sessionId.isNullOrBlank()) builder.addQueryParameter("session_id", sessionId)
        http.get(builder.build().toString())
    }
}
