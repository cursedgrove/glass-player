package io.github.cursedgrove.glass.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import io.github.cursedgrove.glass.AppState
import io.github.cursedgrove.glass.Player
import io.github.cursedgrove.glass.Spotify
import io.github.cursedgrove.glass.Tile
import io.github.cursedgrove.glass.Track
import io.github.cursedgrove.glass.bestImage
import io.github.cursedgrove.glass.fmt
import io.github.cursedgrove.glass.toTile
import io.github.cursedgrove.glass.toTrack
import java.util.Calendar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One thing shown in the list: a heading, a song, a row of tiles, a button or a note. */
sealed class Item {
  data class Heading(val text: String, val big: Boolean = false) : Item()
  data class Song(val track: Track, val list: String, val index: Int) : Item()
  data class Tiles(val tiles: List<Tile>) : Item()
  data class Hero(val title: String, val sub: String, val art: String?, val contextUri: String?, val list: String?) : Item()
  data class Note(val text: String) : Item()
  data class LikedRow(val x: Int = 0) : Item()
}

private class PlayList(val contextUri: String?, val uris: List<String>)

@Composable
fun BrowsePanel(onLogout: () -> Unit) {
  GlassSurface(Modifier.fillMaxSize(), corner = 40.dp) {
    if (!AppState.loggedIn) LoginView() else LibraryView(onLogout)
  }
}

// ---------------- login ----------------
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginView() {
  val scope = rememberCoroutineScope()
  var error by remember { mutableStateOf<String?>(null) }
  val url = AppState.authUrl
  if (url == null) {
    Column(
        Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
          Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
      ) {
        Icon(Ico.Play, 44.dp)
      }
      Spacer(Modifier.height(20.dp))
      Text("Glass Player", color = TextMain, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
      Spacer(Modifier.height(10.dp))
      Text(
          "Connect your Spotify account to start listening. Spotify Premium is needed to play music on the headset.",
          color = TextMuted,
          fontSize = 18.sp,
          lineHeight = 26.sp,
          modifier = Modifier.width(460.dp),
      )
      Spacer(Modifier.height(26.dp))
      PillButton("Connect Spotify") {
        error = null
        AppState.authUrl = Spotify.buildAuthUrl()
      }
      Spacer(Modifier.height(14.dp))
      val ctx = androidx.compose.ui.platform.LocalContext.current
      Text(
          "Log in with the Quest Browser instead",
          color = TextMuted,
          fontSize = 16.sp,
          modifier =
              Modifier.clip(RoundedCornerShape(12.dp))
                  .hapticClickable {
                    error = null
                    val url = Spotify.buildAuthUrl(Spotify.BROWSER_REDIRECT_URI)
                    runCatching {
                          ctx.startActivity(
                              android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                  .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        .onFailure { error = "Couldn't open the browser: ${it.message}" }
                  }
                  .padding(10.dp),
      )
      error?.let {
        Spacer(Modifier.height(14.dp))
        Text(it, color = Color(0xFFFF8A80), fontSize = 16.sp)
      }
    }
  } else {
    Column(Modifier.fillMaxSize()) {
      Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(46.dp, { AppState.authUrl = null }) { Icon(Ico.Back, 22.dp) }
        Text("Log in to Spotify", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
      }
      AndroidView(
          modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp).clip(RoundedCornerShape(24.dp)),
          factory = { ctx ->
            CookieManager.getInstance().setAcceptCookie(true)
            WebView(ctx).apply {
              setBackgroundColor(android.graphics.Color.WHITE)
              settings.javaScriptEnabled = true
              settings.domStorageEnabled = true
              settings.loadWithOverviewMode = true
              settings.useWideViewPort = true
              settings.javaScriptCanOpenWindowsAutomatically = true
              // Spotify's login page shows nothing for embedded WebViews, so present as desktop Chrome.
              settings.userAgentString =
                  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
              CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
              webChromeClient = android.webkit.WebChromeClient()
              webViewClient =
                  object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                      val u = request.url.toString()
                      if (u.startsWith(Spotify.REDIRECT_URI)) {
                        scope.launch {
                          try {
                            Spotify.handleRedirect(u)
                            AppState.authUrl = null
                            AppState.loggedIn = true
                          } catch (e: Exception) {
                            AppState.authUrl = null
                            error = e.message ?: "Login failed"
                          }
                        }
                        return true
                      }
                      return false
                    }
                  }
              loadUrl(url)
            }
          },
      )
    }
  }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit) {
  Box(
      Modifier.clip(RoundedCornerShape(50))
          .background(Color.White.copy(alpha = 0.92f))
          .hapticClickable(onClick)
          .padding(horizontal = 30.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center,
  ) {
    Text(text, color = Color(0xFF111111), fontSize = 18.sp, fontWeight = FontWeight.Bold)
  }
}

// ---------------- library / search ----------------
@Composable
fun LibraryView(onLogout: () -> Unit) {
  val scope = rememberCoroutineScope()
  var tab by remember { mutableStateOf("home") }
  val items = remember { mutableStateListOf<Item>() }
  val lists = remember { HashMap<String, PlayList>() }
  var loading by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf("") }
  var job by remember { mutableStateOf<Job?>(null) }
  val backStack = remember { mutableStateListOf<String>() }

  fun load(block: suspend () -> List<Item>) {
    job?.cancel()
    job =
        scope.launch {
          loading = true
          items.clear()
          try {
            items.addAll(block())
          } catch (e: Exception) {
            items.clear()
            items.add(Item.Note("Couldn't load this. ${e.message ?: ""}"))
          }
          loading = false
        }
  }

  fun tracksToItems(tracks: List<Track>, key: String, contextUri: String?): List<Item> {
    lists[key] = PlayList(contextUri, tracks.map { it.uri })
    return tracks.mapIndexed { i, t -> Item.Song(t, key, i) }
  }

  suspend fun home(): List<Item> {
    val out = mutableListOf<Item>()
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greet = when { hour < 5 -> "Late night"; hour < 12 -> "Good morning"; hour < 18 -> "Good afternoon"; else -> "Good evening" }
    val me = runCatching { Spotify.api("GET", "/me") }.getOrNull()
    val first = me?.optString("display_name")?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
    out += Item.Heading(if (first != null) "$greet, $first" else greet, big = true)
    val recent = runCatching { Spotify.api("GET", "/me/player/recently-played?limit=30") }.getOrNull()
    val seen = HashSet<String>()
    val tracks =
        recent?.optJSONArray("items")?.let { arr ->
          (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optJSONObject("track")?.toTrack() }
        }.orEmpty().filter { seen.add(it.uri) }.take(10)
    if (tracks.isNotEmpty()) {
      out += Item.Heading("Recently played")
      out += tracksToItems(tracks, "recent", null)
    }
    val pls = Spotify.api("GET", "/me/playlists?limit=24")?.optJSONArray("items")
    val tiles = pls?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.toTile("playlist") } }.orEmpty()
    if (tiles.isNotEmpty()) {
      out += Item.Heading("Your playlists")
      out += tiles.chunked(4).map { Item.Tiles(it) }
    }
    if (tracks.isEmpty() && tiles.isEmpty()) out += Item.Note("Nothing here yet. Try Search.")
    return out
  }

  suspend fun library(): List<Item> {
    val out = mutableListOf<Item>(Item.Heading("Library", big = true), Item.LikedRow())
    val pls = Spotify.api("GET", "/me/playlists?limit=50")?.optJSONArray("items")
    val tiles = pls?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.toTile("playlist") } }.orEmpty()
    out += Item.Heading("Playlists")
    out += tiles.chunked(4).map { Item.Tiles(it) }
    return out
  }

  suspend fun search(q: String): List<Item> {
    if (q.isBlank()) return emptyList()
    val r = Spotify.api("GET", "/search?q=${Spotify.enc(q)}&type=track,album,playlist&limit=10") ?: return emptyList()
    val out = mutableListOf<Item>()
    val tr = r.optJSONObject("tracks")?.optJSONArray("items")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.toTrack() } }.orEmpty()
    val al = r.optJSONObject("albums")?.optJSONArray("items")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.toTile("album") } }.orEmpty()
    val pl = r.optJSONObject("playlists")?.optJSONArray("items")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.toTile("playlist") } }.orEmpty()
    if (tr.isNotEmpty()) { out += Item.Heading("Songs"); out += tracksToItems(tr, "search", null) }
    if (al.isNotEmpty()) { out += Item.Heading("Albums"); out += al.chunked(4).map { Item.Tiles(it) } }
    if (pl.isNotEmpty()) { out += Item.Heading("Playlists"); out += pl.chunked(4).map { Item.Tiles(it) } }
    if (out.isEmpty()) out += Item.Note("No results")
    return out
  }

  suspend fun playlist(id: String): List<Item> {
    val p = Spotify.api("GET", "/playlists/$id") ?: return listOf(Item.Note("Playlist not found"))
    val uri = p.optString("uri")
    val out = mutableListOf<Item>(Item.Hero(p.optString("name"), "Playlist · " + (p.optJSONObject("owner")?.optString("display_name") ?: ""), bestImage(p.optJSONArray("images")), uri, null))
    val tracks =
        runCatching {
              val arr = Spotify.api("GET", "/playlists/$id/items?limit=100")?.optJSONArray("items")
              arr?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { x -> (x.optJSONObject("item") ?: x.optJSONObject("track"))?.toTrack() } } }.orEmpty()
            }
            .getOrDefault(emptyList())
    if (tracks.isEmpty()) out += Item.Note("Spotify only lists the songs for playlists you own or collaborate on. Press Play to listen anyway.")
    else out += tracksToItems(tracks, "pl", uri)
    return out
  }

  suspend fun album(id: String): List<Item> {
    val a = Spotify.api("GET", "/albums/$id") ?: return listOf(Item.Note("Album not found"))
    val art = bestImage(a.optJSONArray("images"))
    val small = bestImage(a.optJSONArray("images"), small = true)
    val year = a.optString("release_date").take(4)
    val arr = a.optJSONObject("tracks")?.optJSONArray("items")
    val tracks = arr?.let { x -> (0 until x.length()).mapNotNull { x.optJSONObject(it)?.toTrack(small) } }.orEmpty()
    return listOf(Item.Hero(a.optString("name"), "Album · $year", art, a.optString("uri"), null)) + tracksToItems(tracks, "al", a.optString("uri"))
  }

  suspend fun liked(): List<Item> {
    val arr = Spotify.api("GET", "/me/tracks?limit=50")?.optJSONArray("items")
    val tracks = arr?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optJSONObject("track")?.toTrack() } }.orEmpty()
    val songs = tracksToItems(tracks, "liked", null)
    return listOf(Item.Hero("Liked Songs", "${tracks.size} songs", null, null, "liked")) + songs
  }

  fun showTab(t: String) {
    tab = t
    backStack.clear()
    when (t) {
      "home" -> load { home() }
      "library" -> load { library() }
      "search" -> load { search(query) }
    }
  }

  fun open(target: String) {
    backStack.add(target)
    when {
      target.startsWith("playlist:") -> load { playlist(target.removePrefix("playlist:")) }
      target.startsWith("album:") -> load { album(target.removePrefix("album:")) }
      target == "liked" -> load { liked() }
    }
  }

  fun back() {
    if (backStack.isNotEmpty()) backStack.removeAt(backStack.size - 1)
    val prev = backStack.lastOrNull()
    if (prev == null) showTab(tab)
    else {
      backStack.removeAt(backStack.size - 1)
      open(prev)
    }
  }

  LaunchedEffect(Unit) { showTab("home") }

  Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      TabChip("Home", Ico.Home, tab == "home") { showTab("home") }
      Spacer(Modifier.width(6.dp))
      TabChip("Search", Ico.Search, tab == "search") { showTab("search") }
      Spacer(Modifier.width(6.dp))
      TabChip("Library", Ico.Library, tab == "library") { showTab("library") }
      Spacer(Modifier.weight(1f))
      RoundButton(48.dp, onLogout) { Icon(Ico.Logout, 22.dp, TextMuted) }
    }

    if (tab == "search" && backStack.isEmpty()) {
      Row(
          Modifier.padding(horizontal = 18.dp)
              .fillMaxWidth()
              .clip(RoundedCornerShape(50))
              .background(Color.White.copy(alpha = 0.12f))
              .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Ico.Search, 20.dp, TextMuted)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
          if (query.isEmpty()) Text("Songs, artists, albums", color = TextFaint, fontSize = 19.sp)
          BasicTextField(
              value = query,
              onValueChange = {
                query = it
                load {
                  delay(450)
                  search(it)
                }
              },
              singleLine = true,
              textStyle = TextStyle(color = TextMain, fontSize = 19.sp),
              cursorBrush = SolidColor(Color.White),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { load { search(query) } }),
              modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    if (backStack.isNotEmpty()) {
      Row(
          Modifier.padding(start = 12.dp).clip(RoundedCornerShape(14.dp)).hapticClickable { back() }.padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Ico.Back, 18.dp, TextMuted)
        Text("Back", color = TextMuted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
      if (loading && items.isEmpty()) item { Text("Loading…", color = TextFaint, fontSize = 17.sp, modifier = Modifier.padding(24.dp)) }
      items(items) { it ->
        when (it) {
          is Item.Heading ->
              Text(
                  if (it.big) it.text else it.text.uppercase(),
                  color = if (it.big) TextMain else TextFaint,
                  fontSize = if (it.big) 28.sp else 14.sp,
                  fontWeight = if (it.big) FontWeight.ExtraBold else FontWeight.Bold,
                  letterSpacing = if (it.big) 0.sp else 1.2.sp,
                  modifier = Modifier.padding(start = 8.dp, top = if (it.big) 6.dp else 20.dp, bottom = 10.dp),
              )
          is Item.Note -> Text(it.text, color = TextFaint, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(24.dp))
          is Item.Song ->
              SongRow(it.track, it.track.uri == AppState.currentUri) {
                val l = lists[it.list]
                if (l?.contextUri != null) Player.playContext(l.contextUri, it.track.uri)
                else Player.playUris(l?.uris ?: listOf(it.track.uri), it.index)
              }
          is Item.Tiles ->
              Row(Modifier.fillMaxWidth()) {
                it.tiles.forEach { t -> TileView(t, Modifier.weight(1f)) { open("${t.kind}:${t.id}") } }
                repeat(4 - it.tiles.size) { Spacer(Modifier.weight(1f)) }
              }
          is Item.LikedRow ->
              Row(
                  Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).hapticClickable { open("liked") }.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                    Modifier.size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF6A5CFF), Color(0xFFB7F0FF)))),
                    contentAlignment = Alignment.Center,
                ) {
                  Text("♥", color = Color.White, fontSize = 26.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                  Text("Liked Songs", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                  Text("Your saved tracks", color = TextMuted, fontSize = 15.sp)
                }
              }
          is Item.Hero ->
              Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.size(140.dp).clip(RoundedCornerShape(18.dp))) {
                  if (it.art != null) AsyncImage(it.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                  else Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF6A5CFF), Color(0xFFB7F0FF)))))
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                  Text(it.sub, color = TextMuted, fontSize = 15.sp)
                  Text(it.title, color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                  Spacer(Modifier.height(12.dp))
                  PillButton("▶  Play") {
                    if (it.contextUri != null) Player.playContext(it.contextUri)
                    else it.list?.let { k -> lists[k]?.let { l -> Player.playUris(l.uris, 0) } }
                  }
                }
              }
        }
      }
      item { Spacer(Modifier.height(24.dp)) }
    }
  }
}

@Composable
fun TabChip(label: String, ico: Ico, active: Boolean, onClick: () -> Unit) {
  Row(
      Modifier.clip(RoundedCornerShape(50))
          .background(if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent)
          .hapticClickable(onClick)
          .padding(horizontal = 18.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(ico, 20.dp, if (active) TextMain else TextMuted)
    Spacer(Modifier.width(8.dp))
    Text(label, color = if (active) TextMain else TextMuted, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
fun SongRow(t: Track, playing: Boolean, onClick: () -> Unit) {
  Row(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).hapticClickable(onClick).padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(58.dp).clip(RoundedCornerShape(10.dp))) {
      if (t.art != null) AsyncImage(t.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      else Placeholder(Modifier.fillMaxSize())
    }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            t.name,
            color = if (playing) Accent else TextMain,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (t.explicit) {
          Spacer(Modifier.width(6.dp))
          ExplicitBadge()
        }
      }
      Text(t.artists, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(fmt(t.durationMs), color = TextFaint, fontSize = 15.sp)
  }
}

@Composable
fun TileView(t: Tile, modifier: Modifier, onClick: () -> Unit) {
  Column(modifier.clip(RoundedCornerShape(18.dp)).hapticClickable(onClick).padding(8.dp)) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))) {
      if (t.art != null) AsyncImage(t.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      else Placeholder(Modifier.fillMaxSize())
    }
    Spacer(Modifier.height(8.dp))
    Text(t.name, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(t.sub, color = TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

