package com.personalos.app.ui.features

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personalos.app.data.security.UserSettingsState
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.theme.AppLanguage
import com.personalos.app.ui.theme.AppThemeMode

/** First-run welcome: pick language + theme, optionally load sample data. */
@Composable
fun OnboardingScreen(
    settings: UserSettingsState,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (AppThemeMode) -> Unit,
    onFinish: (loadSample: Boolean) -> Unit
) {
    val isAr = settings.language == AppLanguage.ARABIC
    var loadSample by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = if (isAr) "أهلاً بك في Personal OS" else "Welcome to Personal OS",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (isAr) {
                    "مهامك وملاحظاتك وعاداتك ومحفظتك في مكان واحد، وكلها تعمل بدون إنترنت."
                } else {
                    "Your tasks, notes, habits and wallet in one place, fully offline."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isAr) "اللغة" else "Language",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            FilterChipRow(
                items = AppLanguage.entries,
                selected = settings.language,
                labelFor = { lang ->
                    when (lang) {
                        AppLanguage.ENGLISH -> "English"
                        AppLanguage.ARABIC -> "العربية"
                    }
                },
                onSelect = onSetLanguage
            )

            Text(
                text = if (isAr) "المظهر" else "Appearance",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            FilterChipRow(
                items = AppThemeMode.entries,
                selected = settings.themeMode,
                labelFor = { mode ->
                    when (mode) {
                        AppThemeMode.SYSTEM -> if (isAr) "تلقائي" else "System"
                        AppThemeMode.LIGHT -> if (isAr) "فاتح" else "Light"
                        AppThemeMode.DARK -> if (isAr) "داكن" else "Dark"
                        AppThemeMode.AMOLED -> if (isAr) "أسود" else "AMOLED"
                        AppThemeMode.MIDNIGHT -> if (isAr) "ليلي" else "Midnight"
                    }
                },
                onSelect = onSetTheme
            )

            Surface(
                onClick = { loadSample = !loadSample },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = loadSample, onCheckedChange = { loadSample = it })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAr) "تحميل بيانات تجريبية" else "Load sample data",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isAr) "لتجربة التطبيق بسرعة، ويمكنك حذفها لاحقاً." else "Try the app quickly; you can clear it later.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onFinish(loadSample) },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (isAr) "ابدأ" else "Get started",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
