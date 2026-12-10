package com.personalos.app.data.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

@Serializable
private data class GistFilePayload(val content: String)

@Serializable
private data class GistRequest(
    val description: String,
    @SerialName("public") val isPublic: Boolean = false,
    val files: Map<String, GistFilePayload>
)

@Serializable
private data class GistResponse(
    val id: String,
    val files: Map<String, GistFileContent> = emptyMap()
)

@Serializable
private data class GistFileContent(val content: String? = null)

interface GitHubSyncClient {
    suspend fun uploadEncryptedBackup(
        token: String,
        existingGistId: String?,
        encryptedJson: String
    ): Result<String>

    suspend fun downloadEncryptedBackup(
        token: String,
        gistId: String
    ): Result<String>
}

/**
 * Syncs ONLY the PBKDF2+AES-GCM encrypted envelope JSON to a private GitHub Gist.
 * The GitHub PAT is supplied transiently at call time from Keystore-backed DataStore.
 */
class GistBackupSyncClient(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : GitHubSyncClient {

    override suspend fun uploadEncryptedBackup(
        token: String,
        existingGistId: String?,
        encryptedJson: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val isUpdate = !existingGistId.isNullOrBlank()
            val endpoint = if (isUpdate) {
                "https://api.github.com/gists/$existingGistId"
            } else {
                "https://api.github.com/gists"
            }
            val bodyJson = json.encodeToString(
                GistRequest(
                    description = "Personal OS Encrypted Backup",
                    isPublic = false,
                    files = mapOf(BACKUP_FILENAME to GistFilePayload(encryptedJson))
                )
            )
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = if (isUpdate) "PATCH" else "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(bodyJson.toByteArray(StandardCharsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub Gist upload failed (HTTP $code)")
                }
                val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
                json.decodeFromString<GistResponse>(responseBody).id
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun downloadEncryptedBackup(
        token: String,
        gistId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("https://api.github.com/gists/$gistId").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub Gist download failed (HTTP $code)")
                }
                val responseBody = conn.inputStream.bufferedReader().use { it.readText() }
                val parsed = json.decodeFromString<GistResponse>(responseBody)
                parsed.files[BACKUP_FILENAME]?.content
                    ?: error("Encrypted backup file not found in Gist")
            } finally {
                conn.disconnect()
            }
        }
    }

    private companion object {
        const val BACKUP_FILENAME = "personal_os_backup.enc.json"
    }
}