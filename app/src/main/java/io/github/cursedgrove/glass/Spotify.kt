package io.github.cursedgrove.glass

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ApiException(val status: Int, message: String) : IOException(message)

/** Spotify login (PKCE) and Web API calls. */
object Spotify {
  const val CLIENT_ID = "3a013746f2944120bd93cec5594a2834"
  /** Redirect caught inside the app's own login view (never actually loads). */
  const val REDIRECT_URI = "https://cursedgrove.github.io/glass-player/callback"
  /** Redirect used when logging in through the Quest Browser; that page hands the code back to the app. */
  const val BROWSER_REDIRECT_URI = "https://cursedgrove.github.io/glass-player/callback.html"
  private const val SCOPES =
      "streaming user-read-email user-read-private user-read-playback-state " +
          "user-modify-playback-state user-read-currently-playing user-library-read " +
          "playlist-read-private playlist-read-collaborative user-read-recently-played"

  private lateinit var prefs: SharedPreferences
  private val refreshLock = Mutex()

  fun init(context: Context) {
    prefs = context.getSharedPreferences("spotify", Context.MODE_PRIVATE)
  }

  val isLoggedIn: Boolean
    get() = prefs.getString("refresh", null) != null

  private fun b64url(bytes: ByteArray) =
      Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

  private fun randomBytes(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }

  fun buildAuthUrl(redirect: String = REDIRECT_URI): String {
    val verifier = b64url(randomBytes(64))
    val state = b64url(randomBytes(16))
    prefs.edit().putString("verifier", verifier).putString("state", state).putString("redirect", redirect).apply()
    val challenge =
        b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
    return Uri.parse("https://accounts.spotify.com/authorize")
        .buildUpon()
        .appendQueryParameter("client_id", CLIENT_ID)
        .appendQueryParameter("response_type", "code")
        .appendQueryParameter("redirect_uri", redirect)
        .appendQueryParameter("code_challenge_method", "S256")
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("scope", SCOPES)
        .appendQueryParameter("state", state)
        .appendQueryParameter("show_dialog", "false")
        .build()
        .toString()
  }

  /** Called with the redirect URL Spotify sent the login page to. */
  suspend fun handleRedirect(url: String) {
    val uri = Uri.parse(url)
    uri.getQueryParameter("error")?.let { throw IOException("Spotify said: $it") }
    val code = uri.getQueryParameter("code") ?: throw IOException("No login code returned")
    if (uri.getQueryParameter("state") != prefs.getString("state", null)) {
      throw IOException("Login check failed, please try again")
    }
    tokenRequest(
        mapOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to (prefs.getString("redirect", REDIRECT_URI) ?: REDIRECT_URI),
            "client_id" to CLIENT_ID,
            "code_verifier" to (prefs.getString("verifier", "") ?: ""),
        ))
  }

  fun logout() {
    prefs.edit().clear().apply()
  }

  private suspend fun tokenRequest(params: Map<String, String>): String =
      withContext(Dispatchers.IO) {
        val body =
            params.entries.joinToString("&") {
              it.key + "=" + URLEncoder.encode(it.value, "UTF-8")
            }
        val conn = URL("https://accounts.spotify.com/api/token").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.outputStream.use { it.write(body.toByteArray()) }
        val status = conn.responseCode
        val text =
            (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.readText()
                .orEmpty()
        val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        if (status !in 200..299) {
          if (status == 400 && params["grant_type"] == "refresh_token") logout()
          throw ApiException(
              status, json.optString("error_description", json.optString("error", "Login failed")))
        }
        val access = json.getString("access_token")
        prefs
            .edit()
            .putString("access", access)
            .putLong("expires", System.currentTimeMillis() + (json.optLong("expires_in", 3600) - 60) * 1000)
            .apply {
              json.optString("refresh_token").takeIf { it.isNotEmpty() }?.let { putString("refresh", it) }
            }
            .apply()
        access
      }

  suspend fun token(): String {
    val cached = prefs.getString("access", null)
    if (cached != null && System.currentTimeMillis() < prefs.getLong("expires", 0)) return cached
    return refreshLock.withLock {
      val again = prefs.getString("access", null)
      if (again != null && System.currentTimeMillis() < prefs.getLong("expires", 0)) {
        again
      } else {
        val refresh = prefs.getString("refresh", null) ?: throw ApiException(401, "Not logged in")
        tokenRequest(
            mapOf("grant_type" to "refresh_token", "refresh_token" to refresh, "client_id" to CLIENT_ID))
      }
    }
  }

  /** Calls the Spotify Web API. Returns null for empty responses. */
  suspend fun api(method: String, path: String, body: JSONObject? = null, attempt: Int = 0): JSONObject? {
    val t = token()
    val result =
        withContext(Dispatchers.IO) {
          val conn = URL("https://api.spotify.com/v1$path").openConnection() as HttpURLConnection
          conn.requestMethod = method
          conn.setRequestProperty("Authorization", "Bearer $t")
          conn.connectTimeout = 15000
          conn.readTimeout = 20000
          if (method == "PUT" || method == "POST") {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            val bytes = (body?.toString() ?: "").toByteArray()
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
          }
          val status = conn.responseCode
          val retryAfter = conn.getHeaderField("Retry-After")?.toLongOrNull() ?: 2
          val text =
              (if (status in 200..299) conn.inputStream else conn.errorStream)
                  ?.bufferedReader()
                  ?.readText()
                  .orEmpty()
          Triple(status, text, retryAfter)
        }
    val (status, text, retryAfter) = result
    if (status == 429 && attempt < 3) {
      delay(retryAfter * 1000)
      return api(method, path, body, attempt + 1)
    }
    if (status == 401 && attempt < 1) {
      prefs.edit().putLong("expires", 0).apply()
      return api(method, path, body, attempt + 1)
    }
    if (status == 204 || status == 202 || text.isBlank()) {
      if (status in 200..299) return null
    }
    val json = runCatching { JSONObject(text) }.getOrNull()
    if (status !in 200..299) {
      val msg = json?.optJSONObject("error")?.optString("message") ?: "Spotify error $status"
      throw ApiException(status, msg)
    }
    return json
  }

  fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
