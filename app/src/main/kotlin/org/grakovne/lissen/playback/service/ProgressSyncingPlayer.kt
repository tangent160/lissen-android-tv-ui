package org.grakovne.lissen.playback.service

import android.content.Context
import android.widget.Toast
import androidx.media3.common.ForwardingPlayer
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.grakovne.lissen.R
import org.grakovne.lissen.content.LissenMediaProvider
import org.grakovne.lissen.domain.DetailedItem
import org.grakovne.lissen.persistence.preferences.PlaybackPreferences
import org.grakovne.lissen.playback.service.PlaybackService.Companion.CHAPTER_START_MS
import timber.log.Timber
import kotlin.math.abs

/**
 * Wraps the session player so that every play/pause — UI button, media key,
 * notification, Android Auto — syncs progress with the server:
 * play pulls the latest server progress and seeks to it before starting,
 * pause pauses immediately and then pushes the local progress.
 */
class ProgressSyncingPlayer(
  private val context: Context,
  private val exoPlayer: ExoPlayer,
  private val mediaChannel: LissenMediaProvider,
  private val preferences: PlaybackPreferences,
  private val synchronizationService: PlaybackSynchronizationService,
  private val enabled: Boolean,
) : ForwardingPlayer(exoPlayer) {
  private val scope = MainScope()
  private var refreshing = false

  override fun play() {
    val book = preferences.getPlayingItem()

    if (enabled.not() || refreshing || book == null || book.chapters.isEmpty()) {
      super.play()
      return
    }

    refreshing = true
    scope.launch {
      var syncSucceeded = false

      try {
        val fetched: Pair<Double?, Boolean>? =
          withTimeoutOrNull(FETCH_PROGRESS_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
              mediaChannel
                .fetchBook(book.id)
                .fold(
                  onSuccess = { it.progress?.currentTime to true },
                  onFailure = { null to false },
                )
            }
          }

        syncSucceeded = fetched?.second == true
        fetched?.first?.let { serverTime -> seekIfDrifted(book, serverTime) }
      } catch (e: Exception) {
        Timber.w(e, "Unable to pull the latest progress for ${book.id}, playing from the local position")
      } finally {
        refreshing = false
        showSyncToast(syncSucceeded)
        super.play()
      }
    }
  }

  override fun pause() {
    super.pause()

    if (enabled) {
      scope.launch {
        val result = runCatching { synchronizationService.forceSync() }
        result.onFailure { Timber.e(it, "Unable to push the local progress on pause") }
        showSyncToast(result.isSuccess)
      }
    }
  }

  private fun showSyncToast(success: Boolean) {
    val message =
      when (success) {
        true -> R.string.tv_sync_success
        false -> R.string.tv_sync_failed
      }

    Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()
  }

  private fun seekIfDrifted(
    book: DetailedItem,
    serverTime: Double,
  ) {
    val localTime = currentTotalTime() ?: return

    if (abs(serverTime - localTime) < SEEK_THRESHOLD_SECONDS) return

    val (chapterIndex, chapterPosition) = calculateChapterIndexAndPosition(book, serverTime)
    if (chapterIndex < 0) return

    Timber.d("Server progress for ${book.id} is ${serverTime.toInt()}s, local is ${localTime.toInt()}s. Seeking before play")
    exoPlayer.seekTo(chapterIndex, (chapterPosition * 1000).toLong())
  }

  private fun currentTotalTime(): Double? =
    exoPlayer.currentMediaItem
      ?.mediaMetadata
      ?.extras
      ?.getLong(CHAPTER_START_MS, -1)
      ?.takeIf { it >= 0 }
      ?.let { chapterStartMs -> (chapterStartMs + exoPlayer.currentPosition) / 1000.0 }

  companion object {
    private const val FETCH_PROGRESS_TIMEOUT_MS = 3_000L
    private const val SEEK_THRESHOLD_SECONDS = 2.0
  }
}
