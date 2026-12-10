package com.personalos.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personalos.app.core.i18n.BidiUtils
import com.personalos.app.data.security.SecurePreferencesStore
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

@Composable
fun SettingsScreen(
    settings: UserSettingsState,
    backupBusy: Boolean,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSaveGithubConfig: (String, String?) -> Unit,
    onClearGithubToken: () -> Unit,
    onLoadSampleData: (Boolean) -> Unit,
    onExportBackup: (OutputStream, String) -> Unit,
    onImportBackup: (InputStream, String) -> Unit,
    onPushGithub: (String) -> Unit,
    onPullGithub: (String) -> Unit
) {
    val context = LocalContext.current
    val isAr = settings.language == AppLanguage.ARABIC
    val isDark = isSystemInDarkTheme()
    val semantic = MaterialTheme.semanticColors
    val prefsStore = remember(context) { SecurePreferencesStore(context.applicationContext) }
    val liveSettings by prefsStore.settingsFlow.collectAsState(initial = settings)
    val scope = rememberCoroutineScope()

    var backupPassphrase by remember { mutableStateOf("") }
    var gistIdInput by remember(settings.githubGistId) { mutableStateOf(settings.githubGistId) }
    var githubPatInput by remember { mutableStateOf("") }
    var currencyInput by remember(settings.currencyCode) { mutableStateOf(settings.currencyCode) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { stream ->
                onExportBackup(stream, backupPassphrase)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.let { stream ->
                onImportBackup(stream, backupPassphrase)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopHeader(
            title = if (isAr) "الإعدادات" else "Settings",
            subtitle = if (isAr) "المظهر واللغة والنسخ المشفر" else "Theme, RTL/LTR & PBKDF2 Encrypted Backup"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = rememberScreenListPadding(hasFab = false),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Appearance, Language & Global Card Theme
            item {
                SettingsCard(title = if (isAr) "المظهر واللغة وثيم البطاقات" else "Appearance, Language & Card Themes") {
                    Text(
                        text = if (isAr) "السمة" else "Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChipRow(
                        items = AppThemeMode.entries,
                        selected = settings.themeMode,
                        labelFor = { mode ->
                            when (mode) {
                                AppThemeMode.SYSTEM -> if (isAr) "النظام" else "System"
                                AppThemeMode.LIGHT -> if (isAr) "فاتح" else "Light"
                                AppThemeMode.DARK -> if (isAr) "داكن" else "Dark"
                            }
                        },
                        onSelect = onSetTheme
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isAr) "اللغة والاتجاه" else "Language & Direction",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChipRow(
                        items = AppLanguage.entries,
                        selected = settings.language,
                        labelFor = { lang ->
                            when (lang) {
                                AppLanguage.ENGLISH -> "English (LTR)"
                                AppLanguage.ARABIC -> "العربية (RTL)"
                            }
                        },
                        onSelect = onSetLanguage
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    ThemePresetStrip(
                        title = if (isAr) "الثيم العام للبطاقات (12 ثيم)" else "Global Card Accent Theme (12 Presets)",
                        selected = liveSettings.globalAccentTheme,
                        isAr = isAr,
                        isDark = isDark,
                        onSelect = { preset ->
                            scope.launch { prefsStore.setGlobalAccentTheme(preset) }
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = currencyInput,
                            onValueChange = { currencyInput = it.take(5).uppercase() },
                            label = { Text(if (isAr) "العملة" else "Currency") },
                            shape = MaterialTheme.shapes.small,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { onSetCurrency(currencyInput) },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(if (isAr) "تطبيق" else "Apply")
                        }
                    }
                }
            }

            // Trash Management
            item {
                SettingsCard(title = if (isAr) "سلة المهملات (Trash)" else "Trash & Deleted Items") {
                    val count = liveSettings.trashItems.size
                    Text(
                        text = if (isAr) {
                            "العناصر المحذوفة مؤقتاً: ${BidiUtils.isolateLtr("$count")} عنصر (يمكن استعادتها من شاشة الملاحظات أو المهام)."
                        } else {
                            "Soft-deleted items: $count (restore anytime from Notes or Tasks trash icon)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (count > 0) {
                        OutlinedButton(
                            onClick = { scope.launch { prefsStore.clearTrash() } },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = semantic.error)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isAr) "إفراغ سلة المهملات نهائياً" else "Empty Trash Permanently",
                                color = semantic.error
                            )
                        }
                    }
                }
            }

            // Encrypted Local Backup (.json)
            item {
                SettingsCard(title = if (isAr) "النسخ الاحتياطي المشفر (.json)" else "Encrypted Local Backup (.json)") {
                    Text(
                        text = if (isAr) {
                            "يتم التشفير عبر PBKDF2 + AES-GCM ولا تُحفظ أي كلمات مرور أو رموز داخل الملف."
                        } else {
                            "Uses PBKDF2WithHmacSHA256 + AES-256-GCM. Passphrases & tokens are never exported."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = { Text(if (isAr) "كلمة مرور التشفير (6+ أحرف)" else "Backup Passphrase (6+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = MaterialTheme.shapes.small,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (backupBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                exportLauncher.launch("personal_os_backup.enc.json")
                            },
                            enabled = !backupBusy && backupPassphrase.length >= 6,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isAr) "تصدير" else "Export")
                        }

                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            enabled = !backupBusy && backupPassphrase.isNotBlank(),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isAr) "استيراد" else "Import")
                        }
                    }
                }
            }

            // GitHub Gist Encrypted Sync
            item {
                SettingsCard(title = if (isAr) "مزامنة GitHub المشفرة" else "GitHub Encrypted Sync") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.hasGithubToken) Icons.Rounded.VerifiedUser else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (settings.hasGithubToken) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (settings.hasGithubToken) {
                                if (isAr) "الرمز محفوظ ومشفّر عبر Android Keystore" else "Token encrypted in Android Keystore"
                            } else {
                                if (isAr) "لم يتم حفظ رمز GitHub بعد" else "No GitHub token stored"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (settings.hasGithubToken) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = gistIdInput,
                        onValueChange = { gistIdInput = it },
                        label = { Text(if (isAr) "معرّف Gist (اختياري للرفع الأول)" else "Gist ID (optional for first push)") },
                        shape = MaterialTheme.shapes.small,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = githubPatInput,
                        onValueChange = { githubPatInput = it },
                        label = { Text(if (isAr) "رمز GitHub الشخصي (PAT)" else "New GitHub PAT (stored Keystore-encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = MaterialTheme.shapes.small,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onSaveGithubConfig(gistIdInput, githubPatInput.takeIf { it.isNotBlank() })
                                githubPatInput = ""
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "حفظ الإعداد" else "Save Config")
                        }
                        if (settings.hasGithubToken) {
                            OutlinedButton(
                                onClick = onClearGithubToken,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(if (isAr) "حذف الرمز" else "Clear Token", color = semantic.error)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPushGithub(backupPassphrase) },
                            enabled = !backupBusy && settings.hasGithubToken && backupPassphrase.length >= 6,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "رفع مشفر" else "Push Sync")
                        }
                        OutlinedButton(
                            onClick = { onPullGithub(backupPassphrase) },
                            enabled = !backupBusy && settings.hasGithubToken && gistIdInput.isNotBlank() && backupPassphrase.isNotBlank(),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "سحب واستعادة" else "Pull Restore")
                        }
                    }
                }
            }

            // Sample Data Loader
            item {
                SettingsCard(title = if (isAr) "بيانات تجريبية (تشمل الأهداف والعادات)" else "Sample Dataset (Goals, Habits & More)") {
                    Text(
                        text = if (isAr) {
                            "حمّل بيانات كاملة للمشاريع والمهام والملاحظات والمحفظة والأهداف والعادات."
                        } else {
                            "Populate local Room storage with realistic study & life sample entries including Goals and Habits."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onLoadSampleData(false) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "تحميل إذا فارغ" else "Load If Empty")
                        }
                        OutlinedButton(
                            onClick = { onLoadSampleData(true) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "إعادة تعيين بالعينات" else "Reset w/ Sample")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}