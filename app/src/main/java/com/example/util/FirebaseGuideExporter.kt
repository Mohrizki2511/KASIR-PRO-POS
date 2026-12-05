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

object FirebaseGuideExporter {

    const val GUIDE_FILE_NAME = "Panduan_Instalasi_Firebase_KasirPro.pdf"

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
    private const val TOP_Y = 38f
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 44f

    private sealed interface GuideBlock {
        data class SectionHeader(val stepNumber: String, val title: String) : GuideBlock
        data class Paragraph(val text: String, val bold: Boolean = false) : GuideBlock
        data class Bullet(val text: String) : GuideBlock
        data class CodeBlock(val title: String, val code: String) : GuideBlock
        data class Callout(val title: String, val body: String, val isWarning: Boolean = false) : GuideBlock
        data class SpacerBlock(val height: Float) : GuideBlock
    }

    fun generateGuidePdf(context: Context): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, GUIDE_FILE_NAME)

        val blocks = buildGuideBlocks()
        val pdf = PdfDocument()

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E676") }
        val stepBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#065F46") }
        val codeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        val codeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val calloutInfoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECFDF5") }
        val calloutInfoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val calloutWarnBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFBEB") }
        val calloutWarnBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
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
        val stepBadgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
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
        val codeTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 8.2f
            typeface = Typeface.MONOSPACE
        }
        val calloutTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val calloutWarnTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B45309")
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
                "KasirPro POS v${ApiConfig.APP_API_VERSION} • Panduan Deploy Firebase (Spark Plan)",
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
                canvas!!.drawText("PANDUAN INSTALASI & DEPLOY FIREBASE", MARGIN_X, 38f, titlePaint)
                canvas!!.drawText(
                    "KasirPro POS (Android Native) • Firebase Authentication & Cloud Firestore (Spark Plan)",
                    MARGIN_X,
                    58f,
                    subtitlePaint
                )
                canvas!!.drawText(
                    "Package ID: com.kasirpro.pos  |  Domain Auth Virtual: @${ApiConfig.VIRTUAL_EMAIL_DOMAIN}  |  Versi App: v${ApiConfig.APP_API_VERSION}",
                    MARGIN_X,
                    75f,
                    subtitlePaint
                )
                y = 114f
            } else {
                canvas!!.drawText(
                    "Panduan Instalasi Firebase — KasirPro POS",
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
                is GuideBlock.CodeBlock -> {
                    val titleH = if (block.title.isNotBlank()) 16f else 0f
                    val codeLayout = makeLayout(block.code, codePaint, (CONTENT_WIDTH - 20f).toInt())
                    titleH + codeLayout.height.toFloat() + 18f + 8f
                }
                is GuideBlock.Callout -> {
                    val titleLayout = makeLayout(block.title, calloutTitlePaint, (CONTENT_WIDTH - 24f).toInt())
                    val bodyLayout = makeLayout(block.body, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
                    titleLayout.height + bodyLayout.height + 20f + 8f
                }
                is GuideBlock.SpacerBlock -> block.height
            }
        }

        startNewPage(isFirst = true)

        fun drawCodeBlockBox(title: String, code: String) {
            val c = canvas!!
            val titleH = if (title.isNotBlank()) 15f else 0f
            val codeLayout = makeLayout(code, codePaint, (CONTENT_WIDTH - 20f).toInt())
            val boxH = titleH + codeLayout.height + 16f
            val boxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH)
            c.drawRoundRect(boxRect, 8f, 8f, codeBgPaint)
            c.drawRoundRect(boxRect, 8f, 8f, codeBorderPaint)

            var innerY = y + 8f
            if (title.isNotBlank()) {
                c.drawText(title, MARGIN_X + 10f, innerY + 8f, codeTitlePaint)
                innerY += 15f
            }
            c.save()
            c.translate(MARGIN_X + 10f, innerY)
            codeLayout.draw(c)
            c.restore()
            y += boxH + 8f
        }

        blocks.forEach { block ->
            val blockHeight = measureBlockHeight(block)
            if (block is GuideBlock.CodeBlock && blockHeight > (BOTTOM_LIMIT - 46f)) {
                var remaining = block.code.split("\n")
                var isFirstChunk = true
                while (remaining.isNotEmpty()) {
                    if (BOTTOM_LIMIT - y < 110f) {
                        startNewPage(isFirst = false)
                    }
                    val chunkTitle = if (isFirstChunk) block.title else "${block.title} (lanjutan)"
                    val titleH = if (chunkTitle.isNotBlank()) 16f else 0f
                    val availForCode = (BOTTOM_LIMIT - y - titleH - 26f).coerceAtLeast(30f)
                    var takeCount = 1
                    while (takeCount < remaining.size) {
                        val candidate = remaining.subList(0, takeCount + 1).joinToString("\n")
                        val h = makeLayout(candidate, codePaint, (CONTENT_WIDTH - 20f).toInt()).height.toFloat()
                        if (h <= availForCode) {
                            takeCount++
                        } else {
                            break
                        }
                    }
                    val chunkCode = remaining.subList(0, takeCount).joinToString("\n")
                    drawCodeBlockBox(chunkTitle, chunkCode)
                    remaining = remaining.drop(takeCount)
                    isFirstChunk = false
                    if (remaining.isNotEmpty()) {
                        startNewPage(isFirst = false)
                    }
                }
                return@forEach
            }

            if (y + blockHeight > BOTTOM_LIMIT && y > TOP_Y + 30f) {
                startNewPage(isFirst = false)
            }
            val c = canvas!!

            when (block) {
                is GuideBlock.SectionHeader -> {
                    y += 4f
                    val badgeRect = RectF(MARGIN_X, y, MARGIN_X + 24f, y + 20f)
                    c.drawRoundRect(badgeRect, 6f, 6f, stepBadgePaint)
                    c.drawText(block.stepNumber, MARGIN_X + 12f, y + 13.5f, stepBadgeTextPaint)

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

                is GuideBlock.CodeBlock -> {
                    drawCodeBlockBox(block.title, block.code)
                }

                is GuideBlock.Callout -> {
                    val titlePaintToUse = if (block.isWarning) calloutWarnTitlePaint else calloutTitlePaint
                    val titleLayout = makeLayout(block.title, titlePaintToUse, (CONTENT_WIDTH - 24f).toInt())
                    val bodyLayout = makeLayout(block.body, bodyPaint, (CONTENT_WIDTH - 24f).toInt())
                    val boxH = titleLayout.height + bodyLayout.height + 20f
                    val boxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH)
                    c.drawRoundRect(boxRect, 8f, 8f, if (block.isWarning) calloutWarnBg else calloutInfoBg)
                    c.drawRoundRect(boxRect, 8f, 8f, if (block.isWarning) calloutWarnBorder else calloutInfoBorder)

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

                is GuideBlock.SpacerBlock -> {
                    y += block.height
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
                putExtra(Intent.EXTRA_SUBJECT, "Panduan Instalasi Firebase KasirPro POS")
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Bagikan Panduan Instalasi Firebase (PDF)")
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
            title = "Ringkasan Arsitektur (Spark Plan — Gratis)",
            body = "KasirPro POS berjalan langsung menggunakan Firebase Android SDK tanpa server perantara (GAS) dan tanpa Cloud Functions berbayar. Cukup aktifkan Firebase Authentication (Email/Password) dan Cloud Firestore database (default). Mode offline sudah aktif otomatis via Firestore PersistentCache."
        ),

        GuideBlock.SectionHeader("1", "Buat Project Firebase Baru"),
        GuideBlock.Bullet("Buka browser dan login ke Firebase Console: https://console.firebase.google.com menggunakan akun Google Anda."),
        GuideBlock.Bullet("Klik tombol \"Add project\" (Buat proyek), masukkan nama proyek (contoh: kasirpro-pos-toko)."),
        GuideBlock.Bullet("Google Analytics boleh diaktifkan atau dinonaktifkan (opsional), lalu klik \"Create project\" dan tunggu hingga selesai."),

        GuideBlock.SectionHeader("2", "Daftarkan Aplikasi Android & Hubungkan google-services.json"),
        GuideBlock.Bullet("Di halaman utama Project Overview Firebase Console, klik ikon Android (+) untuk menambahkan aplikasi Android baru."),
        GuideBlock.Bullet("Isi Android package name: com.kasirpro.pos (sesuai Package ID aplikasi ini)."),
        GuideBlock.Bullet("Isi App nickname (contoh: KasirPro POS) lalu klik \"Register app\" dan klik \"Download google-services.json\"."),
        GuideBlock.Paragraph(
            text = "Metode A — Tanpa Build Ulang APK (Direkomendasikan untuk Pengguna Baru):",
            bold = true
        ),
        GuideBlock.Bullet("Install APK yang sudah ada -> buka halaman Login -> ketuk kartu \"Koneksi Firebase\" (atau setelah login buka menu Lainnya -> \"Ganti Project Firebase (JSON)\")."),
        GuideBlock.Bullet("Pilih \"Pilih File JSON\" lalu pilih file google-services.json yang baru diunduh (atau tempel isi JSON / isi Project ID, Application ID, dan API Key secara manual), kemudian tekan \"Simpan & Hubungkan Firebase\"."),
        GuideBlock.Paragraph(
            text = "Metode B — Opsional untuk Developer (Build APK Default):",
            bold = true
        ),
        GuideBlock.Bullet("Salin google-services.json ke path app/google-services.json lalu build ulang APK jika ingin menjadikan project Firebase tersebut sebagai default bawaan APK."),
        GuideBlock.Callout(
            title = "Catatan Multi-Project Tanpa Build Ulang",
            body = "Satu file APK kini dapat digunakan oleh banyak toko/pengguna dengan database Firebase masing-masing. Konfigurasi Firebase kustom tersimpan otomatis di perangkat dan langsung aktif saat login berikutnya.",
            isWarning = false
        ),

        GuideBlock.SectionHeader("3", "Aktifkan Firebase Authentication (Email/Password)"),
        GuideBlock.Bullet("Di menu sebelah kiri Firebase Console, buka Build -> Authentication -> klik \"Get started\"."),
        GuideBlock.Bullet("Masuk ke tab \"Sign-in method\", pilih provider \"Email/Password\"."),
        GuideBlock.Bullet("Aktifkan toggle \"Enable\" pada Email/Password (Email link tidak perlu diaktifkan) -> klik \"Save\"."),
        GuideBlock.Paragraph(
            text = "Bagaimana cara kerja login Username + PIN 6 Digit? Aplikasi otomatis mengubah input username menjadi email virtual @${ApiConfig.VIRTUAL_EMAIL_DOMAIN} dan PIN 6 digit menjadi password Firebase Auth."
        ),
        GuideBlock.CodeBlock(
            title = "Konversi Otomatis Akun Login KasirPro",
            code = "Username di App : admin\nPIN di App      : 123456\n---------------------------------------\nEmail Firebase  : admin@${ApiConfig.VIRTUAL_EMAIL_DOMAIN}\nPassword        : 123456"
        ),

        GuideBlock.SectionHeader("4", "Buat Akun Admin Pertama di Firebase Authentication"),
        GuideBlock.Bullet("Masih di menu Authentication, buka tab \"Users\" -> klik \"Add user\"."),
        GuideBlock.Bullet("Masukkan Email: admin@${ApiConfig.VIRTUAL_EMAIL_DOMAIN} dan Password minimal 6 karakter/digit PIN (contoh: 123456)."),
        GuideBlock.Bullet("Klik \"Add user\". Setelah admin pertama berhasil login di aplikasi, akun kasir/admin tambahan bisa dibuat langsung dari aplikasi di menu Lainnya -> Manajemen Pengguna / Kasir."),

        GuideBlock.SectionHeader("5", "Aktifkan Cloud Firestore Database"),
        GuideBlock.Bullet("Di menu sebelah kiri Firebase Console, buka Build -> Firestore Database -> klik \"Create database\"."),
        GuideBlock.Bullet("Pastikan Database ID menggunakan default: (default)"),
        GuideBlock.Bullet("Pilih lokasi server terdekat untuk Indonesia, misalnya asia-southeast2 (Jakarta) atau asia-southeast1 (Singapore) -> klik Next."),
        GuideBlock.Bullet("Pilih \"Start in production mode\" lalu klik \"Create\" (kita akan memasang Security Rules yang aman pada Langkah 7)."),

        GuideBlock.SectionHeader("6", "Isi Data Awal Wajib di Firestore (users, branches & store_settings)"),
        GuideBlock.Paragraph(
            text = "Agar akun Owner pertama pada Langkah 4 dapat login dan memiliki hak akses penuh multi-cabang, buat 3 dokumen awal berikut di Firestore Database -> tab Data:"
        ),
        GuideBlock.CodeBlock(
            title = "1) Koleksi: users  |  Document ID: admin",
            code = "{\n  \"id\": \"admin\",\n  \"username\": \"admin\",\n  \"fullName\": \"Owner / Administrator\",\n  \"role\": \"owner\",\n  \"branchId\": \"\",\n  \"branchName\": \"Semua Cabang\",\n  \"isActive\": \"TRUE\",\n  \"isDeleted\": \"FALSE\"\n}"
        ),
        GuideBlock.CodeBlock(
            title = "2) Koleksi: branches  |  Document ID: BR-PUSAT",
            code = "{\n  \"id\": \"BR-PUSAT\",\n  \"code\": \"PUSAT\",\n  \"name\": \"Cabang Pusat\",\n  \"address\": \"Alamat Cabang Pusat\",\n  \"phone\": \"081234567890\",\n  \"receiptFooter\": \"Terima kasih atas kunjungan Anda!\",\n  \"taxPercent\": 0,\n  \"isHeadOffice\": \"TRUE\",\n  \"cashToleranceAmount\": 0,\n  \"isActive\": \"TRUE\",\n  \"isDeleted\": \"FALSE\"\n}"
        ),
        GuideBlock.CodeBlock(
            title = "3) Koleksi: store_settings  |  Document ID: SET-DEFAULT",
            code = "{\n  \"storeName\": \"Cabang Pusat\",\n  \"storeAddress\": \"Alamat Cabang Pusat\",\n  \"storePhone\": \"081234567890\",\n  \"receiptFooter\": \"Terima kasih atas kunjungan Anda!\",\n  \"taxPercent\": 0,\n  \"pointsPerAmount\": 10000,\n  \"redeemPointValue\": 100,\n  \"isDeleted\": \"FALSE\"\n}"
        ),
        GuideBlock.Paragraph(
            text = "Koleksi lainnya (products, price_clusters, branch_stocks, suppliers, supplier_invoices, supplier_returns, supplier_debt_payments, store_days, safe_drops, stock_transfers, purchase_orders, customers, transactions, stock_logs, shifts, expenses, _counters) akan dibuat secara otomatis oleh aplikasi saat digunakan. Aplikasi dirancang agar TIDAK memerlukan Composite Index tambahan di Firestore."
        ),

        GuideBlock.SectionHeader("7", "Pasang Firestore Security Rules"),
        GuideBlock.Bullet("Buka Build -> Firestore Database -> tab \"Rules\"."),
        GuideBlock.Bullet("Hapus isi rules lama, lalu tempel (paste) Firestore Security Rules di bawah ini. Rules ini mendukung 3 level akses (Owner multi-cabang, Admin cabang, dan Kasir cabang):"),
        GuideBlock.CodeBlock(
            title = "Firestore Security Rules (Salin ke Tab Rules -> Publish)",
            code = "rules_version = '2';\n" +
                "service cloud.firestore {\n" +
                "  match /databases/{database}/documents {\n" +
                "    function isSignedIn() {\n" +
                "      return request.auth != null && request.auth.token.email != null;\n" +
                "    }\n" +
                "    function usernameKey() {\n" +
                "      return request.auth.token.email.split('@')[0].lower();\n" +
                "    }\n" +
                "    function userPath() {\n" +
                "      return /databases/$(database)/documents/users/$(usernameKey());\n" +
                "    }\n" +
                "    function userData() {\n" +
                "      return get(userPath()).data;\n" +
                "    }\n" +
                "    function isActiveUser() {\n" +
                "      return isSignedIn()\n" +
                "        && exists(userPath())\n" +
                "        && userData().get('isActive', 'FALSE') == 'TRUE'\n" +
                "        && userData().get('isDeleted', 'FALSE') != 'TRUE';\n" +
                "    }\n" +
                "    function isOwner() {\n" +
                "      return isActiveUser() && userData().get('role', '') == 'owner';\n" +
                "    }\n" +
                "    function isDcManager() {\n" +
                "      return isActiveUser() && userData().get('role', '') in ['owner', 'admin_dc'];\n" +
                "    }\n" +
                "    function isAdmin() {\n" +
                "      return isActiveUser() && userData().get('role', '') in ['owner', 'admin_dc', 'admin'];\n" +
                "    }\n" +
                "    function userBranchId() {\n" +
                "      return userData().get('branchId', '');\n" +
                "    }\n" +
                "    function sameBranch(bid) {\n" +
                "      return isDcManager() || bid == '' || bid == userBranchId();\n" +
                "    }\n" +
                "    function isBranchScopedRole(role) {\n" +
                "      return role in ['kasir', 'admin'];\n" +
                "    }\n" +
                "    match /branches/{branchId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create, delete: if isOwner();\n" +
                "      allow update: if isOwner() || (\n" +
                "        isAdmin()\n" +
                "        && userBranchId() == branchId\n" +
                "        && request.resource.data.diff(resource.data).affectedKeys().hasOnly([\n" +
                "          'name', 'address', 'phone', 'receiptFooter', 'taxPercent', 'activeBusinessDate', 'updatedAt'\n" +
                "        ])\n" +
                "      );\n" +
                "    }\n" +
                "    match /price_clusters/{clusterId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow write: if isOwner();\n" +
                "    }\n" +
                "    match /users/{userId} {\n" +
                "      allow get: if isSignedIn() && (\n" +
                "        userId == usernameKey()\n" +
                "        || isOwner()\n" +
                "        || (isAdmin() && sameBranch(resource.data.get('branchId', '')))\n" +
                "      );\n" +
                "      allow list: if isAdmin();\n" +
                "      allow create: if isOwner() || (\n" +
                "        isAdmin()\n" +
                "        && isBranchScopedRole(request.resource.data.get('role', ''))\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      );\n" +
                "      allow update: if isOwner() || (\n" +
                "        isAdmin()\n" +
                "        && isBranchScopedRole(resource.data.get('role', ''))\n" +
                "        && isBranchScopedRole(request.resource.data.get('role', ''))\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && userId == usernameKey()\n" +
                "        && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['updatedAt'])\n" +
                "      );\n" +
                "      allow delete: if isOwner() || (\n" +
                "        isAdmin()\n" +
                "        && isBranchScopedRole(resource.data.get('role', ''))\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "      );\n" +
                "    }\n" +
                "    match /store_settings/{docId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow write: if isAdmin();\n" +
                "    }\n" +
                "    match /products/{productId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create, delete: if isAdmin();\n" +
                "      allow update: if isAdmin() || (\n" +
                "        isActiveUser()\n" +
                "        && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock', 'updatedAt'])\n" +
                "        && resource.data.stock is number\n" +
                "        && request.resource.data.stock is number\n" +
                "        && request.resource.data.stock <= resource.data.stock\n" +
                "      );\n" +
                "    }\n" +
                "    match /branch_stocks/{stockDocId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow delete: if isDcManager();\n" +
                "      allow update: if isDcManager() || (\n" +
                "        isAdmin()\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      ) || (\n" +
                "        isAdmin()\n" +
                "        && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock', 'updatedAt'])\n" +
                "        && resource.data.stock is number\n" +
                "        && request.resource.data.stock is number\n" +
                "        && request.resource.data.stock <= resource.data.stock\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['stock', 'updatedAt'])\n" +
                "        && resource.data.stock is number\n" +
                "        && request.resource.data.stock is number\n" +
                "        && request.resource.data.stock <= resource.data.stock\n" +
                "      );\n" +
                "    }\n" +
                "    match /customers/{customerId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create, update: if isAdmin() || (\n" +
                "        isActiveUser()\n" +
                "        && request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow delete: if isAdmin();\n" +
                "    }\n" +
                "    match /transactions/{trxId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if (\n" +
                "        isAdmin()\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "        && request.resource.data.get('status', '') == 'COMPLETED'\n" +
                "        && request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow update: if isAdmin() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /stock_logs/{logId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if (\n" +
                "        isAdmin()\n" +
                "        && (sameBranch(request.resource.data.get('branchId', '')) || request.resource.data.get('type', '') == 'BL_DC_OUT')\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "        && request.resource.data.get('type', '') == 'SALE'\n" +
                "        && request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow update, delete: if isOwner();\n" +
                "    }\n" +
                "    match /shifts/{shiftId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if (\n" +
                "        isAdmin() && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "        && request.resource.data.get('cashierUsername', '') == usernameKey()\n" +
                "        && request.resource.data.get('status', '') == 'OPEN'\n" +
                "        && request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow update: if (\n" +
                "        isAdmin() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      ) || (\n" +
                "        isActiveUser()\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && resource.data.get('cashierUsername', '') == usernameKey()\n" +
                "        && resource.data.get('status', '') == 'OPEN'\n" +
                "        && request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /expenses/{expenseId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isActiveUser() && sameBranch(request.resource.data.get('branchId', '')) && (\n" +
                "        isAdmin() || request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow update: if isActiveUser() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', '')) && (\n" +
                "        isAdmin() || request.resource.data.get('isDeleted', 'FALSE') != 'TRUE'\n" +
                "      );\n" +
                "      allow delete: if isAdmin() && sameBranch(resource.data.get('branchId', ''));\n" +
                "    }\n" +
                "    match /suppliers/{supplierId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create, update, delete: if isDcManager();\n" +
                "    }\n" +
                "    match /supplier_invoices/{invoiceId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update: if isAdmin() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /supplier_returns/{returnId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update: if isAdmin() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /supplier_debt_payments/{paymentId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create, update, delete: if isOwner();\n" +
                "    }\n" +
                "    match /store_days/{dayId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update: if isAdmin() && sameBranch(resource.data.get('branchId', '')) && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /safe_drops/{dropId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update, delete: if isAdmin() && sameBranch(resource.data.get('branchId', ''));\n" +
                "    }\n" +
                "    match /stock_transfers/{transferId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isAdmin() && (\n" +
                "        sameBranch(request.resource.data.get('sourceBranchId', ''))\n" +
                "        || sameBranch(request.resource.data.get('targetBranchId', ''))\n" +
                "      );\n" +
                "      allow update: if isAdmin() && (\n" +
                "        sameBranch(resource.data.get('sourceBranchId', ''))\n" +
                "        || sameBranch(resource.data.get('targetBranchId', ''))\n" +
                "      );\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /purchase_orders/{poId} {\n" +
                "      allow read: if isActiveUser();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update: if isDcManager() || (\n" +
                "        isAdmin()\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "        && request.resource.data.get('status', '') in ['SUBMITTED', 'PARTIAL_RECEIVED', 'RECEIVED']\n" +
                "      );\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /dc_master_pos/{masterPoId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create, update: if isDcManager();\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /branch_returns/{returnId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create: if isAdmin() && sameBranch(request.resource.data.get('branchId', ''));\n" +
                "      allow update: if isDcManager() || (\n" +
                "        isAdmin()\n" +
                "        && sameBranch(resource.data.get('branchId', ''))\n" +
                "        && sameBranch(request.resource.data.get('branchId', ''))\n" +
                "      );\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /dc_bad_stocks/{badId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create, update: if isDcManager();\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /dc_bad_stock_logs/{logId} {\n" +
                "      allow read: if isAdmin();\n" +
                "      allow create, update: if isDcManager();\n" +
                "      allow delete: if isOwner();\n" +
                "    }\n" +
                "    match /_counters/{counterId} {\n" +
                "      allow read, create, update: if isActiveUser();\n" +
                "      allow delete: if isAdmin();\n" +
                "    }\n" +
                "  }\n" +
                "}"
        ),
        GuideBlock.Bullet("Klik tombol \"Publish\" untuk menerapkan Security Rules."),

        GuideBlock.SectionHeader("8", "Uji Coba & Checklist Troubleshooting"),
        GuideBlock.Bullet("Install & buka aplikasi KasirPro POS -> masukkan username \"admin\" dan PIN 6 digit yang didaftarkan pada Langkah 4 (role \"owner\")."),
        GuideBlock.Bullet("Setup Multi-Cabang (Database Baru): buka menu Lainnya -> Kelola Cabang & Cluster Harga untuk membuat cabang baru serta menentukan % Gross Margin tiap cluster, lalu atur PKM/Minor/BKL per produk cabang."),
        GuideBlock.Bullet("Jika login berhasil, buka menu Lainnya -> Pengaturan Toko & Pajak untuk mengatur nama toko, PPN, dan nilai tukar poin member lintas cabang (khusus Owner)."),
        GuideBlock.Bullet("Operasional Harian: lakukan Start of Day (SOD) sebelum kasir membuka shift, dan jalankan End of Day (EOD) di tutup toko untuk merekap shift serta membuat draft PO Otomatis PKM-Minor."),
        GuideBlock.Bullet("Error \"Username atau PIN salah\": pastikan Email/Password Sign-in sudah aktif (Langkah 3) dan format email di Auth memakai @${ApiConfig.VIRTUAL_EMAIL_DOMAIN}."),
        GuideBlock.Bullet("Error \"Profil akun belum terdaftar di koleksi users\": pastikan Document ID di koleksi users sama persis dengan username huruf kecil (mis. admin) dan isActive = \"TRUE\"."),
        GuideBlock.Bullet("Error \"PERMISSION_DENIED\": pastikan Security Rules sudah di-Publish (Langkah 7) dan Document ID koleksi users memakai huruf kecil sesuai bagian depan email Auth.")
    )
}
