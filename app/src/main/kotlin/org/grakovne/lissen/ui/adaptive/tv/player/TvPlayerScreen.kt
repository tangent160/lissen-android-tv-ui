package org.grakovne.lissen.ui.adaptive.tv.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import coil3.ImageLoader
import coil3.request.ImageRequest
import org.grakovne.lissen.R
import org.grakovne.lissen.domain.DetailedItem
import org.grakovne.lissen.domain.DurationTimerOption
import org.grakovne.lissen.domain.TimerOption
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_HORIZONTAL
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_VERTICAL
import org.grakovne.lissen.ui.adaptive.tv.TV_SECTION_SPACING
import org.grakovne.lissen.ui.components.AsyncShimmeringImage
import org.grakovne.lissen.ui.components.BookCoverKey
import org.grakovne.lissen.ui.extensions.formatTime
import org.grakovne.lissen.ui.navigation.AppNavigationService
import org.grakovne.lissen.viewmodel.CachingModelView
import org.grakovne.lissen.viewmodel.PlayerViewModel
import org.grakovne.lissen.viewmodel.SettingsViewModel

/**
 * 10-foot player: cover art on the left, metadata, a d-pad-driven progress bar and a focusable
 * transport row on the right, plus a chapter list panel instead of a bottom sheet. Media keys
 * are handled by the Media3 session — this screen only wires d-pad focus to the existing
 * [PlayerViewModel] actions.
 */
@Composable
fun TvPlayerScreen(
  navController: AppNavigationService,
  imageLoader: ImageLoader,
  bookId: String,
  bookTitle: String,
  bookSubtitle: String?,
  playInstantly: Boolean,
) {
  val context = LocalContext.current

  val playerViewModel: PlayerViewModel = hiltViewModel()
  val settingsViewModel: SettingsViewModel = hiltViewModel()
  val cachingModelView: CachingModelView = hiltViewModel()

  val playingBook by playerViewModel.book.collectAsState()
  val isPlaying by playerViewModel.isPlaying.collectAsState()
  val isPlaybackReady by playerViewModel.isPlaybackReady.collectAsState()
  val currentChapterIndex by playerViewModel.currentChapterIndex.collectAsState()
  val currentChapterPosition by playerViewModel.currentChapterPosition.collectAsState()
  val currentChapterDuration by playerViewModel.currentChapterDuration.collectAsState()
  val playbackSpeed by playerViewModel.playbackSpeed.collectAsState()
  val timerOption by playerViewModel.timerOption.collectAsState()
  val seekTime by settingsViewModel.seekTime.collectAsState()

  var chapterListVisible by remember { mutableStateOf(false) }

  val lifecycle = LocalLifecycleOwner.current.lifecycle

  // Mirrors the phone player's preparation flow.
  LaunchedEffect(Unit) {
    val needsPreparation =
      playingItemChanged(bookId, playingBook) ||
        cachePolicyChanged(cachingModelView, playingBook)

    if (needsPreparation) {
      if (settingsViewModel.hasCredentials().not()) {
        navController.showLogin()
        return@LaunchedEffect
      }

      playerViewModel.clearPrepared()
    }

    lifecycle.withResumed {}

    if (needsPreparation) {
      playerViewModel.preparePlayback(bookId)
    }

    if (playInstantly) {
      playerViewModel.prepareAndPlay()
    }
  }

  BackHandler(enabled = chapterListVisible || playInstantly) {
    when {
      chapterListVisible -> chapterListVisible = false
      else -> navController.showLibrary(clearHistory = true)
    }
  }

  val playPauseFocusRequester = remember { FocusRequester() }

  LaunchedEffect(isPlaybackReady) {
    if (isPlaybackReady && !chapterListVisible) {
      runCatching { playPauseFocusRequester.requestFocus() }
    }
  }

  val chapters = playingBook?.chapters.orEmpty()
  val chapterTitle = chapters.getOrNull(currentChapterIndex)?.title

  TvDimContainer(
    isPlaying = isPlaying,
    overlayTitle = playingBook?.title ?: bookTitle,
    overlayChapter = chapterTitle,
    overlaySubtitle =
      "${currentChapterPosition.toInt().formatTime()} / " +
        currentChapterDuration.toInt().formatTime(),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(
            horizontal = TV_OVERSCAN_HORIZONTAL,
            vertical = TV_OVERSCAN_VERTICAL,
          ),
      horizontalArrangement = Arrangement.spacedBy(TV_SECTION_SPACING),
    ) {
      val imageRequest =
        remember(bookId) {
          ImageRequest
            .Builder(context)
            .data(BookCoverKey(bookId))
            .build()
        }

      AsyncShimmeringImage(
        imageRequest = imageRequest,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier =
          Modifier
            .fillMaxHeight()
            .aspectRatio(1f, matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(8.dp))
            .align(Alignment.CenterVertically),
        error = painterResource(R.drawable.cover_fallback),
      )

      Column(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = playingBook?.title ?: bookTitle,
          style =
            MaterialTheme.typography.headlineMedium.copy(
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onBackground,
            ),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        (chapterTitle ?: bookSubtitle)
          ?.takeIf { it.isNotBlank() }
          ?.let {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
              text = it,
              style =
                MaterialTheme.typography.titleMedium.copy(
                  color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

        Spacer(modifier = Modifier.height(TV_SECTION_SPACING))

        TvSeekBar(
          position = currentChapterPosition,
          duration = currentChapterDuration,
          onSeekBack = { playerViewModel.rewind() },
          onSeekForward = { playerViewModel.forward() },
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text =
            "${currentChapterPosition.toInt().formatTime()} / " +
              currentChapterDuration.toInt().formatTime(),
          style =
            MaterialTheme.typography.bodyMedium.copy(
              color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            ),
        )

        Spacer(modifier = Modifier.height(TV_SECTION_SPACING))

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { playerViewModel.previousTrack() }) {
            Icon(
              imageVector = Icons.Outlined.SkipPrevious,
              contentDescription = stringResource(R.string.a11y_previous_track),
            )
          }

          IconButton(onClick = { playerViewModel.rewind() }) {
            Icon(
              imageVector = Icons.Outlined.FastRewind,
              contentDescription =
                stringResource(R.string.a11y_rewind_seconds, seekTime.rewind),
            )
          }

          IconButton(
            onClick = { playerViewModel.togglePlayPause() },
            modifier = Modifier.focusRequester(playPauseFocusRequester),
          ) {
            Icon(
              imageVector =
                when (isPlaying) {
                  true -> Icons.Outlined.Pause
                  false -> Icons.Outlined.PlayArrow
                },
              contentDescription =
                when (isPlaying) {
                  true -> stringResource(R.string.a11y_pause)
                  false -> stringResource(R.string.a11y_play)
                },
            )
          }

          IconButton(onClick = { playerViewModel.forward() }) {
            Icon(
              imageVector = Icons.Outlined.FastForward,
              contentDescription =
                stringResource(R.string.a11y_fast_forward_seconds, seekTime.forward),
            )
          }

          IconButton(onClick = { playerViewModel.nextTrack() }) {
            Icon(
              imageVector = Icons.Outlined.SkipNext,
              contentDescription = stringResource(R.string.a11y_next_track),
            )
          }

          Spacer(modifier = Modifier.width(TV_SECTION_SPACING))

          IconButton(
            onClick = {
              playerViewModel.setPlaybackSpeed(nextSpeed(playbackSpeed))
            },
          ) {
            Icon(
              imageVector = Icons.Outlined.Speed,
              contentDescription = null,
            )
          }

          Text(
            text = "×$playbackSpeed",
            style =
              MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
              ),
          )

          Spacer(modifier = Modifier.width(TV_SECTION_SPACING))

          IconButton(
            onClick = { playerViewModel.setTimer(nextTimerOption(timerOption)) },
          ) {
            Icon(
              imageVector = Icons.Outlined.Bedtime,
              contentDescription = null,
              tint =
                when (timerOption) {
                  null -> androidx.tv.material3.LocalContentColor.current
                  else -> MaterialTheme.colorScheme.primary
                },
            )
          }

          Spacer(modifier = Modifier.width(TV_SECTION_SPACING))

          IconButton(onClick = { chapterListVisible = !chapterListVisible }) {
            Icon(
              imageVector = Icons.Outlined.QueueMusic,
              contentDescription = null,
            )
          }
        }
      }

      if (chapterListVisible) {
        TvChapterList(
          playingBook = playingBook,
          currentChapterIndex = currentChapterIndex,
          onChapterSelected = {
            playerViewModel.setChapter(it)
            chapterListVisible = false
          },
          playerViewModel = playerViewModel,
        )
      }
    }
  }
}

/**
 * Focusable progress bar: while focused, d-pad left/right seeks back/forward with the seek
 * amounts from the existing playback preferences.
 */
@Composable
private fun TvSeekBar(
  position: Double,
  duration: Double,
  onSeekBack: () -> Unit,
  onSeekForward: () -> Unit,
) {
  var focused by remember { mutableStateOf(false) }

  val borderColor =
    when (focused) {
      true -> MaterialTheme.colorScheme.primary
      false -> Color.Transparent
    }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .onFocusChanged { focused = it.isFocused }
        .onKeyEvent { event ->
          if (event.type != KeyEventType.KeyDown) {
            return@onKeyEvent false
          }

          when (event.key) {
            Key.DirectionLeft -> {
              onSeekBack()
              true
            }

            Key.DirectionRight -> {
              onSeekForward()
              true
            }

            else -> {
              false
            }
          }
        }.focusable()
        .border(2.dp, borderColor, RoundedCornerShape(8.dp))
        .padding(6.dp),
  ) {
    LinearProgressIndicator(
      progress = {
        when {
          duration > 0 -> (position / duration).toFloat().coerceIn(0f, 1f)
          else -> 0f
        }
      },
      color = MaterialTheme.colorScheme.primary,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier =
        Modifier
          .fillMaxWidth()
          .height(6.dp),
    )
  }
}

@Composable
private fun TvChapterList(
  playingBook: DetailedItem?,
  currentChapterIndex: Int,
  onChapterSelected: (org.grakovne.lissen.domain.PlayingChapter) -> Unit,
  playerViewModel: PlayerViewModel,
) {
  val chapters = playingBook?.chapters.orEmpty()
  val listState = rememberLazyListState()

  LaunchedEffect(Unit) {
    if (currentChapterIndex in chapters.indices) {
      listState.scrollToItem(currentChapterIndex)
    }
  }

  LazyColumn(
    state = listState,
    modifier =
      Modifier
        .width(320.dp)
        .fillMaxHeight(),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    items(chapters.size, key = { chapters[it].id }) { index ->
      val chapter = chapters[index]

      ListItem(
        selected = index == currentChapterIndex,
        onClick = { onChapterSelected(chapter) },
        enabled = chapter.available,
        colors =
          ListItemDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedContentColor = MaterialTheme.colorScheme.onBackground,
            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            selectedContentColor = MaterialTheme.colorScheme.primary,
          ),
        headlineContent = {
          Text(
            text = chapter.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        supportingContent = {
          Text(text = chapter.duration.toInt().formatTime())
        },
      )
    }
  }
}

private fun nextSpeed(current: Float): Float {
  val presets = listOf(1f, 1.2f, 1.5f, 2f, 3f)
  val index = presets.indexOfFirst { it >= current }

  return when {
    index == -1 || index == presets.lastIndex -> presets.first()
    presets[index] > current -> presets[index]
    else -> presets[index + 1]
  }
}

private fun nextTimerOption(current: TimerOption?): TimerOption? =
  when (current) {
    null -> {
      DurationTimerOption(TIMER_STEP_MINUTES)
    }

    is DurationTimerOption -> {
      when {
        current.duration >= TIMER_MAX_MINUTES -> null
        else -> DurationTimerOption(current.duration + TIMER_STEP_MINUTES)
      }
    }

    else -> {
      null
    }
  }

private const val TIMER_STEP_MINUTES = 15
private const val TIMER_MAX_MINUTES = 60

private fun playingItemChanged(
  item: String,
  playingBook: DetailedItem?,
) = item != playingBook?.id

private fun cachePolicyChanged(
  cachingModelView: CachingModelView,
  playingBook: DetailedItem?,
) = cachingModelView.localCacheUsing() != playingBook?.localProvided
