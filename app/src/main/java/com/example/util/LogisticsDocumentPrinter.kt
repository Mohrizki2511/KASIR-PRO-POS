package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.model.StoreSettings
import java.io.File
import java.io.FileOutputStream

object LogisticsDocumentPrinter {

    private fun toPrintableDoc(target: DocumentPrintTarget): PrintableLogisticsDoc? = when (target) {
        is DocumentPrintTarget.StoreDayDoc -> LogisticsDocumentMapper.mapStoreDay(target.storeDay)
        is DocumentPrintTarget.PurchaseOrderDoc -> LogisticsDocumentMapper.mapPurchaseOrder(target.po)
        is DocumentPrintTarget.StockTransferDoc -> LogisticsDocumentMapper.mapStockTransfer(target.transfer)
        is DocumentPrintTarget.DcMasterPoDoc -> LogisticsDocumentMapper.mapDcMasterPo(target.masterPo)
        is DocumentPrintTarget.BranchReturnDoc -> LogisticsDocumentMapper.mapBranchReturn(target.branchReturn)
        is DocumentPrintTarget.BadStockDisposalDoc -> LogisticsDocumentMapper.mapBadStockDisposal(target.entry)
        is DocumentPrintTarget.SupplierInvoiceDoc,
        is DocumentPrintTarget.SupplierReturnDoc -> null
    }

    fun printThermal(
        context: Context,
        target: DocumentPrintTarget,
        settings: StoreSettings
    ) {
        when (target) {
            is DocumentPrintTarget.SupplierInvoiceDoc -> {
                ReceiptPrinter.printThermalSupplierInvoice(context, target.invoice, settings, target.supplier)
                return
            }
            is DocumentPrintTarget.SupplierReturnDoc -> {
                ReceiptPrinter.printThermalSupplierReturn(context, target.supplierReturn, settings, target.supplier)
                return
            }
            else -> Unit
        }
        val doc = toPrintableDoc(target) ?: return
        val html = buildThermalHtml(doc, settings)
        launchWebPrint(
            context = context,
            html = html,
            jobName = "${doc.filePrefix}_Termal_${sanitizeName(doc.docNumber)}",
            attributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize("THERMAL_58_80", "Thermal 58mm/80mm", 2283, 11690))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
        )
    }

    fun printA4(
        context: Context,
        target: DocumentPrintTarget,
        settings: StoreSettings
    ) {
        when (target) {
            is DocumentPrintTarget.SupplierInvoiceDoc -> {
                ReceiptPrinter.printA4SupplierInvoice(context, target.invoice, settings, target.supplier)
                return
            }
            is DocumentPrintTarget.SupplierReturnDoc -> {
                ReceiptPrinter.printA4SupplierReturn(context, target.supplierReturn, settings, target.supplier)
                return
            }
            else -> Unit
        }
        val doc = toPrintableDoc(target) ?: return
        val html = buildA4Html(doc, settings)
        launchWebPrint(
            context = context,
            html = html,
            jobName = "${doc.filePrefix}_A4_${sanitizeName(doc.docNumber)}",
            attributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
        )
    }

    fun sharePdf(
        context: Context,
        target: DocumentPrintTarget,
        settings: StoreSettings
    ): Boolean {
        when (target) {
            is DocumentPrintTarget.SupplierInvoiceDoc ->
                return ReceiptPrinter.shareA4SupplierInvoicePdf(context, target.invoice, settings, target.supplier)
            is DocumentPrintTarget.SupplierReturnDoc ->
                return ReceiptPrinter.shareA4SupplierReturnPdf(context, target.supplierReturn, settings, target.supplier)
            else -> Unit
        }
        val doc = toPrintableDoc(target) ?: return false
        return try {
            val sharedDir = cleanAndGetSharedDir(context)
            val safeName = sanitizeName(doc.docNumber)
            val pdfFile = File(sharedDir, "${doc.filePrefix}_A4_$safeName.pdf")
            renderA4Pdf(doc, settings, pdfFile)
            shareFileUri(
                context = context,
                file = pdfFile,
                mimeType = "application/pdf",
                subject = "${doc.categoryTitle} - ${doc.docNumber}",
                chooserTitle = "Bagikan PDF A4 ${doc.docNumber}"
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun shareImage(
        context: Context,
        target: DocumentPrintTarget,
        settings: StoreSettings
    ): Boolean {
        when (target) {
            is DocumentPrintTarget.SupplierInvoiceDoc ->
                return ReceiptPrinter.shareSupplierInvoice(context, target.invoice, settings, target.supplier)
            is DocumentPrintTarget.SupplierReturnDoc ->
                return ReceiptPrinter.shareSupplierReturn(context, target.supplierReturn, settings, target.supplier)
            else -> Unit
        }
        val doc = toPrintableDoc(target) ?: return false
        return try {
            val sharedDir = cleanAndGetSharedDir(context)
            val safeName = sanitizeName(doc.docNumber)
            val imageFile = File(sharedDir, "${doc.filePrefix}_$safeName.png")
            val bitmap = renderDocumentBitmap(doc, settings)
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            shareFileUri(
                context = context,
                file = imageFile,
                mimeType = "image/png",
                subject = "${doc.categoryTitle} - ${doc.docNumber}",
                chooserTitle = "Bagikan Gambar ${doc.docNumber}"
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun launchWebPrint(
        context: Context,
        html: String,
        jobName: String,
        attributes: PrintAttributes
    ) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = view.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun cleanAndGetSharedDir(context: Context): File {
        return File(context.cacheDir, "shared").apply {
            mkdirs()
            listFiles()?.sortedByDescending { it.lastModified() }?.drop(20)?.forEach { runCatching { it.delete() } }
        }
    }

    private fun shareFileUri(
        context: Context,
        file: File,
        mimeType: String,
        subject: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    private fun sanitizeName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "dokumen" }

    private fun esc(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildThermalHtml(doc: PrintableLogisticsDoc, settings: StoreSettings): String {
        val storeName = esc(settings.storeName.ifBlank { "KasirPro POS" })
        val metaHtml = doc.metaRows.joinToString("") { (k, v) ->
            "<tr><td class='lbl'>${esc(k)}</td><td class='val'>${esc(v)}</td></tr>"
        }
        val sectionsHtml = doc.sections.joinToString("") { (title, rows) ->
            val rowsHtml = rows.joinToString("") { r ->
                val cls = if (r.isBold) " class='bold'" else ""
                "<tr$cls><td class='lbl'>${esc(r.label)}</td><td class='val'>${esc(r.value)}</td></tr>"
            }
            "<div class='sec-title'>${esc(title)}</div><table>$rowsHtml</table><div class='dash'></div>"
        }
        val itemsHtml = if (doc.items.isNotEmpty()) {
            val rows = doc.items.joinToString("") { item ->
                val sku = if (item.sku.isNotBlank()) "[${esc(item.sku)}] " else ""
                val sub = if (item.subtitle.isNotBlank()) "<div class='sub'>${esc(item.subtitle)}</div>" else ""
                """
                <div class='item'>
                  <div class='item-title'>$sku${esc(item.title)}</div>
                  $sub
                  <table><tr>
                    <td class='lbl'>${esc(item.qtyText)} ${esc(item.unit)} x ${esc(item.unitPriceText)}</td>
                    <td class='val'>${esc(item.subtotalText)}</td>
                  </tr></table>
                </div>
                """.trimIndent()
            }
            "<div class='sec-title'>${esc(doc.itemsTitle)}</div>$rows<div class='dash'></div>"
        } else ""
        val sumHtml = doc.summaryRows.joinToString("") { r ->
            val cls = if (r.isBold) " class='bold'" else ""
            "<tr$cls><td class='lbl'>${esc(r.label)}</td><td class='val'>${esc(r.value)}</td></tr>"
        }
        val notesHtml = if (doc.notes.isNotBlank()) {
            "<div class='dash'></div><div class='sub'>Catatan: ${esc(doc.notes)}</div>"
        } else ""

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <style>
              @page { margin: 2mm; }
              body { font-family: monospace; font-size: 11px; color: #000; margin: 0; padding: 6px; width: 54mm; }
              .center { text-align: center; }
              .title { font-weight: 700; font-size: 13px; }
              .cat { font-weight: 700; font-size: 11px; margin-top: 4px; }
              .badge { display: inline-block; border: 1px solid #000; padding: 1px 6px; margin-top: 4px; font-weight: 700; font-size: 10px; }
              .dash { border-top: 1px dashed #444; margin: 6px 0; }
              table { width: 100%; border-collapse: collapse; }
              td { vertical-align: top; padding: 1px 0; font-size: 10.5px; }
              td.lbl { text-align: left; padding-right: 4px; }
              td.val { text-align: right; font-weight: 600; }
              tr.bold td { font-weight: 700; font-size: 11.5px; }
              .sec-title { font-weight: 700; margin: 4px 0 2px; text-transform: uppercase; font-size: 10.5px; }
              .item { margin-bottom: 4px; }
              .item-title { font-weight: 700; font-size: 11px; }
              .sub { font-size: 9.5px; color: #222; }
            </style></head><body>
              <div class="center">
                <div class="title">$storeName</div>
                ${if (settings.storeAddress.isNotBlank()) "<div class='sub'>${esc(settings.storeAddress)}</div>" else ""}
                <div class="cat">${esc(doc.categoryTitle)}</div>
                <div class="badge">${esc(doc.docNumber)} • ${esc(doc.badgeText)}</div>
              </div>
              <div class="dash"></div>
              <table>$metaHtml</table>
              <div class="dash"></div>
              $sectionsHtml
              $itemsHtml
              <table>$sumHtml</table>
              $notesHtml
              <div class="dash"></div>
              <div class="center sub">Dicetak: ${esc(FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString()))}</div>
            </body></html>
        """.trimIndent()
    }

    private fun buildA4Html(doc: PrintableLogisticsDoc, settings: StoreSettings): String {
        val storeName = esc(settings.storeName.ifBlank { "KasirPro POS" })
        val metaHtml = doc.metaRows.joinToString("") { (k, v) ->
            "<tr><td class='m-k'>${esc(k)}</td><td class='m-v'>${esc(v)}</td></tr>"
        }
        val sectionsHtml = doc.sections.joinToString("") { (title, rows) ->
            val rowsHtml = rows.joinToString("") { r ->
                val cls = if (r.isBold) " class='bold-row'" else ""
                "<tr$cls><td>${esc(r.label)}</td><td class='num'>${esc(r.value)}</td></tr>"
            }
            "<h3>${esc(title)}</h3><table class='grid'>$rowsHtml</table>"
        }
        val itemsHtml = if (doc.items.isNotEmpty()) {
            val bodyRows = doc.items.mapIndexed { idx, item ->
                val subHtml = if (item.subtitle.isNotBlank()) "<div class='item-sub'>${esc(item.subtitle)}</div>" else ""
                """
                <tr>
                  <td class='ctr'>${idx + 1}</td>
                  <td class='mono'>${esc(item.sku)}</td>
                  <td><b>${esc(item.title)}</b>$subHtml</td>
                  <td class='num'>${esc(item.qtyText)}</td>
                  <td class='ctr'>${esc(item.unit)}</td>
                  <td class='num mono'>${esc(item.unitPriceText)}</td>
                  <td class='num mono'>${esc(item.subtotalText)}</td>
                </tr>
                """.trimIndent()
            }.joinToString("")
            """
            <h3>${esc(doc.itemsTitle)}</h3>
            <table class='grid'>
              <thead><tr>
                <th>No</th><th>SKU</th><th>Nama Barang</th><th class='num'>${esc(doc.itemQtyHeader)}</th><th>Satuan</th><th class='num'>${esc(doc.itemPriceHeader)}</th><th class='num'>${esc(doc.itemSubtotalHeader)}</th>
              </tr></thead>
              <tbody>$bodyRows</tbody>
            </table>
            """.trimIndent()
        } else ""

        val sumHtml = doc.summaryRows.joinToString("") { r ->
            val cls = if (r.isBold) " class='sum-bold'" else ""
            "<tr$cls><td>${esc(r.label)}</td><td class='num mono'>${esc(r.value)}</td></tr>"
        }
        val sigHtml = doc.signatures.joinToString("") { s ->
            "<div class='sig-box'><div class='sig-lbl'>${esc(s)}</div><div class='sig-line'>( ________________ )</div></div>"
        }
        val notesHtml = if (doc.notes.isNotBlank()) {
            "<div class='notes'><b>Catatan:</b> ${esc(doc.notes).replace("\n", "<br/>")}</div>"
        } else ""

        return """
            <!DOCTYPE html><html><head><meta charset="utf-8"/>
            <style>
              @page { size: A4; margin: 12mm; }
              body { font-family: sans-serif; color: #0F172A; font-size: 11px; margin: 0; }
              .hdr { display: flex; justify-content: space-between; border-bottom: 2px solid ${doc.accentHex}; padding-bottom: 10px; margin-bottom: 12px; }
              .store { font-size: 17px; font-weight: 800; color: ${doc.accentHex}; }
              .sub { font-size: 10px; color: #475569; margin-top: 2px; }
              .doc-box { text-align: right; }
              .doc-cat { font-size: 12px; font-weight: 800; color: #0F172A; }
              .doc-no { font-size: 14px; font-weight: 800; color: ${doc.accentHex}; font-family: monospace; margin-top: 2px; }
              .badge { display: inline-block; background: ${doc.softBgHex}; color: ${doc.accentHex}; border: 1px solid ${doc.accentHex}; border-radius: 4px; padding: 2px 8px; font-size: 9.5px; font-weight: 700; margin-top: 4px; }
              .meta { width: 100%; border-collapse: collapse; background: #F8FAFC; border: 1px solid #CBD5E1; margin-bottom: 12px; }
              .meta td { padding: 5px 8px; border-bottom: 1px solid #E2E8F0; font-size: 10.5px; }
              .m-k { width: 32%; color: #475569; font-weight: 600; }
              .m-v { color: #0F172A; font-weight: 600; }
              h3 { font-size: 11.5px; color: ${doc.accentHex}; margin: 10px 0 5px; text-transform: uppercase; }
              table.grid { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
              table.grid thead { display: table-header-group; }
              table.grid tr { break-inside: avoid; page-break-inside: avoid; }
              table.grid th { background: ${doc.accentHex}; color: #FFF; padding: 6px; font-size: 10px; text-align: left; }
              table.grid td { border: 1px solid #CBD5E1; padding: 5px 6px; font-size: 10px; vertical-align: top; }
              table.grid tr:nth-child(even) td { background: #F8FAFC; }
              tr.bold-row td { font-weight: 700; background: ${doc.softBgHex} !important; }
              .num { text-align: right !important; }
              .ctr { text-align: center !important; }
              .mono { font-family: monospace; }
              .item-sub { font-size: 9px; color: #64748B; margin-top: 2px; }
              .summary { width: 52%; margin-left: auto; border-collapse: collapse; margin-top: 8px; break-inside: avoid; page-break-inside: avoid; }
              .summary td { padding: 5px 8px; border: 1px solid #CBD5E1; font-size: 10.5px; }
              tr.sum-bold td { font-weight: 800; color: ${doc.accentHex}; background: ${doc.softBgHex}; }
              .notes { margin-top: 10px; padding: 8px; background: #FFFBEB; border: 1px solid #FCD34D; font-size: 10px; break-inside: avoid; page-break-inside: avoid; }
              .sigs { display: flex; justify-content: space-between; margin-top: 24px; gap: 16px; break-inside: avoid; page-break-inside: avoid; }
              .sig-box { flex: 1; text-align: center; }
              .sig-lbl { font-size: 10px; color: #475569; margin-bottom: 36px; }
              .sig-line { font-size: 10px; color: #0F172A; font-weight: 600; }
            </style></head><body>
              <div class='hdr'>
                <div>
                  <div class='store'>$storeName</div>
                  ${if (settings.storeAddress.isNotBlank()) "<div class='sub'>${esc(settings.storeAddress)}</div>" else ""}
                  ${if (settings.storePhone.isNotBlank()) "<div class='sub'>Telp: ${esc(settings.storePhone)}</div>" else ""}
                </div>
                <div class='doc-box'>
                  <div class='doc-cat'>${esc(doc.categoryTitle)}</div>
                  <div class='doc-no'>${esc(doc.docNumber)}</div>
                  <div class='badge'>${esc(doc.badgeText)}</div>
                </div>
              </div>
              <table class='meta'>$metaHtml</table>
              $sectionsHtml
              $itemsHtml
              ${if (sumHtml.isNotBlank()) "<table class='summary'>$sumHtml</table>" else ""}
              $notesHtml
              <div class='sigs'>$sigHtml</div>
            </body></html>
        """.trimIndent()
    }

    private fun renderA4Pdf(doc: PrintableLogisticsDoc, settings: StoreSettings, outputFile: File) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2 // 523f
        val bottomLimit = pageHeight - 44f
        val accent = Color.parseColor(doc.accentHex)
        val softBg = Color.parseColor(doc.softBgHex)
        val storeName = settings.storeName.ifBlank { "KasirPro POS" }
        val printedAt = FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())

        val storeTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 14.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docCatPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val docNoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 7.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 9.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaKeyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569"); textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaValPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 7.8f
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 7.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B"); textSize = 7f
        }
        val cellMonoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 7.6f; typeface = Typeface.MONOSPACE
        }
        val sumBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 8.3f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sumBoldMonoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 8.1f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569"); textSize = 7.8f
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 8f
        }
        val sigLinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val accentFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.FILL }
        val accentStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val accentLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 1.8f }
        val softFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softBg; style = Paint.Style.FILL }
        val zebraFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.65f }
        val metaRowLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val noteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFBEB"); style = Paint.Style.FILL }
        val noteBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FCD34D"); style = Paint.Style.STROKE; strokeWidth = 0.8f }

        // 7-column layout matching buildA4Html (sum = 523f == contentWidth)
        val colWidths = floatArrayOf(24f, 76f, 175f, 38f, 42f, 82f, 86f)
        val colLefts = FloatArray(colWidths.size).apply {
            var x = margin
            for (i in indices) {
                this[i] = x
                x += colWidths[i]
            }
        }

        val pdf = PdfDocument()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = margin

        fun drawRightText(c: Canvas, text: String, rightX: Float, baselineY: Float, paint: TextPaint) {
            c.drawText(text, rightX - paint.measureText(text), baselineY, paint)
        }

        fun drawCenterText(c: Canvas, text: String, centerX: Float, baselineY: Float, paint: TextPaint) {
            c.drawText(text, centerX - paint.measureText(text) / 2f, baselineY, paint)
        }

        fun makeLayout(text: String, paint: TextPaint, widthPx: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(16))
                .setAlignment(align)
                .setLineSpacing(1.2f, 1f)
                .build()
        }

        fun finishPage() {
            val p = page ?: return
            val c = canvas ?: return
            c.drawLine(margin, pageHeight - 30f, pageWidth - margin, pageHeight - 30f, borderPaint)
            c.drawText("$storeName • ${doc.docNumber}", margin, pageHeight - 17f, mutedPaint)
            drawRightText(c, "Hal. $pageNum • $printedAt", pageWidth - margin, pageHeight - 17f, mutedPaint)
            pdf.finishPage(p)
            page = null
            canvas = null
        }

        fun startPage() {
            finishPage()
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page!!.canvas.apply { drawColor(Color.WHITE) }
            y = margin
        }

        fun ensureSpace(h: Float): Boolean {
            if (y + h > bottomLimit) {
                startPage()
                return true
            }
            return false
        }

        fun drawItemsTableHeader() {
            val c = canvas ?: return
            val headerH = 19f
            c.drawRect(margin, y, margin + contentWidth, y + headerH, accentFillPaint)
            val headers = arrayOf(
                "No",
                "SKU",
                "Nama Barang",
                doc.itemQtyHeader,
                "Satuan",
                doc.itemPriceHeader,
                doc.itemSubtotalHeader
            )
            val baseY = y + 12.5f
            for (i in headers.indices) {
                val left = colLefts[i]
                val w = colWidths[i]
                when (i) {
                    0, 4 -> drawCenterText(c, headers[i], left + w / 2f, baseY, thPaint)
                    3, 5, 6 -> drawRightText(c, headers[i], left + w - 4f, baseY, thPaint)
                    else -> c.drawText(headers[i], left + 4f, baseY, thPaint)
                }
            }
            y += headerH
        }

        startPage()

        // 1. HEADER (.hdr)
        run {
            val c = canvas!!
            val leftMaxW = (contentWidth * 0.48f).toInt()
            var leftY = y
            val storeLayout = makeLayout(storeName, storeTitlePaint, leftMaxW)
            c.save(); c.translate(margin, leftY); storeLayout.draw(c); c.restore()
            leftY += storeLayout.height + 2f
            if (settings.storeAddress.isNotBlank()) {
                val addrLayout = makeLayout(settings.storeAddress, mutedPaint, leftMaxW)
                c.save(); c.translate(margin, leftY); addrLayout.draw(c); c.restore()
                leftY += addrLayout.height + 1.5f
            }
            if (settings.storePhone.isNotBlank()) {
                val phoneTxt = "Telp: ${settings.storePhone}"
                c.drawText(phoneTxt, margin, leftY - mutedPaint.ascent(), mutedPaint)
                leftY += mutedPaint.textSize + 3f
            }

            val rightX = margin + contentWidth
            var rightY = y
            val catLayout = makeLayout(doc.categoryTitle, docCatPaint, (contentWidth * 0.50f).toInt(), Layout.Alignment.ALIGN_OPPOSITE)
            c.save(); c.translate(rightX - catLayout.width, rightY); catLayout.draw(c); c.restore()
            rightY += catLayout.height + 2f
            drawRightText(c, doc.docNumber, rightX, rightY - docNoPaint.ascent(), docNoPaint)
            rightY += docNoPaint.textSize + 5f

            if (doc.badgeText.isNotBlank()) {
                val padX = 7f
                val badgeH = 14f
                val badgeW = badgeTextPaint.measureText(doc.badgeText) + padX * 2
                val badgeLeft = rightX - badgeW
                c.drawRoundRect(badgeLeft, rightY, rightX, rightY + badgeH, 3f, 3f, softFillPaint)
                c.drawRoundRect(badgeLeft, rightY, rightX, rightY + badgeH, 3f, 3f, accentStrokePaint)
                drawCenterText(c, doc.badgeText, badgeLeft + badgeW / 2f, rightY + 9.8f, badgeTextPaint)
                rightY += badgeH + 2f
            }

            y = maxOf(leftY, rightY) + 7f
            c.drawLine(margin, y, rightX, y, accentLinePaint)
            y += 10f
        }

        // 2. METADATA TABLE (.meta)
        if (doc.metaRows.isNotEmpty()) {
            val keyW = contentWidth * 0.32f
            val valW = contentWidth - keyW
            val metaLayouts = doc.metaRows.map { (k, v) ->
                val kl = makeLayout(k, metaKeyPaint, (keyW - 14f).toInt())
                val vl = makeLayout(v, metaValPaint, (valW - 14f).toInt())
                val rowH = maxOf(kl.height, vl.height) + 7.5f
                Triple(kl, vl, rowH)
            }
            val totalMetaH = metaLayouts.sumOf { it.third.toDouble() }.toFloat()
            ensureSpace(totalMetaH.coerceAtMost(bottomLimit - margin))
            val boxTop = y
            val c = canvas!!
            c.drawRect(margin, boxTop, margin + contentWidth, boxTop + totalMetaH, zebraFillPaint)
            var rowY = boxTop
            metaLayouts.forEachIndexed { idx, (kl, vl, rowH) ->
                c.save(); c.translate(margin + 7f, rowY + (rowH - kl.height) / 2f); kl.draw(c); c.restore()
                c.save(); c.translate(margin + keyW + 7f, rowY + (rowH - vl.height) / 2f); vl.draw(c); c.restore()
                rowY += rowH
                if (idx < metaLayouts.lastIndex) {
                    c.drawLine(margin, rowY, margin + contentWidth, rowY, metaRowLinePaint)
                }
            }
            c.drawRect(margin, boxTop, margin + contentWidth, rowY, borderPaint)
            y = rowY + 10f
        }

        // 3. KEY-VALUE SECTIONS (.sections - e.g. Laporan EOD / SOD)
        doc.sections.forEach { (secTitle, rows) ->
            ensureSpace(34f)
            canvas!!.drawText(secTitle.uppercase(), margin, y + 9f, sectionTitlePaint)
            y += 13f
            val valColW = contentWidth * 0.36f
            val lblColW = contentWidth - valColW
            rows.forEachIndexed { idx, r ->
                val lp = if (r.isBold) cellBoldPaint else cellPaint
                val rp = if (r.isBold) sumBoldMonoPaint else cellMonoPaint
                val ll = makeLayout(r.label, lp, (lblColW - 12f).toInt())
                val rl = makeLayout(r.value, rp, (valColW - 12f).toInt(), Layout.Alignment.ALIGN_OPPOSITE)
                val rowH = maxOf(ll.height, rl.height) + 7.5f
                ensureSpace(rowH)
                val c = canvas!!
                when {
                    r.isBold -> c.drawRect(margin, y, margin + contentWidth, y + rowH, softFillPaint)
                    idx % 2 == 1 -> c.drawRect(margin, y, margin + contentWidth, y + rowH, zebraFillPaint)
                }
                c.drawRect(margin, y, margin + lblColW, y + rowH, borderPaint)
                c.drawRect(margin + lblColW, y, margin + contentWidth, y + rowH, borderPaint)
                c.save(); c.translate(margin + 6f, y + (rowH - ll.height) / 2f); ll.draw(c); c.restore()
                c.save(); c.translate(margin + lblColW + 6f, y + (rowH - rl.height) / 2f); rl.draw(c); c.restore()
                y += rowH
            }
            y += 9f
        }

        // 4. ITEMS TABLE (.grid - 7 bordered columns, matching buildA4Html)
        if (doc.items.isNotEmpty()) {
            ensureSpace(46f)
            canvas!!.drawText(doc.itemsTitle.uppercase(), margin, y + 9f, sectionTitlePaint)
            y += 13f
            drawItemsTableHeader()

            doc.items.forEachIndexed { idx, item ->
                val skuLayout = makeLayout(item.sku, cellMonoPaint, (colWidths[1] - 8f).toInt())
                val nameLayout = makeLayout(item.title, cellBoldPaint, (colWidths[2] - 8f).toInt())
                val subLayout = if (item.subtitle.isNotBlank()) {
                    makeLayout(item.subtitle, cellSubPaint, (colWidths[2] - 8f).toInt())
                } else null
                val nameBlockH = nameLayout.height + (subLayout?.let { it.height + 1.5f } ?: 0f)
                val rowH = maxOf(15.5f, maxOf(skuLayout.height.toFloat(), nameBlockH) + 6f)

                if (ensureSpace(rowH)) {
                    drawItemsTableHeader()
                }
                val c = canvas!!
                if (idx % 2 == 1) {
                    c.drawRect(margin, y, margin + contentWidth, y + rowH, zebraFillPaint)
                }
                // Cell borders
                for (i in colWidths.indices) {
                    val left = colLefts[i]
                    c.drawRect(left, y, left + colWidths[i], y + rowH, borderPaint)
                }
                val midBaseline = y + (rowH + cellPaint.textSize) / 2f - 1.5f

                // Col 0: No
                drawCenterText(c, "${idx + 1}", colLefts[0] + colWidths[0] / 2f, midBaseline, cellPaint)
                // Col 1: SKU
                c.save(); c.translate(colLefts[1] + 4f, y + (rowH - skuLayout.height) / 2f); skuLayout.draw(c); c.restore()
                // Col 2: Nama Barang + subtitle
                val nameTop = y + (rowH - nameBlockH) / 2f
                c.save(); c.translate(colLefts[2] + 4f, nameTop); nameLayout.draw(c); c.restore()
                if (subLayout != null) {
                    c.save(); c.translate(colLefts[2] + 4f, nameTop + nameLayout.height + 1.5f); subLayout.draw(c); c.restore()
                }
                // Col 3: Qty
                drawRightText(c, item.qtyText, colLefts[3] + colWidths[3] - 4f, midBaseline, cellPaint)
                // Col 4: Satuan
                drawCenterText(c, item.unit, colLefts[4] + colWidths[4] / 2f, midBaseline, cellPaint)
                // Col 5: Harga / HPP
                drawRightText(c, item.unitPriceText, colLefts[5] + colWidths[5] - 4f, midBaseline, cellMonoPaint)
                // Col 6: Subtotal
                drawRightText(c, item.subtotalText, colLefts[6] + colWidths[6] - 4f, midBaseline, cellMonoPaint)

                y += rowH
            }
            y += 8f
        }

        // 5. SUMMARY TABLE (.summary - right-aligned 52%, keep-together!)
        if (doc.summaryRows.isNotEmpty()) {
            val sumW = contentWidth * 0.52f
            val sumLeft = margin + contentWidth - sumW
            val sumLblW = sumW * 0.50f
            val sumValW = sumW - sumLblW
            val preparedSum = doc.summaryRows.map { r ->
                val lp = if (r.isBold) sumBoldPaint else cellPaint
                val rp = if (r.isBold) sumBoldMonoPaint else cellMonoPaint
                val ll = makeLayout(r.label, lp, (sumLblW - 12f).toInt())
                val rl = makeLayout(r.value, rp, (sumValW - 12f).toInt(), Layout.Alignment.ALIGN_OPPOSITE)
                val rowH = maxOf(17f, maxOf(ll.height, rl.height) + 7f)
                Triple(r, ll to rl, rowH)
            }
            val totalSumH = preparedSum.sumOf { it.third.toDouble() }.toFloat()
            ensureSpace(totalSumH + 4f)
            val c = canvas!!
            preparedSum.forEach { (r, layouts, rowH) ->
                val (ll, rl) = layouts
                if (r.isBold) {
                    c.drawRect(sumLeft, y, sumLeft + sumW, y + rowH, softFillPaint)
                }
                c.drawRect(sumLeft, y, sumLeft + sumLblW, y + rowH, borderPaint)
                c.drawRect(sumLeft + sumLblW, y, sumLeft + sumW, y + rowH, borderPaint)
                c.save(); c.translate(sumLeft + 6f, y + (rowH - ll.height) / 2f); ll.draw(c); c.restore()
                c.save(); c.translate(sumLeft + sumLblW + 6f, y + (rowH - rl.height) / 2f); rl.draw(c); c.restore()
                y += rowH
            }
            y += 10f
        }

        // 6. NOTES BOX (.notes - amber banner)
        val noteLayout = if (doc.notes.isNotBlank()) {
            makeLayout("Catatan: ${doc.notes}", notePaint, (contentWidth - 16f).toInt())
        } else null
        val noteBoxH = noteLayout?.let { it.height + 12f } ?: 0f
        val sigBlockH = if (doc.signatures.isNotEmpty()) 64f else 0f

        // Keep notes + signatures together when they fit comfortably on one page
        if (noteBoxH > 0f && sigBlockH > 0f && noteBoxH + sigBlockH + 18f <= bottomLimit - margin) {
            ensureSpace(noteBoxH + sigBlockH + 18f)
        }

        if (noteLayout != null) {
            ensureSpace(noteBoxH + 4f)
            val c = canvas!!
            c.drawRect(margin, y, margin + contentWidth, y + noteBoxH, noteBgPaint)
            c.drawRect(margin, y, margin + contentWidth, y + noteBoxH, noteBorderPaint)
            c.save(); c.translate(margin + 8f, y + 6f); noteLayout.draw(c); c.restore()
            y += noteBoxH + 10f
        }

        // 7. SIGNATURES (.sigs)
        if (doc.signatures.isNotEmpty()) {
            ensureSpace(sigBlockH)
            y += 14f
            val c = canvas!!
            val sigW = contentWidth / doc.signatures.size.coerceAtLeast(1)
            doc.signatures.forEachIndexed { idx, label ->
                val cx = margin + sigW * idx + sigW / 2f
                drawCenterText(c, label, cx, y, mutedPaint)
                drawCenterText(c, "( ________________ )", cx, y + 38f, sigLinePaint)
            }
        }

        finishPage()
        FileOutputStream(outputFile).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun renderDocumentBitmap(doc: PrintableLogisticsDoc, settings: StoreSettings): Bitmap {
        val width = 820
        val pad = 36f
        val contentWidth = (width - pad * 2).toInt()
        val accent = Color.parseColor(doc.accentHex)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 28f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val catPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 22f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 21f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 20f }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 21f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569"); textSize = 18f }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 19f; typeface = Typeface.MONOSPACE }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8"); strokeWidth = 2f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        val ops = mutableListOf<(Canvas) -> Unit>()
        var y = 32f

        fun addCentered(text: String, paint: TextPaint, gap: Float = 6f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            val top = y
            ops.add { c -> c.save(); c.translate(pad, top); layout.draw(c); c.restore() }
            y += layout.height + gap
        }

        fun addDash() {
            y += 10f
            val ly = y
            ops.add { c -> c.drawLine(pad, ly, width - pad, ly, dashPaint) }
            y += 14f
        }

        fun addRow(label: String, value: String, lPaint: TextPaint, rPaint: TextPaint, gap: Float = 8f) {
            val vW = if (value.isBlank()) 0f else rPaint.measureText(value) + 14f
            val lW = (contentWidth - vW).toInt().coerceAtLeast(180)
            val layout = StaticLayout.Builder.obtain(label, 0, label.length, lPaint, lW).build()
            val h = maxOf(layout.height.toFloat(), rPaint.textSize + 4f)
            val top = y
            ops.add { c ->
                c.save(); c.translate(pad, top); layout.draw(c); c.restore()
                if (value.isNotBlank()) c.drawText(value, width - pad - rPaint.measureText(value), top - rPaint.ascent(), rPaint)
            }
            y += h + gap
        }

        addCentered(settings.storeName.ifBlank { "KasirPro POS" }, titlePaint, 4f)
        if (settings.storeAddress.isNotBlank()) addCentered(settings.storeAddress, mutedPaint, 4f)
        addCentered(doc.categoryTitle, catPaint, 4f)
        addCentered("${doc.docNumber} • ${doc.badgeText}", badgePaint, 6f)
        addDash()

        doc.metaRows.forEach { (k, v) -> addRow(k, v, mutedPaint, bodyPaint) }
        addDash()

        doc.sections.forEach { (sec, rows) ->
            addCentered(sec.uppercase(), boldPaint, 6f)
            rows.forEach { r -> addRow(r.label, r.value, if (r.isBold) boldPaint else bodyPaint, if (r.isBold) boldPaint else monoPaint) }
            addDash()
        }

        if (doc.items.isNotEmpty()) {
            addCentered(doc.itemsTitle.uppercase(), boldPaint, 6f)
            doc.items.forEachIndexed { idx, item ->
                val sku = if (item.sku.isNotBlank()) "[${item.sku}] " else ""
                addRow("${idx + 1}. $sku${item.title}", "${item.qtyText} ${item.unit}", boldPaint, monoPaint, 3f)
                val subLeft = item.subtitle.ifBlank { "${item.unitPriceText}/unit" }
                addRow(subLeft, item.subtotalText, mutedPaint, monoPaint, 10f)
            }
            addDash()
        }

        doc.summaryRows.forEach { r ->
            addRow(r.label, r.value, if (r.isBold) boldPaint else bodyPaint, if (r.isBold) badgePaint else monoPaint)
        }
        if (doc.notes.isNotBlank()) {
            addDash()
            addRow("Catatan: ${doc.notes}", "", mutedPaint, mutedPaint)
        }
        addDash()
        addCentered("Dicetak: ${FormatUtils.formatDateTimeDisplay(FormatUtils.nowIsoString())}", mutedPaint, 16f)

        val totalHeight = y.toInt().coerceAtLeast(360) + 20
        val bmp = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        ops.forEach { it(c) }
        return bmp
    }
}
