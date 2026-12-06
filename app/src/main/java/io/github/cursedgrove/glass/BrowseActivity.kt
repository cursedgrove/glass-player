package io.github.cursedgrove.glass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cursedgrove.glass.ui.BrowsePanel
import io.github.cursedgrove.glass.ui.Toast

/** Browse window: Home, Search, Library. */
class BrowseActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    appInit()
    setContent {
      Box(Modifier.fillMaxSize()) {
        BrowsePanel(
            onLogout = {
              Spotify.logout()
              AppState.loggedIn = false
              AppState.browseOpened = false
              AppState.showToast("Logged out")
              finish()
            })
        Toast(Modifier.align(Alignment.TopCenter).padding(top = 16.dp))
      }
    }
  }
}
