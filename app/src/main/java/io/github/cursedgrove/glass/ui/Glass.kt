package io.github.cursedgrove.glass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

val TextMain = Color.White
val TextMuted = Color.White.copy(alpha = 0.66f)
val TextFaint = Color.White.copy(alpha = 0.42f)
val Accent = Color(0xFFFFD27A)

/**
 * Apple-style liquid glass: a translucent tinted sheet with a bright rim and a soft wash of the
 * album colours. The room shows through it (passthrough).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    corner: Dp = 40.dp,
    tintArt: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
  val shape = RoundedCornerShape(corner)
  Box(
      modifier
          .clip(shape)
          .background(
              Brush.linearGradient(
                  listOf(
                      Color(0x33FFFFFF),
                      Color(0x14FFFFFF),
                      Color(0x0AFFFFFF),
                      Color(0x1FFFFFFF),
                  )))
          .background(Color(0x40101018))
          .border(
              1.5.dp,
              Brush.linearGradient(
                  listOf(
                      Color.White.copy(alpha = 0.75f),
                      Color.White.copy(alpha = 0.12f),
                      Color.White.copy(alpha = 0.06f),
                      Color.White.copy(alpha = 0.35f),
                  )),
              shape,
          )) {
        if (tintArt != null) {
          AsyncImage(
              model = tintArt,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize().blur(70.dp).alpha(0.38f),
          )
        }
        // Specular sheen across the top-left like real glass.
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.16f),
                        0.3f to Color.Transparent,
                        0.75f to Color.Transparent,
                        1f to Color.White.copy(alpha = 0.06f),
                    )))
        content()
      }
}

/** A thin Apple-style progress / volume bar you can tap or drag. */
@Composable
fun GlassBar(fraction: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier, height: Dp = 7.dp) {
  var drag by remember { mutableStateOf<Float?>(null) }
  val change by rememberUpdatedState(onChange)
  val shown = (drag ?: fraction).coerceIn(0f, 1f)
  Box(
      modifier
          .height(34.dp)
          .pointerInput(Unit) {
            detectTapGestures { o ->
              io.github.cursedgrove.glass.Haptics.tap()
              change((o.x / size.width).coerceIn(0f, 1f))
            }
          }
          .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { o ->
                  drag = (o.x / size.width).coerceIn(0f, 1f)
                  io.github.cursedgrove.glass.Haptics.tap()
                },
                onDragEnd = {
                  drag?.let { change(it) }
                  drag = null
                  io.github.cursedgrove.glass.Haptics.tap()
                },
                onDragCancel = { drag = null },
            ) { c, _ ->
              val before = drag ?: 0f
              val now = (c.position.x / size.width).coerceIn(0f, 1f)
              // Tick every 5% like a detent.
              if ((before * 20).toInt() != (now * 20).toInt()) io.github.cursedgrove.glass.Haptics.tick()
              drag = now
            }
          },
      contentAlignment = Alignment.CenterStart,
  ) {
    val h = if (drag != null) height + 3.dp else height
    Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.24f)))
    Box(Modifier.fillMaxWidth(shown).height(h).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.95f)))
  }
}

@Composable
fun ExplicitBadge() {
  Box(
      Modifier.clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.85f)),
      contentAlignment = Alignment.Center,
  ) {
    Text(
        "E",
        color = Color(0xFF111111),
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}

/** clickable() that also gives a little controller buzz. */
fun Modifier.hapticClickable(onClick: () -> Unit): Modifier =
    this.clickable {
      io.github.cursedgrove.glass.Haptics.tap()
      onClick()
    }

/** Round tappable button with a press highlight. */
@Composable
fun RoundButton(size: Dp, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
  Box(
      Modifier.size(size)
          .clip(CircleShape)
          .clickable(interactionSource = remember { MutableInteractionSource() }, indication = androidx.compose.material3.ripple(color = Color.White)) {
            io.github.cursedgrove.glass.Haptics.tap()
            onClick()
          },
      contentAlignment = Alignment.Center,
      content = content,
  )
}

// ---------------- simple drawn icons (no icon library needed) ----------------
enum class Ico { Play, Pause, Next, Prev, Shuffle, Repeat, RepeatOne, VolLow, VolHigh, Back, Shrink, Expand, Device, Logout, Search, Home, Library }

@Composable
fun Icon(ico: Ico, size: Dp, color: Color = Color.White, modifier: Modifier = Modifier) {
  Canvas(modifier.size(size)) { drawIco(ico, color) }
}

private fun DrawScope.drawIco(ico: Ico, c: Color) {
  val w = size.width
  val h = size.height
  fun tri(x0: Float, x1: Float, pointRight: Boolean) {
    val p = Path()
    if (pointRight) {
      p.moveTo(x0, h * 0.2f); p.lineTo(x1, h * 0.5f); p.lineTo(x0, h * 0.8f)
    } else {
      p.moveTo(x1, h * 0.2f); p.lineTo(x0, h * 0.5f); p.lineTo(x1, h * 0.8f)
    }
    p.close()
    drawPath(p, c)
  }
  val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
  when (ico) {
    Ico.Play -> {
      val p = Path(); p.moveTo(w * 0.28f, h * 0.16f); p.lineTo(w * 0.86f, h * 0.5f); p.lineTo(w * 0.28f, h * 0.84f); p.close(); drawPath(p, c)
    }
    Ico.Pause -> {
      drawRoundRect(c, Offset(w * 0.22f, h * 0.17f), Size(w * 0.19f, h * 0.66f), CornerRadius(w * 0.05f))
      drawRoundRect(c, Offset(w * 0.59f, h * 0.17f), Size(w * 0.19f, h * 0.66f), CornerRadius(w * 0.05f))
    }
    Ico.Next -> { tri(w * 0.1f, w * 0.5f, true); tri(w * 0.5f, w * 0.9f, true) }
    Ico.Prev -> { tri(w * 0.1f, w * 0.5f, false); tri(w * 0.5f, w * 0.9f, false) }
    Ico.Shuffle -> {
      drawLine(c, Offset(w * 0.12f, h * 0.75f), Offset(w * 0.85f, h * 0.25f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.12f, h * 0.25f), Offset(w * 0.4f, h * 0.45f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.58f, h * 0.57f), Offset(w * 0.85f, h * 0.75f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.65f, h * 0.22f), Offset(w * 0.87f, h * 0.24f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.86f, h * 0.24f), Offset(w * 0.84f, h * 0.45f), stroke.width, StrokeCap.Round)
    }
    Ico.Repeat, Ico.RepeatOne -> {
      drawRoundRect(c, Offset(w * 0.14f, h * 0.28f), Size(w * 0.72f, h * 0.44f), CornerRadius(w * 0.16f), style = stroke)
      tri(w * 0.62f, w * 0.8f, true)
      if (ico == Ico.RepeatOne) drawCircle(c, w * 0.09f, Offset(w * 0.5f, h * 0.5f))
    }
    Ico.VolLow, Ico.VolHigh -> {
      val p = Path(); p.moveTo(w * 0.12f, h * 0.38f); p.lineTo(w * 0.3f, h * 0.38f); p.lineTo(w * 0.52f, h * 0.18f); p.lineTo(w * 0.52f, h * 0.82f); p.lineTo(w * 0.3f, h * 0.62f); p.lineTo(w * 0.12f, h * 0.62f); p.close(); drawPath(p, c)
      if (ico == Ico.VolHigh) {
        drawArc(c, -50f, 100f, false, Offset(w * 0.42f, h * 0.3f), Size(w * 0.3f, h * 0.4f), style = stroke)
        drawArc(c, -55f, 110f, false, Offset(w * 0.4f, h * 0.15f), Size(w * 0.5f, h * 0.7f), style = stroke)
      }
    }
    Ico.Back -> {
      drawLine(c, Offset(w * 0.62f, h * 0.2f), Offset(w * 0.32f, h * 0.5f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.32f, h * 0.5f), Offset(w * 0.62f, h * 0.8f), stroke.width, StrokeCap.Round)
    }
    Ico.Shrink, Ico.Expand -> {
      val inward = ico == Ico.Shrink
      val a = if (inward) 0.42f else 0.18f
      val b = if (inward) 0.18f else 0.42f
      drawLine(c, Offset(w * a, h * b), Offset(w * a, h * a), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * b, h * a), Offset(w * a, h * a), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.42f, h * 0.42f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * (1 - a), h * (1 - b)), Offset(w * (1 - a), h * (1 - a)), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * (1 - b), h * (1 - a)), Offset(w * (1 - a), h * (1 - a)), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.82f, h * 0.82f), Offset(w * 0.58f, h * 0.58f), stroke.width, StrokeCap.Round)
    }
    Ico.Device -> {
      drawRoundRect(c, Offset(w * 0.12f, h * 0.2f), Size(w * 0.76f, h * 0.5f), CornerRadius(w * 0.06f), style = stroke)
      drawLine(c, Offset(w * 0.32f, h * 0.84f), Offset(w * 0.68f, h * 0.84f), stroke.width, StrokeCap.Round)
    }
    Ico.Logout -> {
      drawLine(c, Offset(w * 0.4f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.7f, h * 0.32f), Offset(w * 0.88f, h * 0.5f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.7f, h * 0.68f), Offset(w * 0.88f, h * 0.5f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.55f, h * 0.15f), Offset(w * 0.15f, h * 0.15f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.15f, h * 0.15f), Offset(w * 0.15f, h * 0.85f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.15f, h * 0.85f), Offset(w * 0.55f, h * 0.85f), stroke.width, StrokeCap.Round)
    }
    Ico.Search -> {
      drawCircle(c, w * 0.27f, Offset(w * 0.44f, h * 0.44f), style = stroke)
      drawLine(c, Offset(w * 0.64f, h * 0.64f), Offset(w * 0.86f, h * 0.86f), stroke.width, StrokeCap.Round)
    }
    Ico.Home -> {
      val p = Path(); p.moveTo(w * 0.14f, h * 0.48f); p.lineTo(w * 0.5f, h * 0.16f); p.lineTo(w * 0.86f, h * 0.48f); p.lineTo(w * 0.86f, h * 0.86f); p.lineTo(w * 0.14f, h * 0.86f); p.close()
      drawPath(p, c, style = stroke)
    }
    Ico.Library -> {
      drawLine(c, Offset(w * 0.2f, h * 0.15f), Offset(w * 0.2f, h * 0.85f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.42f, h * 0.15f), Offset(w * 0.42f, h * 0.85f), stroke.width, StrokeCap.Round)
      drawLine(c, Offset(w * 0.62f, h * 0.17f), Offset(w * 0.84f, h * 0.83f), stroke.width, StrokeCap.Round)
    }
  }
}

@Composable
fun Placeholder(modifier: Modifier) {
  Box(modifier.background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxWidth(0.3f).fillMaxHeight(0.3f)) {
      drawCircle(Color.White.copy(alpha = 0.35f), size.minDimension * 0.18f, Offset(size.width * 0.3f, size.height * 0.78f))
      drawCircle(Color.White.copy(alpha = 0.35f), size.minDimension * 0.18f, Offset(size.width * 0.78f, size.height * 0.68f))
      drawLine(Color.White.copy(alpha = 0.35f), Offset(size.width * 0.46f, size.height * 0.78f), Offset(size.width * 0.46f, size.height * 0.15f), size.width * 0.07f)
      drawLine(Color.White.copy(alpha = 0.35f), Offset(size.width * 0.94f, size.height * 0.68f), Offset(size.width * 0.94f, size.height * 0.05f), size.width * 0.07f)
      drawLine(Color.White.copy(alpha = 0.35f), Offset(size.width * 0.46f, size.height * 0.15f), Offset(size.width * 0.94f, size.height * 0.05f), size.width * 0.07f)
    }
  }
}
