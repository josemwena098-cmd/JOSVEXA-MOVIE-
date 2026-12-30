package com.josvexa.josvexamovies

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.firebase.database.*
import kotlinx.coroutines.delay

data class Movie(
    val id: String = "", val title: String = "", val description: String = "",
    val category: String = "", val releaseYear: Int = 0, val posterUrl: String = "",
    val bannerUrl: String = "", val driveUrl: String = "", val featured: Boolean = false,
    val trending: Boolean = false, val popular: Boolean = false, val createdAt: Long = 0,
    val downloadEnabled: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(query: Query) {
    var movies by remember { mutableStateOf<List<Movie>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                movies = s.children.mapNotNull { runCatching { it.getValue(Movie::class.java) }.getOrNull() }
                    .sortedByDescending { it.createdAt }
                error = null
            }
            override fun onCancelled(e: DatabaseError) { error = e.message }
        }
        query.addValueEventListener(listener)
        onDispose { query.removeEventListener(listener) }
    }
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    var saved by remember { mutableStateOf(prefs.getStringSet("list", emptySet())!!.toSet()) }
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<Pair<String, Uri>?>(null) }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1500); splash = false }

    if (splash) { Splash(); return }
    playing?.let { (id, uri) -> BackHandler { playing = null }; VideoScreen(id, uri); return }

    val open: (Movie) -> Unit = { selected = it.id }
    val toggle: (String) -> Unit = { id ->
        saved = if (id in saved) saved - id else saved + id
        prefs.edit().putStringSet("list", saved).apply()
    }
    fun play(m: Movie) { playing = m.id to Uri.parse(directUrl(m.driveUrl)) }
    fun offline(id: String) { playing = id to Uri.fromFile(Downloads.file(context, id)) }

    Scaffold(bottomBar = {
        NavigationBar(containerColor = Color(0xFF101010)) {
            listOf("Home" to Icons.Default.Home, "Explore" to Icons.Default.Search,
                "Downloads" to Icons.Default.KeyboardArrowDown, "My List" to Icons.Default.Favorite)
                .forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(tab == i, { tab = i; selected = null }, { Icon(icon, name) }, label = { Text(name) })
                }
        }
    }) { pad ->
        BackHandler(selected != null) { selected = null }
        AnimatedContent(selected ?: "tab$tab", Modifier.padding(pad).fillMaxSize(), label = "screen",
            transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 10 }) togetherWith fadeOut(tween(200)) }
        ) { screen ->
            val all = movies
            val movie = all?.find { it.id == screen }
            when {
                screen == "tab2" -> DownloadsScreen { offline(it.id) }
                all == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    if (error != null) Text("Imeshindikana: $error") else CircularProgressIndicator()
                }
                movie != null -> LazyColumn {
                    item {
                        Poster(movie.posterUrl, Modifier.fillMaxWidth().height(420.dp))
                        Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(movie.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            Text("${movie.releaseYear}  •  ${movie.category}", color = Color.Gray)
                            Button({ play(movie) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayArrow, null); Text("Tazama sasa") }
                            if (movie.downloadEnabled) DownloadButton(movie) { offline(movie.id) }
                            OutlinedButton({ toggle(movie.id) }, Modifier.fillMaxWidth()) {
                                Text(if (movie.id in saved) "✓ Ipo My List" else "+ My List")
                            }
                            Text(movie.description)
                        }
                        Section("Zinazofanana", all.filter { it.category == movie.category && it.id != movie.id }, open)
                    }
                }
                screen == "tab0" -> LazyColumn {
                    item {
                        if (all.isEmpty()) Text("Bado hakuna movie.", Modifier.padding(16.dp))
                        else Banner(all.sortedByDescending { it.featured }.take(5), saved, open, ::play, toggle)
                        Section("Trending", all.filter { it.trending }, open)
                        if (all.size > 1) Section("Mpya", all.take(10), open)
                        Section("Popular", all.filter { it.popular }, open)
                        all.groupBy { it.category }.filter { it.value.size > 1 }.forEach { (name, list) -> Section(name, list, open) }
                        Spacer(Modifier.height(24.dp))
                    }
                }
                else -> Column {
                    val explore = screen == "tab1"
                    if (explore) {
                        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(16.dp, 8.dp),
                            label = { Text("Tafuta movie") }, singleLine = true, shape = CircleShape)
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("") + all.map { it.category }.distinct()) { c ->
                                FilterChip(category == c, { category = c }, { Text(c.ifEmpty { "Zote" }) })
                            }
                        }
                    } else Text("My List", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
                    val list = if (!explore) all.filter { it.id in saved }
                        else all.filter { it.title.contains(search, true) && (category.isEmpty() || it.category == category) }
                    if (list.isEmpty()) Text("Hakuna movie hapa.", Modifier.padding(16.dp))
                    LazyVerticalGrid(GridCells.Adaptive(105.dp), contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list) { m -> Card(m, Modifier.fillMaxWidth(), open) }
                    }
                }
            }
        }
    }
}

@Composable
fun Splash() {
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Box(Modifier.fillMaxSize().background(Color(0xFF080808)), Alignment.Center) {
        Column(Modifier.scale(scale.value), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(androidx.compose.ui.res.painterResource(R.drawable.logo), null, Modifier.size(140.dp))
            Text("JOSVEXA MOVIES", color = Color(0xFFE50914), fontSize = 28.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun Banner(list: List<Movie>, saved: Set<String>, open: (Movie) -> Unit, play: (Movie) -> Unit, toggle: (String) -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(index, list.size) { if (list.size > 1) { delay(4500); index = (index + 1) % list.size } }
    val zoom by rememberInfiniteTransition(label = "zoom").animateFloat(1f, 1.08f,
        infiniteRepeatable(tween(6000), RepeatMode.Reverse), label = "zoom")
    val height = minOf(480, (LocalConfiguration.current.screenHeightDp * 0.65f).toInt()).coerceAtLeast(260).dp
    Box(Modifier.fillMaxWidth().height(height).clipToBounds()) {
        Crossfade(list[index % list.size], animationSpec = tween(900), label = "banner") { m ->
            Box(Modifier.fillMaxSize().clickable { open(m) }) {
                // Simu ikiwa wima poster inakaa vizuri, ikilala banner pana
                val wide = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
                Poster(if (wide) m.bannerUrl.ifBlank { m.posterUrl } else m.posterUrl, Modifier.fillMaxSize().scale(zoom))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color(0x99000000), 0.3f to Color.Transparent, 1f to Color(0xFF080808))))
                Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(m.title, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2)
                    Text("${m.category}  •  ${m.releaseYear}", color = Color.LightGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button({ play(m) }, shape = RoundedCornerShape(6.dp)) { Icon(Icons.Default.PlayArrow, null); Text("Tazama") }
                        FilledTonalButton({ toggle(m.id) }, shape = RoundedCornerShape(6.dp)) { Text(if (m.id in saved) "✓ My List" else "+ My List") }
                    }
                }
            }
        }
        Text("JOSVEXA MOVIES", Modifier.padding(16.dp), color = Color(0xFFE50914), fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun Poster(url: String, modifier: Modifier) = AsyncImage(
    ImageRequest.Builder(LocalContext.current).data(url).crossfade(500).build(), null,
    modifier.clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)

@Composable
fun Card(m: Movie, modifier: Modifier, open: (Movie) -> Unit) {
    val appear = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(400)) }
    Column(modifier.scale(appear.value).clickable { open(m) }) {
        Poster(m.posterUrl, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        Text(m.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
        Text("${m.category}, ${m.releaseYear}", fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
fun Section(name: String, list: List<Movie>, open: (Movie) -> Unit) {
    if (list.isEmpty()) return
    Text(name, Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(list) { m -> Card(m, Modifier.width(115.dp), open) }
    }
}

@Composable
fun VideoScreen(id: String, uri: Uri) {
    val context = LocalContext.current
    val positions = context.getSharedPreferences("positions", Context.MODE_PRIVATE)
    var failed by remember { mutableStateOf(false) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri), positions.getLong(id, 0))
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) { failed = true }
            })
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        val window = (context as Activity).window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            val done = player.playbackState == Player.STATE_ENDED
            if (!failed) positions.edit().putLong(id, if (done) 0 else player.currentPosition).apply()
            player.release()
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { this.player = player; keepScreenOn = true } }, Modifier.fillMaxSize())
        if (failed) Text("Video haichezi. Angalia link na sharing ya faili.", Modifier.padding(24.dp), color = Color.White)
    }
}
