package com.felipehub1.miksave

import android.app.Activity
import android.app.DownloadManager
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var input: EditText
    private lateinit var btnProcess: Button
    private lateinit var status: TextView
    private lateinit var optionsBox: LinearLayout
    private lateinit var title: TextView
    private lateinit var progress: ProgressBar

    private var videoUrl: String? = null
    private var audioUrl: String? = null
    private var videoTitle: String = "tiktok"

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    private fun gradBtn(c1: Int, c2: Int) = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(c1, c2)
    ).apply { cornerRadius = dp(16).toFloat() }

    private fun makeButton(text: String, c1: String, c2: String) = Button(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 16f
        typeface = Typeface.DEFAULT_BOLD
        isAllCaps = false
        background = gradBtn(Color.parseColor(c1), Color.parseColor(c2))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(56)
        ).apply { topMargin = dp(14) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0F0C29"), Color.parseColor("#302B63"), Color.parseColor("#24243E"))
            )
            isFillViewport = true
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(56), dp(24), dp(32))
        }
        root.addView(col)

        col.addView(TextView(this).apply {
            text = "TikSave"
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        col.addView(TextView(this).apply {
            text = "Baixe vídeos do TikTok em HD, sem marca d'água"
            textSize = 14f
            setTextColor(Color.parseColor("#B8B5D6"))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(32))
        })

        input = EditText(this).apply {
            hint = "Cole o link do TikTok aqui"
            setHintTextColor(Color.parseColor("#8E8BB5"))
            setTextColor(Color.WHITE)
            textSize = 16f
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            maxLines = 2
            background = rounded(Color.parseColor("#33FFFFFF"))
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        col.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val paste = TextView(this).apply {
            text = "📋 Colar link"
            setTextColor(Color.parseColor("#7CF5FF"))
            textSize = 14f
            setPadding(0, dp(12), 0, dp(4))
            setOnClickListener { pasteFromClipboard() }
        }
        col.addView(paste)

        btnProcess = makeButton("Baixar", "#FE2C55", "#FF7A59")
        btnProcess.setOnClickListener { process() }
        col.addView(btnProcess)

        progress = ProgressBar(this).apply { visibility = View.GONE }
        col.addView(progress, LinearLayout.LayoutParams(dp(40), dp(40)).apply { topMargin = dp(20) })

        status = TextView(this).apply {
            setTextColor(Color.parseColor("#D8D6F0"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }
        col.addView(status)

        optionsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = rounded(Color.parseColor("#22FFFFFF"), 20)
            setPadding(dp(18), dp(18), dp(18), dp(22))
        }
        title = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 3
        }
        optionsBox.addView(title)
        val mp4 = makeButton("🎬  Baixar MP4 (HD)", "#00C6FF", "#0072FF")
        mp4.setOnClickListener { videoUrl?.let { download(it, "mp4") } }
        val mp3 = makeButton("🎵  Baixar MP3", "#11998E", "#38EF7D")
        mp3.setOnClickListener { audioUrl?.let { download(it, "mp3") } }
        optionsBox.addView(mp4)
        optionsBox.addView(mp3)
        col.addView(optionsBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(24) })

        setContentView(root)

        // Link recebido pelo "Compartilhar" do TikTok
        if (intent?.action == android.content.Intent.ACTION_SEND) {
            intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.let { input.setText(extractUrl(it)) }
        }
    }

    private fun extractUrl(t: String): String =
        Regex("https?://\\S+").find(t)?.value ?: t.trim()

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        if (!txt.isNullOrBlank()) input.setText(extractUrl(txt))
    }

    private fun process() {
        val link = extractUrl(input.text.toString())
        if (!link.contains("tiktok.com")) {
            status.text = "Cole um link válido do TikTok."
            return
        }
        optionsBox.visibility = View.GONE
        progress.visibility = View.VISIBLE
        status.text = "Processando o vídeo..."
        btnProcess.isEnabled = false

        Thread {
            try {
                val api = "https://www.tikwm.com/api/?hd=1&url=" + URLEncoder.encode(link, "UTF-8")
                val conn = URL(api).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                val body = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(body)
                if (json.optInt("code", -1) != 0) {
                    throw Exception(json.optString("msg", "Não foi possível processar"))
                }
                val d = json.getJSONObject("data")
                fun abs(u: String) = if (u.startsWith("http")) u else "https://www.tikwm.com$u"
                val hd = d.optString("hdplay").ifBlank { d.optString("play") }
                videoUrl = abs(hd)
                audioUrl = abs(d.optString("music"))
                videoTitle = d.optString("title").ifBlank { "tiktok_" + System.currentTimeMillis() }
                ui.post {
                    progress.visibility = View.GONE
                    btnProcess.isEnabled = true
                    status.text = "Pronto! Escolha o formato:"
                    title.text = videoTitle
                    optionsBox.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                ui.post {
                    progress.visibility = View.GONE
                    btnProcess.isEnabled = true
                    status.text = "Erro: ${e.message ?: "tente novamente"}"
                }
            }
        }.start()
    }

    private fun download(url: String, ext: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("titulo", videoTitle))
        try {
            val safe = videoTitle.replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
                .take(40).ifBlank { "tiktok" }
            val name = "TikSave_${safe}_${System.currentTimeMillis()}.$ext"
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                .addRequestHeader("User-Agent", "Mozilla/5.0")
            if (Build.VERSION.SDK_INT >= 29) req.setAllowedOverMetered(true)
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            Toast.makeText(this, "Título copiado! Baixando $ext...", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao baixar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
