package io.github.cursedgrove.glass

import android.os.Bundle
import androidx.compose.ui.platform.ComposeView
import com.meta.spatial.compose.ComposeFeature
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.core.Entity
import com.meta.spatial.isdk.IsdkPanelGrabHandle
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Query
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.AvatarAttachment
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.Grabbable
import com.meta.spatial.toolkit.GrabbableType
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.vr.VRFeature
import io.github.cursedgrove.glass.ui.BrowsePanel
import io.github.cursedgrove.glass.ui.MiniPanel
import io.github.cursedgrove.glass.ui.NowPlayingPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppSystemActivity() {
  companion object {
    // Panel sizes in metres. 1100 dp per metre keeps text crisp.
    const val DP_PER_M = 1100f
    const val NP_W = 0.40f
    const val NP_H = 0.72f
    const val BR_W = 0.66f
    const val BR_H = 0.72f
    const val MINI_W = 0.46f
    const val MINI_H = 0.19f
  }

  private var nowPlaying: Entity? = null
  private var browse: Entity? = null
  private var mini: Entity? = null

  override fun registerFeatures(): List<SpatialFeature> = listOf(VRFeature(this), ComposeFeature())

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    Spotify.init(applicationContext)
    AppState.loggedIn = Spotify.isLoggedIn
    Haptics.spatial = spatial
    systemManager.registerSystem(LastHandSystem())
    handleLoginIntent(intent)
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    handleLoginIntent(intent)
  }

  /** Finishes a login that happened in the Quest Browser (glassplayer://callback?code=...). */
  private fun handleLoginIntent(intent: android.content.Intent?) {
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

  override fun onSceneReady() {
    super.onSceneReady()
    scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
    scene.setLightingEnvironment(
        ambientColor = Vector3(0.6f),
        sunColor = Vector3(0f),
        sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
        environmentIntensity = 0.3f,
    )
    scene.setViewOrigin(0.0f, 0.0f, 0.0f, 0.0f)
    // See-through: show the real room behind the glass panels.
    scene.enablePassthrough(true)

    nowPlaying = Entity.create(listOf(Panel(R.id.panel_now_playing), Transform(Pose(Vector3(0.24f, 1.35f, 1.1f))), Grabbable(type = GrabbableType.PIVOT_Y), IsdkPanelGrabHandle()))
    browse = Entity.create(listOf(Panel(R.id.panel_browse), Transform(Pose(Vector3(-0.36f, 1.35f, 1.1f))), Grabbable(type = GrabbableType.PIVOT_Y), IsdkPanelGrabHandle()))
    mini = Entity.create(listOf(Panel(R.id.panel_mini), Transform(Pose(Vector3(0f, 0.9f, 1.0f))), Grabbable(type = GrabbableType.PIVOT_Y), IsdkPanelGrabHandle()))

    // Once the headset knows where your head is, bring the panels in front of you.
    Player.scope.launch {
      repeat(40) {
        delay(250)
        val head = headPose()
        if (head != null && head.t.y > 0.3f) {
          placeAll(head)
          return@launch
        }
      }
    }
  }

  private fun headPose(): Pose? =
      runCatching {
            Query.where { has(AvatarAttachment.id) }
                .eval()
                .filter { it.isLocal() && it.getComponent<AvatarAttachment>().type == "head" }
                .firstOrNull()
                ?.getComponent<Transform>()
                ?.transform
          }
          .getOrNull()

  private fun placeAll(head: Pose) {
    val fwd = head.q * Vector3(0f, 0f, 1f)
    fwd.y = 0f
    val forward = if (fwd.length() < 0.01f) Vector3(0f, 0f, 1f) else fwd.normalize()
    val right = Vector3(forward.z, 0f, -forward.x)
    fun place(e: Entity?, side: Float, up: Float, dist: Float) {
      if (e == null) return
      val pos = head.t + forward * dist + right * side
      pos.y = head.t.y + up
      val look = pos - head.t
      look.y = 0f
      e.setComponent(Transform(Pose(pos, Quaternion.lookRotation(look.normalize()))))
    }
    place(nowPlaying, 0.25f, -0.02f, 1.05f)
    place(browse, -0.33f, -0.02f, 1.1f)
    place(mini, 0.0f, -0.48f, 0.95f)
  }

  fun setCompact(compact: Boolean) {
    AppState.compact = compact
    nowPlaying?.setComponent(Visible(!compact))
    browse?.setComponent(Visible(!compact))
    if (!compact) headPose()?.let { placeAll(it) }
  }

  private fun settings(w: Float, h: Float) =
      UIPanelSettings(
          shape = QuadShapeOptions(width = w, height = h),
          style = PanelStyleOptions(themeResourceId = R.style.PanelAppThemeTransparent),
          display = DpPerMeterDisplayOptions(dpPerMeter = DP_PER_M),
      )

  override fun registerPanels(): List<PanelRegistration> =
      listOf(
          ComposeViewPanelRegistration(
              R.id.panel_now_playing,
              composeViewCreator = { _, ctx -> ComposeView(ctx).apply { setContent { NowPlayingPanel(onCompact = { setCompact(true) }) } } },
              settingsCreator = { settings(NP_W, NP_H) },
          ),
          ComposeViewPanelRegistration(
              R.id.panel_browse,
              composeViewCreator = { _, ctx ->
                ComposeView(ctx).apply {
                  setContent {
                    BrowsePanel(
                        onLogout = {
                          Spotify.logout()
                          AppState.loggedIn = false
                          AppState.showToast("Logged out")
                        })
                  }
                }
              },
              settingsCreator = { settings(BR_W, BR_H) },
          ),
          ComposeViewPanelRegistration(
              R.id.panel_mini,
              composeViewCreator = { _, ctx -> ComposeView(ctx).apply { setContent { MiniPanel(onExpand = { setCompact(!AppState.compact) }) } } },
              settingsCreator = { settings(MINI_W, MINI_H) },
          ),
      )
}
