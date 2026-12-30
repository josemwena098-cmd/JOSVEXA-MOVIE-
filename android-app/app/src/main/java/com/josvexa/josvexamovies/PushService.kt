package com.josvexa.josvexamovies

import android.app.*
import android.content.Intent
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// App ikiwa wazi tunaonyesha notification wenyewe; ikiwa imefungwa Android inaionyesha.
class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification ?: return
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = if (android.os.Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "movies")
            else @Suppress("DEPRECATION") Notification.Builder(this)
        getSystemService(NotificationManager::class.java).notify(
            System.currentTimeMillis().toInt(),
            builder.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(n.title)
                .setContentText(n.body).setContentIntent(open).setAutoCancel(true).build()
        )
    }
}
