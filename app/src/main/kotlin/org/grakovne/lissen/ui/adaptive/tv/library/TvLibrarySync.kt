package org.grakovne.lissen.ui.adaptive.tv.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import org.grakovne.lissen.playback.service.PlaybackSynchronizationService

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlaybackSynchronizationEntryPoint {
  fun playbackSynchronizationService(): PlaybackSynchronizationService
}

@Composable
@ReadOnlyComposable
fun playbackSynchronizationService(): PlaybackSynchronizationService =
  EntryPointAccessors
    .fromApplication(
      LocalContext.current.applicationContext,
      PlaybackSynchronizationEntryPoint::class.java,
    ).playbackSynchronizationService()
