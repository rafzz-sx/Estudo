package br.com.batcaverna.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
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
import br.com.batcaverna.app.ui.theme.*

/**
 * Tela secundária para módulos extras (Chat, Redação, Música, Admin, etc.)
 * que ainda estão em migração para Compose nas Fases 2 e 3.
 * Injeta o cookie de sessão autenticado para evitar segundo login.
 */
@Composable
fun WebModuleScreen(
    titulo: String,
    path: String,
    sessionManager: SessionManager,
    onBack: () -> Unit
) {
    val cleanPath = if (path.startsWith("/")) path else "/$path"
    val fullUrl = "https://estudo-tan.vercel.app$cleanPath"
    var carregando by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BatBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(color = BatCard) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar", tint = BatGold)
                }
                Text(
                    text = titulo,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = BatText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (carregando) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = BatGold,
                trackColor = BatBgSecondary
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    configureSecureWebView(this, sessionManager) { carregando = false }
                    loadUrl(fullUrl)
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureSecureWebView(
    webView: WebView,
    sessionManager: SessionManager,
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
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = false
    }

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
            onLoaded()
        }
    }
}
