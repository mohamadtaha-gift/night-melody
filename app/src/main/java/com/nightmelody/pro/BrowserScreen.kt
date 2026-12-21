package com.nightmelody.pro

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var address by remember { mutableStateOf("https://www.google.com") }
    var pageTitle by remember { mutableStateOf("مرورگر") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = address, onValueChange = { address = it },
                modifier = Modifier.weight(1f), singleLine = true,
                shape = RoundedCornerShape(16.dp), label = { Text("آدرس یا جست‌وجو") }
            )
            IconButton(onClick = {
                val target = address.trim()
                val url = if (target.startsWith("https://") || target.startsWith("http://")) target
                    else "https://www.google.com/search?q=" + URLEncoder.encode(target, "UTF-8")
                webView?.loadUrl(url)
            }) { Icon(Icons.Default.Search, "Go") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = { if (webView?.canGoBack() == true) webView?.goBack() }) { Icon(Icons.Default.ArrowBack, "Back") }
            IconButton(onClick = { if (webView?.canGoForward() == true) webView?.goForward() }) { Icon(Icons.Default.ArrowForward, "Forward") }
            IconButton(onClick = { webView?.reload() }) { Icon(Icons.Default.Refresh, "Reload") }
            IconButton(onClick = { webView?.loadUrl("https://www.google.com") }) { Icon(Icons.Default.Home, "Home") }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            address = url
                            pageTitle = view.title ?: url
                        }
                    }
                    webChromeClient = WebChromeClient()
                    loadUrl("https://www.google.com")
                    webView = this
                }
            },
            update = { webView = it }
        )
    }
}
