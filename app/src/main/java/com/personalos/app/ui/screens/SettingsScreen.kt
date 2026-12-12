package com.personalos.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.LocalPreferencesStore
import com.personalos.app.ui.features.canUseAppLock
import android.os.Build
import com.personalos.app.ui.theme.LocalIsDarkTheme
import androidx.compose.ui.text.style.TextOverflow
import com.personalos.app.ui.components.ScreenTopHeader
import com.personalos.app.ui.components.rememberScreenListPadding
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode
import com.personalos.app.ui.theme.semanticColors
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

@OptIn(ExperimentalMaterial3Api::class)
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
    onPullGithub: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAppLock: (Boolean) -> Unit,
    onSetDailyDigest: (Boolean, Int, Int) -> Unit,
    onOpenReports: () -> Unit,
    onSetHubHidden: (String, Boolean) -> Unit,
    onSetVault: suspend (String, String) -> Unit,
    onRemoveVault: suspend (String) -> Boolean,
    onVerifyVault: suspend (String) -> Boolean
) {
    val context = LocalContext.current
    val isAr = settings.language == AppLanguage.ARABIC
    val isDark = LocalIsDarkTheme.current
    val semantic = MaterialTheme.semanticColors
    val prefsStore = LocalPreferencesStore.current
    val liveSettings = settings
    var showTimePicker by remember { mutableStateOf(false) }
    var vaultDialog by remember { mutableStateOf<String?>(null) } // setup | change | remove
    val hasVault = settings.vaultLockType.isNotBlank() && settings.vaultHash.isNotBlank()
    var currencyMenu by remember { mutableStateOf(false) }
    val appLockAvailable = remember(context) { canUseAppLock(context) }
    val scope = rememberCoroutineScope()

    var backupPassphrase by remember { mutableStateOf("") }
    var gistIdInput by remember(settings.githubGistId) { mutableStateOf(settings.githubGistId) }
    var githubPatInput by remember { mutableStateOf("") }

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

        when (vaultDialog) {
            "setup" -> com.personalos.app.ui.features.VaultSetupDialog(
                isAr = isAr,
                onSave = onSetVault,
                onDone = { vaultDialog = null },
                onDismiss = { vaultDialog = null }
            )
            "change" -> com.personalos.app.ui.features.VaultUnlockDialog(
                isAr = isAr,
                lockType = settings.vaultLockType,
                title = if (isAr) "أدخل القفل الحالي" else "Enter current lock",
                onSubmit = onVerifyVault,
                onSuccess = { vaultDialog = "setup" },
                onDismiss = { vaultDialog = null }
            )
            "remove" -> com.personalos.app.ui.features.VaultUnlockDialog(
                isAr = isAr,
                lockType = settings.vaultLockType,
                title = if (isAr) "إزالة القفل (يفتح كل الملاحظات)" else "Remove lock (unlocks all notes)",
                onSubmit = onRemoveVault,
                onSuccess = { vaultDialog = null },
                onDismiss = { vaultDialog = null }
            )
        }

        if (showTimePicker) {
            val pickerState = rememberTimePickerState(
                initialHour = settings.dailyDigestHour,
                initialMinute = settings.dailyDigestMinute,
                is24Hour = false
            )
            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        showTimePicker = false
                        onSetDailyDigest(true, pickerState.hour, pickerState.minute)
                    }) { Text(if (isAr) "حفظ" else "Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
                },
                text = { TimePicker(state = pickerState) }
            )
        }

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
                                AppThemeMode.AMOLED -> if (isAr) "أسود" else "AMOLED"
                                AppThemeMode.MIDNIGHT -> if (isAr) "ليلي" else "Midnight"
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
                    Text(
                        text = if (isAr) "العملة" else "Currency",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        OutlinedButton(
                            onClick = { currencyMenu = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val label = CURRENCY_OPTIONS.firstOrNull { it.first == settings.currencyCode }
                                ?.let { "${it.first} — ${if (isAr) it.third else it.second}" }
                                ?: settings.currencyCode
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = currencyMenu, onDismissRequest = { currencyMenu = false }) {
                            CURRENCY_OPTIONS.forEach { (code, en, ar) ->
                                DropdownMenuItem(
                                    text = { Text("$code — ${if (isAr) ar else en}") },
                                    onClick = {
                                        currencyMenu = false
                                        onSetCurrency(code)
                                    }
                                )
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= 31) {
                        SettingsSwitchRow(
                            title = if (isAr) "ألوان النظام (Material You)" else "System colors (Material You)",
                            subtitle = if (isAr) "استخدم ألوان خلفية الهاتف" else "Use your wallpaper colors",
                            checked = settings.useDynamicColor,
                            onChange = onSetDynamicColor
                        )
                    }
                }
            }

            // Security & Reminders
            item {
                SettingsCard(title = if (isAr) "الأمان والتنبيهات" else "Security & Digest") {
                    SettingsSwitchRow(
                        title = if (isAr) "قفل التطبيق" else "App lock",
                        subtitle = if (appLockAvailable) {
                            if (isAr) "بصمة أو قفل الشاشة عند الفتح" else "Fingerprint or screen lock on open"
                        } else {
                            if (isAr) "فعّل قفل شاشة أو بصمة في إعدادات الهاتف أولاً" else "Set up a screen lock or fingerprint on your phone first"
                        },
                        checked = settings.appLockEnabled,
                        enabled = appLockAvailable || settings.appLockEnabled,
                        onChange = onSetAppLock
                    )
                    SettingsSwitchRow(
                        title = if (isAr) "ملخص يومي" else "Daily digest",
                        subtitle = if (isAr) "إشعار صباحي بمهام ومواعيد اليوم" else "A morning notification with today's plan",
                        checked = settings.dailyDigestEnabled,
                        onChange = { on -> onSetDailyDigest(on, settings.dailyDigestHour, settings.dailyDigestMinute) }
                    )
                    if (settings.dailyDigestEnabled) {
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                (if (isAr) "وقت الملخص: " else "Digest time: ") +
                                    BidiUtils.isolateLtr(String.format(java.util.Locale.US, "%02d:%02d", settings.dailyDigestHour, settings.dailyDigestMinute))
                            )
                        }
                    }
                }
            }

            // Feature toggles: show / hide whole sections (data is kept).
            item {
                SettingsCard(title = if (isAr) "الأقسام الظاهرة" else "Visible sections") {
                    Text(
                        text = if (isAr) "اخفي أي قسم من الشريط السفلي من غير ما بياناته تتمسح." else "Hide a section from the bottom bar without deleting its data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    com.personalos.app.ui.navigation.Hub.entries
                        .filter { it != com.personalos.app.ui.navigation.Hub.TODAY }
                        .forEach { hub ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(hub.label(isAr), style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = hub.name !in settings.hiddenHubs,
                                    onCheckedChange = { onSetHubHidden(hub.name, !it) }
                                )
                            }
                        }
                }
            }

            // Notes lock (pattern / password). Salt + hash travel inside the encrypted backup.
            item {
                SettingsCard(title = if (isAr) "قفل الملاحظات" else "Notes lock") {
                    Text(
                        text = if (hasVault) {
                            if (isAr) {
                                "مفعّل (${if (settings.vaultLockType == "PATTERN") "نمط" else "كلمة مرور"}). بيترفع مع النسخة الاحتياطية ويرجع معها."
                            } else {
                                "Active (${if (settings.vaultLockType == "PATTERN") "pattern" else "password"}). It is saved in and restored from your backup."
                            }
                        } else {
                            if (isAr) "اقفل ملاحظة أو مجلد كامل بنمط أو كلمة مرور." else "Lock a note or a whole folder with a pattern or password."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!hasVault) {
                        FilledTonalButton(
                            onClick = { vaultDialog = "setup" },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isAr) "تعيين قفل" else "Set a lock") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { vaultDialog = "change" },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isAr) "تغيير" else "Change") }
                            OutlinedButton(
                                onClick = { vaultDialog = "remove" },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isAr) "إزالة" else "Remove") }
                        }
                    }
                }
            }

            // Reports shortcut
            item {
                SettingsCard(title = if (isAr) "التقارير" else "Reports") {
                    Text(
                        text = if (isAr) "ملخص آخر 7 أيام: المهام والتركيز والعادات والمصروفات." else "Last 7 days: tasks, focus, habits and spending.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onOpenReports,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isAr) "فتح التقرير الأسبوعي" else "Open weekly report")
                    }
                }
            }

            // Trash Management (one trash for every section)
            item {
                val trashCtl = com.personalos.app.ui.components.LocalTrash.current
                var showTrash by remember { mutableStateOf(false) }
                SettingsCard(title = if (isAr) "سلة المهملات" else "Trash & Deleted Items") {
                    val count = trashCtl?.items?.size ?: 0
                    Text(
                        text = if (isAr) {
                            "العناصر المحذوفة مؤقتاً من كل الأقسام: ${BidiUtils.isolateLtr("$count")} عنصر. بتتمسح نهائياً بعد 30 يوم."
                        } else {
                            "Deleted items from every section: $count. Removed permanently after 30 days."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showTrash = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isAr) "فتح سلة المهملات" else "Open Trash")
                    }
                }
                if (showTrash) {
                    com.personalos.app.ui.components.TrashSheet(isAr = isAr, kinds = null, onDismiss = { showTrash = false })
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
private val CURRENCY_OPTIONS = listOf(
    Triple("EGP", "Egyptian pound", "جنيه مصري"),
    Triple("USD", "US dollar", "دولار أمريكي"),
    Triple("EUR", "Euro", "يورو"),
    Triple("GBP", "British pound", "جنيه إسترليني"),
    Triple("SAR", "Saudi riyal", "ريال سعودي"),
    Triple("AED", "UAE dirham", "درهم إماراتي"),
    Triple("KWD", "Kuwaiti dinar", "دينار كويتي"),
    Triple("QAR", "Qatari riyal", "ريال قطري"),
    Triple("BHD", "Bahraini dinar", "دينار بحريني"),
    Triple("OMR", "Omani rial", "ريال عماني"),
    Triple("JOD", "Jordanian dinar", "دينار أردني"),
    Triple("TRY", "Turkish lira", "ليرة تركية")
)

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
