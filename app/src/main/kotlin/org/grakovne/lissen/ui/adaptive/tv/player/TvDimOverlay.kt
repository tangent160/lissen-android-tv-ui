package org.grakovne.lissen.ui.adaptive.tv.player

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_HORIZONTAL
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_VERTICAL
import org.grakovne.lissen.ui.adaptive.tv.settings.TvPreferences
import org.grakovne.lissen.ui.adaptive.tv.settings.rememberTvPreferences
import java.util.Date

/**
 * Inactivity screensaver for the TV player: after the [TvPreferences] dim timeout of playback
 * with no remote input, fades a scrim over [content] at the configured opacity, keeping a faint
 * title/progress line visible. When the dim-immediately preference is enabled the scrim also
 * fades in the moment playback starts and fades out on pause; a wake press while playing undims
 * the screen, and the regular timed dimmer then re-dims it after the configured timeout.
 * Any key press wakes the screen and is also delivered to the application unchanged, so the
 * wake press acts on the focused control (or media session) exactly as if the overlay were not
 * there. The timer resets on any input and while paused.
 *
 * TVs expose no backlight API to apps, so a scrim is the correct dimming mechanism.
 */
@Composable
fun TvDimContainer(
  isPlaying: Boolean,
  overlayTitle: String?,
  overlayChapter: String? = null,
  overlayBookPosition: String? = null,
  overlaySubtitle: String?,
  content: @Composable () -> Unit,
) {
  val tvPreferences = rememberTvPreferences()
  val dimTimeoutSeconds by tvPreferences.dimTimeoutSecondsFlow
    .collectAsState(initial = tvPreferences.getDimTimeoutSeconds())
  val dimOpacity by tvPreferences.dimOpacityFlow
    .collectAsState(initial = tvPreferences.getDimOpacity())
  val dimImmediately by tvPreferences.dimImmediatelyFlow
    .collectAsState(initial = tvPreferences.getDimImmediately())

  var dimmed by remember { mutableStateOf(false) }
  var interactionNonce by remember { mutableIntStateOf(0) }

  // Immediate mode: dim exactly when playback starts (play pressed and the book plays), undim
  // when it pauses. This effect only re-runs on a playback state change, never on key input, so
  // a wake press undims and the screen stays awake until the timed dimmer below kicks in again.
  LaunchedEffect(isPlaying, dimImmediately) {
    if (dimImmediately) {
      dimmed = isPlaying
    }
  }

  // Timed dimmer: runs alongside immediate mode, so after a wake press the screen still re-dims
  // on its own after the timeout. Both dimmers just raise the same [dimmed] flag, so whichever
  // fires first wins and the other is a no-op while the scrim is already up.
  LaunchedEffect(isPlaying, interactionNonce, dimTimeoutSeconds, dimImmediately) {
    if (!isPlaying || dimTimeoutSeconds <= TvPreferences.DIM_TIMEOUT_DISABLED) {
      if (dimImmediately.not()) {
        dimmed = false
      }
      return@LaunchedEffect
    }

    delay(dimTimeoutSeconds * 1_000L)
    dimmed = true
  }

  val scrimAlpha by animateFloatAsState(
    targetValue = if (dimmed) dimOpacity else 0f,
    animationSpec = tween(durationMillis = if (dimmed) DIM_FADE_IN_MS else DIM_FADE_OUT_MS),
    label = "tvDimScrimAlpha",
  )

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .onPreviewKeyEvent { event ->
          if (dimmed && event.type == KeyEventType.KeyDown) {
            dimmed = false
          }

          interactionNonce++
          false
        },
  ) {
    content()

    if (scrimAlpha > 0f) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha)),
      ) {
        TvDimClock(
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .padding(
                horizontal = TV_OVERSCAN_HORIZONTAL,
                vertical = TV_OVERSCAN_VERTICAL,
              ),
        )

        Column(
          modifier =
            Modifier
              .align(Alignment.BottomStart)
              .padding(
                horizontal = TV_OVERSCAN_HORIZONTAL,
                vertical = TV_OVERSCAN_VERTICAL,
              ),
        ) {
          overlayTitle?.let {
            Text(
              text = it,
              style =
                MaterialTheme.typography.titleMedium.copy(
                  color = Color.White.copy(alpha = DIM_TEXT_ALPHA),
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          overlayChapter?.let {
            Text(
              text = it,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  color = Color.White.copy(alpha = DIM_TEXT_ALPHA),
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          overlayBookPosition?.let {
            Text(
              text = it,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  color = Color.White.copy(alpha = DIM_TEXT_ALPHA),
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          overlaySubtitle?.let {
            Text(
              text = it,
              style =
                MaterialTheme.typography.bodyMedium.copy(
                  color = Color.White.copy(alpha = DIM_TEXT_ALPHA),
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

private const val DIM_TEXT_ALPHA = 0.4f
private const val DIM_FADE_IN_MS = 1_500
private const val DIM_FADE_OUT_MS = 200

/** Current time, in the system 12h/24h format. Ticks on each minute while the scrim is shown. */
@Composable
private fun TvDimClock(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val timeFormat = remember { DateFormat.getTimeFormat(context) }
  var now by remember { mutableStateOf(Date()) }

  LaunchedEffect(Unit) {
    while (true) {
      now = Date()
      delay(MILLIS_PER_MINUTE - System.currentTimeMillis() % MILLIS_PER_MINUTE)
    }
  }

  Text(
    text = timeFormat.format(now),
    style =
      MaterialTheme.typography.titleMedium.copy(
        color = Color.White.copy(alpha = DIM_TEXT_ALPHA),
      ),
    maxLines = 1,
    modifier = modifier,
  )
}

private const val MILLIS_PER_MINUTE = 60_000L
