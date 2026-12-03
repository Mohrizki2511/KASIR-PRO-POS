package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.config.ApiConfig
import java.io.File
import java.io.FileOutputStream

object AppUserGuideExporter {

    const val GUIDE_FILE_NAME = "Panduan_Penggunaan_KasirPro_POS.pdf"

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
    private const val TOP_Y = 38f
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 44f

    private sealed interface GuideBlock {
        data class SectionHeader(val sectionNumber: String, val title: String) : GuideBlock
        data class Paragraph(val text: String, val bold: Boolean = false) : GuideBlock
        data class Bullet(val text: String) : GuideBlock
        data class Callout(val title: String, val body: String, val isHighlight: Boolean = false) : GuideBlock
    }

    fun generateGuidePdf(context: Context): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, GUIDE_FILE_NAME)

        val blocks = buildGuideBlocks()
        val pdf = PdfDocument()

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E676") }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0369A1") }
        val calloutInfoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFF6FF") }
        val calloutInfoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3B82F6")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val calloutGreenBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFDF5") }
        val calloutGreenBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 9.5f
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.8f
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val calloutBlueTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val calloutGreenTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.2f
        }

        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = TOP_Y

        fun finishCurrentPage() {
            val activePage = page ?: return
            val activeCanvas = canvas ?: return
            activeCanvas.drawLine(MARGIN_X, PAGE_HEIGHT - 30f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 30f, dividerPaint)
            activeCanvas.drawText(
                "KasirPro POS v${ApiConfig.APP_API_VERSION} • Buku Panduan Penggunaan Aplikasi Multi-Cabang",
                MARGIN_X,
                PAGE_HEIGHT - 16f,
                footerPaint
            )
            val pageLabel = "Hal. $pageNum"
            val labelWidth = footerPaint.measureText(pageLabel)
            activeCanvas.drawText(
                pageLabel,
                PAGE_WIDTH - MARGIN_X - labelWidth,
                PAGE_HEIGHT - 16f,
                footerPaint
            )
            pdf.finishPage(activePage)
            page = null
            canvas = null
        }

        fun startNewPage(isFirst: Boolean) {
            finishCurrentPage()
            pageNum++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            page = pdf.startPage(pageInfo)
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)

            if (isFirst) {
                val bannerRect = RectF(0f, 0f, PAGE_WIDTH.toFloat(), 96f)
                canvas!!.drawRect(bannerRect, headerBgPaint)
                canvas!!.drawRect(RectF(0f, 92f, PAGE_WIDTH.toFloat(), 96f), accentPaint)
                canvas!!.drawText("PANDUAN PENGGUNAAN KASIRPRO POS", MARGIN_X, 38f, titlePaint)
                canvas!!.drawText(
                    "Operasional Multi-Cabang • Cluster Harga Gross Margin • SOD/EOD • PKM-Minor • Member Lintas Cabang",
                    MARGIN_X,
                    58f,
                    subtitlePaint
                )
                canvas!!.drawText(
                    "Versi Aplikasi: v${ApiConfig.APP_API_VERSION}  |  Diperuntukkan bagi Owner, Admin Cabang & Kasir",
                    MARGIN_X,
                    75f,
                    subtitlePaint
                )
                y = 114f
            } else {
                canvas!!.drawText(
                    "Panduan Penggunaan Aplikasi — KasirPro POS Multi-Cabang",
                    MARGIN_X,
                    26f,
                    footerPaint
                )
                canvas!!.drawLine(MARGIN_X, 32f, PAGE_WIDTH - MARGIN_X, 32f, dividerPaint)
                y = 46f
            }
        }

        fun makeLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.5f, 1.0f)
                .setIncludePad(false)
                .build()
        }

        fun measureBlockHeight(block: GuideBlock): Float {
            return when (block) {
                is GuideBlock.SectionHeader -> {
                    val titleLayout = makeLayout(block.title, sectionTitlePaint, (CONTENT_WIDTH - 34f).toInt())
                    maxOf(24f, titleLayout.height.toFloat() + 6f) + 8f
                }
                is GuideBlock.Paragraph -> {
                    val paint = if (block.bold) bodyBoldPaint else bodyPaint
                    makeLayout(block.text, paint, CONTENT_WIDTH.toInt()).height.toFloat() + 6f
                }
                is GuideBlock.Bullet -> {
                    makeLayout(block.text, bodyPaint, (CONTENT_WIDTH - 16f).toInt()).height.toFloat() + 5f
                }
                is GuideBlock.Callout -> {
                    val titleLayout = makeLayout(block.title, calloutBlueTitlePaint, (CONTENT_WIDTH - 24f).toInt())
                    val bodyLayout = makeLayout(block.body, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
                    titleLayout.height + bodyLayout.height + 20f + 8f
                }
            }
        }

        startNewPage(isFirst = true)

        blocks.forEach { block ->
            val blockHeight = measureBlockHeight(block)
            if (y + blockHeight > BOTTOM_LIMIT && y > TOP_Y + 30f) {
                startNewPage(isFirst = false)
            }
            val c = canvas!!

            when (block) {
                is GuideBlock.SectionHeader -> {
                    y += 4f
                    val badgeRect = RectF(MARGIN_X, y, MARGIN_X + 24f, y + 20f)
                    c.drawRoundRect(badgeRect, 6f, 6f, badgePaint)
                    c.drawText(block.sectionNumber, MARGIN_X + 12f, y + 13.5f, badgeTextPaint)

                    val titleLayout = makeLayout(block.title, sectionTitlePaint, (CONTENT_WIDTH - 34f).toInt())
                    c.save()
                    c.translate(MARGIN_X + 32f, y + 3f)
                    titleLayout.draw(c)
                    c.restore()

                    y += maxOf(22f, titleLayout.height.toFloat() + 4f) + 4f
                    c.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)
                    y += 8f
                }

                is GuideBlock.Paragraph -> {
                    val paint = if (block.bold) bodyBoldPaint else bodyPaint
                    val layout = makeLayout(block.text, paint, CONTENT_WIDTH.toInt())
                    c.save()
                    c.translate(MARGIN_X, y)
                    layout.draw(c)
                    c.restore()
                    y += layout.height + 6f
                }

                is GuideBlock.Bullet -> {
                    c.drawText("•", MARGIN_X + 4f, y + 9.5f, bodyBoldPaint)
                    val layout = makeLayout(block.text, bodyPaint, (CONTENT_WIDTH - 16f).toInt())
                    c.save()
                    c.translate(MARGIN_X + 16f, y)
                    layout.draw(c)
                    c.restore()
                    y += layout.height + 5f
                }

                is GuideBlock.Callout -> {
                    val titlePaintToUse = if (block.isHighlight) calloutGreenTitlePaint else calloutBlueTitlePaint
                    val titleLayout = makeLayout(block.title, titlePaintToUse, (CONTENT_WIDTH - 24f).toInt())
                    val bodyLayout = makeLayout(block.body, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
                    val boxH = titleLayout.height + bodyLayout.height + 20f
                    val boxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH)
                    c.drawRoundRect(boxRect, 8f, 8f, if (block.isHighlight) calloutGreenBg else calloutInfoBg)
                    c.drawRoundRect(boxRect, 8f, 8f, if (block.isHighlight) calloutGreenBorder else calloutInfoBorder)

                    c.save()
                    c.translate(MARGIN_X + 12f, y + 8f)
                    titleLayout.draw(c)
                    c.restore()

                    c.save()
                    c.translate(MARGIN_X + 12f, y + 12f + titleLayout.height)
                    bodyLayout.draw(c)
                    c.restore()

                    y += boxH + 8f
                }
            }
        }

        finishCurrentPage()
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    fun shareGuidePdf(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Panduan Penggunaan KasirPro POS Multi-Cabang")
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Bagikan Panduan Penggunaan (PDF)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openGuidePdf(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Buka Panduan PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun buildGuideBlocks(): List<GuideBlock> = listOf(
        GuideBlock.Callout(
            title = "Alur Singkat Memulai Aplikasi (Owner Pertama Kali)",
            body = "1) Login memakai akun Owner -> 2) Buat Cluster Harga (Gross Margin) & Cabang di menu Lainnya -> 3) Input/Import Katalog Produk, atur BKL, Minor & PKM -> 4) Terima stok dari Supplier di Toko Pusat lalu Transfer Stok ke cabang -> 5) Buat akun Admin Cabang & Kasir untuk operasional kasir harian.",
            isHighlight = true
        ),

        GuideBlock.SectionHeader("1", "Peran Pengguna & Hak Akses"),
        GuideBlock.Bullet("OWNER (Pemilik / Pusat): Akses manajemen & monitoring penuh seluruh cabang (tanpa mesin kasir POS). Mengatur cabang, cluster harga, master produk & HPP, pembayaran hutang terpusat, memutus sengketa retur 2-arah, parameter PKM, pindah cabang aktif, serta melihat Laporan Keuangan & Konsolidasi Semua Cabang."),
        GuideBlock.Bullet("ADMIN DC (Distributor Center / Gudang Pusat): Terikat khusus di Cabang Pusat/HO (tanpa mesin kasir POS & tanpa laporan laba/HPP konsolidasi). Mengelola PO Induk & PO Buffer DC ke Supplier, penerimaan faktur + penyesuaian qty/SKU fisik, mengaktifkan SKU untuk cabang baru (dari 0 SKU aktif), mengirim Draft Kiriman DC (mengunci stok reservedQty), otorisasi retur BTA > 24 jam, Receipt/Tolak retur cabang, serta disposisi Bad Stock DC."),
        GuideBlock.Bullet("ADMIN CABANG (Kepala Toko): Mengelola operasional 1 cabang tempat ia ditugaskan. Menjalankan SOD/EOD cabang, Safe Drop, opname stok cabang, menerima faktur supplier khusus produk BKL, Simpan Draft (Receipt) kiriman DC, mengajukan/menerima PO cabang, membuat Retur Cabang ke DC (BTA/BRP/BL/BKE) serta menindaklanjuti Tolak Retur 2-arah."),
        GuideBlock.Bullet("KASIR: Membuka & menutup shift kasir setelah SOD dibuka, melakukan transaksi penjualan di menu Kasir, Hold Bill, cetak struk Bluetooth, mencatat pengeluaran kasir, serta melayani member lintas cabang."),

        GuideBlock.SectionHeader("2", "Manajemen Cabang, Cluster Harga & Aktivasi SKU (0 SKU Awal)"),
        GuideBlock.Paragraph(
            text = "Owner mengatur Cluster Harga Gross Margin untuk cabang. Cabang retail baru dimulai dengan 0 SKU aktif sampai DC / Owner mengaktifkan SKU pilihan atau menyalin dari cabang lain.",
            bold = false
        ),
        GuideBlock.Bullet("Buka menu Lainnya -> Cluster Harga Cabang (Gross Margin) -> Tambah Cluster (contoh: Kota A 25%, Luar Kota 30%). Harga Jual otomatis = HPP / (1 - Margin%)."),
        GuideBlock.Bullet("Buka Lainnya -> Aktivasi SKU Cabang (0 SKU Awal): pilih cabang tujuan, centang SKU terpilih / per kategori atau tekan \"Salin dari Cabang Lain\". Aturan PKM, Min Display, Max Rak, Minor, Lead Time & Safety Stock ikut disalin otomatis."),
        GuideBlock.Bullet("Owner dapat berpindah cabang aktif kapan saja melalui badge cabang di header atau tombol \"Ganti Cabang Aktif\"."),

        GuideBlock.SectionHeader("3", "Katalog Produk, Barang Kirim Langsung (BKL) & Parameter PKM-Minor"),
        GuideBlock.Bullet("Master produk, HPP, harga jual dasar, satuan bertingkat, dan harga grosir dikelola terpusat oleh Owner / Admin DC di menu Produk."),
        GuideBlock.Bullet("Status BKL (Barang Kirim Langsung): Aktifkan switch BKL pada produk tertentu (mis. roti/susu segar) agar Admin Cabang dapat menerima faktur langsung dari supplier tanpa menunggu pengiriman DC."),
        GuideBlock.Bullet("Pengaturan PKM per Cabang: Buka Lainnya -> Atur PKM & Batas Minor Stok. Tiap cabang memiliki PKM sendiri sesuai riwayat penjualannya."),
        GuideBlock.Callout(
            title = "Rumus PKM & Batas Minor Otomatis",
            body = "• PKM = (Rata-rata Penjualan Harian x Lead Time) + Safety Stock.\n• Rata-rata dihitung dari jendela 4–8 minggu dengan otomatis membuang hari lonjakan ekstrem.\n• Kebutuhan PO = PKM - (Stok Saat Ini + Barang Dalam Perjalanan), dibulatkan ke kelipatan Minor.",
            isHighlight = false
        ),

        GuideBlock.SectionHeader("4", "Siklus Toko Harian: SOD, Shift Kasir, Safe Drop & EOD"),
        GuideBlock.Bullet("Start of Day (SOD): Wajib dijalankan setiap awal hari bisnis sebelum kasir membuka shift."),
        GuideBlock.Bullet("Safe Drop / Setor Brankas: Catat pemindahan kas laci berlebih ke brankas/bank dengan audit trail lengkap."),
        GuideBlock.Bullet("End of Day (EOD) & PO Otomatis: Pastikan semua shift ditutup. Saat EOD selesai, sistem memeriksa SKU di bawah PKM dan membentuk draft PO Otomatis menuju DC."),

        GuideBlock.SectionHeader("5", "Sistem Distributor Center (DC), PO Induk & Draft Kiriman"),
        GuideBlock.Bullet("Hub Distributor Center (DC): Buka menu Lainnya -> Hub Distributor Center (DC). DC menampung stok dari Supplier untuk memenuhi PO cabang."),
        GuideBlock.Bullet("PO Induk & PO Buffer DC: Admin DC / Owner menggabungkan PO cabang non-BKL berstatus SUBMITTED menjadi Draft PO Induk per Supplier, atau membuat PO Buffer DC. Saat barang datang, sesuaikan qty/SKU fisik & faktur sebelum menekan Receipt ke stok DC."),
        GuideBlock.Bullet("Draft Kiriman & Penguncian Stok (Reserved Qty): Saat DC mengirim barang ke cabang, stok siap kirim DC dikunci sebagai Reserved Qty (stok fisik DC tidak berkurang sampai cabang menekan \"Simpan Draft / Receipt\")."),

        GuideBlock.SectionHeader("6", "Retur Cabang ke DC 2-Arah (BTA, BRP, BL, BKE) & Bad Stock DC"),
        GuideBlock.Bullet("BTA (Barang Tidak Ada): Wajib pilih No. Referensi Draft Kiriman DC. Batas maksimal 1x24 jam sejak Receipt cabang (jika lewat, butuh otorisasi Owner/Admin DC). Jika di-Receipt DC -> masuk stok siap jual DC."),
        GuideBlock.Bullet("BRP (Barang Rusak Pengiriman) & BKE (Barang Expired Toko): BRP wajib No. Ref Draft, sedangkan BKE tanpa No. Ref. Jika di-Receipt DC -> masuk ke Bad Stock DC (terpisah dari stok siap jual, untuk dimusnahkan / klaim supplier)."),
        GuideBlock.Bullet("BL (Barang Lebih): Wajib No. Ref Draft. Kondisi 1: Simpan di Cabang (+stok cabang, potong stok DC). Kondisi 2: Retur ke DC (masuk Draft DC, menambah stok siap jual DC setelah Receipt)."),
        GuideBlock.Bullet("Alur Draft & Sengketa 2-Arah: Semua retur (selain BL Simpan Cabang) menjadi Draft di DC. Jika DC menolak (\"Tolak Retur\"), cabang menerima status Tolak Retur untuk menyetujui atau menyanggah kembali sampai Owner memberi keputusan final jika perlu."),

        GuideBlock.SectionHeader("7", "Mutasi Stok Harian (MAT In / MAT Out) & Laporan Export"),
        GuideBlock.Bullet("Tabel Mutasi Stok Harian kini memisahkan kolom In, MAT In (transfer masuk/batal), Out (termasuk catatan retur BTA/BRP/BKE), dan MAT Out (transfer keluar/BL DC) beserta kolom BL masuk di In."),
        GuideBlock.Bullet("Laporan Keuangan, Laba Rugi, Konsolidasi Cabang & Export (.xlsx/.pdf/.csv) dapat diakses Owner melalui tab Laporan dan menu Lainnya -> Export Laporan.")
    )
}
