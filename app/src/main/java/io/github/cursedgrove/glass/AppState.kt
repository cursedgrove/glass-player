package io.github.cursedgrove.glass

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class Track(
    val uri: String,
    val name: String,
    val artists: String,
    val art: String?,
    val durationMs: Long,
    val explicit: Boolean,
)

data class Tile(
    val kind: String, // playlist | album
    val id: String,
    val uri: String,
    val name: String,
    val sub: String,
    val art: String?,
)

/** Everything the panels show. Compose re-draws when these change. */
object AppState {
  var loggedIn by mutableStateOf(false)
  var authUrl by mutableStateOf<String?>(null)

  var title by mutableStateOf<String?>(null)
  var artists by mutableStateOf("")
  var art by mutableStateOf<String?>(null)
  var explicit by mutableStateOf(false)
  var durationMs by mutableStateOf(0L)
  var positionMs by mutableStateOf(0L)
  var positionStamp by mutableStateOf(0L)
  var paused by mutableStateOf(true)
  var device by mutableStateOf("Connecting…")
  var local by mutableStateOf(false)
  var shuffle by mutableStateOf(false)
  var repeat by mutableStateOf("off")
  var volume by mutableStateOf(0.6f)
  var currentUri by mutableStateOf<String?>(null)

  var compact by mutableStateOf(false)
  var toast by mutableStateOf<String?>(null)
  var toastId by mutableStateOf(0)

  fun showToast(msg: String) {
    toast = msg
    toastId++
  }

  fun currentPosition(nowMs: Long = SystemClock.elapsedRealtime()): Long {
    if (paused) return positionMs
    return (positionMs + (nowMs - positionStamp)).coerceAtMost(durationMs)
  }

  fun setPlayback(
      uri: String?,
      name: String?,
      artistNames: String,
      artUrl: String?,
      isExplicit: Boolean,
      duration: Long,
      position: Long,
      isPaused: Boolean,
      deviceName: String,
      isLocal: Boolean,
      isShuffle: Boolean,
      repeatMode: String,
  ) {
    if (uri != currentUri) {
      currentUri = uri
      title = name
      artists = artistNames
      art = artUrl
      explicit = isExplicit
    } else if (isExplicit) {
      explicit = true
    }
    durationMs = duration
    positionMs = position
    positionStamp = SystemClock.elapsedRealtime()
    paused = isPaused
    device = deviceName
    local = isLocal
    shuffle = isShuffle
    repeat = repeatMode
  }
}

fun bestImage(images: JSONArray?, small: Boolean = false): String? {
  if (images == null || images.length() == 0) return null
  val list = (0 until images.length()).mapNotNull { images.optJSONObject(it) }
  val sorted = list.sortedBy { it.optInt("width", 300) }
  val pick = if (small) sorted.firstOrNull { it.optInt("width", 300) >= 120 } ?: sorted.last() else sorted.last()
  return pick.optString("url").takeIf { it.isNotEmpty() }
}

fun artistNames(arr: JSONArray?): String =
    if (arr == null) ""
    else (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name") }.joinToString(", ")

fun JSONObject.toTrack(fallbackArt: String? = null): Track? {
  val uri = optString("uri")
  if (uri.isEmpty() || optString("type", "track") != "track") return null
  return Track(
      uri = uri,
      name = optString("name"),
      artists = artistNames(optJSONArray("artists")),
      art = bestImage(optJSONObject("album")?.optJSONArray("images"), small = true) ?: fallbackArt,
      durationMs = optLong("duration_ms"),
      explicit = optBoolean("explicit"),
  )
}

fun JSONObject.toTile(kind: String): Tile? {
  val id = optString("id")
  if (id.isEmpty()) return null
  val sub =
      if (kind == "album") artistNames(optJSONArray("artists"))
      else optJSONObject("owner")?.optString("display_name").orEmpty()
  return Tile(kind, id, optString("uri"), optString("name"), sub, bestImage(optJSONArray("images"), small = true))
}

fun fmt(ms: Long): String {
  val s = (ms.coerceAtLeast(0) / 1000).toInt()
  return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
