package com.sarkarseva.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.sarkarseva.app.bridge.SarkarSevaBridge
import com.sarkarseva.app.ui.theme.SarkarSevaTheme
import com.sarkarseva.app.ui.theme.SevaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {

    private companion object {
        const val APP_URL = "https://sarkarseva-v2.vercel.app"
        val IN_APP_HOSTS = setOf(
            "sarkarseva-v2.vercel.app",
            "alsqodvrsefjlinstzth.supabase.co",
        )
    }

    private var webView: WebView? = null
    private var pendingPermissionRequest: PermissionRequest? = null

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val req = pendingPermissionRequest
        pendingPermissionRequest = null
        if (req != null) {
            if (granted) {
                req.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
            } else {
                req.deny()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.parseColor("#FAF9F5"),
                AndroidColor.parseColor("#FAF9F5"),
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.WHITE,
                AndroidColor.WHITE,
            ),
        )
        super.onCreate(savedInstanceState)

        val app = application as SarkarSevaApplication
        val bridge = SarkarSevaBridge(app.localSchemeEngine)

        setContent {
            SarkarSevaTheme {
                SarkarSevaWebShell(
                    bridge = bridge,
                    savedState = savedInstanceState,
                    onWebViewReady = { wv -> webView = wv },
                    onExternalUrl = { uri -> openExternalUrl(uri) },
                    onAudioPermissionRequest = { req -> handleAudioPermission(req) },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.saveState(outState)
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun handleAudioPermission(request: PermissionRequest) {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
        } else {
            pendingPermissionRequest?.deny()
            pendingPermissionRequest = request
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun openExternalUrl(uri: Uri) {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            runCatching {
                val colorParams = CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(AndroidColor.parseColor("#1A1A2E"))
                    .build()
                val customTabs = CustomTabsIntent.Builder()
                    .setDefaultColorSchemeParams(colorParams)
                    .setShowTitle(true)
                    .build()
                customTabs.launchUrl(this, uri)
                return
            }
        }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun SarkarSevaWebShell(
        bridge: SarkarSevaBridge,
        savedState: Bundle?,
        onWebViewReady: (WebView) -> Unit,
        onExternalUrl: (Uri) -> Unit,
        onAudioPermissionRequest: (PermissionRequest) -> Unit,
    ) {
        var isInitialLoading by remember { mutableStateOf(true) }
        var pageProgress by remember { mutableIntStateOf(0) }
        var hasMainFrameError by remember { mutableStateOf(false) }
        var canGoBack by remember { mutableStateOf(false) }
        var viewInstance by remember { mutableStateOf<WebView?>(null) }

        BackHandler(enabled = canGoBack) {
            viewInstance?.goBack()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SevaColors.CreamBg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val swipe = SwipeRefreshLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setColorSchemeColors(
                            AndroidColor.parseColor("#FF8A32"),
                            AndroidColor.parseColor("#1A1A2E"),
                        )
                    }

                    val wv = WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        overScrollMode = View.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = false
                        setBackgroundColor(AndroidColor.parseColor("#FAF9F5"))

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                            cacheMode = if (isOnline(ctx)) {
                                WebSettings.LOAD_DEFAULT
                            } else {
                                WebSettings.LOAD_CACHE_ELSE_NETWORK
                            }
                        }

                        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
                        }

                        val currentWebView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(currentWebView, true)
                        }

                        setOnScrollChangeListener { _, _, scrollY, _, _ ->
                            swipe.isEnabled = scrollY == 0
                        }

                        bridge.attach(this)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                                if (newProgress >= 85 && isInitialLoading) {
                                    isInitialLoading = false
                                }
                            }

                            override fun onPermissionRequest(request: PermissionRequest) {
                                if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources) {
                                    onAudioPermissionRequest(request)
                                } else {
                                    request.deny()
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                hasMainFrameError = false
                                bridge.injectIfUnsupported(view)
                                canGoBack = view.canGoBack()
                            }

                            override fun onPageCommitVisible(view: WebView, url: String?) {
                                isInitialLoading = false
                                canGoBack = view.canGoBack()
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                swipe.isRefreshing = false
                                isInitialLoading = false
                                canGoBack = view.canGoBack()
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView,
                                url: String?,
                                isReload: Boolean,
                            ) {
                                canGoBack = view.canGoBack()
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val uri = request.url
                                val host = uri.host?.lowercase() ?: return false
                                if (host in IN_APP_HOSTS) {
                                    return false
                                }
                                onExternalUrl(uri)
                                return true
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                if (request.isForMainFrame) {
                                    swipe.isRefreshing = false
                                    isInitialLoading = false
                                    hasMainFrameError = true
                                }
                            }
                        }

                        if (savedState != null) {
                            restoreState(savedState)
                            isInitialLoading = false
                        } else {
                            loadUrl(APP_URL)
                        }
                    }

                    swipe.setOnRefreshListener {
                        hasMainFrameError = false
                        wv.reload()
                    }
                    swipe.addView(wv)
                    viewInstance = wv
                    onWebViewReady(wv)
                    swipe
                },
            )

            if (pageProgress in 1..99 && !isInitialLoading && !hasMainFrameError) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp),
                    color = SevaColors.Primary,
                    trackColor = Color.Transparent,
                )
            }

            if (hasMainFrameError) {
                OfflineRetryOverlay(
                    onRetry = {
                        hasMainFrameError = false
                        isInitialLoading = true
                        viewInstance?.loadUrl(APP_URL)
                    },
                )
            }

            AnimatedVisibility(
                visible = isInitialLoading && !hasMainFrameError,
                exit = fadeOut(animationSpec = tween(durationMillis = 220)),
            ) {
                BrandedSplashOverlay()
            }
        }
    }

    @Composable
    private fun BrandedSplashOverlay() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = SevaColors.CreamBg,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SevaColors.Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    AshokaWheelMark(
                        color = Color(0xFFFF8A32),
                        modifier = Modifier.size(56.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SarkarSeva",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = SevaColors.Ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "नागरिक सेवा मार्गदर्शक",
                    fontSize = 14.sp,
                    color = SevaColors.MutedInk,
                )
                Spacer(modifier = Modifier.height(28.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .width(160.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color(0xFFFF8A32),
                    trackColor = SevaColors.Line,
                )
            }
        }
    }

    @Composable
    private fun OfflineRetryOverlay(onRetry: () -> Unit) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = SevaColors.CreamBg,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = SevaColors.Primary,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Unable to connect",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = SevaColors.Ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Please check your internet connection and tap Retry to open SarkarSeva.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SevaColors.MutedInk,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SevaColors.Ink,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry")
                }
            }
        }
    }

    @Composable
    private fun AshokaWheelMark(color: Color, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier) {
            val radius = size.minDimension / 2f * 0.85f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(width = size.minDimension * 0.065f),
            )
            drawCircle(
                color = color,
                radius = radius * 0.16f,
                center = center,
            )
            for (i in 0 until 12) {
                val angle = i * (2.0 * PI / 12.0)
                val endX = center.x + (radius * cos(angle)).toFloat()
                val endY = center.y + (radius * sin(angle)).toFloat()
                drawLine(
                    color = color,
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = size.minDimension * 0.042f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
