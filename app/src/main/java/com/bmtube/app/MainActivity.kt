package com.bmtube.app

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bmtube.app.data.LocalStore
import com.bmtube.app.data.StreamRepository
import com.bmtube.app.data.VideoItem
import com.bmtube.app.playback.PlaybackService
import com.bmtube.app.ui.theme.*
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.launch

enum class BmTab(val label: String) {
    HOME("Accueil"),
    SHORTS("Courts"),
    SUBS("Abonnements"),
    OFFLINE("Hors-ligne"),
    YOU("Vous")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BMTubeTheme {
                BMTubeApp()
            }
        }
    }
}

@Composable
fun BMTubeApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { LocalStore(context) }

    var activeTab by remember { mutableStateOf(BmTab.HOME) }
    var audioOnly by remember { mutableStateOf(store.isAudioOnly()) }
    var bgPlay by remember { mutableStateOf(store.isBackgroundPlayEnabled()) }
    var subscriptions by remember { mutableStateOf(store.getSubscriptions()) }
    var likes by remember { mutableStateOf(store.getLikes()) }

    var searchQuery by remember { mutableStateOf("") }
    var searchVisible by remember { mutableStateOf(false) }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var currentVideo by remember { mutableStateOf<VideoItem?>(null) }
    var watchOpen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }

    // Connexion au service de lecture en arrière-plan (Media3)
    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        var ctrlFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
        runCatching {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            ctrlFuture = future
            future.addListener({
                controller = runCatching { future.get() }.getOrNull()
            }, MoreExecutors.directExecutor())
        }
        onDispose {
            ctrlFuture?.let { MediaController.releaseFuture(it) }
        }
    }

    fun performSearch(q: String) {
        val term = q.trim().ifEmpty { "musique calme sans interruption" }
        loading = true
        errorMsg = null
        scope.launch {
            StreamRepository.searchVideos(term)
                .onSuccess { list -> videos = list }
                .onFailure { errorMsg = "Impossible de charger les vidéos pour le moment." }
            loading = false
        }
    }

    fun playVideo(item: VideoItem) {
        currentVideo = item
        watchOpen = true
        scope.launch {
            StreamRepository.resolveStream(item.url)
                .onSuccess { resolved ->
                    val targetUrl = if (audioOnly) {
                        resolved.audioStreamUrl ?: resolved.videoStreamUrl
                    } else {
                        resolved.videoStreamUrl ?: resolved.audioStreamUrl
                    }
                    if (!targetUrl.isNullOrBlank()) {
                        val metadata = MediaMetadata.Builder()
                            .setTitle(resolved.title)
                            .setArtist(resolved.channelName)
                            .build()
                        val mediaItem = MediaItem.Builder()
                            .setUri(targetUrl)
                            .setMediaMetadata(metadata)
                            .build()
                        controller?.setMediaItem(mediaItem)
                        controller?.prepare()
                        controller?.play()
                        isPlaying = true
                    } else {
                        errorMsg = "Aucun flux disponible pour cette vidéo."
                    }
                }
                .onFailure {
                    errorMsg = "Erreur de chargement. Pense à vérifier les mises à jour."
                }
        }
    }

    LaunchedEffect(Unit) {
        performSearch("musique calme focus")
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
                            IconButton(onClick = { performSearch(searchQuery) }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Chercher", tint = BmTextPrimary)
                            }
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Icône dynamique audio / vidéo qui suit le mode actif
                    IconButton(onClick = {
                        audioOnly = !audioOnly
                        store.setAudioOnly(audioOnly)
                        currentVideo?.let { playVideo(it) }
                    }) {
                        Icon(
                            imageVector = if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                            contentDescription = if (audioOnly) "Mode audio seul actif" else "Mode vidéo actif",
                            tint = if (audioOnly) BmEmerald else Color(0xFF38BDF8)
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
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = v.thumbnailUrl,
                            contentDescription = v.title,
                            modifier = Modifier
                                .width(96.dp)
                                .fillMaxHeight()
                                .background(Color.Black),
                            contentScale = ContentScale.Crop
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        ) {
                            Text(v.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(v.channelName, color = BmTextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                        IconButton(onClick = {
                            if (isPlaying) {
                                controller?.pause()
                                isPlaying = false
                            } else {
                                controller?.play()
                                isPlaying = true
                            }
                        }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Lecture / Pause",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            controller?.stop()
                            isPlaying = false
                            currentVideo = null
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = BmTextSecondary)
                        }
                    }
                }

                // Barre 5 onglets
                NavigationBar(containerColor = BmBackground, tonalElevation = 0.dp) {
                    BmTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            BmTab.HOME -> Icons.Rounded.Home
                            BmTab.SHORTS -> Icons.Rounded.PlayCircle
                            BmTab.SUBS -> Icons.Rounded.Subscriptions
                            BmTab.OFFLINE -> Icons.Rounded.Download
                            BmTab.YOU -> Icons.Rounded.AccountCircle
                        }
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = {
                                activeTab = tab
                                watchOpen = false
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
                Column(modifier = Modifier.fillMaxSize().background(BmBackground)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        if (audioOnly) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = BmEmerald, modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Mode audio seul activé", color = BmEmerald, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("Économie de batterie et d'Internet", color = BmTextSecondary, fontSize = 11.sp)
                            }
                        } else {
                            controller?.let { ctrl ->
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply { player = ctrl }
                                    },
                                    update = { it.player = ctrl },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        IconButton(
                            onClick = { watchOpen = false },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Réduire", tint = Color.White)
                        }
                    }

                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(v.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${v.channelName} • ${v.viewsText}", color = BmTextSecondary, fontSize = 12.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isLiked = likes.contains(v.id)
                            AssistChip(
                                onClick = { likes = store.toggleLike(v.id) },
                                label = { Text(if (isLiked) "Aimé" else "J'aime") },
                                leadingIcon = { Icon(Icons.Rounded.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            val isSub = subscriptions.contains(v.channelName)
                            AssistChip(
                                onClick = { subscriptions = store.toggleSubscription(v.channelName) },
                                label = { Text(if (isSub) "Abonné" else "S'abonner") }
                            )
                            AssistChip(
                                onClick = {
                                    audioOnly = !audioOnly
                                    store.setAudioOnly(audioOnly)
                                    playVideo(v)
                                },
                                label = { Text(if (audioOnly) "Audio" else "Vidéo") },
                                leadingIcon = {
                                    Icon(
                                        if (audioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = if (audioOnly) BmEmerald else Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            } else {
                when (activeTab) {
                    BmTab.HOME -> {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = BmRed)
                        } else if (errorMsg != null) {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(errorMsg!!, color = BmTextSecondary, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = { performSearch(searchQuery) }) { Text("Réessayer") }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(videos) { item ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { playVideo(item) }
                                    ) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .background(BmSurface),
                                            contentScale = ContentScale.Crop
                                        )
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text("${item.channelName} • ${item.viewsText}", color = BmTextSecondary, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    BmTab.YOU -> {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Mon espace", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Tout est enregistré en privé sur ton téléphone.", fontSize = 12.sp, color = BmTextSecondary)
                            HorizontalDivider(color = BmSurfaceAlt)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Mode audio seul", color = Color.White, fontWeight = FontWeight.Medium)
                                    Text("Économise la batterie et Internet", color = BmTextSecondary, fontSize = 12.sp)
                                }
                                Switch(checked = audioOnly, onCheckedChange = {
                                    audioOnly = it
                                    store.setAudioOnly(it)
                                })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Écoute écran éteint", color = Color.White, fontWeight = FontWeight.Medium)
                                    Text("Le son continue quand le téléphone se verrouille", color = BmTextSecondary, fontSize = 12.sp)
                                }
                                Switch(checked = bgPlay, onCheckedChange = {
                                    bgPlay = it
                                    store.setBackgroundPlayEnabled(it)
                                })
                            }
                        }
                    }
                    BmTab.SUBS -> {
                        LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (subscriptions.isEmpty()) {
                                item {
                                    Text("Aucun abonnement pour le moment.", color = BmTextSecondary, fontSize = 13.sp)
                                }
                            } else {
                                items(subscriptions.toList()) { channel ->
                                    Surface(color = BmSurface, shape = RoundedCornerShape(12.dp)) {
                                        Text(channel, color = Color.White, modifier = Modifier.fillMaxWidth().padding(14.dp), fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                    BmTab.SHORTS -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Vidéos courtes sans publicité", color = BmTextSecondary, fontSize = 13.sp)
                        }
                    }
                    BmTab.OFFLINE -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Tes audios enregistrés hors-ligne apparaîtront ici.", color = BmTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
