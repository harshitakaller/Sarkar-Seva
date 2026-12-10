package com.sarkarseva.app.bridge

import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.sarkarseva.app.BuildConfig
import com.sarkarseva.app.data.local.LocalSchemeEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.lang.ref.WeakReference

class SarkarSevaBridge(
    private val engine: LocalSchemeEngine,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var webViewRef: WeakReference<WebView>? = null
    private val json = Json { ignoreUnknownKeys = true }

    fun attach(webView: WebView) {
        webViewRef = WeakReference(webView)
        webView.addJavascriptInterface(this, NATIVE_NAME)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                DOCUMENT_START_JS,
                setOf("https://sarkarseva-v2.vercel.app"),
            )
        }
    }

    fun injectIfUnsupported(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            webView.evaluateJavascript(DOCUMENT_START_JS, null)
        }
    }

    @JavascriptInterface
    fun handleRequest(requestId: String, method: String, pathAndQuery: String, bodyJson: String) {
        scope.launch {
            val result = runCatching {
                dispatchLocal(method, pathAndQuery, bodyJson, allowFallback = false)
            }.getOrNull()
            deliverToJs(requestId, result)
        }
    }

    @JavascriptInterface
    fun fallbackRequest(requestId: String, method: String, pathAndQuery: String, bodyJson: String) {
        scope.launch {
            val result = runCatching {
                dispatchLocal(method, pathAndQuery, bodyJson, allowFallback = true)
            }.getOrNull()
            deliverToJs(requestId, result)
        }
    }

    @JavascriptInterface
    fun cacheResponse(method: String, pathAndQuery: String, bodyJson: String, responseJson: String) {
        scope.launch {
            runCatching {
                val uri = Uri.parse("https://local$pathAndQuery")
                val path = uri.path ?: return@runCatching
                val upperMethod = method.uppercase()

                if (upperMethod == "GET" && path == "/catalogue") {
                    val q = uri.getQueryParameter("q") ?: ""
                    val category = uri.getQueryParameter("category") ?: ""
                    val level = uri.getQueryParameter("level") ?: ""
                    val offset = uri.getQueryParameter("offset")?.toIntOrNull() ?: 0
                    val limit = uri.getQueryParameter("limit")?.toIntOrNull() ?: 24
                    val lang = uri.getQueryParameter("lang") ?: "en"
                    engine.cacheCatalogueListResponse(q, category, level, offset, limit, lang, responseJson)
                } else if (upperMethod == "GET" && path.startsWith("/catalogue/")) {
                    val slug = path.removePrefix("/catalogue/").trim('/')
                    val lang = uri.getQueryParameter("lang") ?: "en"
                    if (slug.isNotEmpty()) {
                        engine.cacheCatalogueDetailResponse(slug, lang, responseJson)
                    }
                } else if (upperMethod == "POST" && path == "/assistant") {
                    val reqObj = runCatching { json.parseToJsonElement(bodyJson).jsonObject }.getOrNull()
                    val question = reqObj?.get("question")?.jsonPrimitive?.contentOrNull ?: ""
                    val lang = reqObj?.get("lang")?.jsonPrimitive?.contentOrNull ?: "en"
                    if (question.isNotBlank()) {
                        engine.cacheAssistantResponse(question, lang, responseJson)
                    }
                }
            }
        }
    }

    private fun dispatchLocal(
        method: String,
        pathAndQuery: String,
        bodyJson: String,
        allowFallback: Boolean,
    ): BridgeResult? {
        val uri = Uri.parse("https://local$pathAndQuery")
        val path = uri.path ?: return null
        val upperMethod = method.uppercase()

        return when {
            upperMethod == "GET" && path == "/capabilities" -> {
                BridgeResult(200, engine.capabilitiesJson())
            }
            upperMethod == "GET" && path == "/catalogue" -> {
                val q = uri.getQueryParameter("q") ?: ""
                val category = uri.getQueryParameter("category") ?: ""
                val level = uri.getQueryParameter("level") ?: ""
                val offset = uri.getQueryParameter("offset")?.toIntOrNull() ?: 0
                val limit = uri.getQueryParameter("limit")?.toIntOrNull() ?: 24
                val lang = uri.getQueryParameter("lang") ?: "en"
                val payload = engine.catalogueListJson(
                    query = q,
                    category = category,
                    level = level,
                    offset = offset,
                    limit = limit,
                    lang = lang,
                    allowPartialFallback = allowFallback,
                ) ?: return null
                BridgeResult(200, payload)
            }
            upperMethod == "GET" && path.startsWith("/catalogue/") -> {
                val slug = path.removePrefix("/catalogue/").trim('/')
                if (slug.isEmpty()) return null
                val lang = uri.getQueryParameter("lang") ?: "en"
                val payload = engine.catalogueDetailJson(
                    slug = slug,
                    lang = lang,
                    allowUntranslatedFallback = allowFallback,
                )
                if (payload != null) {
                    BridgeResult(200, payload)
                } else if (allowFallback) {
                    BridgeResult(404, """{"detail":"Scheme record not found."}""")
                } else {
                    null
                }
            }
            upperMethod == "POST" && path == "/assistant" -> {
                val reqObj = runCatching { json.parseToJsonElement(bodyJson).jsonObject }.getOrNull()
                val question = reqObj?.get("question")?.jsonPrimitive?.contentOrNull ?: ""
                val lang = reqObj?.get("lang")?.jsonPrimitive?.contentOrNull ?: "en"
                if (question.isBlank()) return null
                val payload = engine.assistantJson(
                    question = question,
                    lang = lang,
                    allowFallbackForRegional = allowFallback,
                ) ?: return null
                BridgeResult(200, payload)
            }
            else -> null
        }
    }

    private fun deliverToJs(requestId: String, result: BridgeResult?) {
        val webView = webViewRef?.get() ?: return
        val idQuoted = JSONObject.quote(requestId)
        val status = result?.status ?: 0
        val bodyQuoted = if (result != null) JSONObject.quote(result.body) else "null"
        val script = "window.__sarkarBridgeResolve && window.__sarkarBridgeResolve($idQuoted, $status, $bodyQuoted);"
        webView.post {
            webViewRef?.get()?.evaluateJavascript(script, null)
        }
    }

    private data class BridgeResult(val status: Int, val body: String)

    companion object {
        private const val NATIVE_NAME = "SarkarSevaNative"
        private const val API_PREFIX = BuildConfig.API_BASE_URL

        private val DOCUMENT_START_JS = """
            (function() {
              if (window.__sarkarFetchPatched) return;
              window.__sarkarFetchPatched = true;
              const API_PREFIX = ${JSONObject.quote(API_PREFIX)};
              const realFetch = window.fetch.bind(window);
              const pending = new Map();
              let seq = 0;

              window.__sarkarBridgeResolve = function(reqId, status, body) {
                const entry = pending.get(reqId);
                if (!entry) return;
                pending.delete(reqId);
                entry.resolve({ status: status, body: body });
              };

              function askNative(fnName, method, pathAndQuery, bodyStr) {
                return new Promise(function(resolve) {
                  const id = "r" + (++seq);
                  pending.set(id, { resolve: resolve });
                  try {
                    window.$NATIVE_NAME[fnName](id, method, pathAndQuery, bodyStr || "");
                  } catch (e) {
                    pending.delete(id);
                    resolve({ status: 0, body: null });
                  }
                });
              }

              function jsonResponse(status, body) {
                return new Response(body, {
                  status: status,
                  headers: { "Content-Type": "application/json" }
                });
              }

              function matchesLocalRoute(method, pathAndQuery) {
                const qIdx = pathAndQuery.indexOf("?");
                const path = qIdx >= 0 ? pathAndQuery.slice(0, qIdx) : pathAndQuery;
                if (method === "GET" && (path === "/capabilities" || path === "/catalogue" || path.startsWith("/catalogue/"))) {
                  return true;
                }
                if (method === "POST" && path === "/assistant") {
                  return true;
                }
                return false;
              }

              window.fetch = async function(input, init) {
                try {
                  const url = (typeof Request !== "undefined" && input instanceof Request)
                    ? input.url
                    : String(input || "");
                  if (!url.startsWith(API_PREFIX) || typeof window.$NATIVE_NAME === "undefined") {
                    return realFetch(input, init);
                  }
                  const pathAndQuery = url.slice(API_PREFIX.length) || "/";
                  const method = ((init && init.method) || (input && input.method) || "GET").toUpperCase();
                  if (!matchesLocalRoute(method, pathAndQuery)) {
                    return realFetch(input, init);
                  }

                  let bodyStr = "";
                  if (init && typeof init.body === "string") {
                    bodyStr = init.body;
                  } else if (input && typeof Request !== "undefined" && input instanceof Request) {
                    try { bodyStr = await input.clone().text(); } catch (_) {}
                  }

                  const localRes = await askNative("handleRequest", method, pathAndQuery, bodyStr);
                  if (localRes && localRes.status > 0 && localRes.body !== null) {
                    return jsonResponse(localRes.status, localRes.body);
                  }

                  // Regional (HI/KN) uncached miss: try live API with bounded 15s wait, cache & fallback gracefully
                  try {
                    const controller = new AbortController();
                    const timer = setTimeout(function() { controller.abort(); }, 15000);
                    if (init && init.signal) {
                      if (init.signal.aborted) controller.abort();
                      else init.signal.addEventListener("abort", function() { controller.abort(); }, { once: true });
                    }
                    const mergedInit = Object.assign({}, init || {}, { signal: controller.signal });
                    const netResp = await realFetch(input, mergedInit);
                    clearTimeout(timer);

                    if (netResp && netResp.ok) {
                      const text = await netResp.clone().text();
                      if (pathAndQuery.startsWith("/assistant")) {
                        try {
                          const parsed = JSON.parse(text);
                          if (!parsed.sources || parsed.sources.length === 0) {
                            const fbEmpty = await askNative("fallbackRequest", method, pathAndQuery, bodyStr);
                            if (fbEmpty && fbEmpty.status === 200 && fbEmpty.body) {
                              const fbParsed = JSON.parse(fbEmpty.body);
                              if (fbParsed.sources && fbParsed.sources.length > 0) {
                                return jsonResponse(200, fbEmpty.body);
                              }
                            }
                          }
                        } catch (_) {}
                      }
                      try { window.$NATIVE_NAME.cacheResponse(method, pathAndQuery, bodyStr, text); } catch (_) {}
                      return jsonResponse(netResp.status, text);
                    }
                  } catch (_) {}

                  const fb = await askNative("fallbackRequest", method, pathAndQuery, bodyStr);
                  if (fb && fb.status > 0 && fb.body !== null) {
                    return jsonResponse(fb.status, fb.body);
                  }
                  return realFetch(input, init);
                } catch (_) {
                  return realFetch(input, init);
                }
              };
            })();
        """.trimIndent()
    }
}
