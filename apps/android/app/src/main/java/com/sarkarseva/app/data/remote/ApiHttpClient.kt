package com.sarkarseva.app.data.remote

import com.sarkarseva.app.core.ApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class ApiHttpClient(
    val json: Json = defaultJson,
    private val client: OkHttpClient = defaultOkHttpClient,
) {
    suspend inline fun <reified T> get(
        url: String,
        bearerToken: String? = null,
    ): T {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        val body = executeWithRecovery(builder.build(), retryOnTransient = true)
        return json.decodeFromString(body)
    }

    suspend inline fun <reified Req, reified Res> post(
        url: String,
        payload: Req,
        bearerToken: String? = null,
    ): Res {
        val encoded = json.encodeToString(payload)
        val builder = Request.Builder()
            .url(url)
            .post(encoded.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        val body = executeWithRecovery(builder.build(), retryOnTransient = false)
        return json.decodeFromString(body)
    }

    suspend inline fun <reified Req, reified Res> put(
        url: String,
        payload: Req,
        bearerToken: String? = null,
    ): Res {
        val encoded = json.encodeToString(payload)
        val builder = Request.Builder()
            .url(url)
            .put(encoded.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        val body = executeWithRecovery(builder.build(), retryOnTransient = false)
        return json.decodeFromString(body)
    }

    suspend fun postEmpty(url: String, bearerToken: String? = null): String {
        val builder = Request.Builder()
            .url(url)
            .post("{}".toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        return executeWithRecovery(builder.build(), retryOnTransient = false)
    }

    suspend fun delete(url: String, bearerToken: String? = null) {
        val builder = Request.Builder()
            .url(url)
            .delete()
            .header("Accept", "application/json")
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        executeWithRecovery(builder.build(), retryOnTransient = false)
    }

    suspend fun executeWithRecovery(
        request: Request,
        retryOnTransient: Boolean,
    ): String = withContext(Dispatchers.IO) {
        var attempt = 0
        while (true) {
            try {
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (retryOnTransient && attempt == 0 && response.code in listOf(502, 503, 504)) {
                        attempt++
                        return@use
                    }
                    if (!response.isSuccessful) {
                        val message = extractErrorDetail(raw)
                            ?: raw.take(300).ifBlank { "Request failed (${response.code})" }
                        throw ApiException(
                            code = "HTTP_${response.code}",
                            message = "${request.url.encodedPath}: $message",
                            statusCode = response.code,
                        )
                    }
                    return@withContext raw
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: SocketTimeoutException) {
                if (retryOnTransient && attempt == 0) {
                    attempt++
                    continue
                }
                throw ApiException(
                    code = "TIMEOUT",
                    message = "The service is taking longer to respond. Please try again.",
                )
            } catch (e: IOException) {
                if (retryOnTransient && attempt == 0) {
                    attempt++
                    continue
                }
                throw ApiException(
                    code = "NETWORK_ERROR",
                    message = "Unable to reach SarkarSeva servers. Check your internet connection.",
                )
            }
        }
        throw ApiException("NETWORK_ERROR", "Unexpected network failure")
    }

    private fun extractErrorDetail(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            val element = json.parseToJsonElement(raw)
            val obj = element as? kotlinx.serialization.json.JsonObject ?: return@runCatching null
            val detail = obj["detail"]
            when (detail) {
                is kotlinx.serialization.json.JsonPrimitive -> detail.content
                is kotlinx.serialization.json.JsonArray -> {
                    detail.firstOrNull()?.let { item ->
                        (item as? kotlinx.serialization.json.JsonObject)?.get("msg")
                            ?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
                    }
                }
                else -> (obj["error"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                    ?: (obj["message"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            }
        }.getOrNull()
    }

    companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            explicitNulls = true
            coerceInputValues = true
        }

        val defaultOkHttpClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
