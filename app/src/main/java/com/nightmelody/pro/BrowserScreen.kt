package com.nightmelody.pro

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder
import java.util.Locale
import java.text.DateFormat
import java.util.Date
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    modifier: Modifier = Modifier,
    tracks: List<MusicTrack> = emptyList(),
    favoriteTrackIds: Set<Long> = emptySet()
) {
    val context = LocalContext.current
    var address by remember { mutableStateOf("https://www.google.com") }
    var pageTitle by remember { mutableStateOf(context.getString(R.string.browser_title)) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var bookmarksMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var releaseResults by remember { mutableStateOf<List<ArtistRelease>>(emptyList()) }
    var checkingArtist by remember { mutableStateOf<String?>(null) }
    var releaseError by remember { mutableStateOf<String?>(null) }
    val favoriteArtists = remember(tracks, favoriteTrackIds) {
        tracks.filter { it.id in favoriteTrackIds }
            .map { it.artist.trim() }
            .filter { it.isNotBlank() && !it.equals("<unknown>", true) }
            .distinctBy { MusicTextNormalizer.normalize(it) }
            .sorted()
            .take(12)
    }
    val updateChecks = remember {
        mutableStateMapOf<String, Long>().apply {
            runCatching {
                val saved = JSONObject(context.getSharedPreferences("night_melody_browser", 0).getString("artist_checks", "{}") ?: "{}")
                saved.keys().forEach { key ->
                    val timestamp = saved.optLong(key, 0L)
                    if (timestamp > 0L) put(key, timestamp)
                }
            }
        }
    }
    val bookmarks = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            runCatching {
                val saved = JSONArray(context.getSharedPreferences("night_melody_browser", 0).getString("bookmarks", "[]") ?: "[]")
                for (index in 0 until saved.length()) {
                    val item = saved.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    if (url.startsWith("https://") || url.startsWith("http://")) add(url to item.optString("title", url))
                }
            }
        }
    }
    fun saveBookmarks() {
        val json = JSONArray().apply {
            bookmarks.forEach { (url, title) -> put(JSONObject().put("url", url).put("title", title)) }
        }
        context.getSharedPreferences("night_melody_browser", 0).edit().putString("bookmarks", json.toString()).apply()
    }
    fun openAddress(raw: String) {
        val target = raw.trim()
        val url = if (target.startsWith("https://", true) || target.startsWith("http://", true)) target
            else "https://www.google.com/search?q=" + URLEncoder.encode(target, "UTF-8")
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        if (parsed != null && parsed.scheme?.lowercase() in setOf("https", "http") && !parsed.host.isNullOrBlank()) {
            address = url
            webView?.loadUrl(url)
        }
    }
    fun searchArtistOnSource(artist: String, source: String) {
        val encoded = URLEncoder.encode(artist, "UTF-8")
        val target = when (source) {
            "musicdel" -> "https://musicdel.ir/?s=$encoded"
            "kashoob" -> "https://www.google.com/search?q=" +
                URLEncoder.encode("site:kashoob.com $artist", "UTF-8")
            else -> return
        }
        selectedArtist = artist
        openAddress(target)
    }

    fun searchArtistUpdates(artist: String) {
        scope.launch {
            checkingArtist = artist
            selectedArtist = artist
            releaseError = null
            releaseResults = emptyList()
            try {
                val country = Locale.getDefault().country
                val results = withContext(Dispatchers.IO) {
                    ArtistReleaseRepository.search(artist, country)
                }
                releaseResults = results
                val key = MusicTextNormalizer.normalize(artist)
                updateChecks[key] = System.currentTimeMillis()
                val checksJson = JSONObject().apply {
                    updateChecks.forEach { (name, timestamp) -> put(name, timestamp) }
                }
                context.getSharedPreferences("night_melody_browser", 0)
                    .edit().putString("artist_checks", checksJson.toString()).apply()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                releaseError = context.getString(R.string.artist_search_failed)
            } finally {
                checkingArtist = null
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                runCatching {
                    view.stopLoading()
                    view.webChromeClient = null
                    view.webViewClient = WebViewClient()
                    view.removeAllViews()
                    view.destroy()
                }
            }
            webView = null
        }
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(stringResource(R.string.music_sites), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { openAddress("https://musicdel.ir/") }, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.musicdel_site))
                }
                OutlinedButton(onClick = { openAddress("https://kashoob.com/") }, shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.kashoob_site))
                }
            }
            if (favoriteArtists.isNotEmpty()) {
                Text(stringResource(R.string.favorite_artist_updates), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.favorite_artist_updates_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    favoriteArtists.forEach { artist ->
                        AssistChip(
                            onClick = { searchArtistUpdates(artist) },
                            label = {
                                Column {
                                    Text(artist, maxLines = 1)
                                    updateChecks[MusicTextNormalizer.normalize(artist)]?.let { checkedAt ->
                                        Text(
                                            stringResource(
                                                R.string.artist_last_checked,
                                                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(checkedAt))
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                        )
                    }
                }
                selectedArtist?.let { artist ->
                    Text(
                        stringResource(R.string.artist_sources_title, artist),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = { searchArtistOnSource(artist, "musicdel") },
                            label = { Text(stringResource(R.string.search_musicdel)) }
                        )
                        AssistChip(
                            onClick = { searchArtistOnSource(artist, "kashoob") },
                            label = { Text(stringResource(R.string.search_kashoob)) }
                        )
                        AssistChip(
                            onClick = { searchArtistUpdates(artist) },
                            label = { Text(stringResource(R.string.search_apple_catalog)) }
                        )
                    }
                    Text(
                        stringResource(R.string.download_source_notice),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                checkingArtist?.let { artist ->
                    Text(
                        stringResource(R.string.artist_searching, artist),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                releaseError?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                selectedArtist?.let { artist ->
                    Text(
                        stringResource(R.string.artist_releases_for, artist),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (releaseResults.isEmpty() && checkingArtist == null && releaseError == null) {
                        Text(stringResource(R.string.artist_no_releases), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 190.dp).verticalScroll(rememberScrollState())
                    ) {
                        releaseResults.forEach { release ->
                            TextButton(
                                onClick = { openAddress(release.storeUrl) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(release.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                    Text(
                                        listOf(release.album, release.releaseDate).filter { it.isNotBlank() }.joinToString(" · "),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = address, onValueChange = { address = it },
                modifier = Modifier.weight(1f), singleLine = true,
                shape = RoundedCornerShape(16.dp), label = { Text(stringResource(R.string.address_or_search)) }
            )
            IconButton(onClick = { openAddress(address) }) { Icon(Icons.Default.Search, stringResource(R.string.search_or_open)) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(pageTitle, modifier = Modifier.weight(1f).padding(start = 8.dp, top = 10.dp), maxLines = 1, style = MaterialTheme.typography.labelMedium)
            IconButton(onClick = {
                val current = address.trim()
                if ((current.startsWith("https://") || current.startsWith("http://")) && bookmarks.none { it.first == current }) {
                    bookmarks.add(0, current to pageTitle)
                    saveBookmarks()
                }
            }, enabled = (address.startsWith("https://") || address.startsWith("http://")) && bookmarks.none { it.first == address }) {
                Icon(Icons.Default.Bookmark, stringResource(R.string.add_bookmark))
            }
            Box {
                IconButton(onClick = { bookmarksMenu = true }) { Icon(Icons.Default.BookmarkBorder, stringResource(R.string.bookmarks)) }
                DropdownMenu(expanded = bookmarksMenu, onDismissRequest = { bookmarksMenu = false }) {
                    if (bookmarks.isEmpty()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.no_bookmarks)) }, onClick = { bookmarksMenu = false })
                    } else bookmarks.forEach { (url, title) ->
                        DropdownMenuItem(text = { Text(title, maxLines = 1) }, onClick = {
                            address = url
                            webView?.loadUrl(url)
                            bookmarksMenu = false
                        }, trailingIcon = {
                            TextButton(onClick = { bookmarks.remove(url to title); saveBookmarks() }) { Text(stringResource(R.string.delete)) }
                        })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = { if (webView?.canGoBack() == true) webView?.goBack() }) { Icon(Icons.Default.ArrowBack, "Back") }
            IconButton(onClick = { if (webView?.canGoForward() == true) webView?.goForward() }) { Icon(Icons.Default.ArrowForward, "Forward") }
            IconButton(onClick = { webView?.reload() }) { Icon(Icons.Default.Refresh, "Reload") }
            IconButton(onClick = { webView?.loadUrl("https://www.google.com") }) { Icon(Icons.Default.Home, "Home") }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = {
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) settings.safeBrowsingEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val uri = request.url
                            return uri.scheme?.lowercase() !in setOf("https", "http") || uri.host.isNullOrBlank()
                        }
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
