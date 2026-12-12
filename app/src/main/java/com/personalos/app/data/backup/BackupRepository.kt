package com.personalos.app.data.backup

import androidx.room.withTransaction
import com.personalos.app.core.scheduler.ReminderScheduler
import com.personalos.app.data.local.AppDatabase
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

class BackupRepository(
    private val database: AppDatabase,
    private val preferencesStore: SecurePreferencesStore,
    private val cryptoEngine: BackupCryptoEngine = BackupCryptoEngine(),
    private val gitHubSyncClient: GitHubSyncClient = GistBackupSyncClient(),
    private val reminderScheduler: ReminderScheduler? = null
) {
    suspend fun createEncryptedJson(passphrase: CharArray): String = withContext(Dispatchers.IO) {
        val prefs = preferencesStore.settingsFlow.first()
        val payload = PersonalOsBackupPayload(
            exportedAtEpochMillis = System.currentTimeMillis(),
            themeMode = prefs.themeMode.name,
            languageCode = prefs.language.code,
            currencyCode = prefs.currencyCode,
            projects = database.projectDao().getAllOnce().map { it.toDto() },
            tasks = database.taskDao().getAllOnce().map { it.toDto() },
            scheduleEvents = database.scheduleDao().getAllOnce().map { it.toDto() },
            focusSessions = database.focusDao().getAllOnce().map { it.toDto() },
            goals = database.goalDao().getAllOnce().map { it.toDto() },
            habits = database.habitDao().getAllHabitsOnce().map { it.toDto() },
            habitLogs = database.habitDao().getAllLogsOnce().map { it.toDto() },
            notes = database.noteDao().getAllOnce().map { it.toDto() },
            resources = database.resourceDao().getAllOnce().map { it.toDto() },
            walletTransactions = database.walletDao().getAllOnce().map { it.toDto() },
            walletAccounts = database.walletDao().getAllAccountsOnce().map { it.toDto() },
            walletDebts = database.walletDao().getAllDebtsOnce().map { it.toDto() },
            walletBills = database.walletDao().getAllBillsOnce().map { it.toDto() },
            reminders = database.reminderDao().getAllOnce().map { it.toDto() },
            noteFolders = database.noteFolderDao().getAllOnce().map { it.toDto() },
            walletCards = database.walletCardDao().getAllOnce().map { it.toDto() },
            vaultLock = if (prefs.vaultLockType.isNotBlank() && prefs.vaultHash.isNotBlank()) {
                VaultLockBackupDto(prefs.vaultLockType, prefs.vaultSalt, prefs.vaultHash)
            } else {
                null
            }
        )
        cryptoEngine.encryptPayload(payload, passphrase)
    }

    suspend fun exportToStream(outputStream: OutputStream, passphrase: CharArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encryptedJson = createEncryptedJson(passphrase)
                outputStream.use { it.write(encryptedJson.toByteArray(StandardCharsets.UTF_8)) }
            }
        }

    suspend fun importFromStream(inputStream: InputStream, passphrase: CharArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encryptedJson = inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                restoreFromEncryptedJson(encryptedJson, passphrase).getOrThrow()
            }
        }

    suspend fun restoreFromEncryptedJson(
        encryptedJson: String,
        passphrase: CharArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = cryptoEngine.decryptEnvelope(encryptedJson, passphrase)

            // Cancel existing scheduled alarms before replacing reminders
            database.reminderDao().getActiveScheduledOnce().forEach {
                reminderScheduler?.cancelReminder(it.id, it.notificationId)
            }

            database.withTransaction {
                database.habitDao().clearAllLogs()
                database.habitDao().clearAllHabits()
                database.taskDao().clearAll()
                database.projectDao().clearAll()
                database.scheduleDao().clearAll()
                database.focusDao().clearAll()
                database.goalDao().clearAll()
                database.noteDao().clearAll()
                database.noteFolderDao().clearAll()
                database.resourceDao().clearAll()
                database.walletDao().clearAll()
                database.walletDao().clearAllAccounts()
                database.walletDao().clearAllDebts()
                database.walletDao().clearAllBills()
                database.walletCardDao().clearAll()
                database.reminderDao().clearAll()

                database.projectDao().insertAll(payload.projects.map { it.toEntity() })
                database.taskDao().insertAll(payload.tasks.map { it.toEntity() })
                database.scheduleDao().insertAll(payload.scheduleEvents.map { it.toEntity() })
                database.focusDao().insertAll(payload.focusSessions.map { it.toEntity() })
                database.goalDao().insertAll(payload.goals.map { it.toEntity() })
                database.habitDao().insertAllHabits(payload.habits.map { it.toEntity() })
                database.habitDao().insertAllLogs(payload.habitLogs.map { it.toEntity() })
                database.noteFolderDao().insertAll(payload.noteFolders.map { it.toEntity() })
                database.noteDao().insertAll(payload.notes.map { it.toEntity() })
                database.resourceDao().insertAll(payload.resources.map { it.toEntity() })
                database.walletDao().insertAll(payload.walletTransactions.map { it.toEntity() })
                database.walletDao().insertAllAccounts(payload.walletAccounts.map { it.toEntity() })
                database.walletDao().insertAllDebts(payload.walletDebts.map { it.toEntity() })
                database.walletDao().insertAllBills(payload.walletBills.map { it.toEntity() })
                database.walletCardDao().insertAll(payload.walletCards.map { it.toEntity() })
                database.reminderDao().insertAll(payload.reminders.map { it.toEntity() })
            }

            runCatching { AppThemeMode.valueOf(payload.themeMode) }.getOrNull()
                ?.let { preferencesStore.setThemeMode(it) }
            preferencesStore.setLanguage(AppLanguage.fromCode(payload.languageCode))
            preferencesStore.setCurrencyCode(payload.currencyCode)
            payload.vaultLock?.let { preferencesStore.setVaultLock(it.type, it.salt, it.hash) }

            // Re-arm active offline reminders after restore
            database.reminderDao().getActiveScheduledOnce().forEach { reminder ->
                reminderScheduler?.scheduleReminder(
                    reminderId = reminder.id,
                    notificationId = reminder.notificationId,
                    title = reminder.title,
                    body = reminder.body,
                    triggerAtEpochMillis = reminder.triggerAtEpochMillis
                )
            }
        }
    }

    suspend fun pushEncryptedBackupToGitHub(passphrase: CharArray): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = preferencesStore.readGithubToken()
                    ?: error("GitHub token is not configured")
                val gistId = preferencesStore.settingsFlow.first().githubGistId.ifBlank { null }
                val encryptedJson = createEncryptedJson(passphrase)
                val savedGistId = gitHubSyncClient
                    .uploadEncryptedBackup(token, gistId, encryptedJson)
                    .getOrThrow()
                preferencesStore.setGithubGistId(savedGistId)
                savedGistId
            }
        }

    suspend fun pullEncryptedBackupFromGitHub(passphrase: CharArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = preferencesStore.readGithubToken()
                    ?: error("GitHub token is not configured")
                val gistId = preferencesStore.settingsFlow.first().githubGistId
                require(gistId.isNotBlank()) { "GitHub Gist ID is not configured" }
                val encryptedJson = gitHubSyncClient
                    .downloadEncryptedBackup(token, gistId)
                    .getOrThrow()
                restoreFromEncryptedJson(encryptedJson, passphrase).getOrThrow()
            }
        }
}