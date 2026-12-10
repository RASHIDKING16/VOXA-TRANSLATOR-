package com.voxa.translator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager
import android.widget.Button
import androidx.core.app.NotificationCompat

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun roundBg(color: Int, radius: Float, stroke: Int = 0) = GradientDrawable().apply {
    setColor(color); cornerRadius = radius; if (stroke != 0) setStroke(3, stroke)
}

fun Context.overlayButton(label: String, onClick: () -> Unit) = Button(this).apply {
    text = label; isAllCaps = false; setTextColor(Color.WHITE); textSize = 13f
    background = roundBg(0xFF3A86FF.toInt(), dp(14).toFloat()); minHeight = 0; minimumHeight = dp(40)
    setOnClickListener { onClick() }
}

fun overlayParams(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
    w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
)

object Notif {
    fun build(ctx: Context, title: String, text: String, svc: Class<*>): Notification {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("voxa", "VOXA services", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(ctx, svc.hashCode(), Intent(ctx, svc).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(ctx, "voxa").setSmallIcon(R.drawable.ic_stat).setContentTitle(title)
            .setContentText(text).setOngoing(true).setContentIntent(open).addAction(0, "Stop", stop).build()
    }
}
