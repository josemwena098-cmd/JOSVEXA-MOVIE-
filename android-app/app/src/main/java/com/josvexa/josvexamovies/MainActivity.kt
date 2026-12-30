package com.josvexa.josvexamovies

import android.app.*
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessaging

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("movies", "Movie mpya", NotificationManager.IMPORTANCE_HIGH))
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        FirebaseMessaging.getInstance().subscribeToTopic("movies")
        runCatching { FirebaseDatabase.getInstance().setPersistenceEnabled(true) }
        val query = FirebaseDatabase.getInstance().getReference("movies").orderByChild("published").equalTo(true)
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFE50914), onPrimary = Color.White,
                background = Color(0xFF080808), surface = Color(0xFF080808),
                secondaryContainer = Color(0xFF5A0D12), onSecondaryContainer = Color.White)) { OnlineOnly { App(query) } }
        }
    }
}
