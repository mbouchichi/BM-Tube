package com.bmtube.app.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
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
    SUBS("Abonnements"),
    OFFLINE("Hors-ligne"),
    YOU("Vous")
}

@Composable
fun BMTubeApp(
    inPipMode: Boolean,
    onControllerReady: (MediaController?) -> Unit,
    onBgPlayChanged: (Boolean) -> Unit,
    onAudioOnlyChanged: (Boolean) -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { LocalStore(context) }

    var activeTab by remember { mutableStateOf(BmTab.HOME) }
    var audioOnly by remember { mutableStateOf(store.isAudioOnly()) }
    var bgPlay by remember { mutableStateOf(store.isBackgroundPlayEnabled()) }
    var subscriptions by remember { mutableStateOf(store.getSubscriptions()) }
    var likes by remember { mutableStateOf(store.getLikes()) }
    var offlineTracks by remember { mutableStateOf(AudioDownloader.listOfflineTracks(context)) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf(store.getLastSearch()) }
    var feedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var feedLoading by remember { mutableStateOf(false) }
    var feedError by remember { mutableStateOf<String?>(null) }

    var selectedChannel by remember { mutableStateOf<ChannelSubscription?>(null) }
    var channelVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var channelLoading by remember { mutableStateOf(false) }

    var currentVideo by remember { mutableStateOf<VideoItem?>(null) }
    var currentStream by remember { mutableStateOf<ResolvedStream?>(null) }
    var watchOpen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var streamLoading by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var relatedVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

    var sleepMinutes by remember { mutableStateOf(0) }

    // Synchroniser les callbacks activité
    LaunchedEffect(bgPlay) { onBgPlayChanged(bgPlay) }
    LaunchedEffect(audioOnly) { onAudioOnlyChanged(audioOnly) }

    // Connexion au service Media3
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

    fun startMediaUri(uri: String, title: String, artist: String, startPositionMs: Long = 0L) {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .build()
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
        controller?.setMediaItem(mediaItem, startPositionMs)
        controller?.prepare()
        controller?.play()
    }

    fun playVideo(item: VideoItem, openWatch: Boolean = true) {
        currentVideo = item
        watchOpen = openWatch
        playerError = null

        if (item.isOffline && item.localPath.isNotBlank()) {
            currentStream = null
            relatedVideos = emptyList()
            streamLoading = false
            startMediaUri(Uri.fromFile(java.io.File(item.localPath)).toString(), item.title, "Hors-ligne", 0L)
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
                        startMediaUri(targetUrl, resolved.title, resolved.channelName, 0L)
                    } else {
                        playerError = "Aucun flux disponible pour cette vidéo."
                    }
                }
                .onFailure { err ->
                    playerError = err.localizedMessage?.take(120)
                        ?: "Impossible de lire cette vidéo pour le moment."
                }
            streamLoading = false
        }
    }

    // Bascule instantanée Audio <-> Vidéo sans perdre la position en cours !
    fun toggleAudioVideoMode() {
        val nextMode = !audioOnly
        audioOnly = nextMode
        store.setAudioOnly(nextMode)

        val resolved = currentStream
        val video = currentVideo
        if (resolved != null && video != null && !video.isOffline) {
            val savedPos = controller?.currentPosition ?: 0L
            val targetUrl = if (nextMode) {
                resolved.audioStreamUrl ?: resolved.videoStreamUrl
            } else {
                resolved.videoStreamUrl ?: resolved.audioStreamUrl
            }
            if (!targetUrl.isNullOrBlank()) {
                playerError = null
                startMediaUri(targetUrl, resolved.title, resolved.channelName, savedPos)
            }
        }
    }

    // Vraie synchronisation Player.Listener (écran verrouillé, Bluetooth, fin de vidéo)
    DisposableEffect(controller) {
        val ctrl = controller
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && relatedVideos.isNotEmpty()) {
                    // Enchaînement automatique pour écouter écran éteint
                    val next = relatedVideos.first()
                    playVideo(next, openWatch = watchOpen)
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

    // Minuteur de veille réel
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(60_000L)
            sleepMinutes -= 1
            if (sleepMinutes == 0) {
                controller?.pause()
                Toast.makeText(context, "Minuteur terminé : lecture mise en pause", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun performSearch(rawQuery: String) {
        val term = rawQuery.trim().ifEmpty { "musique calme focus" }
        store.setLastSearch(term)
        feedLoading = true
        feedError = null
        scope.launch {
            StreamRepository.searchVideos(term)
                .onSuccess { feedVideos = it }
                .onFailure { feedError = "Impossible de charger les vidéos pour le moment." }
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

    LaunchedEffect(Unit) {
        performSearch(store.getLastSearch().ifBlank { "musique calme focus" })
    }

    // Bouton Retour Android : réduit le lecteur au lieu de fermer l'application
    BackHandler(enabled = watchOpen || selectedChannel != null) {
        when {
            watchOpen -> watchOpen = false
            selectedChannel != null -> selectedChannel = null
        }
    }

    // Mode mini-fenêtre flottante (PiP)
    if (inPipMode && currentVideo != null) {
        WatchPlayerScreen(
            video = currentVideo!!,
            controller = controller,
            audioOnly = false,
            isPlaying = isPlaying,
            isLoadingStream = streamLoading,
            playerError = playerError,
            isLiked = false,
            isSubscribed = false,
            sleepMinutesRemaining = 0,
            relatedVideos = emptyList(),
            onMinimize = {},
            onRetry = { playVideo(currentVideo!!) },
            onToggleAudioVideo = {},
            onToggleLike = {},
            onToggleSubscribe = {},
            onDownloadAudio = {},
            onCycleSleepTimer = {},
            onEnterPip = {},
            onPlayRelated = {}
        )
        return
    }

    Scaffold(
        containerColor = BmBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BmBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!searchVisible) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_bm_logo),
                            contentDescription = "BM-Tube",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BM-Tube",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = BmTextPrimary
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher...", color = BmTextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        trailingIcon = {
                            IconButton(onClick = {
                                performSearch(searchQuery)
                                activeTab = BmTab.HOME
                                watchOpen = false
                            }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Chercher", tint = BmTextPrimary)
                            }
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { toggleAudioVideoMode() }) {
                        Icon(
                            imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                            contentDescription = if (audioOnly) "Mode audio seul actif" else "Mode vidéo actif",
                            tint = if (audioOnly) BmEmerald else BmSky
                        )
                    }
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Recherche",
                            tint = BmTextPrimary
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.background(BmBackground)) {
                // Mini-lecteur persistant
                if (currentVideo != null && !watchOpen) {
                    val v = currentVideo!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .background(Color(0xFF212121))
                            .clickable { watchOpen = true }
                            .padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (v.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                                model = v.thumbnailUrl,
                                contentDescription = v.title,
                                modifier = Modifier
                                    .width(96.dp)
                                    .fillMaxHeight()
                                    .background(Color.Black),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .fillMaxHeight()
                                    .background(BmSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = BmEmerald)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        ) {
                            Text(v.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(v.channelName.ifBlank { "Hors-ligne" }, color = BmTextSecondary, fontSize = 11.sp, maxLines = 1)
                        }

                        IconButton(onClick = {
                            if (isPlaying) controller?.pause() else controller?.play()
                        }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Lecture / Pause",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            controller?.stop()
                            currentVideo = null
                            currentStream = null
                            isPlaying = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = BmTextSecondary)
                        }
                    }
                }

                // Barre 4 onglets propres
                NavigationBar(containerColor = BmBackground, tonalElevation = 0.dp) {
                    BmTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            BmTab.HOME -> Icons.Rounded.Home
                            BmTab.SUBS -> Icons.Rounded.Subscriptions
                            BmTab.OFFLINE -> Icons.Rounded.Download
                            BmTab.YOU -> Icons.Rounded.AccountCircle
                        }
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = {
                                activeTab = tab
                                watchOpen = false
                                if (tab == BmTab.OFFLINE) {
                                    offlineTracks = AudioDownloader.listOfflineTracks(context)
                                }
                            },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color.White,
                                unselectedIconColor = BmTextSecondary,
                                unselectedTextColor = BmTextSecondary,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (watchOpen && currentVideo != null) {
                val v = currentVideo!!
                val chName = currentStream?.channelName?.ifBlank { v.channelName } ?: v.channelName
                val chUrl = currentStream?.channelUrl?.ifBlank { v.channelUrl } ?: v.channelUrl
                WatchPlayerScreen(
                    video = v,
                    controller = controller,
                    audioOnly = audioOnly,
                    isPlaying = isPlaying,
                    isLoadingStream = streamLoading,
                    playerError = playerError,
                    isLiked = likes.contains(v.id),
                    isSubscribed = subscriptions.any { it.name.equals(chName, ignoreCase = true) },
                    sleepMinutesRemaining = sleepMinutes,
                    relatedVideos = relatedVideos,
                    onMinimize = { watchOpen = false },
                    onRetry = { playVideo(v, openWatch = true) },
                    onToggleAudioVideo = { toggleAudioVideoMode() },
                    onToggleLike = { likes = store.toggleLike(v.id) },
                    onToggleSubscribe = {
                        subscriptions = store.toggleSubscription(chName, chUrl)
                    },
                    onDownloadAudio = {
                        val audioUrl = currentStream?.audioStreamUrl
                        if (audioUrl.isNullOrBlank()) {
                            Toast.makeText(context, "Flux audio indisponible pour le téléchargement", Toast.LENGTH_SHORT).show()
                        } else {
                            AudioDownloader.enqueueAudioDownload(context, v.title, audioUrl)
                                .onSuccess {
                                    Toast.makeText(context, "Téléchargement audio lancé", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure {
                                    Toast.makeText(context, "Échec du téléchargement", Toast.LENGTH_SHORT).show()
                                }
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
                    onPlayRelated = { next -> playVideo(next, openWatch = true) }
                )
            } else {
                when (activeTab) {
                    BmTab.HOME -> {
                        when {
                            feedLoading -> {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = BmRed)
                            }
                            feedError != null -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(feedError!!, color = BmTextSecondary, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { performSearch(searchQuery) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BmRed)
                                    ) { Text("Réessayer", color = Color.White) }
                                }
                            }
                            else -> {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(feedVideos, key = { it.id }) { item ->
                                        VideoFeedCard(item = item, onClick = { playVideo(item) })
                                    }
                                }
                            }
                        }
                    }

                    BmTab.SUBS -> {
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
                                    Text(selectedChannel!!.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                                if (channelLoading) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = BmRed)
                                    }
                                } else if (channelVideos.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Aucune vidéo trouvée pour cette chaîne.", color = BmTextSecondary, fontSize = 13.sp)
                                    }
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        items(channelVideos, key = { it.id }) { item ->
                                            VideoFeedCard(item = item, onClick = { playVideo(item) })
                                        }
                                    }
                                }
                            }
                        } else if (subscriptions.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Aucun abonnement pour le moment. Appuie sur « S'abonner » sous une vidéo.", color = BmTextSecondary, fontSize = 13.sp)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(subscriptions, key = { it.name }) { sub ->
                                    Surface(
                                        color = BmSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { loadChannel(sub) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(sub.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BmTextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BmTab.OFFLINE -> {
                        if (offlineTracks.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Aucun audio téléchargé. Utilise « Télécharger audio » dans le lecteur.", color = BmTextSecondary, fontSize = 13.sp)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(offlineTracks, key = { it.filePath }) { track ->
                                    Surface(
                                        color = BmSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                playVideo(
                                                    VideoItem(
                                                        id = track.fileName,
                                                        title = track.title,
                                                        channelName = "Hors-ligne",
                                                        isOffline = true,
                                                        localPath = track.filePath
                                                    )
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = BmEmerald)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(track.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                val mb = String.format("%.1f Mo", track.sizeBytes / (1024f * 1024f))
                                                Text("Audio hors-ligne • $mb", color = BmTextSecondary, fontSize = 11.sp)
                                            }
                                            IconButton(onClick = {
                                                AudioDownloader.deleteTrack(track.filePath)
                                                offlineTracks = AudioDownloader.listOfflineTracks(context)
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Supprimer", tint = BmTextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BmTab.YOU -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Text("Mon espace", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Tout est enregistré en privé sur ton téléphone.", fontSize = 12.sp, color = BmTextSecondary)
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatTile("J'aime", likes.size.toString(), Modifier.weight(1f))
                                    StatTile("Abonnés", subscriptions.size.toString(), Modifier.weight(1f))
                                    StatTile("Hors-ligne", offlineTracks.size.toString(), Modifier.weight(1f))
                                }
                            }

                            item { HorizontalDivider(color = BmSurfaceAlt) }

                            item {
                                SettingRow(
                                    title = "Mode audio seul",
                                    subtitle = "Économise la batterie et Internet",
                                    checked = audioOnly,
                                    onCheckedChange = {
                                        if (it != audioOnly) toggleAudioVideoMode()
                                    }
                                )
                            }

                            item {
                                SettingRow(
                                    title = "Écoute écran éteint",
                                    subtitle = "Maintient le son quand le téléphone se verrouille",
                                    checked = bgPlay,
                                    onCheckedChange = {
                                        bgPlay = it
                                        store.setBackgroundPlayEnabled(it)
                                    }
                                )
                            }

                            item {
                                Surface(
                                    color = BmSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            runCatching {
                                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                }
                                                context.startActivity(intent)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Batterie non restreinte", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                            Text("Ouvrir les réglages de l'application", color = BmTextSecondary, fontSize = 12.sp)
                                        }
                                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = BmEmerald)
                                    }
                                }
                            }

                            item {
                                OutlinedButton(
                                    onClick = {
                                        store.clearHistory()
                                        searchQuery = ""
                                        Toast.makeText(context, "Historique de recherche effacé", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Effacer l'historique de recherche", color = BmTextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFeedCard(item: VideoItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(BmSurface)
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
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val meta = if (item.viewsText.isNotBlank()) "${item.channelName} • ${item.viewsText}" else item.channelName
            Text(meta, color = BmTextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = BmSurface, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(label, color = BmTextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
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
