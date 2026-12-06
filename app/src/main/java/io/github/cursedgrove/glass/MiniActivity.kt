package io.github.cursedgrove.glass

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.cursedgrove.glass.ui.MiniPanel

/** Small pill player window. */
class MiniActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    appInit()
    setContent {
      MiniPanel(
          onExpand = {
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
          })
    }
  }
}
