package com.nightmelody.pro

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.util.Locale

internal class ArtistDiscoveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val followed = FollowedArtistsStore(applicationContext).artists()
        if (followed.isEmpty()) return Result.success()

        return try {
            val permission = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            if (ContextCompat.checkSelfPermission(applicationContext, permission) != PackageManager.PERMISSION_GRANTED) {
                return Result.success()
            }
            val library = MusicRepository(applicationContext).loadTracks()
            val discoveries = ArtistDiscoveryRepository.scan(followed, library, Locale.getDefault().country)
            val missing = ArtistDiscoveryPolicy.sanitize(discoveries.flatMap { it.missingTracks })
            DiscoveredArtistTracksStore.save(applicationContext, missing)

            val fingerprints = missing.map(ArtistDiscoveryPolicy::fingerprint).toSet()
            val prefs = applicationContext.getSharedPreferences("night_melody_discovery", Context.MODE_PRIVATE)
            val previous = prefs.getStringSet("notified_tracks", emptySet()).orEmpty()
            val newFingerprints = ArtistDiscoveryPolicy.newlyDiscoveredFingerprints(fingerprints, previous)
            // Remember discoveries even when notification permission is denied; granting it later
            // must not trigger a burst of stale notifications.
            prefs.edit().putStringSet("notified_tracks", (previous + fingerprints).toSet()).apply()
            val notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (newFingerprints.isNotEmpty() && notificationsAllowed) {
                val newTracks = missing.filter { ArtistDiscoveryPolicy.fingerprint(it) in newFingerprints }
                val newArtistCount = discoveries.count { result ->
                    result.missingTracks.any { ArtistDiscoveryPolicy.fingerprint(it) in newFingerprints }
                }
                notifyNewFindings(newTracks.size, newArtistCount)
            }
            Result.success()
        } catch (_: SecurityException) {
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun notifyNewFindings(trackCount: Int, artistCount: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, applicationContext.getString(R.string.artist_discovery_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(applicationContext.getString(R.string.artist_discovery_notification_title))
            .setContentText(applicationContext.getString(R.string.artist_discovery_notification_body, trackCount, artistCount))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "night_melody_artist_discovery"
        private const val CHANNEL_ID = "artist_discovery"
        private const val NOTIFICATION_ID = 4207
    }
}
