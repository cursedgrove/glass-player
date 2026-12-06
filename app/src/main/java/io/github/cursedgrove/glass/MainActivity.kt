package io.github.cursedgrove.glass

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp
import io.github.cursedgrove.glass.ui.GlassSurface
import io.github.cursedgrove.glass.ui.LoginView
import io.github.cursedgrove.glass.ui.NowPlayingPanel
import io.github.cursedgrove.glass.ui.Toast
import kotlinx.coroutines.launch

/** Shared setup for all three windows. */
fun Context.appInit() {
  Spotify.init(applicationContext)
  Haptics.init(applicationContext)
  AppState.loggedIn = Spotify.isLoggedIn
}

/** Opens another Glass Player window beside the current one. Each window moves on its own. */
fun Activity.openWindow(cls: Class<out Activity>) {
  startActivity(
      Intent(this, cls)
          .addFlags(
              Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                  Intent.FLAG_ACTIVITY_NEW_TASK or
                  Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
}

/** Now Playing window. Also hosts the hidden player engine and the login screen. */
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    appInit()
    handleLoginIntent(intent)
    setContent {
      LaunchedEffect(AppState.loggedIn) {
        if (AppState.loggedIn && !AppState.browseOpened) {
          AppState.browseOpened = true
          openWindow(BrowseActivity::class.java)
        }
      }
      Box(Modifier.fillMaxSize()) {
        if (AppState.loggedIn) {
          NowPlayingPanel(
              onLibrary = { openWindow(BrowseActivity::class.java) },
              onMini = { openWindow(MiniActivity::class.java) },
          )
        } else {
          GlassSurface(Modifier.fillMaxSize(), corner = 48.dp) { LoginView() }
          Toast(Modifier)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleLoginIntent(intent)
  }

  /** Finishes a login that happened in the Quest Browser (glassplayer://callback?code=...). */
  private fun handleLoginIntent(intent: Intent?) {
    val data = intent?.data ?: return
    if (data.scheme != "glassplayer") return
    Player.scope.launch {
      try {
        Spotify.handleRedirect(data.toString())
        AppState.authUrl = null
        AppState.loggedIn = true
        AppState.showToast("Logged in to Spotify")
      } catch (e: Exception) {
        AppState.showToast(e.message ?: "Login failed")
      }
    }
  }
}
