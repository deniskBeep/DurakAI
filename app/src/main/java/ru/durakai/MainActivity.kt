package ru.durakai
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28,36,28,24); setBackgroundColor(Color.rgb(15,18,27)) }
        root.addView(TextView(this).apply { text = "🃏 Durak AI"; textSize = 30f; setTextColor(Color.WHITE) })
        root.addView(TextView(this).apply { text = "Версия 0.1.0 • Переводной дурак"; textSize = 15f; setTextColor(Color.LTGRAY) })
        root.addView(TextView(this).apply { text = "\nПервый этап: плавающая панель. Распознавание карт и стратегический движок будут добавлены после проверки интерфейса."; textSize = 16f; setTextColor(Color.WHITE) })
        root.addView(Button(this).apply { text = "Разрешить отображение поверх других окон"; setOnClickListener { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } })
        root.addView(Button(this).apply { text = "Запустить плавающую панель"; setOnClickListener { if (Settings.canDrawOverlays(this@MainActivity)) startForegroundService(Intent(this@MainActivity, OverlayService::class.java)) else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } })
        root.addView(TextView(this).apply { text = "\nПока приложение не считывает игру и не подсказывает ходы."; textSize = 13f; setTextColor(0xFFFFBE78.toInt()) })
        setContentView(root)
    }
}
