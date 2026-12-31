package com.pvmarcon.amp.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.ui.AmpAppViewModel
import com.pvmarcon.amp.ui.components.AmpNavDestination
import com.pvmarcon.amp.ui.components.FloatingBottomBar
import com.pvmarcon.amp.ui.components.FloatingMiniPlayer
import com.pvmarcon.amp.ui.components.UpdateAvailableBanner
import com.pvmarcon.amp.ui.components.UpdateBottomSheet
import com.pvmarcon.amp.ui.screens.connect.ConnectScreen
import com.pvmarcon.amp.ui.screens.detail.AlbumDetailScreen
import com.pvmarcon.amp.ui.screens.detail.ArtistDetailScreen
import com.pvmarcon.amp.ui.screens.detail.PlaylistDetailScreen
import com.pvmarcon.amp.ui.screens.discover.DiscoverScreen
import com.pvmarcon.amp.ui.screens.home.HomeScreen
import com.pvmarcon.amp.ui.screens.library.LibraryScreen
import com.pvmarcon.amp.ui.screens.player.NowPlayingScreen
import com.pvmarcon.amp.ui.screens.search.SearchScreen
import com.pvmarcon.amp.ui.screens.settings.SettingsScreen
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.LocalReducedMotion

object AmpRoutes {
    const val CONNECT = "connect"
    const val HOME = "home"
    const val DISCOVER = "discover"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val ALBUM_DETAIL = "album/{albumId}"
    const val ARTIST_DETAIL = "artist/{artistId}"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val SETTINGS = "settings"

    val topLevelRoutes: Set<String> = setOf(HOME, DISCOVER, LIBRARY, SEARCH)

    fun albumDetail(albumId: String): String = "album/${Uri.encode(albumId)}"
    fun artistDetail(artistId: String): String = "artist/${Uri.encode(artistId)}"
    fun playlistDetail(playlistId: String): String = "playlist/${Uri.encode(playlistId)}"
}

@Composable
fun AmpAppRoot(
    viewModel: AmpAppViewModel = hiltViewModel()
) {
    val serverConfig by viewModel.serverConfig.collectAsStateWithLifecycle()
    val isConfigLoaded by viewModel.isConfigLoaded.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current

    if (!isConfigLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmpColors.Canvas)
        )
        return
    }

    val startDestination = remember(isConfigLoaded) {
        if (serverConfig != null) AmpRoutes.HOME else AmpRoutes.CONNECT
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: startDestination

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showUpdateSheet by rememberSaveable { mutableStateOf(false) }
    var lastTopLevelTab by rememberSaveable { mutableStateOf(AmpNavDestination.HOME) }
    var pendingSlskdQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var tabReselectSignal by remember { mutableStateOf(TabReselectSignal()) }

    val navigateToTab: (AmpNavDestination) -> Unit = { destination ->
        val targetRoute = when (destination) {
            AmpNavDestination.HOME -> AmpRoutes.HOME
            AmpNavDestination.DISCOVER -> AmpRoutes.DISCOVER
            AmpNavDestination.LIBRARY -> AmpRoutes.LIBRARY
            AmpNavDestination.SEARCH -> AmpRoutes.SEARCH
        }
        when {
            currentRoute == targetRoute -> {
                tabReselectSignal = TabReselectSignal(
                    route = targetRoute,
                    tick = tabReselectSignal.tick + 1
                )
            }
            destination == lastTopLevelTab && currentRoute !in AmpRoutes.topLevelRoutes -> {
                val popped = navController.popBackStack(targetRoute, inclusive = false)
                if (!popped) {
                    navController.navigate(targetRoute) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }
            }
            else -> {
                navController.navigate(targetRoute) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            AmpRoutes.HOME -> lastTopLevelTab = AmpNavDestination.HOME
            AmpRoutes.DISCOVER -> lastTopLevelTab = AmpNavDestination.DISCOVER
            AmpRoutes.LIBRARY -> lastTopLevelTab = AmpNavDestination.LIBRARY
            AmpRoutes.SEARCH -> lastTopLevelTab = AmpNavDestination.SEARCH
        }
    }

    LaunchedEffect(playbackState.currentSong) {
        if (playbackState.currentSong == null && showNowPlaying) {
            showNowPlaying = false
        }
    }

    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }

    val isConnectRoute = currentRoute == AmpRoutes.CONNECT
    val isSettingsRoute = currentRoute == AmpRoutes.SETTINGS
    val showBottomBar = !isConnectRoute && !isSettingsRoute
    val currentSong = playbackState.currentSong
    val showMiniPlayer = !isConnectRoute && currentSong != null
    val showHomeUpdateBanner = currentRoute == AmpRoutes.HOME && (
        updateState is UpdateState.Available ||
            updateState is UpdateState.Downloading ||
            updateState is UpdateState.ReadyToInstall
        )

    val contentBottomPadding = when {
        showBottomBar && showMiniPlayer -> 168.dp
        showBottomBar -> 96.dp
        showMiniPlayer -> 92.dp
        else -> 24.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = showHomeUpdateBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmpColors.Canvas)
                        .statusBarsPadding()
                        .padding(
                            start = AmpSpacing.Md,
                            end = AmpSpacing.Md,
                            top = AmpSpacing.Xs
                        )
                ) {
                    UpdateAvailableBanner(
                        updateState = updateState,
                        onClick = { showUpdateSheet = true }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                CompositionLocalProvider(LocalTabReselectSignal provides tabReselectSignal) {
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.fillMaxSize()
                    ) {
                    composable(AmpRoutes.CONNECT) {
                        ConnectScreen(
                            onConnected = {
                                navController.navigate(AmpRoutes.HOME) {
                                    popUpTo(AmpRoutes.CONNECT) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(AmpRoutes.HOME) {
                        HomeScreen(
                            onAlbumClick = { albumId ->
                                navController.navigate(AmpRoutes.albumDetail(albumId))
                            },
                            onSettingsClick = {
                                navController.navigate(AmpRoutes.SETTINGS)
                            },
                            onOpenDiscover = { query ->
                                pendingSlskdQuery = query
                                navigateToTab(AmpNavDestination.DISCOVER)
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(AmpRoutes.DISCOVER) {
                        DiscoverScreen(
                            initialSlskdQuery = pendingSlskdQuery,
                            onClearInitialQuery = { pendingSlskdQuery = null },
                            onAlbumClick = { albumId ->
                                navController.navigate(AmpRoutes.albumDetail(albumId))
                            },
                            onOpenSettings = {
                                navController.navigate(AmpRoutes.SETTINGS)
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(AmpRoutes.LIBRARY) {
                        LibraryScreen(
                            onAlbumClick = { albumId ->
                                navController.navigate(AmpRoutes.albumDetail(albumId))
                            },
                            onArtistClick = { artistId ->
                                navController.navigate(AmpRoutes.artistDetail(artistId))
                            },
                            onPlaylistClick = { playlistId ->
                                navController.navigate(AmpRoutes.playlistDetail(playlistId))
                            },
                            onSettingsClick = {
                                navController.navigate(AmpRoutes.SETTINGS)
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(AmpRoutes.SEARCH) {
                        SearchScreen(
                            onAlbumClick = { albumId ->
                                navController.navigate(AmpRoutes.albumDetail(albumId))
                            },
                            onArtistClick = { artistId ->
                                navController.navigate(AmpRoutes.artistDetail(artistId))
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(
                        route = AmpRoutes.ALBUM_DETAIL,
                        arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                    ) { entry ->
                        val albumId = entry.arguments?.getString("albumId").orEmpty()
                        AlbumDetailScreen(
                            albumId = albumId,
                            onBack = { navController.popBackStack() },
                            onArtistClick = { artistId ->
                                navController.navigate(AmpRoutes.artistDetail(artistId))
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(
                        route = AmpRoutes.ARTIST_DETAIL,
                        arguments = listOf(navArgument("artistId") { type = NavType.StringType })
                    ) { entry ->
                        val artistId = entry.arguments?.getString("artistId").orEmpty()
                        ArtistDetailScreen(
                            artistId = artistId,
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { albumId ->
                                navController.navigate(AmpRoutes.albumDetail(albumId))
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(
                        route = AmpRoutes.PLAYLIST_DETAIL,
                        arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                    ) { entry ->
                        val playlistId = entry.arguments?.getString("playlistId").orEmpty()
                        PlaylistDetailScreen(
                            playlistId = playlistId,
                            onBack = { navController.popBackStack() },
                            onAlbumClick = { albumId ->
                                if (albumId.isNotBlank()) {
                                    navController.navigate(AmpRoutes.albumDetail(albumId))
                                }
                            },
                            onArtistClick = { artistId ->
                                if (artistId.isNotBlank()) {
                                    navController.navigate(AmpRoutes.artistDetail(artistId))
                                }
                            },
                            contentBottomPadding = contentBottomPadding
                        )
                    }

                    composable(AmpRoutes.SETTINGS) {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onDisconnected = {
                                showNowPlaying = false
                                navController.navigate(AmpRoutes.CONNECT) {
                                    popUpTo(0) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenUpdateSheet = { showUpdateSheet = true },
                            contentBottomPadding = contentBottomPadding
                        )
                    }
                    }
                }
            }
        }

        // Persistent floating functional layer (Mini-Player + Bottom Bar) with scroll edge fade
        if (showMiniPlayer || showBottomBar) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to AmpColors.Canvas.copy(alpha = 0.85f),
                                1.0f to AmpColors.Canvas
                            )
                        )
                    }
                    .padding(top = AmpSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
            ) {
                if (showMiniPlayer) {
                    val song = currentSong!!
                    FloatingMiniPlayer(
                        song = song,
                        isPlaying = playbackState.isPlaying,
                        progressProvider = {
                            val duration = playbackState.durationMs
                            if (duration > 0L) {
                                (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        },
                        onExpand = { showNowPlaying = true },
                        onPlayPause = viewModel::playPause,
                        onNext = viewModel::skipNext,
                        onPrevious = viewModel::skipPrevious,
                        coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 200),
                        modifier = if (!showBottomBar) {
                            Modifier
                                .navigationBarsPadding()
                                .padding(bottom = AmpSpacing.Xs)
                        } else {
                            Modifier
                        }
                    )
                }

                if (showBottomBar) {
                    FloatingBottomBar(
                        currentDestination = lastTopLevelTab,
                        onSelectDestination = navigateToTab
                    )
                }
            }
        }

        // Fullscreen Now Playing animated overlay
        val overlayDuration = if (reducedMotion) {
            AmpMotion.ReducedMotionDurationMs
        } else {
            AmpMotion.TransitionDurationMs
        }

        AnimatedVisibility(
            visible = showNowPlaying && currentSong != null,
            enter = if (reducedMotion) {
                fadeIn(tween(overlayDuration))
            } else {
                slideInVertically(
                    animationSpec = tween(overlayDuration, easing = AmpMotion.AmpEasing),
                    initialOffsetY = { it }
                ) + fadeIn(tween(overlayDuration / 2))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(overlayDuration))
            } else {
                slideOutVertically(
                    animationSpec = tween(overlayDuration, easing = AmpMotion.AmpEasing),
                    targetOffsetY = { it }
                ) + fadeOut(tween(overlayDuration / 2))
            },
            modifier = Modifier.fillMaxSize()
        ) {
            NowPlayingScreen(
                onCollapse = { showNowPlaying = false },
                onOpenAlbum = { albumId ->
                    if (albumId.isNotBlank()) {
                        showNowPlaying = false
                        navController.navigate(AmpRoutes.albumDetail(albumId))
                    }
                },
                onOpenArtist = { artistId ->
                    if (artistId.isNotBlank()) {
                        showNowPlaying = false
                        navController.navigate(AmpRoutes.artistDetail(artistId))
                    }
                }
            )
        }
    }

    if (showUpdateSheet) {
        val installPermissionToast = stringResource(R.string.update_install_permission_toast)
        UpdateBottomSheet(
            updateState = updateState,
            onDismiss = {
                showUpdateSheet = false
                if (updateState is UpdateState.Error) {
                    viewModel.resetUpdateState()
                }
            },
            onStartDownload = { release ->
                viewModel.downloadUpdate(release)
            },
            onInstallApk = { apkFilePath ->
                val launched = viewModel.launchApkInstall(context, apkFilePath)
                if (!launched) {
                    Toast.makeText(
                        context,
                        installPermissionToast,
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onRetryCheck = {
                viewModel.checkForUpdate(force = true)
            }
        )
    }
}
