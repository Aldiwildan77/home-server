package dev.homeserver.tvpower

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class MainActivity : Activity() {
    private lateinit var today: TextView
    private lateinit var status: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            show()
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PushJob.schedule(this)
        val density = resources.displayMetrics.density
        fun text(size: Float, color: Int) = TextView(this).apply { textSize = size; setTextColor(color) }

        today = text(56f, Color.WHITE)
        status = text(20f, Color.parseColor("#C9D6DA")).apply { setLineSpacing(0f, 1.4f) }
        val button = Button(this).apply {
            text = "Kirim sekarang"
            textSize = 18f
            setOnClickListener { PushJob.runNow(this@MainActivity) }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0D2329"))
            setPadding((64 * density).toInt(), (36 * density).toInt(), (64 * density).toInt(), (36 * density).toInt())
            addView(text(22f, Color.parseColor("#FFD166")).apply { text = "TV menyala hari ini" })
            addView(today)
            addView(status)
            addView(button, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (24 * density).toInt()
            })
        })
        button.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun show() {
        val settings = Settings(this)
        val allowed = hasUsageAccess(this)
        today.text = if (allowed) minutesToday().let { "${it / 60} jam ${it % 60} menit" } else "–"
        val sent = settings.sentUntil.takeIf { it > 0 }
            ?.let { DateFormat.format("d/M, HH:mm", Date(it)).toString() } ?: "belum pernah"
        status.text = listOfNotNull(
            "Data terkirim sampai: $sent",
            "Server: ${settings.url.ifEmpty { "belum diatur" }}",
            settings.lastError,
        ).joinToString("\n")
    }

    private fun minutesToday(): Int {
        val now = System.currentTimeMillis()
        val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return minuteSamples(readScreenEvents(this, now), midnight, now, isScreenOn(this)).count { it.on }
    }
}
