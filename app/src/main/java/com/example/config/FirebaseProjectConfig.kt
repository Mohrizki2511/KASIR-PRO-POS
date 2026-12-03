package com.example.config

import android.content.Context
import com.google.firebase.FirebaseOptions
import org.json.JSONObject

data class FirebaseProjectConfig(
    val projectId: String = "",
    val applicationId: String = "",
    val apiKey: String = "",
    val projectNumber: String = "",
    val storageBucket: String = "",
    val databaseUrl: String = "",
    val packageName: String = "",
    val isCustom: Boolean = false
) {
    fun isValid(): Boolean {
        return projectId.isNotBlank() &&
            applicationId.isNotBlank() &&
            apiKey.isNotBlank()
    }
}

sealed interface FirebaseJsonParseResult {
    data class Success(
        val config: FirebaseProjectConfig,
        val warning: String? = null
    ) : FirebaseJsonParseResult

    data class Error(val message: String) : FirebaseJsonParseResult
}

object GoogleServicesJsonParser {

    fun getDefaultConfig(context: Context): FirebaseProjectConfig {
        val opts = runCatching { FirebaseOptions.fromResource(context) }.getOrNull()
        return FirebaseProjectConfig(
            projectId = opts?.projectId.orEmpty(),
            applicationId = opts?.applicationId.orEmpty(),
            apiKey = opts?.apiKey.orEmpty(),
            projectNumber = opts?.gcmSenderId.orEmpty(),
            storageBucket = opts?.storageBucket.orEmpty(),
            databaseUrl = opts?.databaseUrl.orEmpty(),
            packageName = context.packageName,
            isCustom = false
        )
    }

    fun parse(rawJson: String, appPackageName: String): FirebaseJsonParseResult {
        val cleaned = rawJson.trim().removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return FirebaseJsonParseResult.Error("Isi file google-services.json kosong.")
        }
        return try {
            val root = JSONObject(cleaned)
            val projectInfo = root.optJSONObject("project_info")
                ?: return FirebaseJsonParseResult.Error("Format JSON tidak valid: objek \"project_info\" tidak ditemukan.")

            val projectId = projectInfo.optString("project_id", "").trim()
            val projectNumber = projectInfo.optString("project_number", "").trim()
            val storageBucket = projectInfo.optString("storage_bucket", "").trim()
            val databaseUrl = projectInfo.optString("firebase_url", "").trim()

            if (projectId.isBlank()) {
                return FirebaseJsonParseResult.Error("Field \"project_id\" tidak ditemukan di google-services.json.")
            }

            val clients = root.optJSONArray("client")
                ?: return FirebaseJsonParseResult.Error("Format JSON tidak valid: array \"client\" tidak ditemukan.")
            if (clients.length() == 0) {
                return FirebaseJsonParseResult.Error("Belum ada aplikasi Android terdaftar di google-services.json.")
            }

            var matchedClient: JSONObject? = null
            var fallbackClient: JSONObject? = null
            var matchedPkg = ""
            var fallbackPkg = ""

            for (i in 0 until clients.length()) {
                val clientObj = clients.optJSONObject(i) ?: continue
                val clientInfo = clientObj.optJSONObject("client_info") ?: continue
                val pkg = clientInfo.optJSONObject("android_client_info")
                    ?.optString("package_name", "")
                    ?.trim()
                    .orEmpty()
                if (fallbackClient == null) {
                    fallbackClient = clientObj
                    fallbackPkg = pkg
                }
                if (pkg.equals(appPackageName, ignoreCase = true)) {
                    matchedClient = clientObj
                    matchedPkg = pkg
                    break
                }
            }

            val selectedClient = matchedClient ?: fallbackClient
                ?: return FirebaseJsonParseResult.Error("Data client Android di google-services.json tidak valid.")
            val selectedPkg = if (matchedClient != null) matchedPkg else fallbackPkg

            val clientInfo = selectedClient.optJSONObject("client_info")
            val appId = clientInfo?.optString("mobilesdk_app_id", "")?.trim().orEmpty()
            if (appId.isBlank()) {
                return FirebaseJsonParseResult.Error("Field \"mobilesdk_app_id\" tidak ditemukan di google-services.json.")
            }

            val apiKeys = selectedClient.optJSONArray("api_key")
            var apiKey = ""
            if (apiKeys != null) {
                for (i in 0 until apiKeys.length()) {
                    val keyObj = apiKeys.optJSONObject(i) ?: continue
                    val candidate = keyObj.optString("current_key", "").trim()
                    if (candidate.isNotBlank()) {
                        apiKey = candidate
                        break
                    }
                }
            }
            if (apiKey.isBlank()) {
                return FirebaseJsonParseResult.Error("Field \"api_key.current_key\" tidak ditemukan di google-services.json.")
            }

            val warning = if (selectedPkg.isNotBlank() && !selectedPkg.equals(appPackageName, ignoreCase = true)) {
                "Package di file ($selectedPkg) berbeda dengan APK ($appPackageName). Tetap bisa terhubung selama API Key tidak dibatasi per-package."
            } else null

            FirebaseJsonParseResult.Success(
                config = FirebaseProjectConfig(
                    projectId = projectId,
                    applicationId = appId,
                    apiKey = apiKey,
                    projectNumber = projectNumber,
                    storageBucket = storageBucket,
                    databaseUrl = databaseUrl,
                    packageName = selectedPkg.ifBlank { appPackageName },
                    isCustom = true
                ),
                warning = warning
            )
        } catch (t: Throwable) {
            FirebaseJsonParseResult.Error("Gagal membaca JSON google-services.json: ${t.message ?: "format salah"}")
        }
    }
}
