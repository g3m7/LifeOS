package com.personalos.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.personalos.app.data.local.WalletCardEntity
import com.personalos.app.data.security.CardImageStore
import com.personalos.app.ui.components.CardOverflowMenu
import com.personalos.app.ui.components.FilterChipRow
import com.personalos.app.ui.components.FormModalSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/** One copyable line on a card ("Card number", "ID number", ...). [secret] values are masked until revealed. */
internal data class CardField(val label: String, val value: String, val secret: Boolean)

internal object CardFields {
    fun parse(json: String): List<CardField> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            CardField(o.optString("label"), o.optString("value"), o.optBoolean("secret", false))
        }
    }.getOrDefault(emptyList())

    fun toJson(items: List<CardField>): String {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("label", it.label).put("value", it.value).put("secret", it.secret)) }
        return arr.toString()
    }
}

internal val CARD_KINDS = listOf("ID", "BANK", "MEMBERSHIP", "OTHER")

internal fun cardKindLabel(kind: String, isAr: Boolean): String = when (kind) {
    "ID" -> if (isAr) "هوية" else "ID"
    "BANK" -> if (isAr) "بطاقة بنكية" else "Bank card"
    "MEMBERSHIP" -> if (isAr) "عضوية" else "Membership"
    else -> if (isAr) "أخرى" else "Other"
}

internal fun todayEpochDayLocal(): Long = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

/** D-5 = five days left, D-Day = today, D+3 = three days have passed. Always Latin digits. */
internal fun dayCounter(targetEpochDay: Long, today: Long = todayEpochDayLocal()): String {
    val diff = targetEpochDay - today
    return when {
        diff > 0 -> "D-$diff"
        diff == 0L -> "D-Day"
        else -> "D+${-diff}"
    }
}

internal fun maskValue(v: String): String = if (v.length <= 4) "••••" else "•••• ${v.takeLast(4)}"

private fun copyToClipboard(context: Context, label: String, value: String, isAr: Boolean) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, value)
    if (Build.VERSION.SDK_INT >= 33) {
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    }
    cm.setPrimaryClip(clip)
    Toast.makeText(context, if (isAr) "تم النسخ" else "Copied", Toast.LENGTH_SHORT).show()
}

@Composable
private fun CounterChip(text: String, urgent: Boolean) {
    val color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.small,
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** List tile. When [hidden] (locked card, vault not unlocked) nothing sensitive is drawn. */
@Composable
internal fun WalletCardTile(
    card: WalletCardEntity,
    isAr: Boolean,
    hidden: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = todayEpochDayLocal()
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (card.kind == "BANK") Icons.Rounded.CreditCard else Icons.Rounded.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (card.isLocked) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    text = if (hidden) "••••••" else listOf(cardKindLabel(card.kind, isAr), card.holder).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!hidden && (card.expiryEpochDay != null || card.counterEpochDay != null)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        card.expiryEpochDay?.let {
                            CounterChip(
                                text = (if (isAr) "ينتهي " else "Expires ") + dayCounter(it, today),
                                urgent = it - today <= 30
                            )
                        }
                        card.counterEpochDay?.let {
                            CounterChip(
                                text = (card.counterLabel.ifBlank { if (isAr) "عدّاد" else "Counter" }) + " " + dayCounter(it, today),
                                urgent = false
                            )
                        }
                    }
                }
            }
            if (!hidden) {
                CardOverflowMenu(isAr = isAr, onDelete = onRequestDelete, onEdit = onEdit)
            }
        }
    }
}

/** Full card view: decrypted photos, copyable fields, counters. Screenshots are blocked while it is open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletCardViewerSheet(
    card: WalletCardEntity,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val activityWindow = (context as? Activity)?.window
        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    var reveal by remember { mutableStateOf(false) }
    var showBack by remember { mutableStateOf(false) }
    val fields = remember(card.fieldsJson) { CardFields.parse(card.fieldsJson) }
    val today = todayEpochDayLocal()
    val front by produceState<Bitmap?>(null, card.frontImage) {
        value = withContext(Dispatchers.IO) { CardImageStore.load(context, card.frontImage) }
    }
    val back by produceState<Bitmap?>(null, card.backImage) {
        value = withContext(Dispatchers.IO) { CardImageStore.load(context, card.backImage) }
    }
    val hasBoth = card.frontImage != null && card.backImage != null
    val shown = if (showBack || card.frontImage == null) back else front

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(card.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOf(cardKindLabel(card.kind, isAr), card.holder).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { reveal = !reveal }) {
                    Icon(
                        if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (isAr) "إظهار / إخفاء" else "Show / hide"
                    )
                }
                TextButton(onClick = onEdit) { Text(if (isAr) "تعديل" else "Edit") }
            }

            if (card.frontImage != null || card.backImage != null) {
                if (hasBoth) {
                    FilterChipRow(
                        items = listOf(false, true),
                        selected = showBack,
                        labelFor = { b -> if (b) (if (isAr) "الخلف" else "Back") else (if (isAr) "الأمام" else "Front") },
                        onSelect = { showBack = it }
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val bmp = shown
                    if (reveal && bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (reveal) (if (isAr) "تعذّر فتح الصورة" else "Could not open the photo")
                                else (if (isAr) "الصورة مخفية — اضغط على العين لإظهارها" else "Photo hidden — tap the eye to show"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (card.expiryEpochDay != null || card.counterEpochDay != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    card.expiryEpochDay?.let {
                        CounterChip(
                            text = (if (isAr) "الانتهاء " else "Expires ") + LocalDate.ofEpochDay(it) + " • " + dayCounter(it, today),
                            urgent = it - today <= 30
                        )
                    }
                }
                card.counterEpochDay?.let {
                    CounterChip(
                        text = card.counterLabel.ifBlank { if (isAr) "عدّاد" else "Counter" } + " " + LocalDate.ofEpochDay(it) + " • " + dayCounter(it, today),
                        urgent = false
                    )
                }
            }

            fields.forEach { f ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (f.secret && !reveal) maskValue(f.value) else f.value,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        IconButton(onClick = { copyToClipboard(context, f.label, f.value, isAr) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = if (isAr) "نسخ" else "Copy")
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDateField(label: String, epochDay: Long?, isAr: Boolean, onChange: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.weight(1f)) {
            Text(label + ": " + (epochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: "—"))
        }
        if (epochDay != null) {
            IconButton(onClick = { onChange(null) }) {
                Icon(Icons.Rounded.Close, contentDescription = if (isAr) "مسح" else "Clear")
            }
        }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDay?.let { it * 86_400_000L })
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Math.floorDiv(it, 86_400_000L)) }
                    open = false
                }) { Text(if (isAr) "تم" else "OK") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            }
        ) { DatePicker(state = state) }
    }
}

@Composable
internal fun WalletCardEditorSheet(
    existing: WalletCardEntity?,
    hasVault: Boolean,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (WalletCardEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var kind by remember { mutableStateOf(existing?.kind ?: "ID") }
    var holder by remember { mutableStateOf(existing?.holder ?: "") }
    val fields = remember { mutableStateListOf<CardField>().apply { addAll(CardFields.parse(existing?.fieldsJson ?: "[]")) } }
    var expiry by remember { mutableStateOf(existing?.expiryEpochDay) }
    var counterLabel by remember { mutableStateOf(existing?.counterLabel ?: "") }
    var counterDay by remember { mutableStateOf(existing?.counterEpochDay) }
    var locked by remember { mutableStateOf(existing?.isLocked ?: false) }
    var front by remember { mutableStateOf(existing?.frontImage) }
    var back by remember { mutableStateOf(existing?.backImage) }
    // Encrypted files created during this editing session, so a cancel does not leave orphans behind.
    val addedThisSession = remember { mutableStateListOf<String>() }

    fun cancel() {
        addedThisSession.forEach { CardImageStore.delete(context, it) }
        onDismiss()
    }

    fun importPicked(uri: android.net.Uri?, isFront: Boolean) {
        if (uri == null) return
        scope.launch {
            val name = withContext(Dispatchers.IO) { CardImageStore.importEncrypted(context, uri) }
            if (name == null) {
                Toast.makeText(context, if (isAr) "تعذّر استيراد الصورة" else "Could not import the photo", Toast.LENGTH_SHORT).show()
                return@launch
            }
            addedThisSession.add(name)
            if (isFront) {
                front?.takeIf { it in addedThisSession }?.let { CardImageStore.delete(context, it); addedThisSession.remove(it) }
                front = name
            } else {
                back?.takeIf { it in addedThisSession }?.let { CardImageStore.delete(context, it); addedThisSession.remove(it) }
                back = name
            }
        }
    }

    val pickFront = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { importPicked(it, true) }
    val pickBack = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { importPicked(it, false) }

    FormModalSheet(
        title = if (existing == null) (if (isAr) "بطاقة جديدة" else "New Card") else (if (isAr) "تعديل البطاقة" else "Edit Card"),
        saveLabel = if (isAr) "حفظ البطاقة" else "Save Card",
        saveEnabled = title.isNotBlank(),
        onDismiss = { cancel() },
        onSave = {
            // Intermediate files that ended up replaced inside this session are not needed any more.
            addedThisSession.filter { it != front && it != back }.forEach { CardImageStore.delete(context, it) }
            val clean = fields.filter { it.label.isNotBlank() || it.value.isNotBlank() }
            onSave(
                (existing ?: WalletCardEntity(title = title)).copy(
                    title = title.trim(),
                    kind = kind,
                    holder = holder.trim(),
                    fieldsJson = CardFields.toJson(clean),
                    frontImage = front,
                    backImage = back,
                    expiryEpochDay = expiry,
                    counterLabel = counterLabel.trim(),
                    counterEpochDay = counterDay,
                    isLocked = locked && hasVault
                )
            )
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم البطاقة" else "Card name") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            items = CARD_KINDS,
            selected = kind,
            labelFor = { cardKindLabel(it, isAr) },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = holder,
            onValueChange = { holder = it },
            label = { Text(if (isAr) "اسم صاحب البطاقة" else "Holder name") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(if (isAr) "صور البطاقة (مشفّرة)" else "Card photos (encrypted)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { pickFront.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    if (front != null) (if (isAr) "تغيير الأمام" else "Change front") else (if (isAr) "صورة الأمام" else "Front photo"),
                    maxLines = 1
                )
            }
            OutlinedButton(onClick = { pickBack.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    if (back != null) (if (isAr) "تغيير الخلف" else "Change back") else (if (isAr) "صورة الخلف" else "Back photo"),
                    maxLines = 1
                )
            }
        }
        if (front != null || back != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (front != null) {
                    TextButton(onClick = {
                        front?.takeIf { it in addedThisSession }?.let { CardImageStore.delete(context, it); addedThisSession.remove(it) }
                        front = null
                    }) { Text(if (isAr) "إزالة الأمام" else "Remove front") }
                }
                if (back != null) {
                    TextButton(onClick = {
                        back?.takeIf { it in addedThisSession }?.let { CardImageStore.delete(context, it); addedThisSession.remove(it) }
                        back = null
                    }) { Text(if (isAr) "إزالة الخلف" else "Remove back") }
                }
            }
        }

        Text(if (isAr) "الحقول القابلة للنسخ" else "Copyable fields", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(
                (if (isAr) "رقم البطاقة" else "Card number") to true,
                (if (isAr) "الرقم القومي" else "National ID") to true,
                "CVV" to true,
                "PIN" to true,
                "IBAN" to false,
                (if (isAr) "رقم الهاتف" else "Phone") to false
            )
            presets.forEach { (label, secret) ->
                AssistChip(
                    onClick = { fields.add(CardField(label, "", secret)) },
                    label = { Text("+ $label") }
                )
            }
        }
        fields.forEachIndexed { index, f ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = f.label,
                    onValueChange = { fields[index] = f.copy(label = it) },
                    label = { Text(if (isAr) "العنوان" else "Label") },
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.weight(0.45f)
                )
                OutlinedTextField(
                    value = f.value,
                    onValueChange = { fields[index] = f.copy(value = it) },
                    label = { Text(if (isAr) "القيمة" else "Value") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    modifier = Modifier.weight(0.55f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = f.secret, onCheckedChange = { fields[index] = f.copy(secret = it) })
                Spacer(Modifier.size(8.dp))
                Text(if (isAr) "إخفاء القيمة" else "Mask value", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                IconButton(onClick = { fields.removeAt(index) }) {
                    Icon(Icons.Rounded.Close, contentDescription = if (isAr) "حذف الحقل" else "Remove field")
                }
            }
        }
        TextButton(onClick = { fields.add(CardField("", "", false)) }) {
            Text(if (isAr) "+ حقل جديد" else "+ New field")
        }

        Text(if (isAr) "التواريخ والعدّاد" else "Dates & counter", style = MaterialTheme.typography.labelMedium)
        CardDateField(if (isAr) "تاريخ الانتهاء (D-)" else "Expiry date (D-)", expiry, isAr) { expiry = it }
        OutlinedTextField(
            value = counterLabel,
            onValueChange = { counterLabel = it },
            label = { Text(if (isAr) "اسم العدّاد (مثال: منذ الإصدار)" else "Counter name (e.g. since issued)") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        CardDateField(if (isAr) "تاريخ العدّاد (D+ / D-)" else "Counter date (D+ / D-)", counterDay, isAr) { counterDay = it }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isAr) "قفل هذه البطاقة" else "Lock this card", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (hasVault) (if (isAr) "تُفتح بنفس نمط/كلمة مرور قفل الملاحظات" else "Opens with your notes pattern / password")
                    else (if (isAr) "فعّل قفل الملاحظات أولاً (من الملاحظات) لتستخدمه هنا" else "Set up the notes lock first to use it here"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = locked && hasVault, enabled = hasVault, onCheckedChange = { locked = it })
        }
    }
}
