package br.com.batcaverna.app

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    companion object {
        const val TARGET_URL = "https://estudo-tan.vercel.app"
        private val APP_HOSTS = setOf(
            "estudo-tan.vercel.app",
            "batcaverna.app",
            "www.batcaverna.app"
        )
    }

    private lateinit var webView: WebView
    private lateinit var swipeRefreshLayout: SwipeRefreshLayout
    private lateinit var topProgressBar: ProgressBar
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var errorOverlay: LinearLayout
    private lateinit var tvErrorDetails: TextView
    private lateinit var btnRetry: Button

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var isFirstLoad = true
    private var hasPageLoaded = false

    // Seletor de arquivos (fotos/avatares/banners)
    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (filePathCallback == null) return@registerForActivityResult
        val results: Array<Uri>? = if (result.resultCode == RESULT_OK && result.data != null) {
            val clipData = result.data?.clipData
            val dataString = result.data?.dataString
            if (clipData != null) {
                Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
            } else if (dataString != null) {
                arrayOf(Uri.parse(dataString))
            } else {
                null
            }
        } else {
            null
        }
        filePathCallback?.onReceiveValue(results)
        filePathCallback = null
    }

    // Permissão em tempo de execução para gravação de áudio no WebView
    private var pendingAudioPermissionRequest: PermissionRequest? = null
    private var pendingAudioAllowedResources: Array<String>? = null
    private val requestAudioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val req = pendingAudioPermissionRequest
        val allowed = pendingAudioAllowedResources
        if (isGranted && req != null && allowed != null && allowed.isNotEmpty()) {
            runOnUiThread {
                req.grant(allowed)
            }
        } else {
            runOnUiThread {
                req?.deny()
            }
        }
        pendingAudioPermissionRequest = null
        pendingAudioAllowedResources = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupWebView()
        setupBackHandler()

        loadUrl(TARGET_URL)
    }

    private fun initViews() {
        webView = findViewById(R.id.webView)
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout)
        topProgressBar = findViewById(R.id.topProgressBar)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        errorOverlay = findViewById(R.id.errorOverlay)
        tvErrorDetails = findViewById(R.id.tvErrorDetails)
        btnRetry = findViewById(R.id.btnRetry)

        swipeRefreshLayout.setColorSchemeResources(R.color.brand_gold)
        swipeRefreshLayout.setProgressBackgroundColorSchemeResource(R.color.background_dark)
        swipeRefreshLayout.setOnRefreshListener {
            hideError()
            webView.reload()
        }

        btnRetry.setOnClickListener {
            hideError()
            showLoading()
            loadUrl(TARGET_URL)
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false

        // ─── Viewport: ajustar ao tamanho da tela, sem scroll horizontal ───
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = false          // NÃO usar viewport largo
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.mediaPlaybackRequiresUserGesture = false
        settings.javaScriptCanOpenWindowsAutomatically = false

        // Desabilitar barra nativa de scroll horizontal mas permitir rolagem de conteúdo web
        webView.isHorizontalScrollBarEnabled = false
        webView.isVerticalScrollBarEnabled = true
        webView.overScrollMode = View.OVER_SCROLL_NEVER

        // Garante compatibilidade total de User-Agent com Chrome Mobile
        val defaultUA = settings.userAgentString
        settings.userAgentString = defaultUA.replace("; wv", "")

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                if (request.isForMainFrame == false) return false
                return handleUrlScheme(uri.toString())
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                return handleUrlScheme(url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                topProgressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                topProgressBar.visibility = View.GONE
                swipeRefreshLayout.isRefreshing = false
                hasPageLoaded = true

                if (isFirstLoad) {
                    isFirstLoad = false
                    loadingOverlay.animate().alpha(0f).setDuration(300).withEndAction {
                        loadingOverlay.visibility = View.GONE
                    }
                }

                if (errorOverlay.visibility == View.VISIBLE) {
                    hideError()
                }

                // ─── Injetar CSS para forçar overflow-x: hidden ────────────
                view?.evaluateJavascript(
                    """
                    (function() {
                        // Flag para a web saber que está no app mobile
                        window.IS_BATCAVERNA_MOBILE_APP = true;

                        // Forçar overflow-x hidden em todos os níveis
                        var style = document.createElement('style');
                        style.id = 'batcaverna-mobile-fix';
                        style.textContent = 'html, body { overflow-x: hidden !important; width: 100% !important; max-width: 100vw !important; } img, video, canvas { max-width: 100% !important; }';
                        if (!document.getElementById('batcaverna-mobile-fix')) {
                            document.head.appendChild(style);
                        }

                        // Garantir meta viewport acessível (permite zoom em gráficos e figuras)
                        var viewport = document.querySelector('meta[name="viewport"]');
                        if (!viewport) {
                            viewport = document.createElement('meta');
                            viewport.name = 'viewport';
                            document.head.appendChild(viewport);
                        }
                        viewport.content = 'width=device-width, initial-scale=1.0, maximum-scale=5.0';
                    })();
                    """.trimIndent(),
                    null
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true && !hasPageLoaded) {
                    val errorCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        error?.errorCode ?: -1
                    } else {
                        -1
                    }

                    val isRealNetworkError = errorCode in listOf(-2, -6, -7, -8) ||
                            (errorCode == -1 && !isNetworkAvailable())

                    if (isRealNetworkError && !isNetworkAvailable()) {
                        val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            error?.description?.toString() ?: "Falha de conexão"
                        } else {
                            "Falha de conexão"
                        }
                        showError(desc)
                    }
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 500) {
                    if (!hasPageLoaded) {
                        showError("Erro ${errorResponse?.statusCode} no servidor.")
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                if (isDebug && consoleMessage != null) {
                    android.util.Log.d("BatCavernaWeb", "${consoleMessage.message()} -- line ${consoleMessage.lineNumber()} of ${consoleMessage.sourceId()}")
                }
                return true
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                topProgressBar.progress = newProgress
                if (newProgress == 100) {
                    topProgressBar.visibility = View.GONE
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }

                try {
                    fileChooserLauncher.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    this@MainActivity.filePathCallback = null
                    return false
                }
                return true
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val originHost = request.origin?.host?.lowercase()
                val originScheme = request.origin?.scheme?.lowercase()
                if (originScheme != "https" || originHost == null || originHost !in APP_HOSTS) {
                    runOnUiThread { request.deny() }
                    return
                }

                val resources = request.resources ?: emptyArray()
                val allowedResources = resources.filter {
                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE ||
                        it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                }.toTypedArray()

                if (allowedResources.isEmpty()) {
                    runOnUiThread { request.deny() }
                    return
                }

                val needsAudio = allowedResources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                if (needsAudio) {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        runOnUiThread {
                            request.grant(allowedResources)
                        }
                    } else {
                        pendingAudioPermissionRequest = request
                        pendingAudioAllowedResources = allowedResources
                        requestAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else {
                    runOnUiThread {
                        request.grant(allowedResources)
                    }
                }
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            val info = cm.activeNetworkInfo
            @Suppress("DEPRECATION")
            return info != null && info.isConnected
        }
    }

    private fun handleUrlScheme(url: String): Boolean {
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return true
        }
        val scheme = uri.scheme?.lowercase() ?: return true

        // Bloqueia esquemas perigosos (file://, content://, javascript:)
        if (scheme == "file" || scheme == "content" || scheme == "javascript") {
            return true
        }

        if (scheme == "tel" ||
            scheme == "mailto" ||
            scheme == "whatsapp" ||
            scheme == "market"
        ) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri)
                startActivity(intent)
            } catch (_: Exception) {
                // Ignora se não tiver app instalado para o esquema
            }
            return true
        }

        if (scheme == "https" || scheme == "http") {
            val host = uri.host?.lowercase() ?: return true
            val isInternal = host in APP_HOSTS ||
                host.endsWith(".supabase.co") ||
                host == "youtube.com" ||
                host.endsWith(".youtube.com") ||
                host == "youtu.be" ||
                host.endsWith(".googlevideo.com") ||
                host.endsWith(".ytimg.com") ||
                host == "archive.org" ||
                host.endsWith(".archive.org") ||
                host.endsWith(".scdn.co") ||
                host.endsWith(".spotify.com")

            if (!isInternal) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {
                    // Sem navegador disponível
                }
                return true
            }

            // Bloqueia downgrade para HTTP em texto claro em domínios oficiais
            if (scheme == "http") {
                return true
            }
            return false
        }

        return true
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    private fun loadUrl(url: String) {
        hideError()
        hasPageLoaded = false
        showLoading()
        webView.loadUrl(url)
    }

    private fun showLoading() {
        loadingOverlay.alpha = 1f
        loadingOverlay.visibility = View.VISIBLE
    }

    private fun showError(message: String) {
        topProgressBar.visibility = View.GONE
        swipeRefreshLayout.isRefreshing = false
        loadingOverlay.visibility = View.GONE
        tvErrorDetails.text = message
        tvErrorDetails.visibility = View.VISIBLE
        errorOverlay.visibility = View.VISIBLE
    }

    private fun hideError() {
        errorOverlay.visibility = View.GONE
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
