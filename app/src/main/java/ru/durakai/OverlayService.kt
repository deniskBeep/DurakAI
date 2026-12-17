package ru.durakai
import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {
    private var wm: WindowManager? = null
    private var bubble: TextView? = null
    override fun onCreate() {
        super.onCreate()
        val id = "durakai_overlay"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(id,"Durak AI",NotificationManager.IMPORTANCE_LOW))
        val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this,id).setContentTitle("Durak AI").setContentText("Плавающая панель активна").setSmallIcon(android.R.drawable.ic_menu_info_details).build()
        else Notification.Builder(this).setContentTitle("Durak AI").setSmallIcon(android.R.drawable.ic_menu_info_details).build()
        startForeground(1,n)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        bubble = TextView(this).apply { text="AI"; textSize=16f; setTextColor(-1); setBackgroundColor(0xDD6C3CE7.toInt()); setPadding(22,16,22,16); setOnClickListener { text = if (text=="AI") "Durak AI\nАнализатор готовится" else "AI" } }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val p = WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.END; x=24; y=220 }
        wm?.addView(bubble,p)
    }
    override fun onDestroy() { bubble?.let { wm?.removeView(it) }; bubble=null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
