package com.josvexa.josvexamovies

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.*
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
    val downloadEnabled: Boolean = false, val fresh: Boolean = false, val shorts: Boolean = false, val parts: List<String> = emptyList()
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
    var registered by remember { mutableStateOf(prefs.contains("phone")) }
    if (!registered) {
        Register { name, phone ->
            FirebaseDatabase.getInstance().getReference("registrations").push()
                .setValue(mapOf("name" to name, "phone" to phone, "createdAt" to ServerValue.TIMESTAMP))
            prefs.edit().putString("name", name).putString("phone", phone).apply()
            registered = true
        }
        return
    }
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
                "Downloads" to Icons.Default.KeyboardArrowDown, "My List" to Icons.Default.Favorite, "Connection" to Icons.Default.PlayArrow)
                .forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(tab == i, { tab = i; selected = null }, { Icon(icon, name) }, label = { Text(name, fontSize = 10.sp, maxLines = 1) })
                }
        }
    }) { pad ->
        BackHandler(selected != null) { selected = null }
        AnimatedContent(selected ?: "tab$tab", Modifier.padding(pad).fillMaxSize(), label = "screen",
            transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 10 }) togetherWith fadeOut(tween(200)) }
        ) { screen ->
            val all = movies?.filter { !it.shorts }
            val movie = movies?.find { it.id == screen }
            when {
                screen == "tab2" -> DownloadsScreen { offline(it.id) }
                all == null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    if (error != null) Text("Imeshindikana: $error") else Shimmer()
                }
                screen == "tab4" -> LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(movies.orEmpty().filter { it.shorts }) { m ->
                        Box(Modifier.aspectRatio(9f / 16f).clickable { play(m) }) {
                            Poster(m.posterUrl, Modifier.fillMaxSize())
                            Text(m.title, Modifier.align(Alignment.BottomStart).background(Color(0x99000000)).padding(8.dp), maxLines = 2)
                        }
                    }
                }
                movie != null -> LazyColumn {
                    item {
                        Poster(movie.posterUrl, Modifier.fillMaxWidth().height(420.dp))
                        Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(movie.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            Text("${movie.releaseYear}  •  ${movie.category}", color = Color.Gray)
                            Button({ play(movie) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayArrow, null); Text(if (movie.parts.isEmpty()) "Tazama sasa" else "Tazama Kipande 1") }
                            if (movie.downloadEnabled) DownloadButton(movie) { offline(movie.id) }
                            OutlinedButton({ toggle(movie.id) }, Modifier.fillMaxWidth()) {
                                Text(if (movie.id in saved) "✓ Ipo My List" else "+ My List")
                            }
                            Text(movie.description)
                        }
                    }
                    itemsIndexed(movie.parts) { i, link ->
                        val n = i + 2
                        val part = movie.copy(id = "${movie.id}_$n", title = "${movie.title} - Kipande $n", driveUrl = link)
                        Column(Modifier.padding(16.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Kipande $n", fontWeight = FontWeight.Bold)
                            Button({ play(part) }, Modifier.fillMaxWidth()) { Text("Tazama Kipande $n") }
                            if (movie.downloadEnabled) key(part.id) { DownloadButton(part) { offline(part.id) } }
                        }
                    }
                    item {
                        Section("Zinazofanana", all.filter { it.category == movie.category && it.id != movie.id }, open)
                    }
                }
                screen == "tab0" -> LazyColumn {
                    item {
                        if (all.isEmpty()) Text("Bado hakuna movie.", Modifier.padding(16.dp))
                        val fresh = all.filter { it.fresh }
                        if (fresh.isNotEmpty()) Banner(fresh, saved, open, ::play, toggle)
                        Section("Mpya", fresh, open)
                        Section("Trending", all.filter { it.trending }, open)
                        Section("Popular", all.filter { it.popular }, open)
                        all.filter { !it.fresh }.groupBy { it.category }.forEach { (name, list) -> Section(name, list, open) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Banner(list: List<Movie>, saved: Set<String>, open: (Movie) -> Unit, play: (Movie) -> Unit, toggle: (String) -> Unit) {
    val pager = rememberPagerState { list.size }
    val context = LocalContext.current
    // Reduce Motion: usisogeze banner yenyewe
    val motion = android.provider.Settings.Global.getFloat(context.contentResolver, "animator_duration_scale", 1f) > 0f
    LaunchedEffect(pager.settledPage, list.size) {
        if (motion && list.size > 1) { delay(4000); pager.animateScrollToPage((pager.settledPage + 1) % list.size, animationSpec = tween(700)) }
    }
    val height = (LocalConfiguration.current.screenHeightDp * 0.62f).toInt().coerceIn(260, 520).dp
    Box(Modifier.fillMaxWidth().height(height)) {
        HorizontalPager(pager) { page ->
            val m = list[page.coerceAtMost(list.lastIndex)]
            Box(Modifier.fillMaxSize().clipToBounds().clickable { open(m) }) {
                Poster(m.bannerUrl.ifBlank { m.posterUrl }, Modifier.fillMaxSize().graphicsLayer {
                    val offset = pager.currentPage - page + pager.currentPageOffsetFraction
                    translationX = offset * size.width * 0.5f
                    scaleX = 1.05f; scaleY = 1.05f
                })
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color(0x99000000), 0.4f to Color.Transparent, 1f to Color(0xFF080808))))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp, 0.dp, 16.dp, 28.dp)) {
                    Text(m.title, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2)
                    Text("${m.category}  •  ${m.releaseYear}", color = Color.LightGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button({ play(m) }, shape = RoundedCornerShape(24.dp)) { Icon(Icons.Default.PlayArrow, null); Text("Tazama") }
                        FilledTonalButton({ toggle(m.id) }) { Text(if (m.id in saved) "✓ My List" else "+ My List") }
                    }
                }
            }
        }
        Text("JOSVEXA MOVIES", Modifier.padding(16.dp), color = Color(0xFFE50914), fontSize = 22.sp, fontWeight = FontWeight.Black)
        Row(Modifier.align(Alignment.BottomEnd).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(list.size) { i ->
                Box(Modifier.size(if (i == pager.currentPage) 18.dp else 6.dp, 6.dp).clip(CircleShape)
                    .background(if (i == pager.currentPage) Color(0xFFE50914) else Color.Gray))
            }
        }
    }
}

@Composable
fun Shimmer() {
    val alpha by rememberInfiniteTransition(label = "s").animateFloat(0.3f, 0.8f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxSize().padding(16.dp).alpha(alpha), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().height(320.dp).background(Color(0xFF222222)))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { Box(Modifier.size(105.dp, 160.dp).background(Color(0xFF222222))) }
        }
    }
}

@Composable
fun Register(done: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    val valid = name.trim().length in 2..60 && phone.matches(Regex("\\+?[0-9]{9,15}"))
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A0508), Color(0xFF080808))))
        .padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(androidx.compose.ui.res.painterResource(R.drawable.logo), null, Modifier.size(110.dp))
        Text("Karibu JOSVEXA MOVIES", Modifier.padding(16.dp), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Jina lako") }, singleLine = true)
        OutlinedTextField(phone, { phone = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Namba ya simu") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone))
        Text("Jina na namba vitatumwa kwa JOSVEXA kwa ajili ya usajili.", Modifier.padding(12.dp), color = Color.Gray, fontSize = 12.sp)
        Button({ done(name.trim(), phone) }, Modifier.fillMaxWidth(), enabled = valid) { Text("Ingia") }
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
