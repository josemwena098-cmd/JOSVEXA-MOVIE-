package com.josvexa.josvexamovies

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.io.File

fun directUrl(url: String): String {
    val id = Regex("(?:/file/d/|[?&]id=)([\\w-]+)").find(url)?.groupValues?.get(1)
    return if (id != null && url.contains("drive.google.com"))
        "https://drive.usercontent.google.com/download?id=$id&export=download&confirm=t" else url
}

data class Saved(val id: String, val dmId: Long, val title: String, val poster: String)
data class State(val done: Boolean, val failed: Boolean, val progress: Float)

object Downloads {
    private fun prefs(c: Context) = c.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    private fun manager(c: Context) = c.getSystemService(DownloadManager::class.java)
    fun file(c: Context, id: String) = File(c.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "$id.mp4")

    fun all(c: Context) = prefs(c).all.mapNotNull { (id, v) ->
        val p = (v as String).split("\n")
        Saved(id, p[0].toLong(), p[1], p[2])
    }

    fun start(c: Context, m: Movie) {
        remove(c, m.id)
        val request = DownloadManager.Request(Uri.parse(directUrl(m.driveUrl)))
            .setTitle(m.title)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(c, Environment.DIRECTORY_MOVIES, "${m.id}.mp4")
        val dmId = manager(c).enqueue(request)
        prefs(c).edit().putString(m.id, "$dmId\n${m.title.replace("\n", " ")}\n${m.posterUrl}").apply()
    }

    fun remove(c: Context, id: String) {
        all(c).find { it.id == id }?.let { manager(c).remove(it.dmId) }
        file(c, id).delete()
        prefs(c).edit().remove(id).apply()
    }

    fun state(c: Context, s: Saved): State {
        manager(c).query(DownloadManager.Query().setFilterById(s.dmId)).use { q ->
            if (!q.moveToFirst()) return State(file(c, s.id).exists(), !file(c, s.id).exists(), 0f)
            fun num(name: String) = q.getLong(q.getColumnIndexOrThrow(name))
            val status = num(DownloadManager.COLUMN_STATUS).toInt()
            val total = num(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val progress = if (total > 0) num(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR).toFloat() / total else 0f
            // Drive ikirudisha ukurasa wa HTML badala ya video, si download halali
            val html = manager(c).getMimeTypeForDownloadedFile(s.dmId)?.contains("html") == true
            val done = status == DownloadManager.STATUS_SUCCESSFUL
            return State(done && !html, status == DownloadManager.STATUS_FAILED || (done && html), progress)
        }
    }
}

@Composable
fun tick(): Int = produceState(0) { while (true) { delay(1000); value++ } }.value

@Composable
fun DownloadButton(m: Movie, play: () -> Unit) {
    val c = LocalContext.current
    tick()
    var changed by remember { mutableIntStateOf(0) }
    val saved = changed.let { Downloads.all(c).find { it.id == m.id } }
    val state = saved?.let { Downloads.state(c, it) }
    Column(Modifier.fillMaxWidth()) {
        when {
            state?.done == true -> FilledTonalButton(play, Modifier.fillMaxWidth()) { Text("Tazama offline") }
            state != null && !state.failed -> {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                TextButton({ Downloads.remove(c, m.id); changed++ }) { Text("Inapakua ${(state.progress * 100).toInt()}%  •  Ghairi") }
            }
            else -> {
                if (state?.failed == true) Text("Download imeshindikana. Angalia sharing ya faili.")
                FilledTonalButton({ Downloads.start(c, m); changed++ }, Modifier.fillMaxWidth()) { Text("Pakua (Download)") }
            }
        }
    }
}

@Composable
fun DownloadsScreen(play: (Saved) -> Unit) {
    val c = LocalContext.current
    tick()
    var changed by remember { mutableIntStateOf(0) }
    val list = changed.let { Downloads.all(c) }
    Column(Modifier.fillMaxSize()) {
        Text("Downloads", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
        if (list.isEmpty()) Text("Bado hujapakua movie.", Modifier.padding(16.dp))
        LazyColumn {
            items(list, key = { it.id }) { s ->
                val state = Downloads.state(c, s)
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Poster(s.poster, Modifier.size(70.dp, 105.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(s.title)
                        if (state.done) Button({ play(s) }) { Text("Tazama") }
                        else if (state.failed) Text("Imeshindikana")
                        else LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.padding(top = 8.dp))
                    }
                    TextButton({ Downloads.remove(c, s.id); changed++ }) { Text(if (state.done) "Futa" else "Ghairi") }
                }
            }
        }
    }
}
