package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.model.StoreSettings
import com.example.data.model.Supplier
import com.example.data.model.SupplierInvoice
import com.example.data.model.SupplierReturn
import com.example.data.model.Transaction
import java.io.File
import java.io.FileOutputStream

object ReceiptPrinter {

    fun shareReceipt(context: Context, tx: Transaction, settings: StoreSettings): Boolean {
        return try {
            val bitmap = renderReceiptBitmap(tx, settings)
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            // Keep cache tidy by trimming older temporary receipt images
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeName = tx.invoiceNumber.ifBlank { tx.id }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "transaksi" }
            val imageFile = File(sharedDir, "struk_$safeName.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Struk Transaksi", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Bagikan Gambar Struk")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(shareIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun copyReceiptToClipboard(context: Context, tx: Transaction, settings: StoreSettings) {
        val text = FormatUtils.buildWhatsAppReceiptText(tx, settings)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Struk KasirPro", text))
    }

    private fun renderReceiptBitmap(tx: Transaction, settings: StoreSettings): Bitmap {
        val width = 760
        val padX = 40f
        val padY = 42f
        val contentWidth = (width - padX * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 21f
            typeface = Typeface.DEFAULT
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 22f
            typeface = Typeface.DEFAULT
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 21f
            typeface = Typeface.MONOSPACE
        }
        val monoMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
            typeface = Typeface.MONOSPACE
        }
        val totalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 27f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val voidTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
            typeface = Typeface.DEFAULT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        val drawOps = mutableListOf<(Canvas) -> Unit>()
        var y = padY

        fun addCenteredBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addLeftBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addDivider(marginY: Float = 14f) {
            y += marginY
            val lineY = y
            drawOps.add { canvas ->
                canvas.drawLine(padX, lineY, width - padX, lineY, dashPaint)
            }
            y += marginY
        }

        fun addKeyValueRow(
            label: String,
            value: String,
            lPaint: TextPaint = bodyPaint,
            vPaint: TextPaint = monoPaint,
            spacingBottom: Float = 8f
        ) {
            val valWidth = vPaint.measureText(value)
            val maxLabelWidth = (contentWidth - valWidth - 16f).toInt().coerceAtLeast(120)
            val labelLayout = StaticLayout.Builder
                .obtain(label, 0, label.length, lPaint, maxLabelWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowHeight = maxOf(labelLayout.height.toFloat(), vPaint.textSize + 4f)
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                labelLayout.draw(canvas)
                canvas.restore()
                val baseY = top - vPaint.ascent()
                canvas.drawText(value, width - padX - valWidth, baseY, vPaint)
            }
            y += rowHeight + spacingBottom
        }

        // Header
        addCenteredBlock(settings.storeName.ifBlank { "KasirPro POS" }, titlePaint, 6f)
        if (settings.storeAddress.isNotBlank()) {
            addCenteredBlock(settings.storeAddress, subPaint, 4f)
        }
        if (settings.storePhone.isNotBlank()) {
            addCenteredBlock("Telp: ${settings.storePhone}", subPaint, 4f)
        }

        if (tx.status.equals("VOID", ignoreCase = true)) {
            y += 6f
            val voidText = "** TRANSAKSI VOID **\n${tx.voidReason}".trim()
            val layout = StaticLayout.Builder
                .obtain(voidText, 0, voidText.length, voidTextPaint, contentWidth - 24)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            val boxTop = y
            val boxBottom = boxTop + layout.height + 16f
            val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FEE2E2")
                style = Paint.Style.FILL
            }
            val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DC2626")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            drawOps.add { canvas ->
                val rect = RectF(padX, boxTop, width - padX, boxBottom)
                canvas.drawRoundRect(rect, 10f, 10f, boxBg)
                canvas.drawRoundRect(rect, 10f, 10f, boxBorder)
                canvas.save()
                canvas.translate(padX + 12f, boxTop + 8f)
                layout.draw(canvas)
                canvas.restore()
            }
            y = boxBottom + 6f
        }

        addDivider()

        // Metadata
        addKeyValueRow("No. Nota", tx.invoiceNumber.ifBlank { tx.id })
        addKeyValueRow("Tanggal", FormatUtils.formatDateTimeDisplay(tx.createdAt))
        addKeyValueRow("Kasir", tx.cashierName.ifBlank { "-" })
        if (tx.customerName.isNotBlank()) {
            addKeyValueRow("Pelanggan", tx.customerName)
        }

        addDivider()

        // Items
        tx.items.forEach { item ->
            addLeftBlock(item.productName, bodyBoldPaint, 3f)
            addKeyValueRow(
                label = "${item.qty} x ${FormatUtils.formatRupiah(item.price)}",
                value = FormatUtils.formatRupiah(item.subtotal),
                lPaint = monoMutedPaint,
                vPaint = monoPaint,
                spacingBottom = 10f
            )
        }

        addDivider()

        // Totals
        addKeyValueRow("Subtotal", FormatUtils.formatRupiah(tx.subtotal))
        if (tx.discountAmount > 0.0) {
            addKeyValueRow("Diskon", "-${FormatUtils.formatRupiah(tx.discountAmount)}")
        }
        if (tx.taxAmount > 0.0) {
            addKeyValueRow("Pajak", FormatUtils.formatRupiah(tx.taxAmount))
        }
        if (tx.redeemDiscountAmount > 0.0 || (tx.customerPointsRedeemed ?: 0) > 0) {
            addKeyValueRow(
                label = "Redeem Poin (${tx.customerPointsRedeemed ?: 0} poin)",
                value = "-${FormatUtils.formatRupiah(tx.redeemDiscountAmount)}"
            )
        }
        y += 4f
        addKeyValueRow(
            label = "GRAND TOTAL",
            value = FormatUtils.formatRupiah(tx.grandTotal),
            lPaint = totalLabelPaint,
            vPaint = totalValuePaint,
            spacingBottom = 10f
        )
        addKeyValueRow("Bayar (${tx.paymentMethod})", FormatUtils.formatRupiah(tx.amountPaid))
        addKeyValueRow("Kembalian", FormatUtils.formatRupiah(tx.changeAmount))

        if (tx.hasCustomerPoints()) {
            addDivider(10f)
            addKeyValueRow("Jumlah Poin", "${tx.customerPointsBefore ?: 0} poin")
            if ((tx.customerPointsRedeemed ?: 0) > 0 || tx.redeemDiscountAmount > 0.0) {
                addKeyValueRow("Poin Di-redeem", "-${tx.customerPointsRedeemed ?: 0} poin")
                addKeyValueRow("Potongan Redeem", "-${FormatUtils.formatRupiah(tx.redeemDiscountAmount)}")
            }
            addKeyValueRow(
                label = "Ketambahan Poin",
                value = "+${tx.customerPointsEarned ?: 0} poin",
                vPaint = totalValuePaint.let {
                    TextPaint(it).apply { textSize = 21f }
                }
            )
            addKeyValueRow(
                label = "Poin Akhir",
                value = "${tx.customerPointsAfter ?: 0} poin",
                lPaint = bodyBoldPaint,
                vPaint = totalValuePaint.let {
                    TextPaint(it).apply { textSize = 22f }
                }
            )
        }

        if (tx.notes.isNotBlank()) {
            addDivider(10f)
            addLeftBlock("Catatan: ${tx.notes}", subPaint, 4f)
        }

        addDivider()
        addCenteredBlock(
            settings.receiptFooter.ifBlank { "Terima kasih atas kunjungan Anda!" },
            footerPaint,
            8f
        )

        val totalHeight = (y + padY).toInt().coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        // Subtle outer border for neat sharing preview
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(1.5f, 1.5f, width - 1.5f, totalHeight - 1.5f, borderPaint)

        drawOps.forEach { it(canvas) }
        return bitmap
    }

    fun printThermalReceipt(context: Context, tx: Transaction, settings: StoreSettings) {
        val html = buildThermalHtml(tx, settings)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Struk_${tx.invoiceNumber.ifBlank { tx.id }}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(
                        PrintAttributes.MediaSize(
                            "THERMAL_58_80",
                            "Thermal 58mm/80mm",
                            2283, // ~58mm in mils
                            11690
                        )
                    )
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun escapeHtml(raw: String): String = TextUtils.htmlEncode(raw)

    private fun buildThermalHtml(tx: Transaction, settings: StoreSettings): String {
        val itemsRows = buildString {
            tx.items.forEach { item ->
                append(
                    """
                    <div class="item">
                      <div class="item-name">${escapeHtml(item.productName)}</div>
                      <div class="row">
                        <span>${item.qty} x ${escapeHtml(FormatUtils.formatRupiah(item.price))}</span>
                        <span>${escapeHtml(FormatUtils.formatRupiah(item.subtotal))}</span>
                      </div>
                    </div>
                    """.trimIndent()
                )
            }
        }

        val discountRow = if (tx.discountAmount > 0.0) {
            """<div class="row"><span>Diskon</span><span>-${escapeHtml(FormatUtils.formatRupiah(tx.discountAmount))}</span></div>"""
        } else ""

        val taxRow = if (tx.taxAmount > 0.0) {
            """<div class="row"><span>Pajak</span><span>${escapeHtml(FormatUtils.formatRupiah(tx.taxAmount))}</span></div>"""
        } else ""

        val redeemRow = if (tx.redeemDiscountAmount > 0.0 || (tx.customerPointsRedeemed ?: 0) > 0) {
            """<div class="row"><span>Redeem Poin (${tx.customerPointsRedeemed ?: 0}p)</span><span>-${escapeHtml(FormatUtils.formatRupiah(tx.redeemDiscountAmount))}</span></div>"""
        } else ""

        val customerRow = if (tx.customerName.isNotBlank()) {
            """<div class="row"><span>Pelanggan</span><span>${escapeHtml(tx.customerName)}</span></div>"""
        } else ""

        val voidBanner = if (tx.status.equals("VOID", ignoreCase = true)) {
            """<div class="void-box">** TRANSAKSI VOID **<br/>${escapeHtml(tx.voidReason)}</div>"""
        } else ""

        val redeemPointRows = if ((tx.customerPointsRedeemed ?: 0) > 0 || tx.redeemDiscountAmount > 0.0) {
            """
            <div class="row"><span>Poin Di-redeem</span><span>-${tx.customerPointsRedeemed ?: 0} poin</span></div>
            <div class="row"><span>Potongan Redeem</span><span>-${escapeHtml(FormatUtils.formatRupiah(tx.redeemDiscountAmount))}</span></div>
            """.trimIndent()
        } else ""

        val customerPointsHtml = if (tx.hasCustomerPoints()) {
            """
            <div class="sep"></div>
            <div class="row"><span>Jumlah Poin</span><span>${tx.customerPointsBefore ?: 0} poin</span></div>
            $redeemPointRows
            <div class="row"><span>Ketambahan Poin</span><span>+${tx.customerPointsEarned ?: 0} poin</span></div>
            <div class="row bold"><span>Poin Akhir</span><span>${tx.customerPointsAfter ?: 0} poin</span></div>
            """.trimIndent()
        } else ""

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { margin: 4mm; }
                body {
                  font-family: monospace;
                  font-size: 11px;
                  color: #000;
                  width: 54mm;
                  max-width: 76mm;
                  margin: 0 auto;
                }
                .center { text-align: center; }
                .bold { font-weight: bold; }
                .title { font-size: 14px; font-weight: bold; margin-bottom: 2px; }
                .sep { border-top: 1px dashed #000; margin: 6px 0; }
                .row { display: flex; justify-content: space-between; margin: 2px 0; gap: 6px; }
                .item { margin: 4px 0; }
                .item-name { font-weight: bold; }
                .grand { font-size: 13px; font-weight: bold; margin: 4px 0; }
                .void-box { border: 1px solid #000; text-align: center; padding: 3px; font-weight: bold; margin: 4px 0; }
              </style>
            </head>
            <body>
              <div class="center">
                <div class="title">${escapeHtml(settings.storeName.ifBlank { "KasirPro POS" })}</div>
                ${if (settings.storeAddress.isNotBlank()) "<div>${escapeHtml(settings.storeAddress)}</div>" else ""}
                ${if (settings.storePhone.isNotBlank()) "<div>Telp: ${escapeHtml(settings.storePhone)}</div>" else ""}
              </div>
              <div class="sep"></div>
              <div class="row"><span>Nota</span><span>${escapeHtml(tx.invoiceNumber.ifBlank { tx.id })}</span></div>
              <div class="row"><span>Tgl</span><span>${escapeHtml(FormatUtils.formatDateTimeDisplay(tx.createdAt))}</span></div>
              <div class="row"><span>Kasir</span><span>${escapeHtml(tx.cashierName.ifBlank { "-" })}</span></div>
              $customerRow
              $voidBanner
              <div class="sep"></div>
              $itemsRows
              <div class="sep"></div>
              <div class="row"><span>Subtotal</span><span>${escapeHtml(FormatUtils.formatRupiah(tx.subtotal))}</span></div>
              $discountRow
              $taxRow
              $redeemRow
              <div class="row grand"><span>TOTAL</span><span>${escapeHtml(FormatUtils.formatRupiah(tx.grandTotal))}</span></div>
              <div class="row"><span>Bayar (${escapeHtml(tx.paymentMethod)})</span><span>${escapeHtml(FormatUtils.formatRupiah(tx.amountPaid))}</span></div>
              <div class="row"><span>Kembali</span><span>${escapeHtml(FormatUtils.formatRupiah(tx.changeAmount))}</span></div>
              $customerPointsHtml
              ${if (tx.notes.isNotBlank()) "<div class='sep'></div><div>Cat: ${escapeHtml(tx.notes)}</div>" else ""}
              <div class="sep"></div>
              <div class="center">${escapeHtml(settings.receiptFooter.ifBlank { "Terima kasih!" })}</div>
            </body>
            </html>
        """.trimIndent()
    }

    // ==================== SUPPLIER INVOICE SHARE & PRINT (THERMAL + A4) ====================

    fun shareSupplierInvoice(
        context: Context,
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Boolean {
        return try {
            val bitmap = renderSupplierInvoiceBitmap(invoice, settings, supplier)
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeName = invoice.invoiceNumber.ifBlank { invoice.id }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "faktur_supplier" }
            val imageFile = File(sharedDir, "faktur_$safeName.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Bukti Terima Faktur ${invoice.invoiceNumber.ifBlank { invoice.id }}")
                clipData = ClipData.newRawUri("Bukti Faktur Pembelian", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Bagikan Bukti Faktur Pembelian")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(shareIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun printThermalSupplierInvoice(
        context: Context,
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier? = null
    ) {
        val html = buildThermalSupplierInvoiceHtml(invoice, settings, supplier)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Faktur_Termal_${invoice.invoiceNumber.ifBlank { invoice.id }}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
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
                printManager.print(jobName, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun printA4SupplierInvoice(
        context: Context,
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier? = null
    ) {
        val html = buildA4SupplierInvoiceHtml(invoice, settings, supplier)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Faktur_A4_${invoice.invoiceNumber.ifBlank { invoice.id }}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun shareA4SupplierInvoicePdf(
        context: Context,
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Boolean {
        return try {
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeName = invoice.invoiceNumber.ifBlank { invoice.id }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "faktur_supplier" }
            val pdfFile = File(sharedDir, "Faktur_A4_$safeName.pdf")
            renderA4SupplierInvoicePdf(invoice, settings, supplier, pdfFile)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Detail Faktur Pembelian ${invoice.invoiceNumber.ifBlank { invoice.id }}"
                )
                clipData = ClipData.newRawUri("Detail Faktur Pembelian A4", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Bagikan PDF A4 Faktur Pembelian")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(shareIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun renderA4SupplierInvoicePdf(
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier?,
        outputFile: File
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 36f
        val topY = 36f
        val bottomLimit = pageHeight - 44f
        val contentWidth = pageWidth - marginX * 2

        val emeraldDark = Color.parseColor("#065F46")
        val slateDark = Color.parseColor("#0F172A")
        val slateText = Color.parseColor("#1E293B")
        val slateMuted = Color.parseColor("#475569")
        val borderLight = Color.parseColor("#CBD5E1")
        val rowAltBg = Color.parseColor("#F8FAFC")
        val totalBg = Color.parseColor("#ECFDF5")
        val noteBg = Color.parseColor("#FFFBEB")

        val storeTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 9f
        }
        val boxTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 9f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
        }
        val monoBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalMonoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
        }

        val headerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            strokeWidth = 1.6f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val signLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            strokeWidth = 0.9f
        }
        val fillHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldDark
            style = Paint.Style.FILL
        }
        val fillBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rowAltBg
            style = Paint.Style.FILL
        }
        val fillTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = totalBg
            style = Paint.Style.FILL
        }
        val fillNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = noteBg
            style = Paint.Style.FILL
        }

        val storeName = settings.storeName.ifBlank { "KasirPro POS" }
        val printedAt = FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())
        val invoiceNoDisplay = invoice.invoiceNumber.ifBlank { invoice.id }
        val invoiceDateDisplay = FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt })

        val colWidths = floatArrayOf(26f, 68f, 169f, 44f, 46f, 82f, 88f) // sum = 523f == contentWidth
        val colLefts = FloatArray(colWidths.size).apply {
            var x = marginX
            for (i in indices) {
                this[i] = x
                x += colWidths[i]
            }
        }

        val pdf = PdfDocument()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = topY

        fun drawRightText(c: Canvas, text: String, rightX: Float, baselineY: Float, paint: TextPaint) {
            val w = paint.measureText(text)
            c.drawText(text, rightX - w, baselineY, paint)
        }

        fun drawCenterText(c: Canvas, text: String, centerX: Float, baselineY: Float, paint: TextPaint) {
            val w = paint.measureText(text)
            c.drawText(text, centerX - w / 2f, baselineY, paint)
        }

        fun finishCurrentPage() {
            val activePage = page ?: return
            val activeCanvas = canvas ?: return
            activeCanvas.drawLine(marginX, pageHeight - 32f, pageWidth - marginX, pageHeight - 32f, borderPaint)
            activeCanvas.drawText(
                "$storeName • Bukti Penerimaan Barang Sah",
                marginX,
                pageHeight - 18f,
                footerPaint
            )
            drawRightText(
                activeCanvas,
                "Hal. $pageNum • Dicetak: $printedAt",
                pageWidth - marginX,
                pageHeight - 18f,
                footerPaint
            )
            pdf.finishPage(activePage)
            page = null
            canvas = null
        }

        fun startNewPage() {
            finishCurrentPage()
            pageNum++
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = pdf.startPage(info)
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = topY
        }

        fun drawTableHeader() {
            val c = canvas ?: return
            val rowH = 22f
            c.drawRect(marginX, y, marginX + contentWidth, y + rowH, fillHeaderPaint)
            val headers = arrayOf("No", "SKU", "Nama Barang", "Qty", "Satuan", "HPP Satuan", "Subtotal")
            val baseY = y + 14.5f
            for (i in headers.indices) {
                val left = colLefts[i]
                val w = colWidths[i]
                when (i) {
                    0, 4 -> drawCenterText(c, headers[i], left + w / 2f, baseY, thPaint)
                    3, 5, 6 -> drawRightText(c, headers[i], left + w - 5f, baseY, thPaint)
                    else -> c.drawText(headers[i], left + 5f, baseY, thPaint)
                }
            }
            y += rowH
        }

        fun ensureSpace(neededHeight: Float, repeatTableHeader: Boolean = false) {
            if (y + neededHeight > bottomLimit) {
                startNewPage()
                if (repeatTableHeader) {
                    drawTableHeader()
                }
            }
        }

        startNewPage()
        val firstCanvas = canvas!!

        // Header left: store details
        var leftHeaderY = y + 13f
        firstCanvas.drawText(storeName, marginX, leftHeaderY, storeTitlePaint)
        leftHeaderY += 13f
        if (settings.storeAddress.isNotBlank()) {
            val addrLayout = StaticLayout.Builder
                .obtain(settings.storeAddress, 0, settings.storeAddress.length, mutedPaint, 240)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            firstCanvas.save()
            firstCanvas.translate(marginX, leftHeaderY - 8f)
            addrLayout.draw(firstCanvas)
            firstCanvas.restore()
            leftHeaderY += addrLayout.height + 2f
        }
        if (settings.storePhone.isNotBlank()) {
            firstCanvas.drawText("Telp: ${settings.storePhone}", marginX, leftHeaderY, mutedPaint)
            leftHeaderY += 12f
        }

        // Header right: document title
        var rightHeaderY = y + 12f
        drawRightText(firstCanvas, "LAPORAN DETAIL FAKTUR PEMBELIAN", pageWidth - marginX, rightHeaderY, docTitlePaint)
        rightHeaderY += 13f
        drawRightText(firstCanvas, "Bukti Penerimaan Barang Supplier", pageWidth - marginX, rightHeaderY, docSubPaint)
        rightHeaderY += 13f
        drawRightText(firstCanvas, "No. Faktur: $invoiceNoDisplay", pageWidth - marginX, rightHeaderY, bodyBoldPaint)
        rightHeaderY += 10f

        y = maxOf(leftHeaderY, rightHeaderY) + 4f
        firstCanvas.drawLine(marginX, y, pageWidth - marginX, y, headerLinePaint)
        y += 14f

        // Metadata 2 boxes
        val boxGap = 12f
        val boxWidth = (contentWidth - boxGap) / 2f
        val leftBoxX = marginX
        val rightBoxX = marginX + boxWidth + boxGap

        val supplierAddress = supplier?.address?.ifBlank { "-" } ?: "-"
        val addrWrapped = StaticLayout.Builder
            .obtain(supplierAddress, 0, supplierAddress.length, bodyBoldPaint, (boxWidth - 95f).toInt().coerceAtLeast(80))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        val leftBoxH = 66f + (addrWrapped.height - 11f).coerceAtLeast(0f)
        val expenseInfo = if (invoice.recordAsExpense) {
            "Pengeluaran (${invoice.expenseId})"
        } else {
            "Arsip Pembelian"
        }
        val rightBoxH = 82f
        val metaBoxH = maxOf(leftBoxH, rightBoxH)

        val leftRect = RectF(leftBoxX, y, leftBoxX + boxWidth, y + metaBoxH)
        val rightRect = RectF(rightBoxX, y, rightBoxX + boxWidth, y + metaBoxH)
        firstCanvas.drawRoundRect(leftRect, 5f, 5f, fillBoxPaint)
        firstCanvas.drawRoundRect(leftRect, 5f, 5f, borderPaint)
        firstCanvas.drawRoundRect(rightRect, 5f, 5f, fillBoxPaint)
        firstCanvas.drawRoundRect(rightRect, 5f, 5f, borderPaint)

        // Left box content
        firstCanvas.drawText("INFORMASI SUPPLIER", leftBoxX + 10f, y + 15f, boxTitlePaint)
        firstCanvas.drawLine(leftBoxX + 10f, y + 19f, leftBoxX + boxWidth - 10f, y + 19f, borderPaint)
        firstCanvas.drawText("Nama", leftBoxX + 10f, y + 32f, mutedPaint)
        drawRightText(firstCanvas, invoice.supplierName.ifBlank { invoice.supplierId }, leftBoxX + boxWidth - 10f, y + 32f, bodyBoldPaint)
        firstCanvas.drawText("Telepon", leftBoxX + 10f, y + 46f, mutedPaint)
        drawRightText(firstCanvas, supplier?.phone?.ifBlank { "-" } ?: "-", leftBoxX + boxWidth - 10f, y + 46f, bodyPaint)
        firstCanvas.drawText("Alamat", leftBoxX + 10f, y + 60f, mutedPaint)
        firstCanvas.save()
        firstCanvas.translate(leftBoxX + 65f, y + 51f)
        addrWrapped.draw(firstCanvas)
        firstCanvas.restore()

        // Right box content
        firstCanvas.drawText("INFORMASI FAKTUR", rightBoxX + 10f, y + 15f, boxTitlePaint)
        firstCanvas.drawLine(rightBoxX + 10f, y + 19f, rightBoxX + boxWidth - 10f, y + 19f, borderPaint)
        firstCanvas.drawText("ID Sistem", rightBoxX + 10f, y + 32f, mutedPaint)
        drawRightText(firstCanvas, invoice.id, rightBoxX + boxWidth - 10f, y + 32f, monoBoldPaint)
        firstCanvas.drawText("Tgl Faktur", rightBoxX + 10f, y + 46f, mutedPaint)
        drawRightText(firstCanvas, invoiceDateDisplay, rightBoxX + boxWidth - 10f, y + 46f, bodyBoldPaint)
        firstCanvas.drawText("Penerima", rightBoxX + 10f, y + 60f, mutedPaint)
        drawRightText(firstCanvas, invoice.createdBy.ifBlank { "-" }, rightBoxX + boxWidth - 10f, y + 60f, bodyPaint)
        firstCanvas.drawText("Biaya", rightBoxX + 10f, y + 74f, mutedPaint)
        drawRightText(firstCanvas, expenseInfo, rightBoxX + boxWidth - 10f, y + 74f, bodyPaint)

        y += metaBoxH + 14f

        // Items Table
        drawTableHeader()
        invoice.items.forEachIndexed { idx, item ->
            val nameLayout = StaticLayout.Builder
                .obtain(item.productName, 0, item.productName.length, bodyPaint, (colWidths[2] - 10f).toInt().coerceAtLeast(60))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val skuText = item.sku.ifBlank { "-" }
            val skuLayout = StaticLayout.Builder
                .obtain(skuText, 0, skuText.length, monoPaint, (colWidths[1] - 8f).toInt().coerceAtLeast(36))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowH = maxOf(20f, maxOf(nameLayout.height, skuLayout.height) + 10f)
            ensureSpace(rowH, repeatTableHeader = true)

            val activeCanvas = canvas!!
            if (idx % 2 == 1) {
                activeCanvas.drawRect(marginX, y, marginX + contentWidth, y + rowH, fillBoxPaint)
            }
            activeCanvas.drawRect(marginX, y, marginX + contentWidth, y + rowH, borderPaint)
            for (cIdx in 1 until colLefts.size) {
                activeCanvas.drawLine(colLefts[cIdx], y, colLefts[cIdx], y + rowH, borderPaint)
            }

            val baselineY = y + 13.5f
            drawCenterText(activeCanvas, "${idx + 1}", colLefts[0] + colWidths[0] / 2f, baselineY, bodyPaint)
            activeCanvas.save()
            activeCanvas.translate(colLefts[1] + 4f, y + 5f)
            skuLayout.draw(activeCanvas)
            activeCanvas.restore()

            activeCanvas.save()
            activeCanvas.translate(colLefts[2] + 5f, y + 5f)
            nameLayout.draw(activeCanvas)
            activeCanvas.restore()

            drawRightText(activeCanvas, "+${item.qty}", colLefts[3] + colWidths[3] - 5f, baselineY, bodyBoldPaint)
            drawCenterText(activeCanvas, item.unit.ifBlank { "pcs" }, colLefts[4] + colWidths[4] / 2f, baselineY, bodyPaint)
            drawRightText(activeCanvas, FormatUtils.formatRupiah(item.costPrice), colLefts[5] + colWidths[5] - 5f, baselineY, monoPaint)
            drawRightText(activeCanvas, FormatUtils.formatRupiah(item.subtotal), colLefts[6] + colWidths[6] - 5f, baselineY, monoBoldPaint)

            y += rowH
        }

        // Grand Total Row
        val totalRowH = 24f
        ensureSpace(totalRowH, repeatTableHeader = true)
        val totalCanvas = canvas!!
        totalCanvas.drawRect(marginX, y, marginX + contentWidth, y + totalRowH, fillTotalPaint)
        totalCanvas.drawRect(marginX, y, marginX + contentWidth, y + totalRowH, borderPaint)
        totalCanvas.drawLine(marginX, y, marginX + contentWidth, y, headerLinePaint)
        val totalBaseY = y + 15.5f
        drawRightText(totalCanvas, "TOTAL (${invoice.items.size} SKU)", colLefts[3] - 6f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, "+${invoice.totalQty}", colLefts[3] + colWidths[3] - 5f, totalBaseY, totalPaint)
        drawCenterText(totalCanvas, "unit", colLefts[4] + colWidths[4] / 2f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, "GRAND TOTAL", colLefts[5] + colWidths[5] - 5f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, FormatUtils.formatRupiah(invoice.totalAmount), colLefts[6] + colWidths[6] - 5f, totalBaseY, totalMonoPaint)
        y += totalRowH + 12f

        // Notes Box
        if (invoice.notes.isNotBlank()) {
            val noteText = "Catatan Faktur: ${invoice.notes}"
            val noteLayout = StaticLayout.Builder
                .obtain(noteText, 0, noteText.length, bodyPaint, (contentWidth - 20f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val noteH = noteLayout.height + 14f
            ensureSpace(noteH + 10f)
            val noteCanvas = canvas!!
            val noteRect = RectF(marginX, y, marginX + contentWidth, y + noteH)
            noteCanvas.drawRoundRect(noteRect, 5f, 5f, fillNotePaint)
            noteCanvas.drawRoundRect(noteRect, 5f, 5f, borderPaint)
            noteCanvas.save()
            noteCanvas.translate(marginX + 10f, y + 7f)
            noteLayout.draw(noteCanvas)
            noteCanvas.restore()
            y += noteH + 14f
        }

        // Signature Section
        val signBlockH = 92f
        ensureSpace(signBlockH)
        val signCanvas = canvas!!
        val leftSignCenter = marginX + contentWidth * 0.25f
        val rightSignCenter = marginX + contentWidth * 0.75f
        drawCenterText(signCanvas, "Diserahkan Oleh (Supplier / Kurir),", leftSignCenter, y + 12f, bodyPaint)
        drawCenterText(signCanvas, "Diterima Dalam Kondisi Baik Oleh,", rightSignCenter, y + 12f, bodyPaint)

        val lineY = y + 66f
        signCanvas.drawLine(leftSignCenter - 85f, lineY, leftSignCenter + 85f, lineY, signLinePaint)
        signCanvas.drawLine(rightSignCenter - 85f, lineY, rightSignCenter + 85f, lineY, signLinePaint)

        drawCenterText(signCanvas, invoice.supplierName.ifBlank { "Supplier" }, leftSignCenter, lineY + 13f, mutedPaint)
        drawCenterText(signCanvas, invoice.createdBy.ifBlank { storeName }, rightSignCenter, lineY + 13f, mutedPaint)

        finishCurrentPage()
        FileOutputStream(outputFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
    }

    private fun renderSupplierInvoiceBitmap(
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier?
    ): Bitmap {
        val width = 800
        val padX = 40f
        val padY = 42f
        val contentWidth = (width - padX * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 21f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 22f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 21f
            typeface = Typeface.MONOSPACE
        }
        val monoMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
            typeface = Typeface.MONOSPACE
        }
        val totalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 27f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        val drawOps = mutableListOf<(Canvas) -> Unit>()
        var y = padY

        fun addCenteredBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addLeftBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addDivider(marginY: Float = 14f) {
            y += marginY
            val lineY = y
            drawOps.add { canvas ->
                canvas.drawLine(padX, lineY, width - padX, lineY, dashPaint)
            }
            y += marginY
        }

        fun addKeyValueRow(
            label: String,
            value: String,
            lPaint: TextPaint = bodyPaint,
            vPaint: TextPaint = monoPaint,
            spacingBottom: Float = 8f
        ) {
            val valWidth = vPaint.measureText(value)
            val maxLabelWidth = (contentWidth - valWidth - 16f).toInt().coerceAtLeast(120)
            val labelLayout = StaticLayout.Builder
                .obtain(label, 0, label.length, lPaint, maxLabelWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowHeight = maxOf(labelLayout.height.toFloat(), vPaint.textSize + 4f)
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                labelLayout.draw(canvas)
                canvas.restore()
                val baseY = top - vPaint.ascent()
                canvas.drawText(value, width - padX - valWidth, baseY, vPaint)
            }
            y += rowHeight + spacingBottom
        }

        addCenteredBlock(settings.storeName.ifBlank { "KasirPro POS" }, titlePaint, 6f)
        if (settings.storeAddress.isNotBlank()) {
            addCenteredBlock(settings.storeAddress, subPaint, 4f)
        }
        if (settings.storePhone.isNotBlank()) {
            addCenteredBlock("Telp: ${settings.storePhone}", subPaint, 6f)
        }
        addCenteredBlock("BUKTI PENERIMAAN FAKTUR PEMBELIAN", badgePaint, 4f)

        addDivider()

        addKeyValueRow("No. Faktur", invoice.invoiceNumber.ifBlank { invoice.id })
        addKeyValueRow("ID Dokumen", invoice.id)
        addKeyValueRow("Tanggal Faktur", FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }))
        addKeyValueRow("Supplier", invoice.supplierName.ifBlank { invoice.supplierId }, vPaint = bodyBoldPaint)
        if (supplier != null && supplier.phone.isNotBlank()) {
            addKeyValueRow("Telp Supplier", supplier.phone)
        }
        if (supplier != null && supplier.address.isNotBlank()) {
            addKeyValueRow("Alamat Supplier", supplier.address, vPaint = subPaint)
        }
        addKeyValueRow("Diterima Oleh", invoice.createdBy.ifBlank { "-" })

        addDivider()

        invoice.items.forEach { item ->
            val skuPrefix = if (item.sku.isNotBlank()) "[${item.sku}] " else ""
            addLeftBlock("$skuPrefix${item.productName}", bodyBoldPaint, 3f)
            addKeyValueRow(
                label = "+${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}",
                value = FormatUtils.formatRupiah(item.subtotal),
                lPaint = monoMutedPaint,
                vPaint = monoPaint,
                spacingBottom = 10f
            )
        }

        addDivider()

        addKeyValueRow("Jumlah SKU", "${invoice.items.size} SKU")
        addKeyValueRow("Total Qty Diterima", "+${invoice.totalQty} unit")
        y += 4f
        addKeyValueRow(
            label = "TOTAL FAKTUR",
            value = FormatUtils.formatRupiah(invoice.totalAmount),
            lPaint = totalLabelPaint,
            vPaint = totalValuePaint,
            spacingBottom = 10f
        )

        if (invoice.notes.isNotBlank()) {
            addDivider(10f)
            addLeftBlock("Catatan: ${invoice.notes}", subPaint, 4f)
        }

        addDivider()
        addCenteredBlock("Barang telah diterima dengan baik dan sesuai faktur.", footerPaint, 6f)
        addCenteredBlock(
            "Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}",
            footerPaint,
            6f
        )

        val totalHeight = (y + padY).toInt().coerceAtLeast(360)
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(1.5f, 1.5f, width - 1.5f, totalHeight - 1.5f, borderPaint)

        drawOps.forEach { it(canvas) }
        return bitmap
    }

    private fun buildThermalSupplierInvoiceHtml(
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier?
    ): String {
        val itemsRows = buildString {
            invoice.items.forEach { item ->
                append(
                    """
                    <div class="item">
                      <div class="item-name">${escapeHtml(item.productName)}</div>
                      <div class="row">
                        <span>+${item.qty} ${escapeHtml(item.unit)} x ${escapeHtml(FormatUtils.formatRupiah(item.costPrice))}</span>
                        <span>${escapeHtml(FormatUtils.formatRupiah(item.subtotal))}</span>
                      </div>
                    </div>
                    """.trimIndent()
                )
            }
        }

        val supplierPhoneRow = if (supplier != null && supplier.phone.isNotBlank()) {
            """<div class="row"><span>Telp Sup</span><span>${escapeHtml(supplier.phone)}</span></div>"""
        } else ""

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { margin: 4mm; }
                body {
                  font-family: monospace;
                  font-size: 11px;
                  color: #000;
                  width: 54mm;
                  max-width: 76mm;
                  margin: 0 auto;
                }
                .center { text-align: center; }
                .bold { font-weight: bold; }
                .title { font-size: 14px; font-weight: bold; margin-bottom: 2px; }
                .sep { border-top: 1px dashed #000; margin: 6px 0; }
                .row { display: flex; justify-content: space-between; margin: 2px 0; gap: 6px; }
                .item { margin: 4px 0; }
                .item-name { font-weight: bold; }
                .grand { font-size: 13px; font-weight: bold; margin: 4px 0; }
              </style>
            </head>
            <body>
              <div class="center">
                <div class="title">${escapeHtml(settings.storeName.ifBlank { "KasirPro POS" })}</div>
                ${if (settings.storeAddress.isNotBlank()) "<div>${escapeHtml(settings.storeAddress)}</div>" else ""}
                ${if (settings.storePhone.isNotBlank()) "<div>Telp: ${escapeHtml(settings.storePhone)}</div>" else ""}
                <div class="bold" style="margin-top:4px;">BUKTI TERIMA FAKTUR</div>
              </div>
              <div class="sep"></div>
              <div class="row"><span>No.Faktur</span><span>${escapeHtml(invoice.invoiceNumber.ifBlank { invoice.id })}</span></div>
              <div class="row"><span>ID Doc</span><span>${escapeHtml(invoice.id)}</span></div>
              <div class="row"><span>Tgl</span><span>${escapeHtml(FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }))}</span></div>
              <div class="row"><span>Supplier</span><span>${escapeHtml(invoice.supplierName.ifBlank { invoice.supplierId })}</span></div>
              $supplierPhoneRow
              <div class="row"><span>Penerima</span><span>${escapeHtml(invoice.createdBy.ifBlank { "-" })}</span></div>
              <div class="sep"></div>
              $itemsRows
              <div class="sep"></div>
              <div class="row"><span>Jumlah SKU</span><span>${invoice.items.size} SKU</span></div>
              <div class="row"><span>Total Qty</span><span>+${invoice.totalQty} unit</span></div>
              <div class="row grand"><span>TOTAL</span><span>${escapeHtml(FormatUtils.formatRupiah(invoice.totalAmount))}</span></div>
              ${if (invoice.notes.isNotBlank()) "<div class='sep'></div><div>Cat: ${escapeHtml(invoice.notes)}</div>" else ""}
              <div class="sep"></div>
              <div class="center">Barang telah diterima dengan baik.</div>
              <div class="center">Dicetak: ${escapeHtml(FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString()))}</div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildA4SupplierInvoiceHtml(
        invoice: SupplierInvoice,
        settings: StoreSettings,
        supplier: Supplier?
    ): String {
        val storeName = settings.storeName.ifBlank { "KasirPro POS" }
        val tableRows = buildString {
            invoice.items.forEachIndexed { idx, item ->
                val bg = if (idx % 2 == 1) "#F8FAFC" else "#FFFFFF"
                append(
                    """
                    <tr style="background:$bg;">
                      <td class="center">${idx + 1}</td>
                      <td class="mono">${escapeHtml(item.sku.ifBlank { "-" })}</td>
                      <td>${escapeHtml(item.productName)}</td>
                      <td class="right bold">+${item.qty}</td>
                      <td class="center">${escapeHtml(item.unit.ifBlank { "pcs" })}</td>
                      <td class="right mono">${escapeHtml(FormatUtils.formatRupiah(item.costPrice))}</td>
                      <td class="right mono bold">${escapeHtml(FormatUtils.formatRupiah(item.subtotal))}</td>
                    </tr>
                    """.trimIndent()
                )
            }
        }
        val printedAt = FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())
        val expenseInfo = if (invoice.recordAsExpense) {
            "Tercatat ke Pengeluaran (${escapeHtml(invoice.expenseId)})"
        } else {
            "Arsip Pembelian"
        }

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { size: A4 portrait; margin: 14mm; }
                * { box-sizing: border-box; }
                body {
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif;
                  font-size: 12px;
                  color: #0F172A;
                  margin: 0;
                  padding: 0;
                }
                .header {
                  display: flex;
                  justify-content: space-between;
                  align-items: flex-start;
                  border-bottom: 2px solid #065F46;
                  padding-bottom: 12px;
                  margin-bottom: 16px;
                }
                .store-title { font-size: 18px; font-weight: 700; color: #065F46; margin: 0 0 4px 0; }
                .muted { color: #475569; font-size: 11px; line-height: 1.45; }
                .doc-badge {
                  text-align: right;
                }
                .doc-title {
                  font-size: 14px;
                  font-weight: 700;
                  color: #0F172A;
                  text-transform: uppercase;
                  letter-spacing: 0.4px;
                }
                .doc-sub { font-size: 11px; color: #065F46; font-weight: 600; margin-top: 2px; }
                .meta-grid {
                  display: flex;
                  gap: 14px;
                  margin-bottom: 16px;
                }
                .meta-box {
                  flex: 1;
                  border: 1px solid #CBD5E1;
                  border-radius: 6px;
                  padding: 10px 12px;
                  background: #F8FAFC;
                }
                .meta-box h4 {
                  margin: 0 0 6px 0;
                  font-size: 11px;
                  text-transform: uppercase;
                  color: #065F46;
                  border-bottom: 1px solid #E2E8F0;
                  padding-bottom: 4px;
                }
                .meta-row {
                  display: flex;
                  justify-content: space-between;
                  gap: 8px;
                  margin: 3px 0;
                  font-size: 11.5px;
                }
                .meta-label { color: #475569; }
                .meta-val { font-weight: 600; text-align: right; }
                table {
                  width: 100%;
                  border-collapse: collapse;
                  margin-bottom: 14px;
                }
                th {
                  background: #065F46;
                  color: #FFFFFF;
                  padding: 8px 6px;
                  font-size: 11px;
                  text-align: left;
                  border: 1px solid #065F46;
                }
                td {
                  padding: 7px 6px;
                  border: 1px solid #CBD5E1;
                  font-size: 11.5px;
                  vertical-align: middle;
                }
                .center { text-align: center; }
                .right { text-align: right; }
                .bold { font-weight: 700; }
                .mono { font-family: monospace; }
                .total-row td {
                  background: #ECFDF5;
                  font-weight: 700;
                  font-size: 12.5px;
                  color: #065F46;
                  border-top: 2px solid #065F46;
                }
                .notes-box {
                  border: 1px solid #CBD5E1;
                  border-radius: 6px;
                  padding: 8px 12px;
                  background: #FFFBEB;
                  margin-bottom: 24px;
                  font-size: 11.5px;
                }
                .sign-grid {
                  display: flex;
                  justify-content: space-between;
                  gap: 24px;
                  margin-top: 26px;
                  page-break-inside: avoid;
                }
                .sign-box {
                  flex: 1;
                  text-align: center;
                  font-size: 11.5px;
                }
                .sign-space { height: 64px; }
                .sign-line {
                  border-top: 1px solid #334155;
                  width: 75%;
                  margin: 0 auto 4px auto;
                }
                .footer {
                  margin-top: 24px;
                  padding-top: 8px;
                  border-top: 1px solid #E2E8F0;
                  display: flex;
                  justify-content: space-between;
                  font-size: 10px;
                  color: #64748B;
                }
              </style>
            </head>
            <body>
              <div class="header">
                <div>
                  <div class="store-title">${escapeHtml(storeName)}</div>
                  <div class="muted">
                    ${if (settings.storeAddress.isNotBlank()) escapeHtml(settings.storeAddress) + "<br/>" else ""}
                    ${if (settings.storePhone.isNotBlank()) "Telp: " + escapeHtml(settings.storePhone) else ""}
                  </div>
                </div>
                <div class="doc-badge">
                  <div class="doc-title">Laporan Detail Faktur Pembelian</div>
                  <div class="doc-sub">Bukti Penerimaan Barang Supplier</div>
                  <div class="muted" style="margin-top:4px;">No. Faktur: <b>${escapeHtml(invoice.invoiceNumber.ifBlank { invoice.id })}</b></div>
                </div>
              </div>

              <div class="meta-grid">
                <div class="meta-box">
                  <h4>Informasi Supplier</h4>
                  <div class="meta-row"><span class="meta-label">Nama Supplier</span><span class="meta-val">${escapeHtml(invoice.supplierName.ifBlank { invoice.supplierId })}</span></div>
                  <div class="meta-row"><span class="meta-label">Telepon</span><span class="meta-val">${escapeHtml(supplier?.phone?.ifBlank { "-" } ?: "-")}</span></div>
                  <div class="meta-row"><span class="meta-label">Alamat</span><span class="meta-val">${escapeHtml(supplier?.address?.ifBlank { "-" } ?: "-")}</span></div>
                </div>
                <div class="meta-box">
                  <h4>Informasi Faktur</h4>
                  <div class="meta-row"><span class="meta-label">ID Sistem</span><span class="meta-val mono">${escapeHtml(invoice.id)}</span></div>
                  <div class="meta-row"><span class="meta-label">Tanggal Faktur</span><span class="meta-val">${escapeHtml(FormatUtils.apiDateToDisplay(invoice.invoiceDate.ifBlank { invoice.createdAt }))}</span></div>
                  <div class="meta-row"><span class="meta-label">Penerima / Admin</span><span class="meta-val">${escapeHtml(invoice.createdBy.ifBlank { "-" })}</span></div>
                  <div class="meta-row"><span class="meta-label">Status Biaya</span><span class="meta-val">$expenseInfo</span></div>
                </div>
              </div>

              <table>
                <thead>
                  <tr>
                    <th class="center" style="width:36px;">No</th>
                    <th style="width:110px;">SKU</th>
                    <th>Nama Barang</th>
                    <th class="right" style="width:65px;">Qty</th>
                    <th class="center" style="width:65px;">Satuan</th>
                    <th class="right" style="width:115px;">HPP Satuan</th>
                    <th class="right" style="width:125px;">Subtotal</th>
                  </tr>
                </thead>
                <tbody>
                  $tableRows
                  <tr class="total-row">
                    <td colspan="3" class="right">TOTAL (${invoice.items.size} SKU)</td>
                    <td class="right">+${invoice.totalQty}</td>
                    <td class="center">unit</td>
                    <td class="right">GRAND TOTAL</td>
                    <td class="right mono">${escapeHtml(FormatUtils.formatRupiah(invoice.totalAmount))}</td>
                  </tr>
                </tbody>
              </table>

              ${if (invoice.notes.isNotBlank()) "<div class='notes-box'><b>Catatan Faktur:</b> ${escapeHtml(invoice.notes)}</div>" else ""}

              <div class="sign-grid">
                <div class="sign-box">
                  <div>Diserahkan Oleh (Supplier / Kurir),</div>
                  <div class="sign-space"></div>
                  <div class="sign-line"></div>
                  <div class="muted">${escapeHtml(invoice.supplierName.ifBlank { "Supplier" })}</div>
                </div>
                <div class="sign-box">
                  <div>Diterima Dalam Kondisi Baik Oleh,</div>
                  <div class="sign-space"></div>
                  <div class="sign-line"></div>
                  <div class="muted">${escapeHtml(invoice.createdBy.ifBlank { storeName })}</div>
                </div>
              </div>

              <div class="footer">
                <span>${escapeHtml(storeName)} • Bukti Penerimaan Barang Sah</span>
                <span>Dicetak pada: ${escapeHtml(printedAt)}</span>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    // ==================== SUPPLIER RETURN SHARE & PRINT (THERMAL + A4 + A4 PDF) ====================

    fun shareSupplierReturn(
        context: Context,
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Boolean {
        return try {
            val bitmap = renderSupplierReturnBitmap(supplierReturn, settings, supplier)
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeName = supplierReturn.returnNumber.ifBlank { supplierReturn.id }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "retur_supplier" }
            val imageFile = File(sharedDir, "retur_$safeName.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Bukti Retur Barang ${supplierReturn.returnNumber.ifBlank { supplierReturn.id }}"
                )
                clipData = ClipData.newRawUri("Bukti Retur Supplier", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Bagikan Bukti Retur Supplier")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(shareIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun printThermalSupplierReturn(
        context: Context,
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier? = null
    ) {
        val html = buildThermalSupplierReturnHtml(supplierReturn, settings, supplier)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Retur_Termal_${supplierReturn.returnNumber.ifBlank { supplierReturn.id }}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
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
                printManager.print(jobName, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun printA4SupplierReturn(
        context: Context,
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier? = null
    ) {
        val html = buildA4SupplierReturnHtml(supplierReturn, settings, supplier)
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val jobName = "Retur_A4_${supplierReturn.returnNumber.ifBlank { supplierReturn.id }}"
                val printAdapter = view.createPrintDocumentAdapter(jobName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(jobName, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun shareA4SupplierReturnPdf(
        context: Context,
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier? = null
    ): Boolean {
        return try {
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            sharedDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { runCatching { it.delete() } }

            val safeName = supplierReturn.returnNumber.ifBlank { supplierReturn.id }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "retur_supplier" }
            val pdfFile = File(sharedDir, "Retur_A4_$safeName.pdf")
            renderA4SupplierReturnPdf(supplierReturn, settings, supplier, pdfFile)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Bukti Retur Supplier ${supplierReturn.returnNumber.ifBlank { supplierReturn.id }}"
                )
                clipData = ClipData.newRawUri("Bukti Retur Supplier A4", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent.createChooser(sendIntent, "Bagikan PDF A4 Bukti Retur")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(shareIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun renderA4SupplierReturnPdf(
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier?,
        outputFile: File
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 36f
        val topY = 36f
        val bottomLimit = pageHeight - 44f
        val contentWidth = pageWidth - marginX * 2

        val accentRed = Color.parseColor("#B91C1C")
        val slateDark = Color.parseColor("#0F172A")
        val slateText = Color.parseColor("#1E293B")
        val slateMuted = Color.parseColor("#475569")
        val borderLight = Color.parseColor("#CBD5E1")
        val rowAltBg = Color.parseColor("#F8FAFC")
        val totalBg = Color.parseColor("#FEF2F2")
        val noteBg = Color.parseColor("#FFFBEB")

        val storeTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 9f
        }
        val boxTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 9f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateText
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
        }
        val monoBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalMonoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            textSize = 9.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
        }

        val headerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            strokeWidth = 1.6f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val signLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            strokeWidth = 0.9f
        }
        val fillHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentRed
            style = Paint.Style.FILL
        }
        val fillBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rowAltBg
            style = Paint.Style.FILL
        }
        val fillTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = totalBg
            style = Paint.Style.FILL
        }
        val fillNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = noteBg
            style = Paint.Style.FILL
        }

        val storeName = settings.storeName.ifBlank { "KasirPro POS" }
        val printedAt = FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())
        val returnNoDisplay = supplierReturn.returnNumber.ifBlank { supplierReturn.id }
        val returnDateDisplay = FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt })

        val colWidths = floatArrayOf(26f, 68f, 169f, 44f, 46f, 82f, 88f)
        val colLefts = FloatArray(colWidths.size).apply {
            var x = marginX
            for (i in indices) {
                this[i] = x
                x += colWidths[i]
            }
        }

        val pdf = PdfDocument()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = topY

        fun drawRightText(c: Canvas, text: String, rightX: Float, baselineY: Float, paint: TextPaint) {
            val w = paint.measureText(text)
            c.drawText(text, rightX - w, baselineY, paint)
        }

        fun drawCenterText(c: Canvas, text: String, centerX: Float, baselineY: Float, paint: TextPaint) {
            val w = paint.measureText(text)
            c.drawText(text, centerX - w / 2f, baselineY, paint)
        }

        fun finishCurrentPage() {
            val activePage = page ?: return
            val activeCanvas = canvas ?: return
            activeCanvas.drawLine(marginX, pageHeight - 32f, pageWidth - marginX, pageHeight - 32f, borderPaint)
            activeCanvas.drawText(
                "$storeName • Bukti Retur Barang Supplier Sah",
                marginX,
                pageHeight - 18f,
                footerPaint
            )
            drawRightText(
                activeCanvas,
                "Hal. $pageNum • Dicetak: $printedAt",
                pageWidth - marginX,
                pageHeight - 18f,
                footerPaint
            )
            pdf.finishPage(activePage)
            page = null
            canvas = null
        }

        fun startNewPage() {
            finishCurrentPage()
            pageNum++
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = pdf.startPage(info)
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = topY
        }

        fun drawTableHeader() {
            val c = canvas ?: return
            val rowH = 22f
            c.drawRect(marginX, y, marginX + contentWidth, y + rowH, fillHeaderPaint)
            val headers = arrayOf("No", "SKU", "Nama Barang", "Qty", "Satuan", "HPP Satuan", "Subtotal")
            val baseY = y + 14.5f
            for (i in headers.indices) {
                val left = colLefts[i]
                val w = colWidths[i]
                when (i) {
                    0, 4 -> drawCenterText(c, headers[i], left + w / 2f, baseY, thPaint)
                    3, 5, 6 -> drawRightText(c, headers[i], left + w - 5f, baseY, thPaint)
                    else -> c.drawText(headers[i], left + 5f, baseY, thPaint)
                }
            }
            y += rowH
        }

        fun ensureSpace(neededHeight: Float, repeatTableHeader: Boolean = false) {
            if (y + neededHeight > bottomLimit) {
                startNewPage()
                if (repeatTableHeader) {
                    drawTableHeader()
                }
            }
        }

        startNewPage()
        val firstCanvas = canvas!!

        var leftHeaderY = y + 13f
        firstCanvas.drawText(storeName, marginX, leftHeaderY, storeTitlePaint)
        leftHeaderY += 13f
        if (settings.storeAddress.isNotBlank()) {
            val addrLayout = StaticLayout.Builder
                .obtain(settings.storeAddress, 0, settings.storeAddress.length, mutedPaint, 240)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            firstCanvas.save()
            firstCanvas.translate(marginX, leftHeaderY - 8f)
            addrLayout.draw(firstCanvas)
            firstCanvas.restore()
            leftHeaderY += addrLayout.height + 2f
        }
        if (settings.storePhone.isNotBlank()) {
            firstCanvas.drawText("Telp: ${settings.storePhone}", marginX, leftHeaderY, mutedPaint)
            leftHeaderY += 12f
        }

        var rightHeaderY = y + 12f
        drawRightText(firstCanvas, "NOTA RETUR BARANG SUPPLIER", pageWidth - marginX, rightHeaderY, docTitlePaint)
        rightHeaderY += 13f
        drawRightText(firstCanvas, "Bukti Pengembalian Barang ke Supplier", pageWidth - marginX, rightHeaderY, docSubPaint)
        rightHeaderY += 13f
        drawRightText(firstCanvas, "No. Retur: $returnNoDisplay", pageWidth - marginX, rightHeaderY, bodyBoldPaint)
        rightHeaderY += 10f

        y = maxOf(leftHeaderY, rightHeaderY) + 4f
        firstCanvas.drawLine(marginX, y, pageWidth - marginX, y, headerLinePaint)
        y += 14f

        val boxGap = 12f
        val boxWidth = (contentWidth - boxGap) / 2f
        val leftBoxX = marginX
        val rightBoxX = marginX + boxWidth + boxGap

        val supplierAddress = supplier?.address?.ifBlank { "-" } ?: "-"
        val addrWrapped = StaticLayout.Builder
            .obtain(supplierAddress, 0, supplierAddress.length, bodyBoldPaint, (boxWidth - 95f).toInt().coerceAtLeast(80))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        val leftBoxH = 66f + (addrWrapped.height - 11f).coerceAtLeast(0f)
        val refundInfo = if (supplierReturn.recordAsExpenseRefund) {
            "Refund Biaya (${supplierReturn.expenseId})"
        } else {
            "Arsip / Potong Stok"
        }
        val rightBoxH = 82f
        val metaBoxH = maxOf(leftBoxH, rightBoxH)

        val leftRect = RectF(leftBoxX, y, leftBoxX + boxWidth, y + metaBoxH)
        val rightRect = RectF(rightBoxX, y, rightBoxX + boxWidth, y + metaBoxH)
        firstCanvas.drawRoundRect(leftRect, 5f, 5f, fillBoxPaint)
        firstCanvas.drawRoundRect(leftRect, 5f, 5f, borderPaint)
        firstCanvas.drawRoundRect(rightRect, 5f, 5f, fillBoxPaint)
        firstCanvas.drawRoundRect(rightRect, 5f, 5f, borderPaint)

        firstCanvas.drawText("TUJUAN SUPPLIER", leftBoxX + 10f, y + 15f, boxTitlePaint)
        firstCanvas.drawLine(leftBoxX + 10f, y + 19f, leftBoxX + boxWidth - 10f, y + 19f, borderPaint)
        firstCanvas.drawText("Nama", leftBoxX + 10f, y + 32f, mutedPaint)
        drawRightText(firstCanvas, supplierReturn.supplierName.ifBlank { supplierReturn.supplierId }, leftBoxX + boxWidth - 10f, y + 32f, bodyBoldPaint)
        firstCanvas.drawText("Telepon", leftBoxX + 10f, y + 46f, mutedPaint)
        drawRightText(firstCanvas, supplier?.phone?.ifBlank { "-" } ?: "-", leftBoxX + boxWidth - 10f, y + 46f, bodyPaint)
        firstCanvas.drawText("Alamat", leftBoxX + 10f, y + 60f, mutedPaint)
        firstCanvas.save()
        firstCanvas.translate(leftBoxX + 65f, y + 51f)
        addrWrapped.draw(firstCanvas)
        firstCanvas.restore()

        firstCanvas.drawText("INFORMASI RETUR", rightBoxX + 10f, y + 15f, boxTitlePaint)
        firstCanvas.drawLine(rightBoxX + 10f, y + 19f, rightBoxX + boxWidth - 10f, y + 19f, borderPaint)
        firstCanvas.drawText("Ref Faktur", rightBoxX + 10f, y + 32f, mutedPaint)
        drawRightText(firstCanvas, supplierReturn.invoiceNumber.ifBlank { "Tanpa Faktur (SKU)" }, rightBoxX + boxWidth - 10f, y + 32f, monoBoldPaint)
        firstCanvas.drawText("Tgl Retur", rightBoxX + 10f, y + 46f, mutedPaint)
        drawRightText(firstCanvas, returnDateDisplay, rightBoxX + boxWidth - 10f, y + 46f, bodyBoldPaint)
        firstCanvas.drawText("Petugas", rightBoxX + 10f, y + 60f, mutedPaint)
        drawRightText(firstCanvas, supplierReturn.createdBy.ifBlank { "-" }, rightBoxX + boxWidth - 10f, y + 60f, bodyPaint)
        firstCanvas.drawText("Penyelesaian", rightBoxX + 10f, y + 74f, mutedPaint)
        drawRightText(firstCanvas, refundInfo, rightBoxX + boxWidth - 10f, y + 74f, bodyPaint)

        y += metaBoxH + 14f

        drawTableHeader()
        supplierReturn.items.forEachIndexed { idx, item ->
            val nameLayout = StaticLayout.Builder
                .obtain(item.productName, 0, item.productName.length, bodyPaint, (colWidths[2] - 10f).toInt().coerceAtLeast(60))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val skuText = item.sku.ifBlank { "-" }
            val skuLayout = StaticLayout.Builder
                .obtain(skuText, 0, skuText.length, monoPaint, (colWidths[1] - 8f).toInt().coerceAtLeast(36))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowH = maxOf(20f, maxOf(nameLayout.height, skuLayout.height) + 10f)
            ensureSpace(rowH, repeatTableHeader = true)

            val activeCanvas = canvas!!
            if (idx % 2 == 1) {
                activeCanvas.drawRect(marginX, y, marginX + contentWidth, y + rowH, fillBoxPaint)
            }
            activeCanvas.drawRect(marginX, y, marginX + contentWidth, y + rowH, borderPaint)
            for (cIdx in 1 until colLefts.size) {
                activeCanvas.drawLine(colLefts[cIdx], y, colLefts[cIdx], y + rowH, borderPaint)
            }

            val baselineY = y + 13.5f
            drawCenterText(activeCanvas, "${idx + 1}", colLefts[0] + colWidths[0] / 2f, baselineY, bodyPaint)
            activeCanvas.save()
            activeCanvas.translate(colLefts[1] + 4f, y + 5f)
            skuLayout.draw(activeCanvas)
            activeCanvas.restore()

            activeCanvas.save()
            activeCanvas.translate(colLefts[2] + 5f, y + 5f)
            nameLayout.draw(activeCanvas)
            activeCanvas.restore()

            drawRightText(activeCanvas, "-${item.qty}", colLefts[3] + colWidths[3] - 5f, baselineY, bodyBoldPaint)
            drawCenterText(activeCanvas, item.unit.ifBlank { "pcs" }, colLefts[4] + colWidths[4] / 2f, baselineY, bodyPaint)
            drawRightText(activeCanvas, FormatUtils.formatRupiah(item.costPrice), colLefts[5] + colWidths[5] - 5f, baselineY, monoPaint)
            drawRightText(activeCanvas, FormatUtils.formatRupiah(item.subtotal), colLefts[6] + colWidths[6] - 5f, baselineY, monoBoldPaint)

            y += rowH
        }

        val totalRowH = 24f
        ensureSpace(totalRowH, repeatTableHeader = true)
        val totalCanvas = canvas!!
        totalCanvas.drawRect(marginX, y, marginX + contentWidth, y + totalRowH, fillTotalPaint)
        totalCanvas.drawRect(marginX, y, marginX + contentWidth, y + totalRowH, borderPaint)
        totalCanvas.drawLine(marginX, y, marginX + contentWidth, y, headerLinePaint)
        val totalBaseY = y + 15.5f
        drawRightText(totalCanvas, "TOTAL (${supplierReturn.items.size} SKU)", colLefts[3] - 6f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, "-${supplierReturn.totalQty}", colLefts[3] + colWidths[3] - 5f, totalBaseY, totalPaint)
        drawCenterText(totalCanvas, "unit", colLefts[4] + colWidths[4] / 2f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, "NILAI RETUR", colLefts[5] + colWidths[5] - 5f, totalBaseY, totalPaint)
        drawRightText(totalCanvas, FormatUtils.formatRupiah(supplierReturn.totalAmount), colLefts[6] + colWidths[6] - 5f, totalBaseY, totalMonoPaint)
        y += totalRowH + 12f

        val reasonAndNotes = buildString {
            append("Alasan Retur: ${supplierReturn.reason.ifBlank { "-" }}")
            if (supplierReturn.notes.isNotBlank()) {
                append("\nCatatan Tambahan: ${supplierReturn.notes}")
            }
        }
        val noteLayout = StaticLayout.Builder
            .obtain(reasonAndNotes, 0, reasonAndNotes.length, bodyPaint, (contentWidth - 20f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        val noteH = noteLayout.height + 14f
        ensureSpace(noteH + 10f)
        val noteCanvas = canvas!!
        val noteRect = RectF(marginX, y, marginX + contentWidth, y + noteH)
        noteCanvas.drawRoundRect(noteRect, 5f, 5f, fillNotePaint)
        noteCanvas.drawRoundRect(noteRect, 5f, 5f, borderPaint)
        noteCanvas.save()
        noteCanvas.translate(marginX + 10f, y + 7f)
        noteLayout.draw(noteCanvas)
        noteCanvas.restore()
        y += noteH + 14f

        val signBlockH = 92f
        ensureSpace(signBlockH)
        val signCanvas = canvas!!
        val leftSignCenter = marginX + contentWidth * 0.25f
        val rightSignCenter = marginX + contentWidth * 0.75f
        drawCenterText(signCanvas, "Diserahkan Oleh (Pihak Toko),", leftSignCenter, y + 12f, bodyPaint)
        drawCenterText(signCanvas, "Diterima Oleh (Supplier / Kurir),", rightSignCenter, y + 12f, bodyPaint)

        val lineY = y + 66f
        signCanvas.drawLine(leftSignCenter - 85f, lineY, leftSignCenter + 85f, lineY, signLinePaint)
        signCanvas.drawLine(rightSignCenter - 85f, lineY, rightSignCenter + 85f, lineY, signLinePaint)

        drawCenterText(signCanvas, supplierReturn.createdBy.ifBlank { storeName }, leftSignCenter, lineY + 13f, mutedPaint)
        drawCenterText(signCanvas, supplierReturn.supplierName.ifBlank { "Supplier" }, rightSignCenter, lineY + 13f, mutedPaint)

        finishCurrentPage()
        FileOutputStream(outputFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
    }

    private fun renderSupplierReturnBitmap(
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier?
    ): Bitmap {
        val width = 800
        val padX = 40f
        val padY = 42f
        val contentWidth = (width - padX * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 21f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 22f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 21f
            typeface = Typeface.MONOSPACE
        }
        val monoMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
            typeface = Typeface.MONOSPACE
        }
        val totalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 27f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 20f
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        val drawOps = mutableListOf<(Canvas) -> Unit>()
        var y = padY

        fun addCenteredBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addLeftBlock(text: String, paint: TextPaint, spacingBottom: Float = 4f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1f)
                .build()
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + spacingBottom
        }

        fun addDivider(marginY: Float = 14f) {
            y += marginY
            val lineY = y
            drawOps.add { canvas ->
                canvas.drawLine(padX, lineY, width - padX, lineY, dashPaint)
            }
            y += marginY
        }

        fun addKeyValueRow(
            label: String,
            value: String,
            lPaint: TextPaint = bodyPaint,
            vPaint: TextPaint = monoPaint,
            spacingBottom: Float = 8f
        ) {
            val valWidth = vPaint.measureText(value)
            val maxLabelWidth = (contentWidth - valWidth - 16f).toInt().coerceAtLeast(120)
            val labelLayout = StaticLayout.Builder
                .obtain(label, 0, label.length, lPaint, maxLabelWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowHeight = maxOf(labelLayout.height.toFloat(), vPaint.textSize + 4f)
            val top = y
            drawOps.add { canvas ->
                canvas.save()
                canvas.translate(padX, top)
                labelLayout.draw(canvas)
                canvas.restore()
                val baseY = top - vPaint.ascent()
                canvas.drawText(value, width - padX - valWidth, baseY, vPaint)
            }
            y += rowHeight + spacingBottom
        }

        addCenteredBlock(settings.storeName.ifBlank { "KasirPro POS" }, titlePaint, 6f)
        if (settings.storeAddress.isNotBlank()) {
            addCenteredBlock(settings.storeAddress, subPaint, 4f)
        }
        if (settings.storePhone.isNotBlank()) {
            addCenteredBlock("Telp: ${settings.storePhone}", subPaint, 6f)
        }
        addCenteredBlock("BUKTI RETUR BARANG SUPPLIER", badgePaint, 4f)

        addDivider()

        addKeyValueRow("No. Retur", supplierReturn.returnNumber.ifBlank { supplierReturn.id })
        if (supplierReturn.invoiceNumber.isNotBlank()) {
            addKeyValueRow("Ref. Faktur", supplierReturn.invoiceNumber)
        }
        addKeyValueRow("Tanggal Retur", FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt }))
        addKeyValueRow("Supplier", supplierReturn.supplierName.ifBlank { supplierReturn.supplierId }, vPaint = bodyBoldPaint)
        if (supplier != null && supplier.phone.isNotBlank()) {
            addKeyValueRow("Telp Supplier", supplier.phone)
        }
        addKeyValueRow("Petugas", supplierReturn.createdBy.ifBlank { "-" })
        addLeftBlock("Alasan: ${supplierReturn.reason.ifBlank { "-" }}", bodyPaint, 4f)

        addDivider()

        supplierReturn.items.forEach { item ->
            val skuPrefix = if (item.sku.isNotBlank()) "[${item.sku}] " else ""
            addLeftBlock("$skuPrefix${item.productName}", bodyBoldPaint, 3f)
            addKeyValueRow(
                label = "-${item.qty} ${item.unit} x ${FormatUtils.formatRupiah(item.costPrice)}",
                value = FormatUtils.formatRupiah(item.subtotal),
                lPaint = monoMutedPaint,
                vPaint = monoPaint,
                spacingBottom = 10f
            )
        }

        addDivider()

        addKeyValueRow("Jumlah SKU", "${supplierReturn.items.size} SKU")
        addKeyValueRow("Total Qty Diretur", "-${supplierReturn.totalQty} unit")
        y += 4f
        addKeyValueRow(
            label = "TOTAL NILAI RETUR",
            value = FormatUtils.formatRupiah(supplierReturn.totalAmount),
            lPaint = totalLabelPaint,
            vPaint = totalValuePaint,
            spacingBottom = 10f
        )

        if (supplierReturn.notes.isNotBlank()) {
            addDivider(10f)
            addLeftBlock("Catatan: ${supplierReturn.notes}", subPaint, 4f)
        }

        addDivider()
        addCenteredBlock("Barang retur telah diserahkan kepada supplier / kurir.", footerPaint, 6f)
        addCenteredBlock(
            "Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}",
            footerPaint,
            6f
        )

        val totalHeight = (y + padY).toInt().coerceAtLeast(360)
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(1.5f, 1.5f, width - 1.5f, totalHeight - 1.5f, borderPaint)

        drawOps.forEach { it(canvas) }
        return bitmap
    }

    private fun buildThermalSupplierReturnHtml(
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier?
    ): String {
        val itemsRows = buildString {
            supplierReturn.items.forEach { item ->
                append(
                    """
                    <div class="item">
                      <div class="item-name">${escapeHtml(item.productName)}</div>
                      <div class="row">
                        <span>-${item.qty} ${escapeHtml(item.unit)} x ${escapeHtml(FormatUtils.formatRupiah(item.costPrice))}</span>
                        <span>${escapeHtml(FormatUtils.formatRupiah(item.subtotal))}</span>
                      </div>
                    </div>
                    """.trimIndent()
                )
            }
        }

        val supplierPhoneRow = if (supplier != null && supplier.phone.isNotBlank()) {
            """<div class="row"><span>Telp Sup</span><span>${escapeHtml(supplier.phone)}</span></div>"""
        } else ""
        val invoiceRefRow = if (supplierReturn.invoiceNumber.isNotBlank()) {
            """<div class="row"><span>Ref.Faktur</span><span>${escapeHtml(supplierReturn.invoiceNumber)}</span></div>"""
        } else ""

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { margin: 4mm; }
                body {
                  font-family: monospace;
                  font-size: 11px;
                  color: #000;
                  width: 54mm;
                  max-width: 76mm;
                  margin: 0 auto;
                }
                .center { text-align: center; }
                .bold { font-weight: bold; }
                .title { font-size: 14px; font-weight: bold; margin-bottom: 2px; }
                .sep { border-top: 1px dashed #000; margin: 6px 0; }
                .row { display: flex; justify-content: space-between; margin: 2px 0; gap: 6px; }
                .item { margin: 4px 0; }
                .item-name { font-weight: bold; }
                .grand { font-size: 13px; font-weight: bold; margin: 4px 0; }
              </style>
            </head>
            <body>
              <div class="center">
                <div class="title">${escapeHtml(settings.storeName.ifBlank { "KasirPro POS" })}</div>
                ${if (settings.storeAddress.isNotBlank()) "<div>${escapeHtml(settings.storeAddress)}</div>" else ""}
                ${if (settings.storePhone.isNotBlank()) "<div>Telp: ${escapeHtml(settings.storePhone)}</div>" else ""}
                <div class="bold" style="margin-top:4px;">BUKTI RETUR SUPPLIER</div>
              </div>
              <div class="sep"></div>
              <div class="row"><span>No.Retur</span><span>${escapeHtml(supplierReturn.returnNumber.ifBlank { supplierReturn.id })}</span></div>
              $invoiceRefRow
              <div class="row"><span>Tgl</span><span>${escapeHtml(FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt }))}</span></div>
              <div class="row"><span>Supplier</span><span>${escapeHtml(supplierReturn.supplierName.ifBlank { supplierReturn.supplierId })}</span></div>
              $supplierPhoneRow
              <div class="row"><span>Petugas</span><span>${escapeHtml(supplierReturn.createdBy.ifBlank { "-" })}</span></div>
              <div>Alasan: ${escapeHtml(supplierReturn.reason.ifBlank { "-" })}</div>
              <div class="sep"></div>
              $itemsRows
              <div class="sep"></div>
              <div class="row"><span>Jumlah SKU</span><span>${supplierReturn.items.size} SKU</span></div>
              <div class="row"><span>Total Qty</span><span>-${supplierReturn.totalQty} unit</span></div>
              <div class="row grand"><span>TOTAL RETUR</span><span>${escapeHtml(FormatUtils.formatRupiah(supplierReturn.totalAmount))}</span></div>
              ${if (supplierReturn.notes.isNotBlank()) "<div class='sep'></div><div>Cat: ${escapeHtml(supplierReturn.notes)}</div>" else ""}
              <div class="sep"></div>
              <div class="center">Barang retur telah diserahkan.</div>
              <div class="center">Dicetak: ${escapeHtml(FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString()))}</div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildA4SupplierReturnHtml(
        supplierReturn: SupplierReturn,
        settings: StoreSettings,
        supplier: Supplier?
    ): String {
        val storeName = settings.storeName.ifBlank { "KasirPro POS" }
        val tableRows = buildString {
            supplierReturn.items.forEachIndexed { idx, item ->
                val bg = if (idx % 2 == 1) "#F8FAFC" else "#FFFFFF"
                append(
                    """
                    <tr style="background:$bg;">
                      <td class="center">${idx + 1}</td>
                      <td class="mono">${escapeHtml(item.sku.ifBlank { "-" })}</td>
                      <td>${escapeHtml(item.productName)}</td>
                      <td class="right bold">-${item.qty}</td>
                      <td class="center">${escapeHtml(item.unit.ifBlank { "pcs" })}</td>
                      <td class="right mono">${escapeHtml(FormatUtils.formatRupiah(item.costPrice))}</td>
                      <td class="right mono bold">${escapeHtml(FormatUtils.formatRupiah(item.subtotal))}</td>
                    </tr>
                    """.trimIndent()
                )
            }
        }
        val printedAt = FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())
        val refundInfo = if (supplierReturn.recordAsExpenseRefund) {
            "Refund Pengeluaran (${escapeHtml(supplierReturn.expenseId)})"
        } else {
            "Arsip Retur / Potong Stok"
        }

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                @page { size: A4 portrait; margin: 14mm; }
                * { box-sizing: border-box; }
                body {
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif;
                  font-size: 12px;
                  color: #0F172A;
                  margin: 0;
                  padding: 0;
                }
                .header {
                  display: flex;
                  justify-content: space-between;
                  align-items: flex-start;
                  border-bottom: 2px solid #B91C1C;
                  padding-bottom: 12px;
                  margin-bottom: 16px;
                }
                .store-title { font-size: 18px; font-weight: 700; color: #B91C1C; margin: 0 0 4px 0; }
                .muted { color: #475569; font-size: 11px; line-height: 1.45; }
                .doc-badge { text-align: right; }
                .doc-title { font-size: 14px; font-weight: 700; color: #0F172A; text-transform: uppercase; letter-spacing: 0.4px; }
                .doc-sub { font-size: 11px; color: #B91C1C; font-weight: 600; margin-top: 2px; }
                .meta-grid { display: flex; gap: 14px; margin-bottom: 16px; }
                .meta-box {
                  flex: 1;
                  border: 1px solid #CBD5E1;
                  border-radius: 6px;
                  padding: 10px 12px;
                  background: #F8FAFC;
                }
                .meta-box h4 {
                  margin: 0 0 6px 0;
                  font-size: 11px;
                  text-transform: uppercase;
                  color: #B91C1C;
                  border-bottom: 1px solid #E2E8F0;
                  padding-bottom: 4px;
                }
                .meta-row { display: flex; justify-content: space-between; gap: 8px; margin: 3px 0; font-size: 11.5px; }
                .meta-label { color: #475569; }
                .meta-val { font-weight: 600; text-align: right; }
                table { width: 100%; border-collapse: collapse; margin-bottom: 14px; }
                th {
                  background: #B91C1C;
                  color: #FFFFFF;
                  padding: 8px 6px;
                  font-size: 11px;
                  text-align: left;
                  border: 1px solid #B91C1C;
                }
                td { padding: 7px 6px; border: 1px solid #CBD5E1; font-size: 11.5px; vertical-align: middle; }
                .center { text-align: center; }
                .right { text-align: right; }
                .bold { font-weight: 700; }
                .mono { font-family: monospace; }
                .total-row td {
                  background: #FEF2F2;
                  font-weight: 700;
                  font-size: 12.5px;
                  color: #B91C1C;
                  border-top: 2px solid #B91C1C;
                }
                .notes-box {
                  border: 1px solid #CBD5E1;
                  border-radius: 6px;
                  padding: 8px 12px;
                  background: #FFFBEB;
                  margin-bottom: 24px;
                  font-size: 11.5px;
                }
                .sign-grid { display: flex; justify-content: space-between; gap: 24px; margin-top: 26px; page-break-inside: avoid; }
                .sign-box { flex: 1; text-align: center; font-size: 11.5px; }
                .sign-space { height: 64px; }
                .sign-line { border-top: 1px solid #334155; width: 75%; margin: 0 auto 4px auto; }
                .footer {
                  margin-top: 24px;
                  padding-top: 8px;
                  border-top: 1px solid #E2E8F0;
                  display: flex;
                  justify-content: space-between;
                  font-size: 10px;
                  color: #64748B;
                }
              </style>
            </head>
            <body>
              <div class="header">
                <div>
                  <div class="store-title">${escapeHtml(storeName)}</div>
                  <div class="muted">
                    ${if (settings.storeAddress.isNotBlank()) escapeHtml(settings.storeAddress) + "<br/>" else ""}
                    ${if (settings.storePhone.isNotBlank()) "Telp: " + escapeHtml(settings.storePhone) else ""}
                  </div>
                </div>
                <div class="doc-badge">
                  <div class="doc-title">Nota Retur Barang Supplier</div>
                  <div class="doc-sub">Bukti Pengembalian Barang ke Supplier</div>
                  <div class="muted" style="margin-top:4px;">No. Retur: <b>${escapeHtml(supplierReturn.returnNumber.ifBlank { supplierReturn.id })}</b></div>
                </div>
              </div>

              <div class="meta-grid">
                <div class="meta-box">
                  <h4>Tujuan Supplier</h4>
                  <div class="meta-row"><span class="meta-label">Nama Supplier</span><span class="meta-val">${escapeHtml(supplierReturn.supplierName.ifBlank { supplierReturn.supplierId })}</span></div>
                  <div class="meta-row"><span class="meta-label">Telepon</span><span class="meta-val">${escapeHtml(supplier?.phone?.ifBlank { "-" } ?: "-")}</span></div>
                  <div class="meta-row"><span class="meta-label">Alamat</span><span class="meta-val">${escapeHtml(supplier?.address?.ifBlank { "-" } ?: "-")}</span></div>
                </div>
                <div class="meta-box">
                  <h4>Informasi Retur</h4>
                  <div class="meta-row"><span class="meta-label">Ref. Faktur</span><span class="meta-val mono">${escapeHtml(supplierReturn.invoiceNumber.ifBlank { "Tanpa Faktur (SKU)" })}</span></div>
                  <div class="meta-row"><span class="meta-label">Tanggal Retur</span><span class="meta-val">${escapeHtml(FormatUtils.apiDateToDisplay(supplierReturn.returnDate.ifBlank { supplierReturn.createdAt }))}</span></div>
                  <div class="meta-row"><span class="meta-label">Petugas / Admin</span><span class="meta-val">${escapeHtml(supplierReturn.createdBy.ifBlank { "-" })}</span></div>
                  <div class="meta-row"><span class="meta-label">Penyelesaian</span><span class="meta-val">$refundInfo</span></div>
                </div>
              </div>

              <table>
                <thead>
                  <tr>
                    <th class="center" style="width:36px;">No</th>
                    <th style="width:110px;">SKU</th>
                    <th>Nama Barang</th>
                    <th class="right" style="width:65px;">Qty</th>
                    <th class="center" style="width:65px;">Satuan</th>
                    <th class="right" style="width:115px;">HPP Satuan</th>
                    <th class="right" style="width:125px;">Subtotal</th>
                  </tr>
                </thead>
                <tbody>
                  $tableRows
                  <tr class="total-row">
                    <td colspan="3" class="right">TOTAL (${supplierReturn.items.size} SKU)</td>
                    <td class="right">-${supplierReturn.totalQty}</td>
                    <td class="center">unit</td>
                    <td class="right">NILAI RETUR</td>
                    <td class="right mono">${escapeHtml(FormatUtils.formatRupiah(supplierReturn.totalAmount))}</td>
                  </tr>
                </tbody>
              </table>

              <div class='notes-box'>
                <b>Alasan Retur:</b> ${escapeHtml(supplierReturn.reason.ifBlank { "-" })}
                ${if (supplierReturn.notes.isNotBlank()) "<br/><b>Catatan Tambahan:</b> ${escapeHtml(supplierReturn.notes)}" else ""}
              </div>

              <div class="sign-grid">
                <div class="sign-box">
                  <div>Diserahkan Oleh (Pihak Toko),</div>
                  <div class="sign-space"></div>
                  <div class="sign-line"></div>
                  <div class="muted">${escapeHtml(supplierReturn.createdBy.ifBlank { storeName })}</div>
                </div>
                <div class="sign-box">
                  <div>Diterima Oleh (Supplier / Kurir),</div>
                  <div class="sign-space"></div>
                  <div class="sign-line"></div>
                  <div class="muted">${escapeHtml(supplierReturn.supplierName.ifBlank { "Supplier" })}</div>
                </div>
              </div>

              <div class="footer">
                <span>${escapeHtml(storeName)} • Bukti Retur Barang Supplier Sah</span>
                <span>Dicetak pada: ${escapeHtml(printedAt)}</span>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
