package com.example.crosshair

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.WindowManager
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat

/**
 * Держит прицел поверх всех приложений и игр.
 * Управление - через кнопки в постоянном уведомлении (его видно и в игре, если потянуть шторку).
 */
class OverlayService : Service() {

    companion object {
        @Volatile
        var running = false

        const val ACTION_UPDATE = "com.example.crosshair.UPDATE"
        const val ACTION_MOVE = "com.example.crosshair.MOVE"
        const val ACTION_HIDE = "com.example.crosshair.HIDE"
        const val ACTION_STOP = "com.example.crosshair.STOP"

        private const val CHANNEL_ID = "crosshair"
        private const val NOTIF_ID = 1
        const val PREFS = "crosshair"
    }

    private var windowManager: WindowManager? = null
    private var view: CrosshairView? = null
    private var params: WindowManager.LayoutParams? = null
    private var moveMode = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE -> view?.let {
                it.load(prefs())
                it.invalidate()
            }
            ACTION_MOVE -> {
                startAsForeground()
                toggleMove()
            }
            ACTION_HIDE -> view?.let {
                it.visible = !it.visible
                it.invalidate()
            }
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                // Пришли через startForegroundService: обязаны вызвать startForeground быстро
                startAsForeground()
                if (!running) showOverlay()
            }
        }
        return START_STICKY
    }

    private fun prefs(): SharedPreferences = getSharedPreferences(PREFS, MODE_PRIVATE)

    private fun showOverlay() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val v = CrosshairView(this).also { it.load(prefs()) }

        // Изначально окно НЕ принимает касания, поэтому игра получает их сама
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        wm.addView(v, lp)
        windowManager = wm
        view = v
        params = lp
        running = true
    }

    private fun toggleMove() {
        val v = view ?: return
        val lp = params ?: return
        moveMode = !moveMode

        lp.flags = if (moveMode) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        v.moveMode = moveMode
        windowManager?.updateViewLayout(v, lp)
    }

    private fun startAsForeground() {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        fun action(act: String, label: String, code: Int): NotificationCompat.Action {
            val pi = PendingIntent.getService(
                this,
                code,
                Intent(this, OverlayService::class.java).setAction(act),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Action(0, label, pi)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Прицел активний")
            .setContentText(
                if (moveMode) "Режим переміщення: тягни прицел пальцем"
                else "Натисни «Перемістити», щоб змінити місце"
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(action(ACTION_MOVE, if (moveMode) "Готово" else "Перемістити", 1))
            .addAction(action(ACTION_HIDE, "Сховати / показати", 2))
            .addAction(action(ACTION_STOP, "Вимкнути", 3))
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Прицел", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        running = false
        view?.let { windowManager?.removeView(it) }
        view = null
        params = null
        moveMode = false
        super.onDestroy()
    }
}
