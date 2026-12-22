package com.bmtube.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.bmtube.app.BuildConfig
import com.bmtube.app.R
import com.bmtube.app.data.*
import com.bmtube.app.playback.PlaybackService
import com.bmtube.app.ui.theme.*
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class BmTab(val label: String) {
    HOME("Accueil"),
    EXPLORE("Explorer"),
    LIBRARY("Bibliothèque")
}

private val HOME_CHIPS = listOf(
    "Pour toi", "Podcasts", "Énergie", "Bonne humeur", "Détente",
    "Sport", "Pour la route", "Fête", "Concentration", "Romance",
    "Triste", "Sommeil", "Concerts", "Tendances Maroc"
)
private val SPEED_STEPS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BMTubeApp(
    inPipMode: Boolean,
    amoledMode: Boolean,
    accentKey: String,
    sharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    onThemeChanged: (Boolean, String) -> Unit,
    onControllerReady: (MediaController?) -> Unit,
    onBgPlayChanged: (Boolean) -> Unit,
    onAudioOnlyChanged: (Boolean) -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val store = remember { LocalStore(context) }

    val bg = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.primary

    var activeTab by remember { mutableStateOf(BmTab.HOME) }
    var activeChip by remember { mutableStateOf("Pour toi") }
    var libFilter by remember { mutableStateOf(0) } // 0 = Playlists, 1 = Hors-ligne, 2 = Abonnements
    var profileOpen by remember { mutableStateOf(false) }

    var audioOnly by remember { mutableStateOf(store.isAudioOnly()) }
    var bgPlay by remember { mutableStateOf(store.isBackgroundPlayEnabled()) }
    var wifiOnlyDl by remember { mutableStateOf(store.isWifiOnlyDownload()) }
    var subscriptions by remember { mutableStateOf(store.getSubscriptions()) }
    var likes by remember { mutableStateOf(store.getLikes()) }
    var playlists by remember { mutableStateOf(store.getPlaylists()) }
    var resumeEntries by remember { mutableStateOf(store.getResumeEntries()) }
    var offlineTracks by remember { mutableStateOf(MediaProcessor.listAllOfflineMedia(context)) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf(store.getLastSearch()) }
    var feedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var feedLoading by remember { mutableStateOf(false) }
    var feedError by remember { mutableStateOf<String?>(null) }

    var selectedChannel by remember { mutableStateOf<ChannelSubscription?>(null) }
    var channelVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var channelLoading by remember { mutableStateOf(false) }

    var selectedPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    var currentVideo by remember { mutableStateOf<VideoItem?>(null) }
    var currentStream by remember { mutableStateOf<ResolvedStream?>(null) }
    var watchOpen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var isDownloading by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var streamLoading by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var relatedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playbackQueue by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var playHistory by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var sleepMinutes by remember { mutableStateOf(0) }
    var updateStatus by remember { mutableStateOf<String?>(null) }

    var miniProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(bgPlay) { onBgPlayChanged(bgPlay) }
    LaunchedEffect(audioOnly) { onAudioOnlyChanged(audioOnly) }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        var future: ListenableFuture<MediaController>? = null
        runCatching {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            future = MediaController.Builder(context, token).buildAsync()
            future?.addListener({
                val ctrl = runCatching { future?.get() }.getOrNull()
                controller = ctrl
                onControllerReady(ctrl)
            }, MoreExecutors.directExecutor())
        }
        onDispose {
            future?.let { MediaController.releaseFuture(it) }
            onControllerReady(null)
        }
    }

    // Progression temps réel du mini-lecteur
    LaunchedEffect(controller, currentVideo, isPlaying) {
        while (currentVideo != null && !watchOpen) {
            val d = controller?.duration ?: 0L
            val p = controller?.currentPosition ?: 0L
            miniProgress = if (d > 0L) (p.toFloat() / d.toFloat()).coerceIn(0f, 1f) else 0f
            delay(800L)
        }
    }

    fun startMediaUri(uri: String, title: String, artist: String, thumbUrl: String, startPosMs: Long = 0L) {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
        if (thumbUrl.isNotBlank()) {
            runCatching { metaBuilder.setArtworkUri(Uri.parse(thumbUrl)) }
        }
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metaBuilder.build())
            .build()
        controller?.setMediaItem(mediaItem, startPosMs)
        controller?.setPlaybackSpeed(playbackSpeed)
        controller?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        controller?.prepare()
        controller?.play()
    }

    fun playVideo(
        item: VideoItem,
        openWatch: Boolean = true,
        resumePosMs: Long = 0L,
        queue: List<VideoItem>? = null,
        pushHistory: Boolean = true
    ) {
        currentVideo?.let { prev ->
            val pos = controller?.currentPosition ?: 0L
            if (pos >= 10_000L && !prev.isOffline) {
                store.saveResumePosition(prev, pos)
                resumeEntries = store.getResumeEntries()
            }
            if (pushHistory && prev.id != item.id) {
                playHistory = (playHistory + prev).takeLast(30)
            }
        }
        if (queue != null) {
            playbackQueue = queue
        }

        currentVideo = item
        watchOpen = openWatch
        profileOpen = false
        playerError = null

        if (item.isOffline && item.localPath.isNotBlank()) {
            currentStream = null
            relatedVideos = playbackQueue.filterNot { it.id == item.id }
            streamLoading = false
            startMediaUri(Uri.fromFile(java.io.File(item.localPath)).toString(), item.title, "Hors-ligne", "", 0L)
            return
        }

        streamLoading = true
        scope.launch {
            StreamRepository.resolveStream(item.url)
                .onSuccess { resolved ->
                    currentStream = resolved
                    relatedVideos = resolved.relatedItems
                    val targetUrl = if (audioOnly) {
                        resolved.audioStreamUrl ?: resolved.videoStreamUrl
                    } else {
                        resolved.videoStreamUrl ?: resolved.audioStreamUrl
                    }
                    if (!targetUrl.isNullOrBlank()) {
                        startMediaUri(targetUrl, resolved.title, resolved.channelName, resolved.thumbnailUrl, resumePosMs)
                    } else {
                        playerError = "Aucun flux disponible pour cette vidéo."
                    }
                }
                .onFailure { err ->
                    playerError = err.localizedMessage?.take(120) ?: "Impossible de lire cette vidéo."
                }
            streamLoading = false
        }
    }

    fun toggleAudioVideoMode() {
        val next = !audioOnly
        audioOnly = next
        store.setAudioOnly(next)

        val resolved = currentStream
        val video = currentVideo
        if (resolved != null && video != null && !video.isOffline) {
            val savedPos = controller?.currentPosition ?: 0L
            val targetUrl = if (next) {
                resolved.audioStreamUrl ?: resolved.videoStreamUrl
            } else {
                resolved.videoStreamUrl ?: resolved.audioStreamUrl
            }
            if (!targetUrl.isNullOrBlank()) {
                playerError = null
                startMediaUri(targetUrl, resolved.title, resolved.channelName, resolved.thumbnailUrl, savedPos)
            }
        }
    }

    fun hasPreviousTrack(): Boolean = playHistory.isNotEmpty() || playbackQueue.size > 1
    fun hasNextTrack(): Boolean = playbackQueue.size > 1 || relatedVideos.isNotEmpty()

    fun playNextTrack(openWatch: Boolean = watchOpen) {
        val cur = currentVideo ?: return
        val qIdx = playbackQueue.indexOfFirst { it.id == cur.id }
        val nextItem = when {
            shuffleEnabled && playbackQueue.size > 1 -> playbackQueue.filterNot { it.id == cur.id }.randomOrNull()
            qIdx >= 0 && playbackQueue.size > 1 -> playbackQueue[(qIdx + 1) % playbackQueue.size]
            relatedVideos.isNotEmpty() -> relatedVideos.first()
            else -> null
        }
        if (nextItem != null) {
            playVideo(nextItem, openWatch = openWatch)
        }
    }

    fun playPreviousTrack(openWatch: Boolean = watchOpen) {
        val pos = controller?.currentPosition ?: 0L
        if (pos > 3_500L) {
            controller?.seekTo(0L)
            return
        }
        val prevFromHistory = playHistory.lastOrNull()
        if (prevFromHistory != null) {
            playHistory = playHistory.dropLast(1)
            playVideo(prevFromHistory, openWatch = openWatch, pushHistory = false)
            return
        }
        val cur = currentVideo ?: return
        val qIdx = playbackQueue.indexOfFirst { it.id == cur.id }
        if (qIdx >= 0 && playbackQueue.size > 1) {
            val prevIdx = if (qIdx == 0) playbackQueue.lastIndex else qIdx - 1
            playVideo(playbackQueue[prevIdx], openWatch = openWatch, pushHistory = false)
        } else {
            controller?.seekTo(0L)
        }
    }

    DisposableEffect(Unit) {
        PlaybackService.onSkipNext = { playNextTrack(openWatch = watchOpen) }
        PlaybackService.onSkipPrevious = { playPreviousTrack(openWatch = watchOpen) }
        PlaybackService.hasNextAvailable = { hasNextTrack() }
        PlaybackService.hasPreviousAvailable = { hasPreviousTrack() }
        onDispose {
            PlaybackService.onSkipNext = null
            PlaybackService.onSkipPrevious = null
        }
    }

    LaunchedEffect(sharedUrl) {
        val url = sharedUrl
        if (!url.isNullOrBlank()) {
            onSharedUrlConsumed()
            val id = url.substringAfter("v=").substringBefore("&").ifBlank { url.hashCode().toString() }
            playVideo(VideoItem(id = id, title = "Chargement du lien partagé…", channelName = "", url = url), openWatch = true)
        }
    }

    LaunchedEffect(currentVideo, isPlaying) {
        while (isPlaying && currentVideo != null && currentVideo?.isOffline == false) {
            delay(15_000L)
            val pos = controller?.currentPosition ?: 0L
            currentVideo?.let {
                if (pos >= 10_000L) {
                    store.saveResumePosition(it, pos)
                    resumeEntries = store.getResumeEntries()
                }
            }
        }
    }

    DisposableEffect(controller) {
        val ctrl = controller
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && !repeatOne && hasNextTrack()) {
                    currentVideo?.let { resumeEntries = store.removeResume(it.id) }
                    playNextTrack(openWatch = watchOpen)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = "Lecture interrompue. Vérifie ta connexion ou réessaie."
                isPlaying = false
            }
        }
        ctrl?.addListener(listener)
        if (ctrl != null) isPlaying = ctrl.isPlaying
        onDispose { ctrl?.removeListener(listener) }
    }

    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(60_000L)
            sleepMinutes -= 1
            if (sleepMinutes == 0) {
                controller?.pause()
                Toast.makeText(context, "Minuteur terminé : lecture en pause", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val pullRefreshState = rememberPullToRefreshState()

    fun loadChip(chip: String, isRefresh: Boolean = false) {
        activeChip = chip
        if (!isRefresh) feedLoading = true
        feedError = null
        scope.launch {
            val result = if (chip == "Pour toi") {
                StreamRepository.fetchDiverseForYouFeed(store.getLastSearch(), forceShuffle = isRefresh)
            } else {
                StreamRepository.fetchMoodFeed(chip, forceShuffle = isRefresh)
            }
            result
                .onSuccess { feedVideos = it }
                .onFailure { feedError = "Impossible de charger ce fil pour le moment." }
            feedLoading = false
            pullRefreshState.endRefresh()
        }
    }

    LaunchedEffect(pullRefreshState.isRefreshing) {
        if (pullRefreshState.isRefreshing) {
            loadChip(activeChip, isRefresh = true)
        }
    }

    fun performSearch(raw: String) {
        val term = raw.trim().ifEmpty { "musique calme focus" }
        store.setLastSearch(term)
        activeChip = "Pour toi"
        feedLoading = true
        feedError = null
        searchVisible = false
        profileOpen = false
        activeTab = BmTab.HOME
        scope.launch {
            StreamRepository.searchVideos(term)
                .onSuccess { feedVideos = it }
                .onFailure { feedError = "Impossible de charger les vidéos." }
            feedLoading = false
        }
    }

    fun loadChannel(sub: ChannelSubscription) {
        selectedChannel = sub
        if (sub.url.isBlank()) {
            channelVideos = emptyList()
            return
        }
        channelLoading = true
        scope.launch {
            StreamRepository.fetchChannelVideos(sub.url)
                .onSuccess { channelVideos = it }
                .onFailure { channelVideos = emptyList() }
            channelLoading = false
        }
    }

    LaunchedEffect(Unit) { loadChip("Pour toi") }

    BackHandler(enabled = watchOpen || profileOpen || selectedChannel != null || selectedPlaylist != null || searchVisible) {
        when {
            watchOpen -> watchOpen = false
            searchVisible -> searchVisible = false
            profileOpen -> profileOpen = false
            selectedChannel != null -> selectedChannel = null
            selectedPlaylist != null -> selectedPlaylist = null
        }
    }

    if (inPipMode && currentVideo != null) {
        WatchPlayerScreen(
            video = currentVideo!!,
            stream = currentStream,
            controller = controller,
            audioOnly = false,
            selectedQualityLabel = selectedQualityLabel,
            isPlaying = isPlaying,
            isLoadingStream = streamLoading,
            isDownloading = isDownloading,
            playerError = playerError,
            isLiked = false,
            isSubscribed = false,
            shuffleEnabled = shuffleEnabled,
            repeatOne = repeatOne,
            playbackSpeed = playbackSpeed,
            sleepMinutesRemaining = 0,
            relatedVideos = emptyList(),
            onMinimize = {},
            onRetry = { playVideo(currentVideo!!) },
            onToggleAudioVideo = {},
            onSelectQuality = { _, _ -> },
            onToggleLike = {},
            onToggleSubscribe = {},
            onToggleShuffle = {},
            onToggleRepeat = {},
            onCycleSpeed = {},
            onAddToPlaylist = {},
            onDownloadAudioOption = {},
            onDownloadVideoOption = {},
            onDownloadSubtitleOption = {},
            onCycleSleepTimer = {},
            onEnterPip = {},
            onPlayRelated = {}
        )
        return
    }

    // Lecteur plein écran YouTube Music
    if (watchOpen && currentVideo != null) {
        val v = currentVideo!!
        val chName = currentStream?.channelName?.ifBlank { v.channelName } ?: v.channelName
        val chUrl = currentStream?.channelUrl?.ifBlank { v.channelUrl } ?: v.channelUrl
        WatchPlayerScreen(
            video = v,
            stream = currentStream,
            controller = controller,
            audioOnly = audioOnly,
            selectedQualityLabel = selectedQualityLabel,
            isPlaying = isPlaying,
            isLoadingStream = streamLoading,
            isDownloading = isDownloading,
            playerError = playerError,
            isLiked = likes.contains(v.id),
            isSubscribed = subscriptions.any { it.name.equals(chName, ignoreCase = true) },
            shuffleEnabled = shuffleEnabled,
            repeatOne = repeatOne,
            playbackSpeed = playbackSpeed,
            sleepMinutesRemaining = sleepMinutes,
            relatedVideos = relatedVideos,
            onMinimize = { watchOpen = false },
            onRetry = { playVideo(v, openWatch = true) },
            onToggleAudioVideo = { toggleAudioVideoMode() },
            onSelectQuality = { label, opt ->
                val savedPos = controller?.currentPosition ?: 0L
                if (opt == null && label == "Audio seul") {
                    audioOnly = true
                    store.setAudioOnly(true)
                    currentStream?.let { st ->
                        val aUrl = st.audioStreamUrl ?: st.videoStreamUrl
                        if (!aUrl.isNullOrBlank()) startMediaUri(aUrl, st.title, st.channelName, st.thumbnailUrl, savedPos)
                    }
                } else if (opt != null) {
                    audioOnly = false
                    store.setAudioOnly(false)
                    selectedQualityLabel = label
                    currentStream?.let { st ->
                        startMediaUri(opt.videoUrl, st.title, st.channelName, st.thumbnailUrl, savedPos)
                    }
                }
            },
            onToggleLike = { likes = store.toggleLike(v.id) },
            onToggleSubscribe = { subscriptions = store.toggleSubscription(chName, chUrl) },
            onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
            onToggleRepeat = {
                repeatOne = !repeatOne
                controller?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            },
            onCycleSpeed = {
                val idx = SPEED_STEPS.indexOf(playbackSpeed)
                playbackSpeed = SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
                controller?.setPlaybackSpeed(playbackSpeed)
            },
            onAddToPlaylist = { showAddToPlaylistDialog = true },
            onDownloadAudioOption = { opt ->
                isDownloading = true
                Toast.makeText(context, "Téléchargement ${opt.label} lancé…", Toast.LENGTH_SHORT).show()
                scope.launch {
                    MediaProcessor.downloadAudioOption(context, v.title, opt)
                        .onSuccess {
                            offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                            Toast.makeText(context, "Audio enregistré : ${it.name}", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { Toast.makeText(context, "Échec : ${it.localizedMessage?.take(140) ?: "Erreur inconnue"}", Toast.LENGTH_LONG).show() }
                    isDownloading = false
                }
            },
            onDownloadVideoOption = { opt ->
                isDownloading = true
                Toast.makeText(context, "Téléchargement ${opt.label} lancé…", Toast.LENGTH_SHORT).show()
                scope.launch {
                    MediaProcessor.downloadVideoOption(context, v.title, opt)
                        .onSuccess {
                            offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                            Toast.makeText(context, "Vidéo enregistrée : ${it.name}", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { Toast.makeText(context, "Échec : ${it.localizedMessage?.take(140) ?: "Erreur inconnue"}", Toast.LENGTH_LONG).show() }
                    isDownloading = false
                }
            },
            onDownloadSubtitleOption = { sub ->
                isDownloading = true
                scope.launch {
                    MediaProcessor.downloadSubtitle(context, v.title, sub)
                        .onSuccess { Toast.makeText(context, "Sous-titres enregistrés (${sub.displayName})", Toast.LENGTH_SHORT).show() }
                        .onFailure { Toast.makeText(context, "Sous-titres indisponibles", Toast.LENGTH_SHORT).show() }
                    isDownloading = false
                }
            },
            onCycleSleepTimer = {
                sleepMinutes = when (sleepMinutes) {
                    0 -> 15
                    in 1..15 -> 30
                    in 16..30 -> 60
                    else -> 0
                }
            },
            onEnterPip = onEnterPip,
            onPlayRelated = { next -> playVideo(next, openWatch = true) },
            canPrevious = hasPreviousTrack(),
            canNext = hasNextTrack(),
            onPrevious = { playPreviousTrack(openWatch = true) },
            onNext = { playNextTrack(openWatch = true) }
        )
    } else {
        // Fond atmosphérique dégradé façon YouTube Music
        val targetAmbient = if (activeTab == BmTab.HOME && !profileOpen) {
            ambientColorForChip(activeChip)
        } else if (activeTab == BmTab.EXPLORE && !profileOpen) {
            Color(0xFF1A202C)
        } else {
            bg
        }
        val ambientTop by animateColorAsState(
            targetValue = targetAmbient,
            animationSpec = tween(durationMillis = 450),
            label = "ambient"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
        ) {
            // Dégradé doux en haut de l'écran (signature visuelle YT Music)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(ambientTop, ambientTop.copy(alpha = 0.45f), bg)
                        )
                    )
            )

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (profileOpen) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { profileOpen = false }) {
                                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                                }
                                Text(
                                    "Paramètres & espace",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        } else if (!searchVisible) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_bm_logo),
                                    contentDescription = "BM-Tube",
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    "BM-Tube",
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    letterSpacing = (-0.5).sp
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Titres, artistes, vidéos…", color = BmTextSecondary, fontSize = 14.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        performSearch(searchQuery)
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(999.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF212124),
                                    unfocusedContainerColor = Color(0xFF212124),
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        keyboardController?.hide()
                                        performSearch(searchQuery)
                                    }) {
                                        Icon(Icons.Rounded.Search, contentDescription = "Chercher", tint = Color.White)
                                    }
                                }
                            )
                        }

                        if (!profileOpen) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!searchVisible) {
                                    IconButton(onClick = {
                                        toggleAudioVideoMode()
                                        Toast.makeText(
                                            context,
                                            if (audioOnly) "Mode Titre (Audio seul)" else "Mode Vidéo activé",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }) {
                                        Icon(
                                            imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.SmartDisplay,
                                            contentDescription = "Mode audio / vidéo",
                                            tint = if (audioOnly) BmEmerald else Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { searchVisible = !searchVisible }) {
                                    Icon(
                                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = "Recherche",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                if (!searchVisible) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                            .clickable { profileOpen = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("B", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    Column(modifier = Modifier.background(BmNavBg)) {
                        // Mini-lecteur identique à YouTube Music
                        if (currentVideo != null) {
                            val v = currentVideo!!
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF28282B))
                                    .clickable { watchOpen = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .padding(start = 10.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(BmSurfaceAlt),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (v.thumbnailUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = v.thumbnailUrl,
                                                contentDescription = v.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = BmEmerald)
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            v.title,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            v.channelName.ifBlank { "Hors-ligne" },
                                            color = BmTextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(onClick = { if (isPlaying) controller?.pause() else controller?.play() }) {
                                        Icon(
                                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Lecture / Pause",
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    IconButton(onClick = { playNextTrack(openWatch = false) }, enabled = hasNextTrack()) {
                                        Icon(
                                            Icons.Rounded.SkipNext,
                                            contentDescription = "Suivant",
                                            tint = if (hasNextTrack()) Color.White else BmTextSecondary.copy(alpha = 0.4f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                // Ligne de progression 2dp tout en bas du mini-lecteur
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .align(Alignment.BottomStart)
                                        .background(Color(0x33FFFFFF))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(miniProgress)
                                            .fillMaxHeight()
                                            .background(Color.White)
                                    )
                                }
                            }
                        }

                        // Barre de navigation inférieure compacte YouTube Music (Accueil | Explorer | Bibliothèque)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .background(BmNavBg),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BmTab.entries.forEach { tab ->
                                val selected = activeTab == tab && !profileOpen
                                val icon = when (tab) {
                                    BmTab.HOME -> Icons.Rounded.Home
                                    BmTab.EXPLORE -> Icons.Rounded.Explore
                                    BmTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable {
                                            activeTab = tab
                                            profileOpen = false
                                            if (tab == BmTab.LIBRARY) {
                                                offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                                playlists = store.getPlaylists()
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color.White else BmTextSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) Color.White else BmTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    if (profileOpen) {
                        val notifsOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
                        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                        val batteryOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            pm.isIgnoringBatteryOptimizations(context.packageName)
                        } else true

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("B", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Mon espace BM-Tube", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text("v${BuildConfig.VERSION_NAME} • privé et sans publicité", fontSize = 12.sp, color = BmTextSecondary)
                                    }
                                }
                            }

                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    StatTile("J'aime", likes.size.toString(), Modifier.weight(1f))
                                    StatTile("Abonnés", subscriptions.size.toString(), Modifier.weight(1f))
                                    StatTile("Playlists", playlists.size.toString(), Modifier.weight(1f))
                                }
                            }

                            item {
                                Surface(color = BmSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Diagnostic arrière-plan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        DiagnosticLine("Notifications autorisées", notifsOk) {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                })
                                            }
                                        }
                                        DiagnosticLine("Batterie non restreinte", batteryOk) {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                })
                                            }
                                        }
                                    }
                                }
                            }

                            item { HorizontalDivider(color = BmDivider) }

                            item {
                                SettingRow("Mode Titre (audio seul)", "Affiche la pochette carrée et économise Internet", audioOnly) {
                                    if (it != audioOnly) toggleAudioVideoMode()
                                }
                            }
                            item {
                                SettingRow("Écoute écran éteint", "Maintient le son quand le téléphone se verrouille", bgPlay) {
                                    bgPlay = it
                                    store.setBackgroundPlayEnabled(it)
                                }
                            }
                            item {
                                SettingRow("Télécharger en Wi-Fi uniquement", "Protège ton forfait mobile", wifiOnlyDl) {
                                    wifiOnlyDl = it
                                    store.setWifiOnlyDownload(it)
                                }
                            }
                            item {
                                SettingRow("Noir profond OLED", "Économise la batterie sur écran OLED", amoledMode) {
                                    store.setAmoledMode(it)
                                    onThemeChanged(it, accentKey)
                                }
                            }

                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Couleur d'accent", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    listOf("red" to BmRed, "emerald" to BmEmerald, "sky" to BmSky).forEach { (key, col) ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .clickable {
                                                    store.setAccentKey(key)
                                                    onThemeChanged(amoledMode, key)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (accentKey == key) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            item { HorizontalDivider(color = BmDivider) }

                            item {
                                Button(
                                    onClick = {
                                        updateStatus = "Vérification en cours..."
                                        scope.launch {
                                            UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                                .onSuccess { res ->
                                                    if (res.isNewer) {
                                                        updateStatus = "Nouvelle version v${res.latestVersion} disponible !"
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.releaseUrl)))
                                                        }
                                                    } else {
                                                        updateStatus = "Tu utilises déjà la dernière version (v${BuildConfig.VERSION_NAME})."
                                                    }
                                                }
                                                .onFailure {
                                                    updateStatus = "Aucune mise à jour trouvée sur GitHub pour l'instant."
                                                }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Vérifier les mises à jour", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                if (updateStatus != null) {
                                    Text(updateStatus!!, color = BmTextSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                                }
                            }

                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(store.exportBackupJson()))
                                            Toast.makeText(context, "Sauvegarde copiée !", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) { Text("Exporter", color = Color.White, fontSize = 12.sp) }
                                    OutlinedButton(
                                        onClick = { showImportDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) { Text("Importer", color = Color.White, fontSize = 12.sp) }
                                }
                            }

                            item {
                                OutlinedButton(
                                    onClick = {
                                        store.clearHistory()
                                        resumeEntries = emptyList()
                                        searchQuery = ""
                                        Toast.makeText(context, "Historique effacé", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Effacer l'historique & reprises", color = BmTextPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
                        when (activeTab) {
                            BmTab.HOME -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(pullRefreshState.nestedScrollConnection)
                                ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(22.dp),
                                    contentPadding = PaddingValues(bottom = 24.dp)
                                ) {
                                    // 1. Puces d'ambiance translucides (exactement comme YouTube Music)
                                    item {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(HOME_CHIPS) { chip ->
                                                val selected = chip == activeChip
                                                Surface(
                                                    color = if (selected) Color.White else BmPillBg,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .border(
                                                            width = 1.dp,
                                                            color = if (selected) Color.White else BmPillBorder,
                                                            shape = RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable { loadChip(chip) }
                                                ) {
                                                    Text(
                                                        text = chip,
                                                        color = if (selected) Color.Black else Color.White,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // 2. Reprendre l'écoute (miniatures carrées façon YT Music)
                                    if (resumeEntries.isNotEmpty() && activeChip == "Pour toi") {
                                        item {
                                            Column {
                                                Text(
                                                    "Écoutés récemment",
                                                    color = Color.White,
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 14.dp)
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    items(resumeEntries.take(8), key = { it.video.id }) { entry ->
                                                        YtMusicSquareCard(
                                                            title = entry.video.title,
                                                            subtitle = "Reprise à ${StreamRepository.formatDuration(entry.positionMs / 1000)}",
                                                            imageUrl = entry.video.thumbnailUrl,
                                                            sizeDp = 114,
                                                            onClick = { playVideo(entry.video, openWatch = true, resumePosMs = entry.positionMs) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    when {
                                        feedLoading -> {
                                            item { YtMusicLoadingSkeleton() }
                                        }
                                        feedError != null -> {
                                            item {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(32.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(feedError!!, color = BmTextSecondary, fontSize = 13.sp)
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    Button(
                                                        onClick = { loadChip(activeChip) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Text("Réessayer", color = Color.Black, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                        feedVideos.isNotEmpty() -> {
                                            // 3. "Sélections rapides" — LE composant signature de YouTube Music (pager horizontal de colonnes de 4 titres!)
                                            val quickPages = feedVideos.take(12).chunked(4)
                                            item {
                                                Column {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            "Sélections rapides",
                                                            color = Color.White,
                                                            fontSize = 21.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Surface(
                                                            color = Color.Transparent,
                                                            shape = RoundedCornerShape(999.dp),
                                                            modifier = Modifier
                                                                .border(1.dp, BmPillBorder, RoundedCornerShape(999.dp))
                                                                .clickable {
                                                                    feedVideos.firstOrNull()?.let {
                                                                        playVideo(it, openWatch = true, queue = feedVideos)
                                                                    }
                                                                }
                                                        ) {
                                                            Text(
                                                                "Tout lire",
                                                                color = Color.White,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    LazyRow(
                                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                                    ) {
                                                        items(quickPages) { pageItems ->
                                                            Column(
                                                                modifier = Modifier.width(304.dp),
                                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                                            ) {
                                                                pageItems.forEach { item ->
                                                                    YtMusicTrackRow(
                                                                        item = item,
                                                                        onClick = { playVideo(item, queue = feedVideos) }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // 4. "Clips vidéo recommandés" — carrousel horizontal 16:9 compact
                                            val clipItems = feedVideos.drop(2).take(10)
                                            if (clipItems.isNotEmpty()) {
                                                item {
                                                    Column {
                                                        Text(
                                                            "Clips vidéo recommandés",
                                                            color = Color.White,
                                                            fontSize = 20.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.height(10.dp))
                                                        LazyRow(
                                                            contentPadding = PaddingValues(horizontal = 14.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                        ) {
                                                            items(clipItems, key = { "clip_${it.id}" }) { item ->
                                                                YtMusicVideoCarouselCard(
                                                                    item = item,
                                                                    onClick = { playVideo(item, queue = feedVideos) }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // 5. "Recommandé pour vous" — grandes pochettes carrées album-style
                                            val squareItems = feedVideos.drop(6).take(10).ifEmpty { feedVideos.take(6) }
                                            item {
                                                Column {
                                                    Text(
                                                        "Recommandé pour vous",
                                                        color = Color.White,
                                                        fontSize = 20.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    LazyRow(
                                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        items(squareItems, key = { "sq_${it.id}" }) { item ->
                                                            YtMusicSquareCard(
                                                                title = item.title,
                                                                subtitle = item.channelName,
                                                                imageUrl = item.thumbnailUrl,
                                                                sizeDp = 152,
                                                                onClick = { playVideo(item, queue = feedVideos) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // 6. Liste compacte supplémentaire
                                            val restItems = feedVideos.drop(12)
                                            if (restItems.isNotEmpty()) {
                                                item {
                                                    Text(
                                                        "Plus de titres",
                                                        color = Color.White,
                                                        fontSize = 18.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 14.dp)
                                                    )
                                                }
                                                items(restItems, key = { "rest_${it.id}" }) { item ->
                                                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                                        YtMusicTrackRow(
                                                            item = item,
                                                            onClick = { playVideo(item, queue = feedVideos) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                PullToRefreshContainer(
                                    state = pullRefreshState,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    containerColor = Color(0xFF212124),
                                    contentColor = Color.White
                                )
                                }
                            }

                            BmTab.EXPLORE -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(pullRefreshState.nestedScrollConnection)
                                ) {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                    contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp)
                                ) {
                                    // 4 tuiles rapides 2x2 style YT Music Explorer
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                                ExploreActionTile(
                                                    icon = Icons.Rounded.NewReleases,
                                                    label = "Nouveautés",
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    activeTab = BmTab.HOME
                                                    loadChip("Pour toi")
                                                }
                                                ExploreActionTile(
                                                    icon = Icons.Rounded.TrendingUp,
                                                    label = "Classements",
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    activeTab = BmTab.HOME
                                                    loadChip("Tendances Maroc")
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                                ExploreActionTile(
                                                    icon = Icons.Rounded.Mood,
                                                    label = "Ambiances",
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    activeTab = BmTab.HOME
                                                    loadChip("Bonne humeur")
                                                }
                                                ExploreActionTile(
                                                    icon = Icons.Rounded.Podcasts,
                                                    label = "Podcasts",
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    activeTab = BmTab.HOME
                                                    loadChip("Podcasts")
                                                }
                                            }
                                        }
                                    }

                                    if (feedVideos.isNotEmpty()) {
                                        item {
                                            Text(
                                                "Nouveaux singles et clips",
                                                color = Color.White,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                items(feedVideos.take(10), key = { "exp_${it.id}" }) { item ->
                                                    YtMusicSquareCard(
                                                        title = item.title,
                                                        subtitle = item.channelName,
                                                        imageUrl = item.thumbnailUrl,
                                                        sizeDp = 148,
                                                        onClick = { playVideo(item, queue = feedVideos) }
                                                    )
                                                }
                                            }
                                        }

                                        item {
                                            Text(
                                                "Top titres",
                                                color = Color.White,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        itemsIndexed(feedVideos.take(10), key = { _, it -> "top_${it.id}" }) { idx, item ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { playVideo(item, queue = feedVideos) },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "${idx + 1}",
                                                    color = BmTextSecondary,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(26.dp)
                                                )
                                                YtMusicTrackRow(
                                                    item = item,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = { playVideo(item, queue = feedVideos) }
                                                )
                                            }
                                        }
                                    } else {
                                        item { YtMusicLoadingSkeleton() }
                                    }
                                }
                                PullToRefreshContainer(
                                    state = pullRefreshState,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    containerColor = Color(0xFF212124),
                                    contentColor = Color.White
                                )
                                }
                            }

                            BmTab.LIBRARY -> {
                                if (selectedChannel != null) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { selectedChannel = null }) {
                                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                                            }
                                            Text(selectedChannel!!.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                        }
                                        if (channelLoading) {
                                            YtMusicLoadingSkeleton()
                                        } else if (channelVideos.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text("Aucune vidéo trouvée pour cette chaîne.", color = BmTextSecondary, fontSize = 13.sp)
                                            }
                                        } else {
                                            LazyColumn(
                                                contentPadding = PaddingValues(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                items(channelVideos, key = { it.id }) { item ->
                                                    YtMusicTrackRow(
                                                        item = item,
                                                        onClick = { playVideo(item, queue = channelVideos) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (selectedPlaylist != null) {
                                    val pl = playlists.find { it.id == selectedPlaylist!!.id } ?: selectedPlaylist!!
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { selectedPlaylist = null }) {
                                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                                            }
                                            Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                                            IconButton(onClick = {
                                                playlists = store.deletePlaylist(pl.id)
                                                selectedPlaylist = null
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Supprimer", tint = BmTextSecondary)
                                            }
                                        }
                                        if (pl.items.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text("Playlist vide. Ajoute des titres depuis le lecteur.", color = BmTextSecondary, fontSize = 13.sp)
                                            }
                                        } else {
                                            LazyColumn(
                                                contentPadding = PaddingValues(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                items(pl.items, key = { it.id }) { item ->
                                                    YtMusicTrackRow(
                                                        item = item,
                                                        onClick = { playVideo(item, queue = pl.items) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Puces filtres Bibliothèque façon YT Music
                                        item {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                itemsIndexed(listOf("Playlists", "Hors-ligne", "Abonnements")) { idx, label ->
                                                    val sel = libFilter == idx
                                                    Surface(
                                                        color = if (sel) Color.White else BmPillBg,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier
                                                            .border(1.dp, if (sel) Color.White else BmPillBorder, RoundedCornerShape(8.dp))
                                                            .clickable { libFilter = idx }
                                                    ) {
                                                        Text(
                                                            label,
                                                            color = if (sel) Color.Black else Color.White,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (libFilter == 0) {
                                            // Tuiles intelligentes façon YT Music
                                            item {
                                                SmartLibraryRow(
                                                    title = "Titres likés",
                                                    subtitle = "Playlist automatique • ${likes.size} titre(s)",
                                                    icon = Icons.Rounded.ThumbUp,
                                                    gradient = Brush.linearGradient(listOf(Color(0xFF3E1F5C), Color(0xFF1D4E89))),
                                                    onClick = {
                                                        Toast.makeText(context, "${likes.size} titre(s) liké(s)", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                            }
                                            item {
                                                SmartLibraryRow(
                                                    title = "Téléchargements",
                                                    subtitle = "Audio & Vidéo hors-ligne • ${offlineTracks.size} fichier(s)",
                                                    icon = Icons.Rounded.DownloadDone,
                                                    gradient = Brush.linearGradient(listOf(Color(0xFF0E3B33), Color(0xFF1A2226))),
                                                    onClick = { libFilter = 1 }
                                                )
                                            }
                                            item {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "Mes playlists",
                                                        color = Color.White,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Surface(
                                                        color = BmPillBg,
                                                        shape = RoundedCornerShape(999.dp),
                                                        modifier = Modifier
                                                            .border(1.dp, BmPillBorder, RoundedCornerShape(999.dp))
                                                            .clickable { showCreatePlaylistDialog = true }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Nouvelle", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                                        }
                                                    }
                                                }
                                            }
                                            if (playlists.isEmpty()) {
                                                item {
                                                    Text(
                                                        "Crée ta première playlist pour retrouver tes titres rapidement.",
                                                        color = BmTextSecondary,
                                                        fontSize = 13.sp,
                                                        modifier = Modifier.padding(vertical = 8.dp)
                                                    )
                                                }
                                            } else {
                                                items(playlists, key = { it.id }) { pl ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { selectedPlaylist = pl }
                                                            .padding(vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(52.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(BmSurfaceAlt),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            val cover = pl.items.firstOrNull()?.thumbnailUrl.orEmpty()
                                                            if (cover.isNotBlank()) {
                                                                AsyncImage(
                                                                    model = cover,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.fillMaxSize(),
                                                                    contentScale = ContentScale.Crop
                                                                )
                                                            } else {
                                                                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Color.White)
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(pl.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                                            Text("Playlist • ${pl.items.size} titre(s)", color = BmTextSecondary, fontSize = 12.sp)
                                                        }
                                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BmTextSecondary)
                                                    }
                                                }
                                            }
                                        } else if (libFilter == 1) {
                                            if (offlineTracks.isEmpty()) {
                                                item {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 48.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            "Aucun fichier téléchargé. Utilise « Télécharger » dans le lecteur.",
                                                            color = BmTextSecondary,
                                                            fontSize = 13.sp
                                                        )
                                                    }
                                                }
                                            } else {
                                                items(offlineTracks, key = { it.filePath }) { track ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                val offQueue = offlineTracks.map { t ->
                                                                    VideoItem(
                                                                        t.fileName,
                                                                        t.title,
                                                                        if (t.isVideo) "Vidéo hors-ligne" else "Audio hors-ligne",
                                                                        isOffline = true,
                                                                        isVideoOffline = t.isVideo,
                                                                        localPath = t.filePath
                                                                    )
                                                                }
                                                                playVideo(
                                                                    VideoItem(
                                                                        track.fileName,
                                                                        track.title,
                                                                        if (track.isVideo) "Vidéo hors-ligne" else "Audio hors-ligne",
                                                                        isOffline = true,
                                                                        isVideoOffline = track.isVideo,
                                                                        localPath = track.filePath
                                                                    ),
                                                                    queue = offQueue
                                                                )
                                                            }
                                                            .padding(vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(52.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(BmSurfaceAlt),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                if (track.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Headphones,
                                                                contentDescription = null,
                                                                tint = if (track.isVideo) BmSky else BmEmerald
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                track.title,
                                                                color = Color.White,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            val typeLbl = if (track.isVideo) "Vidéo MP4" else "Audio"
                                                            Text(
                                                                "$typeLbl • ${String.format("%.1f Mo", track.sizeBytes / (1024f * 1024f))}",
                                                                color = BmTextSecondary,
                                                                fontSize = 12.sp
                                                            )
                                                        }
                                                        IconButton(onClick = {
                                                            AudioDownloader.deleteTrack(track.filePath)
                                                            offlineTracks = MediaProcessor.listAllOfflineMedia(context)
                                                        }) {
                                                            Icon(Icons.Rounded.Delete, contentDescription = "Supprimer", tint = BmTextSecondary)
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            if (subscriptions.isEmpty()) {
                                                item {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 48.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            "Aucun abonnement. Appuie sur « S'abonner » dans le lecteur.",
                                                            color = BmTextSecondary,
                                                            fontSize = 13.sp
                                                        )
                                                    }
                                                }
                                            } else {
                                                items(subscriptions, key = { it.name }) { sub ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { loadChannel(sub) }
                                                            .padding(vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(46.dp)
                                                                .clip(CircleShape)
                                                                .background(BmSurfaceAlt),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                sub.name.take(1).uppercase(),
                                                                color = Color.White,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Text(
                                                            sub.name,
                                                            color = Color.White,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BmTextSecondary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog créer playlist
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = Color(0xFF212124),
            title = { Text("Nouvelle playlist", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Ex. Voiture, Sport, Focus...") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    playlists = store.createPlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreatePlaylistDialog = false
                }) { Text("Créer", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Annuler", color = BmTextSecondary) }
            }
        )
    }

    // Dialog ajouter à une playlist
    if (showAddToPlaylistDialog && currentVideo != null) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            containerColor = Color(0xFF212124),
            title = { Text("Enregistrer dans", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isEmpty()) {
                        Text("Aucune playlist. Crée-en une d'abord.", color = BmTextSecondary, fontSize = 12.sp)
                    } else {
                        playlists.forEach { pl ->
                            Surface(
                                color = BmSurfaceAlt,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        playlists = store.addVideoToPlaylist(pl.id, currentVideo!!)
                                        Toast.makeText(context, "Ajouté à ${pl.name}", Toast.LENGTH_SHORT).show()
                                        showAddToPlaylistDialog = false
                                    }
                            ) {
                                Text(pl.name, color = Color.White, modifier = Modifier.padding(12.dp), fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddToPlaylistDialog = false
                    showCreatePlaylistDialog = true
                }) { Text("+ Nouvelle", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddToPlaylistDialog = false }) { Text("Fermer", color = BmTextSecondary) }
            }
        )
    }

    // Dialog importer sauvegarde
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = Color(0xFF212124),
            title = { Text("Importer une sauvegarde", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Colle ta sauvegarde ici...") },
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.importBackupJson(importText)
                        .onSuccess {
                            subscriptions = store.getSubscriptions()
                            playlists = store.getPlaylists()
                            likes = store.getLikes()
                            Toast.makeText(context, "Sauvegarde restaurée !", Toast.LENGTH_SHORT).show()
                            importText = ""
                            showImportDialog = false
                        }
                        .onFailure {
                            Toast.makeText(context, "Format invalide", Toast.LENGTH_SHORT).show()
                        }
                }) { Text("Restaurer", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Annuler", color = BmTextSecondary) }
            }
        )
    }
}

// ---------- Composants visuels YouTube Music ----------

@Composable
private fun YtMusicTrackRow(
    item: VideoItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BmSurfaceAlt)
        ) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val sub = listOfNotNull(
                item.channelName.takeIf { it.isNotBlank() }?.let { "\u2066$it\u2069" },
                item.viewsText.takeIf { it.isNotBlank() }?.let { "\u2066$it\u2069" }
            ).joinToString(" • ")
            Text(
                text = sub,
                color = BmTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Rounded.MoreVert,
            contentDescription = null,
            tint = BmTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun YtMusicSquareCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    sizeDp: Int,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(sizeDp.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BmSurfaceAlt)
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = BmTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun YtMusicVideoCarouselCard(
    item: VideoItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(214.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(BmSurfaceAlt)
        ) {
            AsyncImage(
                model = item.thumbnailUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            val dur = StreamRepository.formatDuration(item.durationSec)
            if (dur.isNotBlank()) {
                Text(
                    text = dur,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val sub = listOfNotNull(
            item.channelName.takeIf { it.isNotBlank() },
            item.viewsText.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                color = BmTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExploreActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFF1F1F23),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(54.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SmartLibraryRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: Brush,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(gradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = BmTextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun YtMusicLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x22FFFFFF))
        )
        repeat(4) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x1EFFFFFF))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x1EFFFFFF))
                    )
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(11.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x14FFFFFF))
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x18FFFFFF))
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = BmSurface, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = BmTextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, ok: Boolean, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenSettings() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ok) BmEmerald else Color(0xFFF59E0B),
                modifier = Modifier.size(18.dp)
            )
            Text(label, color = Color.White, fontSize = 13.sp)
        }
        Text(
            if (ok) "OK" else "Régler ›",
            color = if (ok) BmEmerald else Color(0xFFFBBF24),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, color = BmTextSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
