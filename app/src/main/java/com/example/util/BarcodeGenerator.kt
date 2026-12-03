package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.model.Customer
import com.example.data.model.StoreSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object BarcodeGenerator {

    private val CODE128_PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213", // 0..9
        "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132", // 10..19
        "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211", // 20..29
        "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313", // 30..39
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331", // 40..49
        "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111", // 50..59
        "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214", // 60..69
        "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111", // 70..79
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141", // 80..89
        "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141", // 90..99
        "114131", "311141", "411131", "211412", "211214", "211232", "2331112" // 100..106
    )

    private const val CODE_START_B = 104
    private const val CODE_START_C = 105
    private const val CODE_SWITCH_B = 100
    private const val CODE_SWITCH_C = 99
    private const val CODE_STOP = 106

    /**
     * Encodes printable ASCII text into Code 128 modules (black = true, white = false),
     * automatically switching between Code 128B and Code 128C for compact numeric runs.
     */
    fun encodeCode128Modules(rawContent: String, quietModules: Int = 10): BooleanArray {
        val sanitized = rawContent.trim()
            .filter { it.code in 32..126 }
            .ifEmpty { "0" }

        val codes = mutableListOf<Int>()
        var inCodeC = countLeadingDigits(sanitized, 0) >= 4
        codes.add(if (inCodeC) CODE_START_C else CODE_START_B)

        var idx = 0
        while (idx < sanitized.length) {
            if (inCodeC) {
                if (idx + 1 < sanitized.length && sanitized[idx].isDigit() && sanitized[idx + 1].isDigit()) {
                    val pair = (sanitized[idx] - '0') * 10 + (sanitized[idx + 1] - '0')
                    codes.add(pair)
                    idx += 2
                } else {
                    codes.add(CODE_SWITCH_B)
                    inCodeC = false
                }
            } else {
                val digitRun = countLeadingDigits(sanitized, idx)
                val useC = (digitRun >= 4 && (digitRun % 2 == 0 || idx + digitRun < sanitized.length)) ||
                    (digitRun >= 2 && idx + digitRun == sanitized.length && digitRun % 2 == 0)
                if (useC && digitRun >= 4) {
                    if (digitRun % 2 == 1) {
                        // Emit one char in B first so remaining even digit run aligns with Code 128C pairs
                        codes.add(sanitized[idx].code - 32)
                        idx += 1
                    }
                    codes.add(CODE_SWITCH_C)
                    inCodeC = true
                } else {
                    codes.add(sanitized[idx].code - 32)
                    idx += 1
                }
            }
        }

        var checksum = codes[0]
        for (i in 1 until codes.size) {
            checksum += codes[i] * i
        }
        codes.add(checksum % 103)
        codes.add(CODE_STOP)

        val patternModules = codes.sumOf { code ->
            CODE128_PATTERNS[code].sumOf { it - '0' }
        }
        val totalModules = quietModules + patternModules + quietModules
        val modules = BooleanArray(totalModules)

        var cursor = quietModules
        codes.forEach { code ->
            val pattern = CODE128_PATTERNS[code]
            var isBar = true
            for (ch in pattern) {
                val width = ch - '0'
                for (w in 0 until width) {
                    if (cursor < modules.size) {
                        modules[cursor++] = isBar
                    }
                }
                isBar = !isBar
            }
        }
        return modules
    }

    private fun countLeadingDigits(text: String, start: Int): Int {
        var count = 0
        var i = start
        while (i < text.length && text[i].isDigit()) {
            count++
            i++
        }
        return count
    }

    /**
     * Renders a crisp high-contrast black-on-white Code 128 barcode bitmap.
     */
    fun generateCode128Bitmap(
        content: String,
        targetWidthPx: Int = 640,
        heightPx: Int = 180
    ): Bitmap {
        val modules = encodeCode128Modules(content, quietModules = 10)
        val totalModules = modules.size.coerceAtLeast(1)
        val intScale = targetWidthPx / totalModules

        val finalWidth = if (intScale >= 1) targetWidthPx else totalModules
        val bitmap = Bitmap.createBitmap(finalWidth, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val barPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        if (intScale >= 1) {
            val drawnWidth = totalModules * intScale
            val leftOffset = ((finalWidth - drawnWidth) / 2f)
            var i = 0
            while (i < modules.size) {
                if (modules[i]) {
                    val start = i
                    while (i < modules.size && modules[i]) i++
                    val x0 = leftOffset + start * intScale
                    val x1 = leftOffset + i * intScale
                    canvas.drawRect(x0, 0f, x1, heightPx.toFloat(), barPaint)
                } else {
                    i++
                }
            }
        } else {
            // Exact 1px-per-module crisp fallback if content is extraordinarily long
            var i = 0
            while (i < modules.size) {
                if (modules[i]) {
                    val start = i
                    while (i < modules.size && modules[i]) i++
                    canvas.drawRect(start.toFloat(), 0f, i.toFloat(), heightPx.toFloat(), barPaint)
                } else {
                    i++
                }
            }
        }
        return bitmap
    }

    fun renderCustomerBarcodeCardBitmap(
        customer: Customer,
        settings: StoreSettings
    ): Bitmap {
        val width = 760
        val padX = 44f
        val padY = 40f
        val contentWidth = (width - padX * 2).toInt()
        val barcodeValue = customer.id.ifBlank { customer.clientId ?: customer.name }

        val storePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 22f
            typeface = Typeface.DEFAULT
        }
        val pointsPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val idPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 2f
        }

        val drawOps = mutableListOf<(Canvas) -> Unit>()
        var y = padY

        fun addCentered(text: String, paint: TextPaint, spacing: Float = 6f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacing
        }

        addCentered(settings.storeName.ifBlank { "KasirPro POS" }, storePaint, 4f)
        addCentered("KARTU BARCODE PELANGGAN", badgePaint, 16f)

        val lineY = y
        drawOps.add { canvas ->
            canvas.drawLine(padX, lineY, width - padX, lineY, dividerPaint)
        }
        y += 22f

        addCentered(customer.name, namePaint, 6f)
        if (customer.phone.isNotBlank()) {
            addCentered("HP: ${customer.phone}", metaPaint, 4f)
        }
        addCentered("Poin Loyalitas: ${customer.loyaltyPoints} poin", pointsPaint, 22f)

        val barcodeBmp = generateCode128Bitmap(
            content = barcodeValue,
            targetWidthPx = contentWidth,
            heightPx = 190
        )
        val bmpTop = y
        val bmpLeft = (width - barcodeBmp.width) / 2f
        drawOps.add { canvas ->
            canvas.drawBitmap(barcodeBmp, bmpLeft, bmpTop, null)
        }
        y += barcodeBmp.height + 12f

        addCentered(barcodeValue, idPaint, 12f)
        addCentered("Tunjukkan barcode ini saat transaksi di kasir", metaPaint, 4f)

        val totalHeight = (y + padY).toInt().coerceAtLeast(420)
        val outBmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        canvas.drawColor(Color.WHITE)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(6f, 6f, width - 6f, totalHeight - 6f), 20f, 20f, cardBorder)
        drawOps.forEach { it(canvas) }
        barcodeBmp.recycle()
        return outBmp
    }

    fun shareCustomerBarcodeCard(
        context: Context,
        customer: Customer,
        settings: StoreSettings
    ): Boolean {
        return try {
            val bitmap = renderCustomerBarcodeCardBitmap(customer, settings)
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeId = customer.id.ifBlank { customer.name }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "pelanggan" }
            val file = File(sharedDir, "barcode_pelanggan_$safeId.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Barcode Pelanggan", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Bagikan Kartu Barcode Pelanggan")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun printCustomerBarcodeSystem(
        context: Context,
        customer: Customer,
        settings: StoreSettings
    ) {
        val barcodeValue = customer.id.ifBlank { customer.clientId ?: customer.name }
        val barcodeBmp = generateCode128Bitmap(barcodeValue, targetWidthPx = 560, heightPx = 160)
        val baos = ByteArrayOutputStream()
        barcodeBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        barcodeBmp.recycle()
        val base64Png = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { margin: 4mm; }
                body {
                  font-family: sans-serif;
                  color: #000;
                  width: 54mm;
                  max-width: 76mm;
                  margin: 0 auto;
                  text-align: center;
                }
                .store { font-size: 13px; font-weight: bold; }
                .sub { font-size: 10px; color: #333; margin-bottom: 6px; }
                .sep { border-top: 1px dashed #000; margin: 6px 0; }
                .name { font-size: 15px; font-weight: bold; margin: 4px 0 2px; }
                .meta { font-size: 11px; margin: 2px 0; }
                .barcode { width: 100%; height: auto; margin: 8px 0 4px; image-rendering: pixelated; }
                .code { font-family: monospace; font-size: 12px; font-weight: bold; letter-spacing: 1px; }
              </style>
            </head>
            <body>
              <div class="store">${TextUtils.htmlEncode(settings.storeName.ifBlank { "KasirPro POS" })}</div>
              <div class="sub">KARTU BARCODE PELANGGAN</div>
              <div class="sep"></div>
              <div class="name">${TextUtils.htmlEncode(customer.name)}</div>
              ${if (customer.phone.isNotBlank()) "<div class='meta'>HP: ${TextUtils.htmlEncode(customer.phone)}</div>" else ""}
              <div class="meta">Poin: ${customer.loyaltyPoints} poin</div>
              <img class="barcode" src="data:image/png;base64,$base64Png" />
              <div class="code">${TextUtils.htmlEncode(barcodeValue)}</div>
            </body>
            </html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Barcode_${barcodeValue.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
                val adapter = view.createPrintDocumentAdapter(jobName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(
                        PrintAttributes.MediaSize(
                            "THERMAL_58_80",
                            "Thermal 58mm/80mm",
                            2283,
                            11690
                        )
                    )
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, adapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
