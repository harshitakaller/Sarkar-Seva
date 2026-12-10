package com.sarkarseva.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File

class LocalSchemeEngine(private val context: Context) {

    private companion object {
        const val ASSET_NAME = "sarkarseva_schemes.db"
        const val DB_FILE_NAME = "sarkarseva_schemes_v2.db"
        const val SCHEMA_VERSION = "2"
    }

    private val initLock = Any()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var db: SQLiteDatabase? = null

    @Volatile
    private var indexEntries: List<SearchIndexEntry> = emptyList()

    @Volatile
    private var categories: List<String> = emptyList()

    fun warmUp() {
        ensureReady()
    }

    private fun ensureReady(): SQLiteDatabase {
        db?.let { existing ->
            if (existing.isOpen && indexEntries.isNotEmpty()) return existing
        }
        synchronized(initLock) {
            db?.let { existing ->
                if (existing.isOpen && indexEntries.isNotEmpty()) return existing
            }

            val dbFile = File(context.filesDir, DB_FILE_NAME)
            val markerFile = File(context.filesDir, "$DB_FILE_NAME.version")
            val installedVersion = if (markerFile.exists()) markerFile.readText().trim() else ""

            if (!dbFile.exists() || dbFile.length() == 0L || installedVersion != SCHEMA_VERSION) {
                val tmp = File(context.filesDir, "$DB_FILE_NAME.tmp")
                if (tmp.exists()) tmp.delete()
                context.assets.open(ASSET_NAME).use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 65536)
                    }
                }
                if (dbFile.exists()) dbFile.delete()
                tmp.renameTo(dbFile)
                markerFile.writeText(SCHEMA_VERSION)
            }

            val opened = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE,
            )
            // Ensure tables exist cleanly without WAL temp clutter when packaged read-mostly
            val loadedCats = ArrayList<String>(16)
            opened.rawQuery("SELECT name FROM categories ORDER BY name", null).use { c ->
                while (c.moveToNext()) loadedCats.add(c.getString(0))
            }

            val loadedEntries = ArrayList<SearchIndexEntry>(3500)
            opened.rawQuery(
                "SELECT id, slug, name_cf, summary_cf, government_level, raw_categories_json FROM schemes ORDER BY id",
                null,
            ).use { c ->
                while (c.moveToNext()) {
                    val rawCats = parseStringArray(c.getString(5)).toSet()
                    loadedEntries.add(
                        SearchIndexEntry(
                            id = c.getInt(0),
                            slug = c.getString(1),
                            nameLower = c.getString(2),
                            summaryLower = c.getString(3),
                            level = c.getString(4),
                            rawCategories = rawCats,
                        ),
                    )
                }
            }

            categories = loadedCats
            indexEntries = loadedEntries
            db = opened
            return opened
        }
    }

    fun capabilitiesJson(): String =
        """{"speech":true,"profile_extraction":true}"""

    fun catalogueListJson(
        query: String,
        category: String,
        level: String,
        offset: Int,
        limit: Int,
        lang: String,
        allowPartialFallback: Boolean = false,
    ): String? {
        val database = ensureReady()
        val normalizedLang = normalizeLang(lang)

        if (normalizedLang != "en") {
            val cacheKey = "cat:$normalizedLang:${query.trim()}|${category.trim()}|${level.trim()}|$offset|$limit"
            getCachedApiResponse(database, cacheKey)?.let { return it }
        }

        val matchedIds = SchemeSearchLogic.rankIds(indexEntries, query, category, level)
        val total = matchedIds.size
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 60)
        val pageIds = if (safeOffset < total) {
            matchedIds.subList(safeOffset, minOf(safeOffset + safeLimit, total))
        } else {
            emptyList()
        }

        val items = fetchSummaryRows(database, pageIds)

        if (normalizedLang != "en" && items.isNotEmpty()) {
            val slugs = items.map { it.slug }
            val translations = fetchCardTranslations(database, slugs, normalizedLang)
            val allTranslated = translations.size == items.size
            if (!allTranslated && !allowPartialFallback) {
                return null
            }
            val array = buildJsonArray {
                for (item in items) {
                    val tr = translations[item.slug]
                    add(
                        buildJsonObject {
                            put("slug", item.slug)
                            put("name", tr?.first ?: item.name)
                            put("category", SchemeSearchLogic.translateCategory(item.category, normalizedLang))
                            put("government_level", item.governmentLevel)
                            put("summary", tr?.second ?: item.summaryShort)
                            put("verification_status", "unverified")
                            put("scheme_url", item.schemeUrl)
                            put("portal_urls", stringArrayToJson(item.portalUrls))
                        },
                    )
                }
            }
            return buildJsonObject {
                put("items", array)
                put("total", total)
                put("offset", safeOffset)
                put("limit", safeLimit)
                put("categories", stringArrayToJson(categories))
                put("notice", SchemeSearchLogic.NOTICE)
            }.toString()
        }

        val array = buildJsonArray {
            for (item in items) {
                add(
                    buildJsonObject {
                        put("slug", item.slug)
                        put("name", item.name)
                        put(
                            "category",
                            if (normalizedLang == "en") item.category
                            else SchemeSearchLogic.translateCategory(item.category, normalizedLang),
                        )
                        put("government_level", item.governmentLevel)
                        put("summary", item.summaryShort)
                        put("verification_status", "unverified")
                        put("scheme_url", item.schemeUrl)
                        put("portal_urls", stringArrayToJson(item.portalUrls))
                    },
                )
            }
        }
        return buildJsonObject {
            put("items", array)
            put("total", total)
            put("offset", safeOffset)
            put("limit", safeLimit)
            put("categories", stringArrayToJson(categories))
            put("notice", SchemeSearchLogic.NOTICE)
        }.toString()
    }

    fun catalogueDetailJson(
        slug: String,
        lang: String,
        allowUntranslatedFallback: Boolean = false,
    ): String? {
        val database = ensureReady()
        val normalizedLang = normalizeLang(lang)
        val cleanSlug = slug.trim().lowercase()

        if (normalizedLang != "en") {
            getCachedApiResponse(database, "detail:$normalizedLang:$cleanSlug")?.let { return it }
        }

        val detail = fetchDetailRow(database, cleanSlug) ?: return null

        var translatedFields: Map<String, String>? = null
        if (normalizedLang != "en") {
            translatedFields = fetchDetailTranslation(database, cleanSlug, normalizedLang)
            if (translatedFields == null && !allowUntranslatedFallback) {
                return null
            }
        }

        return buildJsonObject {
            put("slug", detail.slug)
            put("name", translatedFields?.get("name") ?: detail.name)
            put("category", SchemeSearchLogic.translateCategory(detail.category, normalizedLang))
            put("government_level", detail.governmentLevel)
            put("summary", translatedFields?.get("summary") ?: detail.summary)
            put("benefits", translatedFields?.get("benefits") ?: detail.benefits)
            put("eligibility", translatedFields?.get("eligibility") ?: detail.eligibility)
            put("application", translatedFields?.get("application") ?: detail.application)
            put("documents", translatedFields?.get("documents") ?: detail.documents)
            put("verification_status", "unverified")
            put("official_url", JsonNull)
            put("dataset_url", detail.datasetUrl)
            put("scheme_url", detail.schemeUrl)
            put("portal_urls", stringArrayToJson(detail.portalUrls))
            put("notice", SchemeSearchLogic.NOTICE)
        }.toString()
    }

    fun assistantJson(
        question: String,
        lang: String,
        allowFallbackForRegional: Boolean = false,
    ): String? {
        val database = ensureReady()
        val normalizedLang = normalizeLang(lang)
        val cleanQuestion = question.trim()

        if (normalizedLang != "en") {
            getCachedApiResponse(database, "ask:$normalizedLang:$cleanQuestion")?.let { return it }
            if (!allowFallbackForRegional) {
                return null
            }
        }

        val ids = SchemeSearchLogic.retrieveAssistantIds(indexEntries, cleanQuestion, limit = 5)
        val rows = fetchSummaryRows(database, ids)
        val cardTranslations = if (normalizedLang != "en" && rows.isNotEmpty()) {
            fetchCardTranslations(database, rows.map { it.slug }, normalizedLang)
        } else {
            emptyMap()
        }

        val sourcesJson = buildJsonArray {
            for (row in rows) {
                val tr = cardTranslations[row.slug]
                val excerptText = tr?.second ?: SchemeSearchLogic.relevantExcerpt(row.summaryFull, cleanQuestion)
                add(
                    buildJsonObject {
                        put("slug", row.slug)
                        put("name", tr?.first ?: row.name)
                        put("excerpt", excerptText)
                        put("verification_status", "unverified")
                        put("scheme_url", row.schemeUrl)
                        put("portal_urls", stringArrayToJson(row.portalUrls))
                    },
                )
            }
        }

        return buildJsonObject {
            put("mode", "extractive")
            put("answer", SchemeSearchLogic.assistantAnswerText(rows.isNotEmpty(), normalizedLang))
            put("sources", sourcesJson)
            put("notice", SchemeSearchLogic.NOTICE)
        }.toString()
    }

    fun cacheCatalogueListResponse(
        query: String,
        category: String,
        level: String,
        offset: Int,
        limit: Int,
        lang: String,
        responseJson: String,
    ) {
        val normalizedLang = normalizeLang(lang)
        if (normalizedLang == "en") return
        val database = ensureReady()
        runCatching {
            val obj = json.parseToJsonElement(responseJson).jsonObject
            val items = obj["items"]?.jsonArray ?: return
            if (items.isNotEmpty()) {
                val key = "cat:$normalizedLang:${query.trim()}|${category.trim()}|${level.trim()}|$offset|$limit"
                putCachedApiResponse(database, key, normalizedLang, responseJson)
                for (el in items) {
                    val item = el.jsonObject
                    val slug = item["slug"]?.jsonPrimitive?.contentOrNull ?: continue
                    val name = item["name"]?.jsonPrimitive?.contentOrNull ?: continue
                    val summary = item["summary"]?.jsonPrimitive?.contentOrNull ?: continue
                    val cardPayload = buildJsonObject {
                        put("name", name)
                        put("summary", summary)
                    }.toString()
                    putTranslation(database, "$normalizedLang:card:$slug", normalizedLang, cardPayload)
                }
            }
        }
    }

    fun cacheCatalogueDetailResponse(slug: String, lang: String, responseJson: String) {
        val normalizedLang = normalizeLang(lang)
        if (normalizedLang == "en") return
        val database = ensureReady()
        val cleanSlug = slug.trim().lowercase()
        runCatching {
            val obj = json.parseToJsonElement(responseJson).jsonObject
            putCachedApiResponse(database, "detail:$normalizedLang:$cleanSlug", normalizedLang, responseJson)
            val detailPayload = buildJsonObject {
                put("name", obj["name"]?.jsonPrimitive?.contentOrNull ?: "")
                put("summary", obj["summary"]?.jsonPrimitive?.contentOrNull ?: "")
                put("benefits", obj["benefits"]?.jsonPrimitive?.contentOrNull ?: "")
                put("eligibility", obj["eligibility"]?.jsonPrimitive?.contentOrNull ?: "")
                put("application", obj["application"]?.jsonPrimitive?.contentOrNull ?: "")
                put("documents", obj["documents"]?.jsonPrimitive?.contentOrNull ?: "")
            }.toString()
            putTranslation(database, "$normalizedLang:detail:$cleanSlug", normalizedLang, detailPayload)
        }
    }

    fun cacheAssistantResponse(question: String, lang: String, responseJson: String) {
        val normalizedLang = normalizeLang(lang)
        if (normalizedLang == "en") return
        val database = ensureReady()
        runCatching {
            val obj = json.parseToJsonElement(responseJson).jsonObject
            val sources = obj["sources"]?.jsonArray ?: JsonArray(emptyList())
            if (sources.isNotEmpty()) {
                putCachedApiResponse(database, "ask:$normalizedLang:${question.trim()}", normalizedLang, responseJson)
            }
        }
    }

    private data class SummaryRow(
        val id: Int,
        val slug: String,
        val name: String,
        val category: String,
        val governmentLevel: String,
        val summaryShort: String,
        val summaryFull: String,
        val schemeUrl: String,
        val portalUrls: List<String>,
    )

    private data class DetailRow(
        val slug: String,
        val name: String,
        val category: String,
        val governmentLevel: String,
        val summary: String,
        val benefits: String,
        val eligibility: String,
        val application: String,
        val documents: String,
        val schemeUrl: String,
        val portalUrls: List<String>,
        val datasetUrl: String,
    )

    private fun fetchSummaryRows(database: SQLiteDatabase, ids: List<Int>): List<SummaryRow> {
        if (ids.isEmpty()) return emptyList()
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        val byId = HashMap<Int, SummaryRow>(ids.size)
        database.rawQuery(
            "SELECT id, slug, name, category, government_level, summary_short, summary, scheme_url, portal_urls_json " +
                "FROM schemes WHERE id IN ($placeholders)",
            args,
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getInt(0)
                byId[id] = SummaryRow(
                    id = id,
                    slug = c.getString(1),
                    name = c.getString(2),
                    category = c.getString(3),
                    governmentLevel = c.getString(4),
                    summaryShort = c.getString(5),
                    summaryFull = c.getString(6),
                    schemeUrl = c.getString(7),
                    portalUrls = parseStringArray(c.getString(8)),
                )
            }
        }
        return ids.mapNotNull { byId[it] }
    }

    private fun fetchDetailRow(database: SQLiteDatabase, slug: String): DetailRow? {
        database.rawQuery(
            "SELECT slug, name, category, government_level, summary, benefits, eligibility, application, documents, scheme_url, portal_urls_json, dataset_url " +
                "FROM schemes WHERE slug = ? LIMIT 1",
            arrayOf(slug),
        ).use { c ->
            if (!c.moveToFirst()) return null
            return DetailRow(
                slug = c.getString(0),
                name = c.getString(1),
                category = c.getString(2),
                governmentLevel = c.getString(3),
                summary = c.getString(4),
                benefits = c.getString(5),
                eligibility = c.getString(6),
                application = c.getString(7),
                documents = c.getString(8),
                schemeUrl = c.getString(9),
                portalUrls = parseStringArray(c.getString(10)),
                datasetUrl = c.getString(11),
            )
        }
    }

    private fun fetchCardTranslations(
        database: SQLiteDatabase,
        slugs: List<String>,
        lang: String,
    ): Map<String, Pair<String, String>> {
        if (slugs.isEmpty()) return emptyMap()
        val keys = slugs.map { "$lang:card:$it" }
        val placeholders = keys.joinToString(",") { "?" }
        val result = HashMap<String, Pair<String, String>>(slugs.size)
        database.rawQuery(
            "SELECT cache_key, payload_json FROM scheme_translations WHERE cache_key IN ($placeholders)",
            keys.toTypedArray(),
        ).use { c ->
            val prefix = "$lang:card:"
            while (c.moveToNext()) {
                val key = c.getString(0)
                val slug = key.removePrefix(prefix)
                runCatching {
                    val obj = json.parseToJsonElement(c.getString(1)).jsonObject
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull
                    val summary = obj["summary"]?.jsonPrimitive?.contentOrNull
                    if (!name.isNullOrBlank() && !summary.isNullOrBlank()) {
                        result[slug] = name to summary
                    }
                }
            }
        }
        return result
    }

    private fun fetchDetailTranslation(
        database: SQLiteDatabase,
        slug: String,
        lang: String,
    ): Map<String, String>? {
        val key = "$lang:detail:$slug"
        database.rawQuery(
            "SELECT payload_json FROM scheme_translations WHERE cache_key = ? LIMIT 1",
            arrayOf(key),
        ).use { c ->
            if (!c.moveToFirst()) return null
            return runCatching {
                val obj = json.parseToJsonElement(c.getString(0)).jsonObject
                mapOf(
                    "name" to (obj["name"]?.jsonPrimitive?.contentOrNull ?: ""),
                    "summary" to (obj["summary"]?.jsonPrimitive?.contentOrNull ?: ""),
                    "benefits" to (obj["benefits"]?.jsonPrimitive?.contentOrNull ?: ""),
                    "eligibility" to (obj["eligibility"]?.jsonPrimitive?.contentOrNull ?: ""),
                    "application" to (obj["application"]?.jsonPrimitive?.contentOrNull ?: ""),
                    "documents" to (obj["documents"]?.jsonPrimitive?.contentOrNull ?: ""),
                ).filterValues { it.isNotBlank() }
            }.getOrNull()?.takeIf { it.containsKey("name") && it.containsKey("summary") }
        }
    }

    private fun getCachedApiResponse(database: SQLiteDatabase, key: String): String? {
        database.rawQuery(
            "SELECT response_json FROM api_cache WHERE cache_key = ? LIMIT 1",
            arrayOf(key),
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    private fun putCachedApiResponse(database: SQLiteDatabase, key: String, lang: String, responseJson: String) {
        val values = ContentValues().apply {
            put("cache_key", key)
            put("lang", lang)
            put("response_json", responseJson)
            put("updated_at", System.currentTimeMillis())
        }
        database.insertWithOnConflict("api_cache", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun putTranslation(database: SQLiteDatabase, key: String, lang: String, payloadJson: String) {
        val values = ContentValues().apply {
            put("cache_key", key)
            put("lang", lang)
            put("payload_json", payloadJson)
        }
        database.insertWithOnConflict("scheme_translations", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun parseStringArray(raw: String): List<String> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull }
        }.getOrDefault(emptyList())
    }

    private fun stringArrayToJson(values: List<String>): JsonArray =
        buildJsonArray {
            for (v in values) add(JsonPrimitive(v))
        }

    private fun normalizeLang(lang: String?): String = when (lang?.lowercase()?.trim()) {
        "hi" -> "hi"
        "kn" -> "kn"
        else -> "en"
    }
}
