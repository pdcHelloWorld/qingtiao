package dev.qingtiao.fixture

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** A separate test APK. These labels are selector fixtures, never production rules. */
open class SplashActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 80, 36, 36) }
        val result = TextView(this).apply { text = "SPLASH_WAITING"; textSize = 24f }
        val button = Button(this).apply {
            text = intent.getStringExtra("label") ?: "SKIP_SPLASH"
            setOnClickListener {
                result.text = "CONTENT_READY:${SystemClock.elapsedRealtime()}"
                isEnabled = false
            }
        }
        layout.addView(result)
        setContentView(layout)
        handler.postDelayed({ layout.addView(button) }, intent.getLongExtra("showAfter", 0))
        val switchAfter = intent.getLongExtra("switchAfter", -1)
        if (switchAfter >= 0) handler.postDelayed({
            startActivity(Intent(this, SecondActivity::class.java).putExtra("showAfter", 3000L))
            finish()
        }, switchAfter)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}

class SecondActivity : SplashActivity()
