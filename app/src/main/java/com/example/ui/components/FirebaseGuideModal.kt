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
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import com.example.config.ApiConfig
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.FirebaseGuideExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class SaveFirebasePdfContract : ActivityResultContract<String, Uri?>() {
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
fun FirebaseGuideModal(
    onNotify: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isGenerating by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = SaveFirebasePdfContract()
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
                if (saved) "Panduan PDF berhasil disimpan (${source.name})."
                else "Gagal menyimpan file panduan PDF.",
                saved
            )
        }
    }

    val quickSteps = remember {
        listOf(
            "1" to "Buat project baru di Firebase Console (Spark Plan gratis).",
            "2" to "Daftarkan app Android (com.kasirpro.pos), unduh google-services.json, lalu import langsung via menu \"Koneksi Firebase\" di aplikasi (tanpa build ulang APK).",
            "3" to "Aktifkan Authentication -> Sign-in method -> Email/Password.",
            "4" to "Tambahkan user admin pertama: admin@${ApiConfig.VIRTUAL_EMAIL_DOMAIN} + PIN 6 digit.",
            "5" to "Aktifkan Cloud Firestore Database (default) di region terdekat.",
            "6" to "Buat dokumen awal koleksi users/admin & store_settings/SET-DEFAULT.",
            "7" to "Pasang & Publish Firestore Security Rules siap pakai.",
            "8" to "Login di app & tambah akun kasir dari menu Manajemen Pengguna."
        )
    }

    KasirModalDialog(
        title = "Panduan Instalasi Firebase",
        subtitle = "Langkah lengkap setting Authentication & Firestore agar siap dideploy oleh pengguna lain.",
        onDismiss = onDismiss
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(NeonGreenDim)
                .border(1.dp, NeonGreenBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = FirebaseGuideExporter.GUIDE_FILE_NAME,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMono,
                    color = NeonGreen,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Termasuk template JSON awal & Firestore Security Rules siap salin.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            quickSteps.forEach { (num, desc) ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgElevated)
                        .border(1.dp, BorderGlass, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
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
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        NeonPrimaryButton(
            text = if (isGenerating) "Menyiapkan PDF..." else "Download / Simpan PDF",
            icon = Icons.Rounded.SaveAlt,
            isLoading = isGenerating,
            enabled = !isGenerating,
            onClick = {
                scope.launch {
                    isGenerating = true
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            FirebaseGuideExporter.generateGuidePdf(context)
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
            testTag = "firebase_guide_download_pdf_button"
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
                                FirebaseGuideExporter.generateGuidePdf(context)
                            }
                        }
                        isGenerating = false
                        result.onSuccess { file ->
                            val ok = FirebaseGuideExporter.openGuidePdf(context, file)
                            if (!ok) onNotify("Tidak ditemukan aplikasi pembaca PDF.", false)
                        }.onFailure { err ->
                            onNotify(err.message ?: "Gagal membuka panduan PDF.", false)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "firebase_guide_open_pdf_button"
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
                                FirebaseGuideExporter.generateGuidePdf(context)
                            }
                        }
                        isGenerating = false
                        result.onSuccess { file ->
                            val ok = FirebaseGuideExporter.shareGuidePdf(context, file)
                            if (!ok) onNotify("Gagal membuka menu bagikan PDF.", false)
                        }.onFailure { err ->
                            onNotify(err.message ?: "Gagal membagikan panduan PDF.", false)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "firebase_guide_share_pdf_button"
            )
        }
    }
}
