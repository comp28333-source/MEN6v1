package com.blik.mmenu.util

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class FloatingBlockService : Service() {
    private lateinit var wm: WindowManager
    private var rootView: View? = null
    private var webView: WebView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra("title") ?: "Мини-окно"
        val html = intent?.getStringExtra("html") ?: ""
        if (html.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        removeOverlay()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val initW = (300 * density).toInt()
        val initH = (360 * density).toInt()

        val params = WindowManager.LayoutParams(
            initW,
            initH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (40 * density).toInt()
            y = (120 * density).toInt()
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#202630"))
                cornerRadius = 16 * density
                setStroke((1.5f * density).toInt(), Color.parseColor("#38BDF8"))
            }
            clipToOutline = true
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            setBackgroundColor(Color.parseColor("#262D39"))
        }

        val titleTv = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 13f
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val closeBtn = TextView(this).apply {
            text = "  ✕  "
            setTextColor(Color.parseColor("#EF4444"))
            textSize = 15f
            setOnClickListener { stopSelf() }
        }

        topBar.addView(titleTv)
        topBar.addView(closeBtn)

        // Перетаскивание окна за шапку
        var startX = 0; var startY = 0; var touchX = 0f; var touchY = 0f
        topBar.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y; touchX = ev.rawX; touchY = ev.rawY; true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (ev.rawX - touchX).toInt()
                    params.y = startY + (ev.rawY - touchY).toInt()
                    runCatching { wm.updateViewLayout(card, params) }
                    true
                }
                else -> false
            }
        }

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#181C23"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            loadDataWithBaseURL("https://mmenu6.local/", html, "text/html", "UTF-8", null)
        }
        webView = wv

        // Уголок изменения размера окна
        val resizeHandle = TextView(this).apply {
            text = "◢"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 14f
            setPadding((8 * density).toInt(), (8 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
            }
        }
        var rw0 = 0; var rh0 = 0; var rtx = 0f; var rty = 0f
        resizeHandle.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    rw0 = params.width; rh0 = params.height; rtx = ev.rawX; rty = ev.rawY; true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = (rw0 + (ev.rawX - rtx).toInt()).coerceAtLeast((180 * density).toInt())
                    params.height = (rh0 + (ev.rawY - rty).toInt()).coerceAtLeast((180 * density).toInt())
                    runCatching { wm.updateViewLayout(card, params) }
                    true
                }
                else -> false
            }
        }

        contentFrame.addView(wv)
        contentFrame.addView(resizeHandle)
        card.addView(topBar)
        card.addView(contentFrame)

        rootView = card
        runCatching { wm.addView(card, params) }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    private fun removeOverlay() {
        webView?.let { wv ->
            wv.stopLoading()
            wv.destroy()
        }
        webView = null
        rootView?.let { v -> runCatching { wm.removeView(v) } }
        rootView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}
