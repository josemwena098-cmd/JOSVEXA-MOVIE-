package com.josvexa.josvexamovies

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.firebase.database.*

data class Movie(
    val id: String = "", val title: String = "", val description: String = "",
    val category: String = "", val releaseYear: Int = 0, val posterUrl: String = "",
    val bannerUrl: String = "", val driveUrl: String = "", val featured: Boolean = false,
    val trending: Boolean = false, val popular: Boolean = false, val createdAt: Long = 0
)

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
    val prefs = LocalContext.current.getSharedPreferences("app", Context.MODE_PRIVATE)
    var saved by remember { mutableStateOf(prefs.getStringSet("list", emptySet())!!.toSet()) }
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Movie?>(null) }
    var playing by remember { mutableStateOf<Movie?>(null) }
    var search by remember { mutableStateOf("") }

    playing?.let { BackHandler { playing = null }; VideoScreen(it); return }

    Scaffold(bottomBar = {
        NavigationBar {
            listOf("Home" to Icons.Default.Home, "Explore" to Icons.Default.Search, "My List" to Icons.Default.Favorite)
                .forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(tab == i, { tab = i; selected = null }, { Icon(icon, null) }, label = { Text(name) })
                }
        }
    }) { pad ->
        val all = movies
        Box(Modifier.padding(pad).fillMaxSize()) {
            val movie = selected
            when {
                error != null -> Text("Imeshindikana kupakia: $error", Modifier.padding(16.dp))
                all == null -> CircularProgressIndicator(Modifier.padding(32.dp))
                movie != null -> {
                    BackHandler { selected = null }
                    LazyColumn {
                        item {
                            Poster(movie.posterUrl, Modifier.fillMaxWidth().height(420.dp))
                            Column(Modifier.padding(16.dp)) {
                                Text(movie.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("${movie.category}, ${movie.releaseYear}")
                                Text(movie.description, Modifier.padding(vertical = 12.dp))
                                Button({ playing = movie }, Modifier.fillMaxWidth()) { Text("Tazama sasa") }
                                OutlinedButton({
                                    saved = if (movie.id in saved) saved - movie.id else saved + movie.id
                                    prefs.edit().putStringSet("list", saved).apply()
                                }, Modifier.fillMaxWidth()) { Text(if (movie.id in saved) "Ondoa kwenye My List" else "Weka kwenye My List") }
                            }
                        }
                        item { Section("Zinazofanana", all.filter { it.category == movie.category && it.id != movie.id }) { selected = it } }
                    }
                }
                tab == 0 -> LazyColumn {
                    item {
                        Text("JOSVEXA MOVIES", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.primary,
                            fontSize = 24.sp, fontWeight = FontWeight.Black)
                        (all.firstOrNull { it.featured } ?: all.firstOrNull())?.let { f ->
                            Column(Modifier.clickable { selected = f }) {
                                Poster(f.bannerUrl.ifBlank { f.posterUrl }, Modifier.fillMaxWidth().height(220.dp))
                                Text(f.title, Modifier.padding(16.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        } ?: Text("Bado hakuna movie.", Modifier.padding(16.dp))
                        Section("Trending", all.filter { it.trending }) { selected = it }
                        Section("Mpya", all.take(10)) { selected = it }
                        Section("Popular", all.filter { it.popular }) { selected = it }
                        all.groupBy { it.category }.forEach { (name, list) -> Section(name, list) { selected = it } }
                    }
                }
                else -> Column {
                    if (tab == 1) OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(16.dp),
                        label = { Text("Tafuta movie au category") }, singleLine = true)
                    val list = if (tab == 2) all.filter { it.id in saved }
                        else all.filter { it.title.contains(search, true) || it.category.contains(search, true) }
                    if (list.isEmpty()) Text("Hakuna movie hapa.", Modifier.padding(16.dp))
                    LazyColumn {
                        items(list) { m ->
                            Row(Modifier.fillMaxWidth().clickable { selected = m }.padding(12.dp)) {
                                Poster(m.posterUrl, Modifier.size(80.dp, 120.dp))
                                Text("${m.title}\n${m.category}, ${m.releaseYear}", Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Poster(url: String, modifier: Modifier) =
    AsyncImage(url, null, modifier.clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)

@Composable
fun Section(name: String, list: List<Movie>, open: (Movie) -> Unit) {
    if (list.isEmpty()) return
    Text(name, Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list) { m ->
            Column(Modifier.width(120.dp).clickable { open(m) }) {
                Poster(m.posterUrl, Modifier.size(120.dp, 180.dp))
                Text(m.title, maxLines = 1)
                Text("${m.category}, ${m.releaseYear}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun VideoScreen(movie: Movie) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val player = remember {
        val drive = Regex("(?:/file/d/|[?&]id=)([\\w-]+)").find(movie.driveUrl)?.groupValues?.get(1)
        val url = if (drive != null && movie.driveUrl.contains("drive.google.com"))
            "https://drive.usercontent.google.com/download?id=$drive&export=download&confirm=t" else movie.driveUrl
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) { failed = true }
            })
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView({ PlayerView(it).apply { this.player = player; keepScreenOn = true } }, Modifier.fillMaxSize())
        if (failed) Text("Video haichezi. Angalia link na sharing ya faili.", Modifier.padding(24.dp),
            color = androidx.compose.ui.graphics.Color.White)
    }
}
