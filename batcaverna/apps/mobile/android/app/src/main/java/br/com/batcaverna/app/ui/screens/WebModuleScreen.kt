package br.com.batcaverna.app.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import br.com.batcaverna.app.data.SessionManager
import br.com.batcaverna.app.ui.components.BatOfficialLogo
import br.com.batcaverna.app.ui.theme.*
import com.google.gson.Gson

/**
 * Container responsivo integrado para módulos complementares da plataforma
 * (Chat & Squad, Redação, Cronograma, Música, Progresso, Novidades, Config, Tickets, Admin).
 *
 * Correções críticas aplicadas:
 * - Hidrata `localStorage["batcaverna-auth"]` com o usuário autenticado do SessionManager
 *   para que Chat, Suporte Admin e demais páginas nunca fiquem com `user = null`.
 * - Re-sincroniza cookies frescos antes de carregar cada rota.
 * - Ancora o `DynamicIsland` no topo (`top: 8px`) logo abaixo do cabeçalho BatCaverna e
 *   empurra `<main>` quando a música está ativa (sem flutuar no meio da tela!).
 * - Suporta seletor de arquivos nativo (`onShowFileChooser`) para fotos/áudios no Chat e Perfil.
 * - Libera o WebView no `DisposableEffect` evitando memory leaks.
 */
@Composable
fun WebModuleScreen(
    titulo: String,
    path: String,
    sessionManager: SessionManager,
    embeddedInShell: Boolean = false,
    onBack: () -> Unit = {}
) {
    val cleanPath = if (path.startsWith("/")) path else "/$path"
    val fullUrl = "https://estudo-tan.vercel.app$cleanPath"
    var carregando by remember(fullUrl) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        cb?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

    BackHandler(enabled = !embeddedInShell || (webViewRef?.canGoBack() == true)) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (!embeddedInShell) {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            webViewRef?.apply {
                stopLoading()
                webChromeClient = null
                destroy()
            }
            webViewRef = null
        }
    }

    val containerModifier = if (embeddedInShell) {
        Modifier
            .fillMaxSize()
            .background(BatBg)
    } else {
        Modifier
            .fillMaxSize()
            .background(BatBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    }

    Column(modifier = containerModifier) {
        if (!embeddedInShell) {
            Surface(color = BatCard) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = BatGold
                        )
                    }
                    BatOfficialLogo(size = 20.dp, showGlow = false)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = titulo,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = BatText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        carregando = true
                        webViewRef?.reload()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Recarregar",
                            tint = BatTextSecondary
                        )
                    }
                }
            }
        }

        if (carregando) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = BatGold,
                trackColor = BatBgSecondary
            )
        }

        key(fullUrl) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0B0F"))
                        configureSecureWebView(
                            webView = this,
                            sessionManager = sessionManager,
                            hideWebShellChrome = embeddedInShell,
                            onRequestFile = { callback, mimeTypes ->
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = callback
                                val mimes = mimeTypes.ifEmpty { arrayOf("image/*", "audio/*", "*/*") }
                                runCatching { filePickerLauncher.launch(mimes) }
                                    .onFailure {
                                        pendingFileCallback = null
                                        callback.onReceiveValue(null)
                                    }
                            },
                            onLoaded = { carregando = false }
                        )
                        webViewRef = this
                        loadUrl(fullUrl)
                    }
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureSecureWebView(
    webView: WebView,
    sessionManager: SessionManager,
    hideWebShellChrome: Boolean,
    onRequestFile: (ValueCallback<Array<Uri>>, Array<String>) -> Unit,
    onLoaded: () -> Unit
) {
    val cm = CookieManager.getInstance()
    cm.setAcceptCookie(true)
    cm.setAcceptThirdPartyCookies(webView, true)
    sessionManager.getAccessToken()?.let { token ->
        cm.setCookie(
            "https://estudo-tan.vercel.app",
            "bat_access_token=$token; Path=/; Secure; SameSite=Lax"
        )
    }
    sessionManager.getRefreshToken()?.let { refresh ->
        cm.setCookie(
            "https://estudo-tan.vercel.app",
            "bat_refresh_token=$refresh; Path=/; Secure; SameSite=Lax"
        )
    }
    cm.flush()

    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        allowFileAccess = false
        allowContentAccess = true
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = false
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest?) {
            val originHost = request?.origin?.host?.lowercase() ?: ""
            if (originHost == "estudo-tan.vercel.app" || originHost == "batcaverna.app") {
                request?.grant(request.resources)
            } else {
                request?.deny()
            }
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            if (filePathCallback == null) return false
            val accept = fileChooserParams?.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray() ?: emptyArray()
            onRequestFile(filePathCallback, accept)
            return true
        }
    }

    val userForStorageJson = rememberSerializedAuthStore(sessionManager)

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val uri = request?.url ?: return true
            val scheme = uri.scheme?.lowercase() ?: return true
            if (scheme != "https") return true
            val host = uri.host?.lowercase() ?: return true
            val allowed = host == "estudo-tan.vercel.app" ||
                host == "batcaverna.app" ||
                host == "www.batcaverna.app" ||
                host.endsWith(".supabase.co") ||
                host.endsWith(".youtube.com") ||
                host == "youtube.com"
            return !allowed
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            val hydrateJs = if (userForStorageJson != null) {
                "try{if(!localStorage.getItem('batcaverna-auth')||localStorage.getItem('batcaverna-auth').indexOf('\"user\":null')!==-1){localStorage.setItem('batcaverna-auth', $userForStorageJson);}}catch(e){}"
            } else ""

            val shellCssJs = if (hideWebShellChrome) {
                """
                if(!document.getElementById('bat-native-shell-css')){
                  var s=document.createElement('style');
                  s.id='bat-native-shell-css';
                  s.textContent='header.lg\\:hidden, nav[aria-label="Navegação rápida móvel"]{display:none!important;} [data-bat-dynamic-island="true"]{top:8px!important;} main{padding-top:8px!important;padding-bottom:112px!important;} main[data-player-active="true"]{padding-top:76px!important;}';
                  document.head.appendChild(s);
                }
                """.trimIndent()
            } else {
                ""
            }

            val fullJs = """
                (function(){
                  $hydrateJs
                  document.documentElement.style.overflowX='hidden';
                  document.body.style.overflowX='hidden';
                  $shellCssJs
                })();
            """.trimIndent()

            view?.evaluateJavascript(fullJs, null)
            onLoaded()
        }
    }
}

private fun rememberSerializedAuthStore(sessionManager: SessionManager): String? {
    val u = sessionManager.getUser() ?: return null
    val payload = mapOf(
        "state" to mapOf(
            "user" to mapOf(
                "id" to u.id,
                "nome" to u.nome,
                "apelido" to u.apelido,
                "email" to u.email,
                "role" to u.role,
                "xp_total" to u.xp_total,
                "nivel_atual" to u.nivel_atual,
                "streak_dias" to u.streak_dias,
                "avatar_url" to u.avatar_url
            )
        ),
        "version" to 0
    )
    val gson = Gson()
    return gson.toJson(gson.toJson(payload))
}
