package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.AppUserGuideExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class SaveAppUserGuidePdfContract : ActivityResultContract<String, Uri?>() {
    override fun createIntent(context: Context, input: String): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            putExtra(Intent.EXTRA_TITLE, input)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

@Composable
fun AppUserGuideModal(
    onNotify: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isGenerating by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = SaveAppUserGuidePdfContract()
    ) { uri ->
        val source = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && source != null && source.exists()) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Output stream null")
            }.isSuccess
            onNotify(
                if (saved) "Panduan penggunaan berhasil disimpan (${source.name})."
                else "Gagal menyimpan file panduan PDF.",
                saved
            )
        }
    }

    val guideSections = remember {
        listOf(
            Triple(
                "1",
                "Peran & Hak Akses (Owner, Admin, Kasir)",
                "Owner mengatur cabang, cluster harga, master produk, hutang supplier, persetujuan PO & laporan konsolidasi. Admin Cabang menjalankan SOD/EOD, opname stok cabang, penerimaan faktur BKL, transfer & pengajuan PO. Kasir membuka shift setelah SOD dan memproses transaksi POS."
            ),
            Triple(
                "2",
                "Cluster Harga (Rumus Gross Margin)",
                "Owner cukup mengatur % Gross Margin pada Cluster Harga lalu menempelkannya ke cabang. Rumus: Harga Jual = HPP / (1 - Margin%). Semua SKU cabang otomatis menyesuaikan harga sesuai cluster."
            ),
            Triple(
                "3",
                "Produk, BKL & Parameter PKM-Minor",
                "Aktifkan BKL agar cabang boleh menerima faktur langsung dari supplier untuk SKU tertentu. Atur Minor (kelipatan karton/pack), min per item, display minimum, kapasitas maks, masa kedaluwarsa, lead time & safety stock."
            ),
            Triple(
                "4",
                "Siklus Harian: SOD -> Shift -> Safe Drop -> EOD",
                "Mulai hari dengan Start of Day (SOD) agar kasir bisa membuka shift. Gunakan Safe Drop saat memindahkan kas laci ke brankas. Saat End of Day (EOD), sistem merekap kas/non-tunai dan otomatis membuat PO PKM-Minor."
            ),
            Triple(
                "5",
                "Logistik Transfer Stok & Purchase Order (PO)",
                "Transfer antar cabang memindahkan stok melalui status IN_TRANSIT hingga cabang tujuan menekan Terima. PO dari cabang/EOD disetujui Owner (menjadi stok dalam perjalanan) lalu diterima oleh cabang."
            ),
            Triple(
                "6",
                "Member Lintas Cabang & Pelaporan",
                "Poin pelanggan berlaku di semua cabang. Owner dapat membandingkan performa antar cabang di menu Laporan dan mengekspor laporan Excel Multi-Sheet, PDF, CSV, maupun Gambar."
            )
        )
    }

    KasirModalDialog(
        title = "Panduan Penggunaan Aplikasi",
        subtitle = "Ringkasan alur kerja & unduh buku panduan lengkap (PDF) untuk Owner, Admin Cabang & Kasir.",
        onDismiss = onDismiss
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(InfoBlueBg)
                .border(1.dp, InfoBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = InfoBlue,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppUserGuideExporter.GUIDE_FILE_NAME,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMono,
                    color = InfoBlue,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Mencakup rumus Gross Margin, PKM-Minor, BKL, SOD/EOD, Transfer & Export.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            guideSections.forEach { (num, title, desc) ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(NeonGreenDim)
                            .border(1.dp, NeonGreenBorder, RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = num,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        NeonPrimaryButton(
            text = if (isGenerating) "Menyiapkan PDF..." else "Download / Simpan PDF Panduan",
            icon = Icons.Rounded.SaveAlt,
            isLoading = isGenerating,
            enabled = !isGenerating,
            onClick = {
                scope.launch {
                    isGenerating = true
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            AppUserGuideExporter.generateGuidePdf(context)
                        }
                    }
                    isGenerating = false
                    result.onSuccess { file ->
                        pendingSaveFile = file
                        savePdfLauncher.launch(file.name)
                    }.onFailure { err ->
                        onNotify(err.message ?: "Gagal membuat panduan PDF.", false)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "app_guide_download_pdf_button"
        )

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassSecondaryButton(
                text = "Buka PDF",
                icon = Icons.Rounded.OpenInNew,
                enabled = !isGenerating,
                onClick = {
                    scope.launch {
                        isGenerating = true
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                AppUserGuideExporter.generateGuidePdf(context)
                            }
                        }
                        isGenerating = false
                        result.onSuccess { file ->
                            val ok = AppUserGuideExporter.openGuidePdf(context, file)
                            if (!ok) onNotify("Tidak ditemukan aplikasi pembaca PDF.", false)
                        }.onFailure { err ->
                            onNotify(err.message ?: "Gagal membuka panduan PDF.", false)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "app_guide_open_pdf_button"
            )
            GlassSecondaryButton(
                text = "Bagikan",
                icon = Icons.Rounded.Share,
                enabled = !isGenerating,
                onClick = {
                    scope.launch {
                        isGenerating = true
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                AppUserGuideExporter.generateGuidePdf(context)
                            }
                        }
                        isGenerating = false
                        result.onSuccess { file ->
                            val ok = AppUserGuideExporter.shareGuidePdf(context, file)
                            if (!ok) onNotify("Gagal membuka menu bagikan PDF.", false)
                        }.onFailure { err ->
                            onNotify(err.message ?: "Gagal membagikan panduan PDF.", false)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "app_guide_share_pdf_button"
            )
        }
    }
}
