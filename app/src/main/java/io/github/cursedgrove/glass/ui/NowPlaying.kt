package io.github.cursedgrove.glass.ui

import android.os.SystemClock
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import io.github.cursedgrove.glass.AppState
import io.github.cursedgrove.glass.Player
import io.github.cursedgrove.glass.fmt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberNow(): Long {
  var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(250)
      now = SystemClock.elapsedRealtime()
    }
  }
  return now
}

/** The tall card from the reference: big art, device, title, progress, controls, volume. */
@Composable
fun NowPlayingPanel(onLibrary: () -> Unit, onMini: () -> Unit) {
  val now = rememberNow()
  var showDevices by remember { mutableStateOf(false) }
  var devices by remember { mutableStateOf<List<Triple<String, String, Boolean>>>(emptyList()) }
  val scope = rememberCoroutineScope()

  Box(Modifier.fillMaxSize()) {
    // Hidden engine that actually plays the audio on the headset.
    AndroidView(
        factory = { ctx -> Player.engineView(ctx).also { Player.start() } },
        modifier = Modifier.size(2.dp).alpha(0.01f),
    )

    GlassSurface(Modifier.fillMaxSize(), corner = 48.dp, tintArt = AppState.art) {
      Column(Modifier.fillMaxSize().padding(22.dp)) {
        // Album art
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .shadow(24.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))) {
              Crossfade(AppState.art, label = "art") { url ->
                if (url != null) {
                  AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                  Placeholder(Modifier.fillMaxSize())
                }
              }
            }

        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.clip(RoundedCornerShape(10.dp))
                .hapticClickable {
                  scope.launch {
                    devices = runCatching { Player.devices() }.getOrDefault(emptyList())
                    showDevices = !showDevices
                  }
                }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Ico.Device, 15.dp, TextMuted)
          Spacer(Modifier.width(6.dp))
          Text(AppState.device, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
              AppState.title ?: "Pick something to play",
              color = TextMain,
              fontSize = 26.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
          )
          if (AppState.explicit) {
            Spacer(Modifier.width(8.dp))
            ExplicitBadge()
          }
        }
        Text(
            if (AppState.title == null) "Open Library to pick a song" else AppState.artists,
            color = TextMuted,
            fontSize = 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(10.dp))
        val pos = AppState.currentPosition(now)
        val dur = AppState.durationMs.coerceAtLeast(1)
        GlassBar(pos.toFloat() / dur, { Player.seek(it) }, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
          Text(fmt(pos), color = TextMuted, fontSize = 14.sp)
          Spacer(Modifier.weight(1f))
          Text("-" + fmt(dur - pos), color = TextMuted, fontSize = 14.sp)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
          RoundButton(52.dp, { Player.toggleShuffle() }) {
            Icon(Ico.Shuffle, 24.dp, if (AppState.shuffle) Accent else TextFaint)
          }
          RoundButton(72.dp, { Player.previous() }) { Icon(Ico.Prev, 40.dp) }
          RoundButton(88.dp, { Player.toggle() }) {
            Icon(if (AppState.paused) Ico.Play else Ico.Pause, 50.dp)
          }
          RoundButton(72.dp, { Player.next() }) { Icon(Ico.Next, 40.dp) }
          RoundButton(52.dp, { Player.cycleRepeat() }) {
            Icon(
                if (AppState.repeat == "track") Ico.RepeatOne else Ico.Repeat,
                24.dp,
                if (AppState.repeat != "off") Accent else TextFaint)
          }
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Ico.VolLow, 20.dp, TextMuted)
          Spacer(Modifier.width(10.dp))
          GlassBar(AppState.volume, { Player.setVolume(it) }, Modifier.weight(1f), height = 6.dp)
          Spacer(Modifier.width(10.dp))
          Icon(Ico.VolHigh, 22.dp, TextMuted)
        }

        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
          WindowButton("Library", Ico.Library, onLibrary)
          WindowButton("Mini player", Ico.Shrink, onMini)
        }
      }

      if (showDevices) {
        DeviceList(devices, Modifier.align(Alignment.Center)) { id ->
          showDevices = false
          if (id != null) Player.transferTo(id)
        }
      }
    }

    Toast(Modifier.align(Alignment.TopCenter).padding(top = 16.dp))
  }
}

@Composable
fun DeviceList(
    devices: List<Triple<String, String, Boolean>>,
    modifier: Modifier,
    onPick: (String?) -> Unit,
) {
  GlassSurface(modifier.width(340.dp), corner = 28.dp) {
    Column(Modifier.background(androidx.compose.ui.graphics.Color(0xB0141418)).padding(12.dp)) {
      Text("PLAY ON", color = TextFaint, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
      if (devices.isEmpty()) {
        Text("No devices found", color = TextMuted, fontSize = 16.sp, modifier = Modifier.padding(12.dp))
      }
      devices.forEach { (id, name, active) ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).hapticClickable { onPick(id) }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Ico.Device, 22.dp, if (active) Accent else TextMuted)
          Spacer(Modifier.width(12.dp))
          Text(name, color = if (active) Accent else TextMain, fontSize = 17.sp, maxLines = 1)
        }
      }
      Text(
          "Close",
          color = TextMuted,
          fontSize = 15.sp,
          modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(10.dp)).hapticClickable { onPick(null) }.padding(10.dp),
      )
    }
  }
}

@Composable
fun Toast(modifier: Modifier) {
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(AppState.toastId) {
    if (AppState.toast != null) {
      visible = true
      delay(3500)
      visible = false
    }
  }
  if (visible && AppState.toast != null) {
    GlassSurface(modifier.padding(horizontal = 20.dp), corner = 22.dp) {
      Text(
          AppState.toast ?: "",
          color = TextMain,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.background(androidx.compose.ui.graphics.Color(0x99141418)).padding(horizontal = 18.dp, vertical = 12.dp),
      )
    }
  }
}

/** The small pill player, like the one at the bottom of the reference. */
@Composable
fun MiniPanel(onExpand: () -> Unit) {
  val now = rememberNow()
  Box(Modifier.fillMaxSize()) {
  GlassSurface(Modifier.fillMaxSize(), corner = 34.dp, tintArt = AppState.art) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(12.dp))) {
          val art = AppState.art
          if (art != null) AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
          else Placeholder(Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                AppState.title ?: "Nothing playing",
                color = TextMain,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (AppState.explicit) {
              Spacer(Modifier.width(6.dp))
              ExplicitBadge()
            }
          }
          Text(AppState.artists, color = TextMuted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      val pos = AppState.currentPosition(now)
      val dur = AppState.durationMs.coerceAtLeast(1)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(fmt(pos), color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.width(10.dp))
        GlassBar(pos.toFloat() / dur, { Player.seek(it) }, Modifier.weight(1f), height = 6.dp)
        Spacer(Modifier.width(10.dp))
        Text("-" + fmt(dur - pos), color = TextMuted, fontSize = 13.sp)
      }
      Box(Modifier.fillMaxWidth()) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
          RoundButton(54.dp, { Player.previous() }) { Icon(Ico.Prev, 28.dp) }
          Spacer(Modifier.width(10.dp))
          RoundButton(58.dp, { Player.toggle() }) { Icon(if (AppState.paused) Ico.Play else Ico.Pause, 32.dp) }
          Spacer(Modifier.width(10.dp))
          RoundButton(54.dp, { Player.next() }) { Icon(Ico.Next, 28.dp) }
        }
        Box(Modifier.align(Alignment.CenterEnd)) {
          RoundButton(46.dp, onExpand) { Icon(Ico.Expand, 20.dp, TextMuted) }
        }
      }
    }
  }
}
}

@Composable
fun WindowButton(label: String, ico: Ico, onClick: () -> Unit) {
  Row(
      Modifier.clip(RoundedCornerShape(50))
          .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.12f))
          .hapticClickable(onClick)
          .padding(horizontal = 18.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(ico, 18.dp, TextMuted)
    Spacer(Modifier.width(8.dp))
    Text(label, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
  }
}
