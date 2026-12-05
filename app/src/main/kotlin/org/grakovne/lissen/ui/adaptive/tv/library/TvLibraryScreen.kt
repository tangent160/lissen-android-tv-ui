package org.grakovne.lissen.ui.adaptive.tv.library

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import coil3.ImageLoader
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import org.grakovne.lissen.R
import org.grakovne.lissen.common.LibraryOrderingConfiguration
import org.grakovne.lissen.domain.LibraryEntry
import org.grakovne.lissen.domain.LibraryType
import org.grakovne.lissen.domain.RecentBook
import org.grakovne.lissen.ui.adaptive.tv.TV_CARD_SPACING
import org.grakovne.lissen.ui.adaptive.tv.TV_CARD_WIDTH
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_HORIZONTAL
import org.grakovne.lissen.ui.adaptive.tv.TV_OVERSCAN_VERTICAL
import org.grakovne.lissen.ui.adaptive.tv.TV_SECTION_SPACING
import org.grakovne.lissen.ui.adaptive.tv.sync.tvProgressSyncCoordinator
import org.grakovne.lissen.ui.extensions.withMinimumTime
import org.grakovne.lissen.ui.navigation.AppNavigationService
import org.grakovne.lissen.ui.screens.library.refreshLibraryContent
import org.grakovne.lissen.viewmodel.CachingModelView
import org.grakovne.lissen.viewmodel.LibrarySettingsViewModel
import org.grakovne.lissen.viewmodel.LibraryViewModel
import org.grakovne.lissen.viewmodel.PlayerViewModel
import timber.log.Timber

/**
 * 10-foot library screen: continue-listening row plus a cover grid of focusable cards. Reuses
 * the phone ViewModels untouched — presentation only. No touch affordances: refresh happens on
 * entry and via a focusable action, search via a focusable text field.
 */
@Composable
fun TvLibraryScreen(
  navController: AppNavigationService,
  libraryViewModel: LibraryViewModel = hiltViewModel(),
  playerViewModel: PlayerViewModel = hiltViewModel(),
  settingsViewModel: LibrarySettingsViewModel = hiltViewModel(),
  cachingModelView: CachingModelView = hiltViewModel(),
  imageLoader: ImageLoader,
  linkedSearchToken: String? = null,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val recentBooks: List<RecentBook> by libraryViewModel.recentBooks.collectAsState()
  val searchRequested by libraryViewModel.searchRequested.collectAsState()
  val searchToken by libraryViewModel.searchToken.collectAsState()
  val preferredLibrary by settingsViewModel.preferredLibrary.collectAsState()
  val preparingError by playerViewModel.preparingError.collectAsState()
  val groups by libraryViewModel.groups.collectAsState()
  val forceCache by cachingModelView.forceCache.collectAsState(false)
  var optionsVisible by remember { mutableStateOf(false) }

  var refreshing by remember { mutableStateOf(false) }
  var currentLibraryId by rememberSaveable { mutableStateOf("") }
  var localCacheUpdatedAt by rememberSaveable { mutableStateOf(0L) }
  var currentOrdering by rememberSaveable(stateSaver = LibraryOrderingConfiguration.saver) {
    mutableStateOf(LibraryOrderingConfiguration.default)
  }

  val library = libraryViewModel.getPager(searchRequested).collectAsLazyPagingItems()
  val progressSyncCoordinator = tvProgressSyncCoordinator()

  fun refreshContent() {
    if (refreshing) return

    coroutineScope.launch {
      if (libraryViewModel.hasCredentials().not()) {
        navController.showLogin()
        return@launch
      }

      refreshing = true
      Timber.d("TV refresh: started")

      try {
        // A failed progress sync must not abort the refresh itself
        val syncResult = runCatching { progressSyncCoordinator.syncNewestWins().getOrThrow() }
        syncResult.onFailure { Timber.e(it, "TV refresh: progress sync failed") }

        val refreshResult =
          runCatching {
            withMinimumTime(500L) {
              listOf(
                async { settingsViewModel.fetchLibraries() },
                async { libraryViewModel.fetchRecentListening() },
              ).awaitAll()
              library.refresh()
            }
          }

        val message =
          when (syncResult.isSuccess && refreshResult.isSuccess) {
            true -> R.string.tv_sync_success
            false -> R.string.tv_sync_failed
          }

        Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()
        Timber.d("TV refresh: finished, sync=${syncResult.isSuccess} refresh=${refreshResult.isSuccess}")
      } finally {
        refreshing = false
      }
    }
  }

  // Reloads the grid after a library option changed, like the phone quick settings do.
  fun reloadLibrary() {
    libraryViewModel.resetGroupExpansion()
    coroutineScope.launch {
      refreshLibraryContent(
        refreshPaging = library::refresh,
        fetchLibraries = settingsViewModel::fetchLibraries,
        fetchRecentListening = libraryViewModel::fetchRecentListening,
      )
    }
  }

  BackHandler(enabled = optionsVisible) { optionsVisible = false }

  LaunchedEffect(preparingError) {
    if (preparingError && cachingModelView.localCacheUsing().not()) {
      playerViewModel.clearPlayingBook()
    }
  }

  LaunchedEffect(Unit) {
    if (linkedSearchToken != null) {
      libraryViewModel.applyLinkedSearch(linkedSearchToken)
    }
  }

  // Mirrors the phone screen's on-entry refresh: reload when the library, ordering or local
  // cache changed since the last composition of this screen.
  LaunchedEffect(Unit) {
    val emptyContent = library.itemCount == 0
    val libraryChanged = currentLibraryId != settingsViewModel.fetchPreferredLibraryId()
    val orderingChanged = currentOrdering != settingsViewModel.fetchLibraryOrdering()

    val localCacheUsing = cachingModelView.localCacheUsing()
    val localCacheUpdated =
      cachingModelView.fetchLatestUpdate(currentLibraryId)?.let { it > localCacheUpdatedAt }
        ?: true

    if (libraryChanged) {
      libraryViewModel.resetGroupExpansion()
    }

    playerViewModel.updatePlayingItem()

    if (emptyContent || libraryChanged || orderingChanged || (localCacheUsing && localCacheUpdated)) {
      currentLibraryId = settingsViewModel.fetchPreferredLibraryId()
      currentOrdering = settingsViewModel.fetchLibraryOrdering()
      localCacheUpdatedAt = cachingModelView.fetchLatestUpdate(currentLibraryId) ?: 0L

      refreshLibraryContent(
        refreshPaging = library::refresh,
        fetchLibraries = settingsViewModel::fetchLibraries,
        fetchRecentListening = libraryViewModel::fetchRecentListening,
      )
    } else {
      settingsViewModel.fetchLibraries()
    }

    if (libraryViewModel.hasCredentials().not()) {
      navController.showLogin()
    }
  }

  val libraryTitle =
    remember(preferredLibrary) {
      when (libraryViewModel.fetchPreferredLibraryType()) {
        LibraryType.LIBRARY -> {
          libraryViewModel.fetchPreferredLibraryTitle()
            ?: context.getString(R.string.library_screen_library_title)
        }

        LibraryType.PODCAST -> {
          libraryViewModel.fetchPreferredLibraryTitle()
            ?: context.getString(R.string.library_screen_podcast_title)
        }
      }
    }

  val searchFieldFocusRequester = remember { FocusRequester() }
  val focusManager = LocalFocusManager.current

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .padding(
          horizontal = TV_OVERSCAN_HORIZONTAL,
          vertical = TV_OVERSCAN_VERTICAL,
        ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = libraryTitle,
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
          ),
        maxLines = 1,
        modifier = Modifier.weight(1f),
      )

      IconButton(
        onClick = {
          when (searchRequested) {
            true -> libraryViewModel.dismissSearch()
            false -> libraryViewModel.requestSearch()
          }
        },
      ) {
        Icon(
          imageVector = Icons.Outlined.Search,
          contentDescription = stringResource(R.string.a11y_search),
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      IconButton(onClick = { refreshContent() }) {
        when (refreshing) {
          true -> {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              // Inherit the tv-material button's content color, like the Icon branch does:
              // the phone scheme's onBackground can match the button container and vanish.
              color = LocalContentColor.current,
            )
          }

          false -> {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.a11y_refresh),
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      IconButton(onClick = { optionsVisible = !optionsVisible }) {
        Icon(
          imageVector = Icons.Outlined.Tune,
          contentDescription = stringResource(R.string.library_quick_settings_grouping_title),
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      IconButton(onClick = { navController.showSettings() }) {
        Icon(
          imageVector = Icons.Outlined.Settings,
          contentDescription = stringResource(R.string.a11y_settings),
        )
      }
    }

    if (searchRequested) {
      Spacer(modifier = Modifier.height(TV_CARD_SPACING))

      OutlinedTextField(
        value = searchToken,
        onValueChange = { libraryViewModel.updateSearch(it) },
        singleLine = true,
        placeholder = { androidx.compose.material3.Text(stringResource(R.string.library_search_hint)) },
        modifier =
          Modifier
            .fillMaxWidth()
            .focusRequester(searchFieldFocusRequester)
            .onPreviewKeyEvent { event ->
              // Compose text fields hold d-pad focus on TV; move it down explicitly so the
              // remote can leave the search field for the results grid.
              when {
                event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown -> {
                  focusManager.moveFocus(FocusDirection.Down)
                }

                else -> {
                  false
                }
              }
            },
      )

      LaunchedEffect(Unit) {
        searchFieldFocusRequester.requestFocus()
      }
    }

    Spacer(modifier = Modifier.height(TV_SECTION_SPACING))

    Row(modifier = Modifier.fillMaxSize()) {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(TV_CARD_WIDTH),
        horizontalArrangement = Arrangement.spacedBy(TV_CARD_SPACING),
        verticalArrangement = Arrangement.spacedBy(TV_CARD_SPACING),
        contentPadding = PaddingValues(bottom = TV_OVERSCAN_VERTICAL),
        modifier = Modifier.weight(1f).fillMaxSize(),
      ) {
        if (!searchRequested && recentBooks.isNotEmpty()) {
          item(key = "recent_title", span = { GridItemSpan(maxLineSpan) }) {
            TvSectionTitle(stringResource(R.string.library_screen_continue_listening_title))
          }

          item(key = "recent_books", span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(TV_CARD_SPACING)) {
              items(recentBooks.size, key = { "recent_${recentBooks[it].id}" }) { index ->
                val book = recentBooks[index]

                TvBookCard(
                  bookId = book.id,
                  title = book.title,
                  subtitle = book.author,
                  imageLoader = imageLoader,
                  onClick = { navController.showPlayer(book.id, book.title, book.subtitle) },
                )
              }
            }
          }

          item(key = "library_title", span = { GridItemSpan(maxLineSpan) }) {
            Column {
              Spacer(modifier = Modifier.height(TV_CARD_SPACING))
              TvSectionTitle(libraryTitle)
            }
          }
        }

        // Indexed loop instead of items(count) so an expanded group can add its shelf right
        // after its own card. peek() does not trigger paging loads.
        for (index in 0 until library.itemCount) {
          item(key = "library_item_$index") {
            val entry = library[index] ?: return@item

            TvLibraryEntryCard(
              entry = entry,
              imageLoader = imageLoader,
              expanded = entry.groupKey() in groups.expanded,
              onBookClick = { book -> navController.showPlayer(book.id, book.title, book.subtitle) },
              onGroupClick = { libraryViewModel.toggleGroup(entry) },
            )
          }

          val entry = library.peek(index) ?: continue
          val groupKey = entry.groupKey() ?: continue
          if (groupKey !in groups.expanded) continue

          item(key = "library_group_$groupKey", span = { GridItemSpan(maxLineSpan) }) {
            TvGroupShelf(
              entry = entry,
              books = groups.books[groupKey].orEmpty(),
              loading = groupKey in groups.loading,
              imageLoader = imageLoader,
              navController = navController,
            )
          }
        }
      }

      if (optionsVisible) {
        TvLibraryOptionsPanel(
          settingsViewModel = settingsViewModel,
          libraryType = libraryViewModel.fetchPreferredLibraryType(),
          forceCache = forceCache,
          onForceCacheToggled = {
            cachingModelView.toggleCacheForce()
            playerViewModel.book.value?.let { book ->
              val representationMismatch = cachingModelView.localCacheUsing() != book.localProvided
              if (representationMismatch || playerViewModel.isPlaybackReady.value.not()) {
                playerViewModel.preparePlayback(book.id, book.libraryType)
              }
            }
            reloadLibrary()
          },
          onChanged = { reloadLibrary() },
        )
      }
    }
  }
}

@Composable
private fun TvSectionTitle(text: String) {
  Text(
    text = text,
    style =
      MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
      ),
    maxLines = 1,
  )
}
