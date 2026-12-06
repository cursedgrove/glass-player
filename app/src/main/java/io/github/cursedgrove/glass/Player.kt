package io.github.cursedgrove.glass

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Plays music on the headset. A hidden WebView runs Spotify's official Web Playback SDK, which makes
 * the Quest show up as a Spotify Connect speaker. If that can't start, everything falls back to
 * remote-controlling Spotify on your other devices through the Web API.
 */
object Player {
  private const val TAG = "GlassPlayer"
  const val ENGINE_URL = "https://cursedgrove.github.io/glass-player/engine.html"

  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val main = Handler(Looper.getMainLooper())

  private var webView: WebView? = null
  var deviceId: String? = null
    private set
  private var engineFailed = false
  private var started = false

  @SuppressLint("SetJavaScriptEnabled")
  fun engineView(context: Context): WebView {
    webView?.let { existing ->
      (existing.parent as? android.view.ViewGroup)?.removeView(existing)
      return existing
    }
    // Application context so music keeps playing even if a window is closed and reopened.
    val wv = WebView(context.applicationContext)
    wv.settings.javaScriptEnabled = true
    wv.settings.domStorageEnabled = true
    wv.settings.mediaPlaybackRequiresUserGesture = false
    wv.webViewClient = WebViewClient()
    wv.webChromeClient =
        object : WebChromeClient() {
          override fun onPermissionRequest(request: PermissionRequest) {
            // Needed for Spotify's protected (DRM) audio.
            request.grant(request.resources)
          }
        }
    wv.addJavascriptInterface(Bridge(), "Android")
    webView = wv
    return wv
  }

  fun start() {
    if (started) return
    started = true
    webView?.loadUrl(ENGINE_URL)
    scope.launch {
      while (true) {
        if (!AppState.local) pollRemote()
        delay(4000)
      }
    }
  }

  private fun js(code: String) {
    main.post { webView?.evaluateJavascript(code, null) }
  }

  private val localActive: Boolean
    get() = AppState.local && deviceId != null && !engineFailed

  // ---------------- controls ----------------
  fun toggle() = scope.launch {
    try {
      if (localActive) js("glass.activate(); glass.toggle()")
      else if (AppState.currentUri == null) AppState.showToast("Pick a song first")
      else {
        Spotify.api("PUT", "/me/player/" + if (AppState.paused) "play" else "pause")
        AppState.positionMs = AppState.currentPosition()
        AppState.positionStamp = android.os.SystemClock.elapsedRealtime()
        AppState.paused = !AppState.paused
        delay(600)
        pollRemote()
      }
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't do that")
    }
  }

  fun next() = scope.launch {
    try {
      if (localActive) js("glass.next()") else { Spotify.api("POST", "/me/player/next"); delay(600); pollRemote() }
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't skip")
    }
  }

  fun previous() = scope.launch {
    try {
      if (localActive) {
        if (AppState.currentPosition() > 3000) js("glass.seek(0)") else js("glass.prev()")
      } else {
        Spotify.api("POST", "/me/player/previous")
        delay(600)
        pollRemote()
      }
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't go back")
    }
  }

  fun seek(fraction: Float) = scope.launch {
    val ms = (fraction * AppState.durationMs).toLong()
    try {
      if (localActive) js("glass.seek($ms)") else Spotify.api("PUT", "/me/player/seek?position_ms=$ms")
      AppState.positionMs = ms
      AppState.positionStamp = android.os.SystemClock.elapsedRealtime()
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't seek")
    }
  }

  private var volumeJob: kotlinx.coroutines.Job? = null

  fun setVolume(v: Float) {
    AppState.volume = v
    volumeJob?.cancel()
    volumeJob =
        scope.launch {
          delay(150)
          try {
            if (localActive) js("glass.volume($v)")
            else Spotify.api("PUT", "/me/player/volume?volume_percent=${(v * 100).toInt()}")
          } catch (e: Exception) {
            AppState.showToast(e.message ?: "Couldn't change volume")
          }
        }
  }

  fun toggleShuffle() = scope.launch {
    try {
      Spotify.api("PUT", "/me/player/shuffle?state=${!AppState.shuffle}")
      AppState.shuffle = !AppState.shuffle
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't shuffle")
    }
  }

  fun cycleRepeat() = scope.launch {
    val next = when (AppState.repeat) { "off" -> "context"; "context" -> "track"; else -> "off" }
    try {
      Spotify.api("PUT", "/me/player/repeat?state=$next")
      AppState.repeat = next
      AppState.showToast(when (next) { "context" -> "Repeat all"; "track" -> "Repeat one"; else -> "Repeat off" })
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't change repeat")
    }
  }

  fun playContext(contextUri: String, offsetUri: String? = null) {
    val body = JSONObject().put("context_uri", contextUri)
    if (offsetUri != null) body.put("offset", JSONObject().put("uri", offsetUri))
    play(body)
  }

  fun playUris(uris: List<String>, index: Int = 0) {
    val body = JSONObject().put("uris", JSONArray(uris.take(100)))
    body.put("offset", JSONObject().put("position", index.coerceIn(0, 99)))
    play(body)
  }

  private fun play(body: JSONObject) = scope.launch {
    js("glass.activate()")
    val dev = if (deviceId != null && !engineFailed) "?device_id=$deviceId" else ""
    try {
      Spotify.api("PUT", "/me/player/play$dev", body)
      delay(800)
      pollRemote()
    } catch (e: ApiException) {
      AppState.showToast(
          when (e.status) {
            404 -> "No active Spotify device yet. Give it a few seconds and try again."
            403 -> "Spotify Premium is needed to play music here"
            else -> e.message ?: "Couldn't play that"
          })
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't play that")
    }
  }

  suspend fun devices(): List<Triple<String, String, Boolean>> {
    val arr = Spotify.api("GET", "/me/player/devices")?.optJSONArray("devices") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
      Triple(it.optString("id"), it.optString("name"), it.optBoolean("is_active"))
    }
  }

  fun transferTo(id: String) = scope.launch {
    try {
      Spotify.api("PUT", "/me/player", JSONObject().put("device_ids", JSONArray(listOf(id))).put("play", true))
      AppState.showToast("Switched device")
      delay(1000)
      pollRemote()
    } catch (e: Exception) {
      AppState.showToast(e.message ?: "Couldn't switch device")
    }
  }

  suspend fun pollRemote() {
    if (!AppState.loggedIn) return
    try {
      val p = Spotify.api("GET", "/me/player") ?: run {
        if (AppState.currentUri == null) AppState.device = if (deviceId != null) "Glass Player · ready" else "Nothing playing"
        return
      }
      val item = p.optJSONObject("item") ?: return
      val images = item.optJSONObject("album")?.optJSONArray("images") ?: item.optJSONArray("images")
      val dev = p.optJSONObject("device")
      AppState.setPlayback(
          uri = item.optString("uri"),
          name = item.optString("name"),
          artistNames = artistNames(item.optJSONArray("artists")).ifEmpty { item.optJSONObject("show")?.optString("name").orEmpty() },
          artUrl = bestImage(images),
          isExplicit = item.optBoolean("explicit"),
          duration = item.optLong("duration_ms"),
          position = p.optLong("progress_ms"),
          isPaused = !p.optBoolean("is_playing"),
          deviceName = if (dev?.optString("id") == deviceId) "Glass Player · Quest" else dev?.optString("name") ?: "Another device",
          isLocal = dev?.optString("id") == deviceId && deviceId != null,
          isShuffle = p.optBoolean("shuffle_state"),
          repeatMode = p.optString("repeat_state", "off"),
      )
    } catch (e: Exception) {
      Log.w(TAG, "poll failed", e)
    }
  }

  // ---------------- messages from the hidden player page ----------------
  private class Bridge {
    @JavascriptInterface
    fun needToken() {
      scope.launch {
        try {
          val t = Spotify.token()
          js("window._giveToken(" + JSONObject.quote(t) + ")")
        } catch (e: Exception) {
          Log.w(TAG, "token for engine failed", e)
        }
      }
    }

    @JavascriptInterface
    fun onReady(id: String) {
      main.post {
        deviceId = id
        engineFailed = false
        AppState.showToast("This headset is now a Spotify speaker")
        scope.launch {
          try {
            val cur = Spotify.api("GET", "/me/player")
            if (cur == null || !cur.optBoolean("is_playing")) {
              Spotify.api("PUT", "/me/player", JSONObject().put("device_ids", JSONArray(listOf(id))).put("play", false))
              AppState.device = "Glass Player · Quest"
            } else {
              AppState.showToast("Playing on " + (cur.optJSONObject("device")?.optString("name") ?: "another device") + ". Tap the device name to move it here.")
            }
          } catch (_: Exception) {}
        }
      }
    }

    @JavascriptInterface
    fun onNotReady() {
      main.post { AppState.local = false }
    }

    @JavascriptInterface
    fun onState(json: String) {
      main.post {
        val s = runCatching { JSONObject(json) }.getOrNull()
        val t = s?.optJSONObject("track")
        if (s == null || t == null) {
          AppState.local = false
          scope.launch { pollRemote() }
          return@post
        }
        val repeatMode = when (s.optInt("repeat")) { 1 -> "context"; 2 -> "track"; else -> "off" }
        AppState.setPlayback(
            uri = t.optString("uri"),
            name = t.optString("name"),
            artistNames = t.optString("artists"),
            artUrl = bestImage(t.optJSONArray("images")),
            isExplicit = false,
            duration = s.optLong("duration"),
            position = s.optLong("position"),
            isPaused = s.optBoolean("paused"),
            deviceName = "Glass Player · Quest",
            isLocal = true,
            isShuffle = s.optBoolean("shuffle"),
            repeatMode = repeatMode,
        )
      }
    }

    @JavascriptInterface
    fun onError(kind: String, message: String) {
      main.post {
        Log.w(TAG, "engine $kind: $message")
        when (kind) {
          "initialization_error" -> {
            engineFailed = true
            AppState.showToast("Can't play audio on the headset, so I'll control your other devices instead")
          }
          "account_error" -> AppState.showToast("Spotify Premium is needed to play on the headset")
          "authentication_error" -> AppState.showToast("Spotify login problem: $message")
          else -> AppState.showToast("Playback: $message")
        }
      }
    }
  }
}
