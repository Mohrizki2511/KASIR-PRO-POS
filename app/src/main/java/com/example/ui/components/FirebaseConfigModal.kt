package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.FirebaseJsonParseResult
import com.example.config.FirebaseProjectConfig
import com.example.config.GoogleServicesJsonParser
import com.example.ui.theme.BgElevated
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedBg
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenBorder
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun FirebaseConfigModal(
    currentConfig: FirebaseProjectConfig,
    isLoggedIn: Boolean,
    isSubmitting: Boolean,
    onApplyConfig: (FirebaseProjectConfig) -> Unit,
    onResetDefault: () -> Unit,
    onOpenGuide: () -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var projectId by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.projectId else "")
    }
    var applicationId by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.applicationId else "")
    }
    var apiKey by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.apiKey else "")
    }
    var projectNumber by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.projectNumber else "")
    }
    var storageBucket by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.storageBucket else "")
    }
    var databaseUrl by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.databaseUrl else "")
    }
    var parsedPackageName by remember(currentConfig) {
        mutableStateOf(if (currentConfig.isCustom) currentConfig.packageName else "")
    }

    var showPasteJson by remember { mutableStateOf(false) }
    var rawJsonText by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf<String?>(null) }
    var parseWarning by remember { mutableStateOf<String?>(null) }
    var importSuccessInfo by remember { mutableStateOf<String?>(null) }

    fun applyParsedJson(rawJson: String, sourceLabel: String) {
        when (val res = GoogleServicesJsonParser.parse(rawJson, context.packageName)) {
            is FirebaseJsonParseResult.Success -> {
                projectId = res.config.projectId
                applicationId = res.config.applicationId
                apiKey = res.config.apiKey
                projectNumber = res.config.projectNumber
                storageBucket = res.config.storageBucket
                databaseUrl = res.config.databaseUrl
                parsedPackageName = res.config.packageName
                parseError = null
                parseWarning = res.warning
                importSuccessInfo = "$sourceLabel terbaca (${res.config.projectId}). Klik \"Simpan & Hubungkan\"."
                showPasteJson = false
            }
            is FirebaseJsonParseResult.Error -> {
                parseError = res.message
                parseWarning = null
                importSuccessInfo = null
            }
        }
    }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val readResult = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: error("File tidak dapat dibaca.")
        }
        readResult.onSuccess { text ->
            applyParsedJson(text, "File google-services.json")
        }.onFailure { err ->
            val msg = err.message ?: "Gagal membaca file google-services.json."
            parseError = msg
            onNotify(msg, false)
        }
    }

    val canSave = projectId.isNotBlank() && applicationId.isNotBlank() && apiKey.isNotBlank() && !isSubmitting

    KasirModalDialog(
        title = "Koneksi Firebase",
        subtitle = "Hubungkan aplikasi ke project Firebase Anda sendiri tanpa perlu build ulang APK.",
        onDismiss = onDismiss
    ) {
        // Active Firebase Project Summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (currentConfig.isCustom) InfoBlueBg else NeonGreenDim)
                .border(
                    1.dp,
                    if (currentConfig.isCustom) InfoBlue.copy(alpha = 0.45f) else NeonGreenBorder,
                    RoundedCornerShape(14.dp)
                )
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (currentConfig.isCustom) InfoBlue else NeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Project Firebase Aktif",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusChip(
                    text = if (currentConfig.isCustom) "KUSTOM" else "DEFAULT APK",
                    color = if (currentConfig.isCustom) InfoBlue else NeonGreen,
                    bgColor = if (currentConfig.isCustom) InfoBlue.copy(alpha = 0.14f) else NeonGreen.copy(alpha = 0.14f)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Project ID: ${currentConfig.projectId.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMono,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (currentConfig.applicationId.isNotBlank()) {
                Text(
                    text = "App ID: ${currentConfig.applicationId}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Import google-services.json",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NeonPrimaryButton(
                text = "Pilih File JSON",
                icon = Icons.Rounded.FolderOpen,
                enabled = !isSubmitting,
                onClick = {
                    jsonPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                modifier = Modifier.weight(1f),
                testTag = "firebase_pick_json_button"
            )
            GlassSecondaryButton(
                text = if (showPasteJson) "Tutup Tempel" else "Tempel JSON",
                icon = Icons.Rounded.Code,
                enabled = !isSubmitting,
                onClick = { showPasteJson = !showPasteJson },
                modifier = Modifier.weight(1f),
                testTag = "firebase_toggle_paste_json_button"
            )
        }

        if (showPasteJson) {
            Spacer(Modifier.height(10.dp))
            KasirTextField(
                value = rawJsonText,
                onValueChange = { rawJsonText = it },
                label = "Tempel isi file google-services.json",
                placeholder = "{\n  \"project_info\": { ... },\n  \"client\": [ ... ]\n}",
                singleLine = false,
                maxLines = 6,
                enabled = !isSubmitting,
                testTag = "firebase_paste_json_input"
            )
            Spacer(Modifier.height(8.dp))
            GlassSecondaryButton(
                text = "Baca Isi JSON",
                enabled = rawJsonText.isNotBlank() && !isSubmitting,
                onClick = { applyParsedJson(rawJsonText, "Teks JSON") },
                modifier = Modifier.fillMaxWidth(),
                testTag = "firebase_parse_pasted_json_button"
            )
        }

        if (!parseError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DangerRedBg)
                    .border(1.dp, DangerRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = parseError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRed
                )
            }
        }

        if (!importSuccessInfo.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NeonGreenDim)
                    .border(1.dp, NeonGreenBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = NeonGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = importSuccessInfo!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonGreen
                )
            }
        }

        if (!parseWarning.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = parseWarning!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber
                )
            }
        }

        HorizontalDivider(color = BorderGlass, modifier = Modifier.padding(vertical = 12.dp))

        Text(
            text = "Parameter Project Kustom (Otomatis terisi dari JSON atau isi manual)",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))

        KasirTextField(
            value = projectId,
            onValueChange = {
                projectId = it
                parseError = null
            },
            label = "Project ID*",
            placeholder = "contoh: kasirpro-toko-baru",
            enabled = !isSubmitting,
            testTag = "firebase_project_id_input"
        )
        Spacer(Modifier.height(8.dp))

        KasirTextField(
            value = applicationId,
            onValueChange = {
                applicationId = it
                parseError = null
            },
            label = "Application ID (mobilesdk_app_id)*",
            placeholder = "contoh: 1:1234567890:android:abcdef",
            enabled = !isSubmitting,
            testTag = "firebase_app_id_input"
        )
        Spacer(Modifier.height(8.dp))

        KasirTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                parseError = null
            },
            label = "Web / Android API Key (current_key)*",
            placeholder = "AIzaSy...",
            enabled = !isSubmitting,
            testTag = "firebase_api_key_input"
        )

        if (isLoggedIn) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WarningAmberBg)
                    .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mengganti atau mereset koneksi Firebase akan keluar dari sesi kasir saat ini agar Anda dapat login ke database yang baru.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        NeonPrimaryButton(
            text = if (isSubmitting) "Menghubungkan..." else "Simpan & Hubungkan Firebase",
            icon = Icons.Rounded.CloudDone,
            isLoading = isSubmitting,
            enabled = canSave,
            onClick = {
                onApplyConfig(
                    FirebaseProjectConfig(
                        projectId = projectId.trim(),
                        applicationId = applicationId.trim(),
                        apiKey = apiKey.trim(),
                        projectNumber = projectNumber.trim(),
                        storageBucket = storageBucket.trim(),
                        databaseUrl = databaseUrl.trim(),
                        packageName = parsedPackageName.ifBlank { context.packageName },
                        isCustom = true
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "firebase_config_save_button"
        )

        if (currentConfig.isCustom) {
            Spacer(Modifier.height(8.dp))
            GlassSecondaryButton(
                text = "Reset ke Firebase Default APK",
                icon = Icons.Rounded.RestartAlt,
                enabled = !isSubmitting,
                contentColor = WarningAmber,
                borderColor = WarningAmber.copy(alpha = 0.45f),
                onClick = onResetDefault,
                modifier = Modifier.fillMaxWidth(),
                testTag = "firebase_config_reset_button"
            )
        }

        Spacer(Modifier.height(8.dp))
        GlassSecondaryButton(
            text = "Buka Panduan Setup Firebase (PDF)",
            icon = Icons.Rounded.PictureAsPdf,
            enabled = !isSubmitting,
            onClick = onOpenGuide,
            modifier = Modifier.fillMaxWidth(),
            testTag = "firebase_config_open_guide_button"
        )
    }
}
