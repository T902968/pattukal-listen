package echo.music.iad1tya.playback.vibeing

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the one active Vibeing Together session so it outlives the screen. The screen, the dual mini-bar and the
 * notification all look at [engine]; only an explicit exit ([exit]) releases it.
 */
object VibeingSession {
  private val _engine = MutableStateFlow<VibeingEngine?>(null)

  /** The running dual-player engine, or null when no Vibeing session is active. */
  val engine: StateFlow<VibeingEngine?> = _engine

  /** Set by the music service: tears the engine down. */
  @Volatile var closer: (() -> Unit)? = null

  fun publish(engine: VibeingEngine?) {
    _engine.value = engine
  }

  /** The only path that ends a session (Exit button or the notification's Exit action). */
  fun exit() {
    closer?.invoke()
  }
}

/**
 * Keeps the app process alive as a foreground service while a Vibeing session plays, so both ears carry on when the
 * user leaves the screen or the app. It owns no audio; it only shows the notification (with an Exit action).
 */
class VibeingKeepAliveService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_EXIT) {
      VibeingSession.exit()
      stopForegroundCompat()
      stopSelf()
      return START_NOT_STICKY
    }
    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(NotificationChannel(CHANNEL, "Vibeing Together", NotificationManager.IMPORTANCE_LOW))
    }
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val exit =
      PendingIntent.getService(
        this,
        1,
        Intent(this, VibeingKeepAliveService::class.java).setAction(ACTION_EXIT),
        PendingIntent.FLAG_IMMUTABLE,
      )
    val notification: Notification =
      NotificationCompat.Builder(this, CHANNEL)
        .setContentTitle("Vibeing Together")
        .setContentText("Two songs are playing, one in each ear")
        .setSmallIcon(echo.music.iad1tya.utils.NotificationIcon.current(this))
        .setContentIntent(open)
        .addAction(0, "Exit", exit)
        .setOngoing(true)
        .build()
    if (Build.VERSION.SDK_INT >= 29) {
      startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    } else {
      startForeground(ID, notification)
    }
    return START_NOT_STICKY
  }

  private fun stopForegroundCompat() {
    if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
  }

  companion object {
    const val ACTION_EXIT = "echo.music.iad1tya.vibeing.EXIT"
    private const val CHANNEL = "vibeing_channel"
    private const val ID = 7421
  }
}
