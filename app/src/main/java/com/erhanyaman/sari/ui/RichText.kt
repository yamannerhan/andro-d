package com.erhanyaman.sari.ui

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/** Sohbet cevaplarindaki basit markdown'u (baslik, kalin, madde) gosterir; kopyalama/yazdirma icin duz metin uretir. */
object RichText {
    private val bold = Regex("\\*\\*(.+?)\\*\\*")

    fun plain(md: String): String = md.lines().joinToString("\n") { l ->
        var t = l.trimEnd()
        t = t.replace(Regex("^#{1,6}\\s+"), "")
        t = t.replace(Regex("^\\s*[-*]\\s+"), "• ")
        bold.replace(t) { it.groupValues[1] }.replace("__", "")
    }.trim()

    fun render(md: String, accent: Color): AnnotatedString = buildAnnotatedString {
        md.trim().lines().forEachIndexed { i, raw ->
            if (i > 0) append('\n')
            val h = Regex("^(#{1,6})\\s+(.*)").find(raw)
            when {
                h != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent, fontSize = if (h.groupValues[1].length <= 2) 18.sp else 16.5.sp)) { append(bold.replace(h.groupValues[2]) { it.groupValues[1] }) }
                else -> {
                    val line = raw.replace(Regex("^\\s*[-*]\\s+"), "• ")
                    var pos = 0
                    bold.findAll(line).forEach { m ->
                        append(line.substring(pos, m.range.first))
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
                        pos = m.range.last + 1
                    }
                    append(line.substring(pos))
                }
            }
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun html(md: String): String {
        val body = md.trim().lines().joinToString("\n") { raw ->
            val h = Regex("^(#{1,6})\\s+(.*)").find(raw)
            val t = bold.replace(esc(if (h != null) h.groupValues[2] else raw)) { "<b>${it.groupValues[1]}</b>" }
            when {
                h != null -> "<h${h.groupValues[1].length.coerceAtMost(3)}>$t</h${h.groupValues[1].length.coerceAtMost(3)}>"
                raw.isBlank() -> "<br>"
                else -> "<p>$t</p>"
            }
        }
        return "<html><head><meta charset='utf-8'><style>body{font-family:serif;font-size:12pt;line-height:1.5;margin:2cm}h1,h2,h3{text-align:center}p{margin:0 0 6pt}</style></head><body>$body</body></html>"
    }

    /** Android yazdirma ekranini acar (PDF olarak kaydet veya yaziciya gonder). */
    fun print(ctx: Context, md: String) {
        val wv = WebView(ctx)
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print("ERHAN AI belge", view.createPrintDocumentAdapter("ERHAN_AI_belge"), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
            }
        }
        wv.loadDataWithBaseURL(null, html(md), "text/html", "utf-8", null)
    }
}
