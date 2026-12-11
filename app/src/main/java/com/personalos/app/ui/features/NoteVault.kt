package com.personalos.app.ui.features

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personalos.app.core.security.VaultCrypto
import kotlinx.coroutines.launch

/** 3x3 pattern pad. Calls [onComplete] with the visited node indexes joined as digits, e.g. "01258". */
@Composable
fun PatternPad(
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onComplete: (String) -> Unit
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val selected = remember { mutableStateListOf<Int>() }
    var pointer by remember { mutableStateOf<Offset?>(null) }
    val latestOnComplete by rememberUpdatedState(onComplete)
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val idle = MaterialTheme.colorScheme.outline
    val activeColor = if (isError) errorColor else primary

    fun center(i: Int): Offset {
        val cw = size.width / 3f
        val ch = size.height / 3f
        return Offset(cw * (i % 3) + cw / 2f, ch * (i / 3) + ch / 2f)
    }

    fun hit(p: Offset) {
        val radius = size.width / 3f * 0.3f
        for (i in 0..8) {
            if (!selected.contains(i)) {
                val c = center(i)
                val dx = c.x - p.x
                val dy = c.y - p.y
                if (dx * dx + dy * dy < radius * radius) {
                    selected.add(i)
                    break
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .size(260.dp)
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o ->
                        selected.clear()
                        pointer = o
                        hit(o)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pointer = change.position
                        hit(change.position)
                    },
                    onDragEnd = {
                        pointer = null
                        if (selected.isNotEmpty()) latestOnComplete(selected.joinToString(""))
                        selected.clear()
                    },
                    onDragCancel = {
                        pointer = null
                        selected.clear()
                    }
                )
            }
    ) {
        for (k in 0 until selected.size - 1) {
            drawLine(activeColor, center(selected[k]), center(selected[k + 1]), strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
        }
        val last = selected.lastOrNull()
        val p = pointer
        if (last != null && p != null) {
            drawLine(activeColor, center(last), p, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
        }
        for (i in 0..8) {
            val on = selected.contains(i)
            drawCircle(if (on) activeColor else idle, radius = if (on) 14.dp.toPx() else 9.dp.toPx(), center = center(i))
        }
    }
}

/** Unlock / verify dialog. [onSubmit] returns true when the secret is right. */
@Composable
fun VaultUnlockDialog(
    isAr: Boolean,
    lockType: String,
    title: String = if (isAr) "فتح القفل" else "Unlock",
    onSubmit: suspend (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun submit(secret: String) {
        if (busy || secret.isEmpty()) return
        busy = true
        scope.launch {
            val ok = onSubmit(secret)
            busy = false
            if (ok) {
                onSuccess()
            } else {
                error = true
                password = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (lockType == VaultCrypto.TYPE_PATTERN) {
                    Text(
                        if (isAr) "ارسم النمط" else "Draw your pattern",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    PatternPad(isError = error) { submit(it) }
                } else {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            error = false
                        },
                        label = { Text(if (isAr) "كلمة المرور" else "Password") },
                        singleLine = true,
                        isError = error,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (isAr) "غير صحيح، حاول مرة أخرى" else "Wrong, try again",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            if (lockType != VaultCrypto.TYPE_PATTERN) {
                TextButton(onClick = { submit(password) }, enabled = password.isNotEmpty() && !busy) {
                    Text(if (isAr) "فتح" else "Unlock")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") } }
    )
}

/** Creates (or replaces) the notes-lock credential: a pattern (min 4 dots) or a password (min 4 chars). */
@Composable
fun VaultSetupDialog(
    isAr: Boolean,
    onSave: suspend (type: String, secret: String) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(VaultCrypto.TYPE_PATTERN) }
    var firstPattern by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val tooShort = if (isAr) "4 نقاط على الأقل" else "Use at least 4 dots"
    val mismatch = if (isAr) "غير متطابق، أعد المحاولة" else "Doesn't match, try again"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "قفل الملاحظات" else "Notes lock") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == VaultCrypto.TYPE_PATTERN,
                        onClick = { type = VaultCrypto.TYPE_PATTERN; firstPattern = null; message = null },
                        label = { Text(if (isAr) "نمط" else "Pattern") }
                    )
                    FilterChip(
                        selected = type == VaultCrypto.TYPE_PASSWORD,
                        onClick = { type = VaultCrypto.TYPE_PASSWORD; message = null },
                        label = { Text(if (isAr) "كلمة مرور" else "Password") }
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (type == VaultCrypto.TYPE_PATTERN) {
                    Text(
                        if (firstPattern == null) {
                            if (isAr) "ارسم نمطاً جديداً" else "Draw a new pattern"
                        } else {
                            if (isAr) "أعد رسم النمط للتأكيد" else "Draw it again to confirm"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    PatternPad(isError = message != null) { drawn ->
                        val first = firstPattern
                        when {
                            drawn.length < 4 -> message = tooShort
                            first == null -> {
                                firstPattern = drawn
                                message = null
                            }
                            first == drawn -> scope.launch {
                                onSave(VaultCrypto.TYPE_PATTERN, drawn)
                                onDone()
                            }
                            else -> {
                                firstPattern = null
                                message = mismatch
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; message = null },
                        label = { Text(if (isAr) "كلمة المرور (4 أحرف على الأقل)" else "Password (min 4 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; message = null },
                        label = { Text(if (isAr) "تأكيد كلمة المرور" else "Confirm password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isAr) "لو نسيته مفيش استرجاع إلا من نسخة احتياطية فيها القفل."
                    else "If you forget it, the only way back is a backup that contains the lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            if (type == VaultCrypto.TYPE_PASSWORD) {
                TextButton(
                    onClick = {
                        when {
                            password.length < 4 -> message = if (isAr) "4 أحرف على الأقل" else "At least 4 characters"
                            password != confirm -> message = mismatch
                            else -> scope.launch {
                                onSave(VaultCrypto.TYPE_PASSWORD, password)
                                onDone()
                            }
                        }
                    }
                ) { Text(if (isAr) "حفظ" else "Save") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") } }
    )
}
