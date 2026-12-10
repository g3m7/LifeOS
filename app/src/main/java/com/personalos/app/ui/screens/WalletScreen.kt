modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricBox(
                label = if (isAr) "دخل الشهر" else "Month Income",
                value = formatWalletCurrency(monthlyIncomeMinor, currencyCode, isAr, signed = true),
                accentColor = semantic.success,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricBox(
                label = if (isAr) "مصروف الشهر" else "Month Expense",
                value = formatWalletCurrency(-monthlyExpenseMinor, currencyCode, isAr, signed = true),
                accentColor = semantic.error,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricBox(
                label = if (isAr) "لي (مستحقات)" else "Receivables (لي)",
                value = formatWalletCurrency(receivablesMinor, currencyCode, isAr),
                accentColor = semantic.info,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricBox(
                label = if (isAr) "عليّ (ديون)" else "Debts (عليّ)",
                value = formatWalletCurrency(debtsMinor, currencyCode, isAr),
                accentColor = semantic.warning,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryMetricBox(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = TabularTextStyles.inlineNumeric,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalletAccountCard(
    account: WalletAccountItem,
    currencyCode: String,
    isAr: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val (kindLabel, icon, tintStart) = when (account.kind) {
        WalletAccountKind.CASH -> Triple(
            if (isAr) "نقدي" else "Cash",
            Icons.Rounded.Payments,
            semantic.successContainer.copy(alpha = 0.35f)
        )
        WalletAccountKind.BANK -> Triple(
            if (isAr) "بنك" else "Bank",
            Icons.Rounded.AccountBalance,
            semantic.infoContainer.copy(alpha = 0.35f)
        )
        WalletAccountKind.VODAFONE_CASH -> Triple(
            if (isAr) "فودافون كاش" else "Vodafone Cash",
            Icons.Rounded.Smartphone,
            semantic.errorContainer.copy(alpha = 0.32f)
        )
        WalletAccountKind.CARD -> Triple(
            if (isAr) "بطاقة" else "Card",
            Icons.Rounded.CreditCard,
            semantic.warningContainer.copy(alpha = 0.32f)
        )
    }

    AccentGradientCard(
        startColor = tintStart,
        endColor = MaterialTheme.colorScheme.surface,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (account.note.isNotBlank()) {
                            Text(
                                text = "• ${account.note}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = if (isAr) "تعديل" else "Edit",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = formatWalletCurrency(account.balanceMinorUnits, currencyCode, isAr, signed = true),
            style = TabularTextStyles.cardMetric,
            color = if (account.balanceMinorUnits >= 0L) semantic.success else semantic.error
        )
    }
}

@Composable
private fun TransactionLedgerCard(
    tx: WalletTxItem,
    sourceWalletName: String?,
    targetWalletName: String?,
    isAr: Boolean
) {
    val semantic = MaterialTheme.semanticColors
    val (icon, color, signedMinor) = when (tx.type) {
        WalletLedgerType.INCOME -> Triple(Icons.Rounded.ArrowDownward, semantic.success, tx.amountMinorUnits)
        WalletLedgerType.EXPENSE -> Triple(Icons.Rounded.ArrowUpward, semantic.error, -tx.amountMinorUnits)
        WalletLedgerType.TRANSFER -> Triple(Icons.Rounded.SwapHoriz, semantic.info, tx.amountMinorUnits)
    }

    val walletSubtitle = when (tx.type) {
        WalletLedgerType.TRANSFER -> {
            val from = sourceWalletName ?: if (isAr) "محفظة" else "Wallet"
            val to = targetWalletName ?: if (isAr) "محفظة" else "Wallet"
            "$from → $to"
        }
        else -> sourceWalletName ?: tx.category
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = PillShape,
                    color = color.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$walletSubtitle • ${BidiUtils.formatShortDate(tx.occurredAtEpochMillis)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = formatWalletCurrency(
                    amountMinorUnits = signedMinor,
                    currencyCode = tx.currencyCode,
                    isAr = isAr,
                    signed = tx.type != WalletLedgerType.TRANSFER
                ),
                style = TabularTextStyles.inlineNumeric,
                color = color
            )
        }
    }
}

@Composable
private fun DebtCard(
    debt: DebtItem,
    currencyCode: String,
    isAr: Boolean,
    onSettle: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val progress = if (debt.totalMinorUnits > 0L) {
        (debt.paidMinorUnits.toFloat() / debt.totalMinorUnits.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val (kindLabel, badgeBg, badgeFg) = if (debt.kind == DebtKind.RECEIVABLE) {
        Triple(if (isAr) "لي" else "Receivable (لي)", semantic.infoContainer, semantic.onInfoContainer)
    } else {
        Triple(if (isAr) "عليّ" else "Debt (عليّ)", semantic.warningContainer, semantic.onWarningContainer)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = debt.personName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(shape = PillShape, color = badgeBg) {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isAr) "المتبقي" else "Remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr),
                        style = TabularTextStyles.cardMetric,
                        color = if (debt.isSettled) semantic.success else MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isAr) "المدفوع / الإجمالي" else "Paid / Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatWalletCurrency(debt.paidMinorUnits, currencyCode, isAr)} / ${formatWalletCurrency(debt.totalMinorUnits, currencyCode, isAr)}",
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = if (debt.isSettled) semantic.success else MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = debt.dueAtEpochMillis?.let {
                        val prefix = if (isAr) "الاستحقاق:" else "Due:"
                        "$prefix ${BidiUtils.formatShortDate(it)}"
                    } ?: if (isAr) "بدون تاريخ استحقاق" else "No due date",
                    style = TabularTextStyles.compactNumeric,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!debt.isSettled) {
                    FilledTonalButton(
                        onClick = onSettle,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(if (isAr) "تسوية جزئية / كاملة" else "Settle")
                    }
                } else {
                    Surface(shape = PillShape, color = semantic.successContainer) {
                        Text(
                            text = if (isAr) "مُسوّى" else "Settled",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onSuccessContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringBillCard(
    bill: RecurringBillItem,
    currencyCode: String,
    isAr: Boolean,
    onConfirmPaid: () -> Unit,
    onSnoozeDays: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val status = bill.computeStatus()
    val dueDate = bill.effectiveDueDate()
    val dueEpoch = dueDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    var showSnoozeMenu by remember { mutableStateOf(false) }

    val (statusLabel, badgeBg, badgeFg) = when (status) {
        BillStatus.UPCOMING -> Triple(
            if (isAr) "قادمة" else "Upcoming",
            semantic.infoContainer,
            semantic.onInfoContainer
        )
        BillStatus.DUE_SOON -> Triple(
            if (isAr) "تستحق قريباً" else "Due Soon",
            semantic.warningContainer,
            semantic.onWarningContainer
        )
        BillStatus.OVERDUE -> Triple(
            if (isAr) "متأخرة" else "Overdue",
            semantic.errorContainer,
            semantic.onErrorContainer
        )
        BillStatus.PAID -> Triple(
            if (isAr) "مدفوعة" else "Paid",
            semantic.successContainer,
            semantic.onSuccessContainer
        )
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (status == BillStatus.OVERDUE) semantic.error.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bill.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isAr) {
                            "يوم الاستحقاق ${BidiUtils.isolateLtr("${bill.dueDayOfMonth}")} • تذكير قبل ${BidiUtils.isolateLtr("${bill.advanceReminderDays}d")} • ${BidiUtils.formatShortDate(dueEpoch)}"
                        } else {
                            "Day ${bill.dueDayOfMonth} • Remind ${bill.advanceReminderDays}d early • ${BidiUtils.formatShortDate(dueEpoch)}"
                        },
                        style = TabularTextStyles.compactNumeric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = if (isAr) "حذف" else "Delete",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatWalletCurrency(bill.amountMinorUnits, currencyCode, isAr),
                    style = TabularTextStyles.cardMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(shape = PillShape, color = badgeBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConfirmPaid,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isAr) "تأكيد الدفع" else "Confirm Paid")
                }

                Box {
                    OutlinedButton(
                        onClick = { showSnoozeMenu = true },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isAr) "تأجيل" else "Snooze")
                    }
                    DropdownMenu(
                        expanded = showSnoozeMenu,
                        onDismissRequest = { showSnoozeMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+3 أيام" else "+3 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(3)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+7 أيام" else "+7 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(7)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAr) "+14 يوماً" else "+14 days") },
                            onClick = {
                                showSnoozeMenu = false
                                onSnoozeDays(14)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEditorSheet(
    existing: WalletAccountItem?,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WalletAccountKind, Long, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing) { mutableStateOf(existing?.kind ?: WalletAccountKind.CASH) }
    var balanceText by remember(existing) {
        mutableStateOf(
            existing?.let { formatMinorAsInput(it.balanceMinorUnits) } ?: "0"
        )
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }

    val parsedBalance = parseAmountMinorUnits(balanceText)

    FormModalSheet(
        title = if (existing == null) {
            if (isAr) "محفظة جديدة" else "New Wallet"
        } else {
            if (isAr) "تعديل المحفظة" else "Edit Wallet"
        },
        saveLabel = if (isAr) "حفظ المحفظة" else "Save Wallet",
        saveEnabled = name.isNotBlank() && parsedBalance != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(name.trim(), kind, parsedBalance ?: 0L, note.trim())
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(if (isAr) "اسم الحساب / المحفظة" else "Wallet name") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            items = WalletAccountKind.entries,
            selected = kind,
            labelFor = { k ->
                when (k) {
                    WalletAccountKind.CASH -> if (isAr) "نقدي" else "Cash"
                    WalletAccountKind.BANK -> if (isAr) "بنك" else "Bank"
                    WalletAccountKind.VODAFONE_CASH -> if (isAr) "فودافون كاش" else "Vodafone Cash"
                    WalletAccountKind.CARD -> if (isAr) "بطاقة" else "Card"
                }
            },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it },
            label = { Text(if (isAr) "الرصيد الحالي ($currencyCode)" else "Balance ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(if (isAr) "ملاحظة اختيارية" else "Optional note") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TransactionEditorSheet(
    accounts: List<WalletAccountItem>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WalletLedgerType, Long, String, String?, String?) -> Unit
) {
    var type by remember { mutableStateOf(WalletLedgerType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (isAr) "عام" else "General") }
    var sourceId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var targetId by remember(accounts) { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }
    val validTransfer = type != WalletLedgerType.TRANSFER || (sourceId != null && targetId != null && sourceId != targetId)

    FormModalSheet(
        title = if (isAr) "معاملة جديدة" else "New Transaction",
        saveLabel = if (isAr) "حفظ المعاملة" else "Save Transaction",
        saveEnabled = title.isNotBlank() && parsedAmount != null && validTransfer,
        onDismiss = onDismiss,
        onSave = {
            onSave(title.trim(), type, parsedAmount ?: 0L, category.trim(), sourceId, targetId)
        }
    ) {
        FilterChipRow(
            items = WalletLedgerType.entries,
            selected = type,
            labelFor = { t ->
                when (t) {
                    WalletLedgerType.INCOME -> if (isAr) "دخل" else "Income"
                    WalletLedgerType.EXPENSE -> if (isAr) "مصروف" else "Expense"
                    WalletLedgerType.TRANSFER -> if (isAr) "تحويل" else "Transfer"
                }
            },
            onSelect = { type = it }
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "الوصف" else "Description") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "المبلغ ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (accounts.isNotEmpty()) {
            Text(
                text = if (type == WalletLedgerType.TRANSFER) {
                    if (isAr) "من محفظة" else "From Wallet"
                } else {
                    if (isAr) "المحفظة" else "Wallet"
                },
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == sourceId } ?: accounts.first(),
                labelFor = { it.name },
                onSelect = { sourceId = it.id }
            )
            if (type == WalletLedgerType.TRANSFER) {
                Text(
                    text = if (isAr) "إلى محفظة" else "To Wallet",
                    style = MaterialTheme.typography.labelMedium
                )
                FilterChipRow(
                    items = accounts,
                    selected = accounts.firstOrNull { it.id == targetId } ?: accounts.first(),
                    labelFor = { it.name },
                    onSelect = { targetId = it.id }
                )
            }
        }
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text(if (isAr) "التصنيف" else "Category") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DebtEditorSheet(
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, DebtKind, Long, Int?, String) -> Unit
) {
    var kind by remember { mutableStateOf(DebtKind.RECEIVABLE) }
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDays by remember { mutableStateOf<Int?>(7) }
    var note by remember { mutableStateOf("") }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "دين أو مستحق جديد" else "New Debt / Receivable",
        saveLabel = if (isAr) "حفظ السجل" else "Save Entry",
        saveEnabled = personName.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(personName.trim(), kind, parsedAmount ?: 0L, dueDays, note.trim())
        }
    ) {
        FilterChipRow(
            items = DebtKind.entries,
            selected = kind,
            labelFor = { k ->
                if (k == DebtKind.RECEIVABLE) {
                    if (isAr) "لي (مستحقات)" else "Receivable (لي)"
                } else {
                    if (isAr) "عليّ (دين)" else "Debt (عليّ)"
                }
            },
            onSelect = { kind = it }
        )
        OutlinedTextField(
            value = personName,
            onValueChange = { personName = it },
            label = { Text(if (isAr) "اسم الشخص / الجهة" else "Person or Entity") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "المبلغ ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "موعد الاستحقاق" else "Due Timeline",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf<Int?>(null, 3, 7, 30),
            selected = dueDays,
            labelFor = { d ->
                when (d) {
                    null -> if (isAr) "بدون" else "None"
                    3 -> if (isAr) "3 أيام" else "3 Days"
                    7 -> if (isAr) "أسبوع" else "1 Week"
                    else -> if (isAr) "شهر" else "1 Month"
                }
            },
            onSelect = { dueDays = it }
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(if (isAr) "ملاحظة" else "Note") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SettleDebtSheet(
    debt: DebtItem,
    accounts: List<WalletAccountItem>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirmSettle: (Long, String?) -> Unit
) {
    var amountText by remember(debt) { mutableStateOf(formatMinorAsInput(debt.remainingMinorUnits)) }
    var selectedWalletId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    val parsedAmount = parseAmountMinorUnits(amountText)
        ?.takeIf { it > 0L && it <= debt.remainingMinorUnits }

    FormModalSheet(
        title = if (isAr) "تسوية مع ${debt.personName}" else "Settle with ${debt.personName}",
        saveLabel = if (isAr) "حفظ التسوية" else "Save Settlement",
        saveEnabled = parsedAmount != null,
        onDismiss = onDismiss,
        onSave = {
            onConfirmSettle(parsedAmount ?: debt.remainingMinorUnits, selectedWalletId)
        }
    ) {
        Text(
            text = if (isAr) {
                "المتبقي حالياً: ${formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr)}"
            } else {
                "Remaining: ${formatWalletCurrency(debt.remainingMinorUnits, currencyCode, isAr)}"
            },
            style = TabularTextStyles.inlineNumeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "مبلغ التسوية ($currencyCode)" else "Settlement Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (accounts.isNotEmpty()) {
            Text(
                text = if (isAr) "ربط بمحفظة" else "Link to Wallet",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == selectedWalletId } ?: accounts.first(),
                labelFor = { it.name },
                onSelect = { selectedWalletId = it.id }
            )
        }
    }
}

@Composable
private fun RecurringBillEditorSheet(
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDay by remember { mutableIntStateOf(1) }
    var advanceDays by remember { mutableIntStateOf(3) }

    val parsedAmount = parseAmountMinorUnits(amountText)?.takeIf { it > 0L }

    FormModalSheet(
        title = if (isAr) "فاتورة شهرية جديدة" else "New Monthly Bill",
        saveLabel = if (isAr) "حفظ الفاتورة" else "Save Bill",
        saveEnabled = title.isNotBlank() && parsedAmount != null,
        onDismiss = onDismiss,
        onSave = {
            onSave(title.trim(), parsedAmount ?: 0L, dueDay, advanceDays)
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (isAr) "اسم الفاتورة" else "Bill title") },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text(if (isAr) "القيمة ($currencyCode)" else "Amount ($currencyCode)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isAr) "يوم الاستحقاق بالشهر" else "Due Day of Month",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(1, 5, 10, 15, 20, 25, 28),
            selected = dueDay,
            labelFor = { BidiUtils.isolateLtr("$it") },
            onSelect = { dueDay = it }
        )
        Text(
            text = if (isAr) "التذكير المسبق" else "Advance Reminder",
            style = MaterialTheme.typography.labelMedium
        )
        FilterChipRow(
            items = listOf(1, 3, 5, 7),
            selected = advanceDays,
            labelFor = { d -> if (isAr) "${BidiUtils.isolateLtr("$d")} أيام" else "${d}d before" },
            onSelect = { advanceDays = it }
        )
    }
}

@Composable
private fun ConfirmPayBillSheet(
    bill: RecurringBillItem,
    accounts: List<WalletAccountItem>,
    currencyCode: String,
    isAr: Boolean,
    onDismiss: () -> Unit,
    onConfirmPaid: (String?) -> Unit
) {
    var selectedWalletId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    FormModalSheet(
        title = if (isAr) "تأكيد دفع: ${bill.title}" else "Confirm Paid: ${bill.title}",
        saveLabel = if (isAr) "تأكيد الدفع للشهر" else "Confirm Paid",
        saveEnabled = true,
        onDismiss = onDismiss,
        onSave = { onConfirmPaid(selectedWalletId) }
    ) {
        Text(
            text = formatWalletCurrency(bill.amountMinorUnits, currencyCode, isAr),
            style = TabularTextStyles.heroMetric,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = if (isAr) {
                "سيتم خصم المبلغ من المحفظة المختارة وترحيل الفاتورة تلقائياً للشهر القادم."
            } else {
                "Deducts from the chosen wallet, logs an expense, and rolls due date to next month."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (accounts.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = if (isAr) "اختر محفظة الدفع" else "Pay From Wallet",
                style = MaterialTheme.typography.labelMedium
            )
            FilterChipRow(
                items = accounts,
                selected = accounts.firstOrNull { it.id == selectedWalletId } ?: accounts.first(),
                labelFor = { "${it.name} (${formatWalletCurrency(it.balanceMinorUnits, currencyCode, isAr)})" },
                onSelect = { selectedWalletId = it.id }
            )
        }
    }
}

private fun formatWalletCurrency(
    amountMinorUnits: Long,
    currencyCode: String,
    isAr: Boolean,
    signed: Boolean = false
): String {
    val negative = amountMinorUnits < 0L
    val absMajor = abs(amountMinorUnits) / 100.0
    val formatter = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    val sign = when {
        negative -> "-"
        signed && amountMinorUnits > 0L -> "+"
        else -> ""
    }
    val displayCurrency = if (isAr && currencyCode.equals("EGP", ignoreCase = true)) {
        "ج.م"
    } else {
        currencyCode
    }
    return BidiUtils.isolateLtr("$sign${formatter.format(absMajor)} $displayCurrency")
}

private fun formatMinorAsInput(minorUnits: Long): String {
    val major = minorUnits / 100.0
    return DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).format(major)
}

private fun parseAmountMinorUnits(raw: String): Long? {
    val normalized = raw
        .trim()
        .replace('٫', '.')
        .replace('٬', ',')
        .replace(",", "")
        .map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
        }
        .joinToString("")
    val parsed = normalized.toDoubleOrNull() ?: return null
    return (parsed * 100.0).roundToLong()
}

private fun isInMonth(epochMillis: Long, yearMonth: YearMonth): Boolean {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.year == yearMonth.year && date.monthValue == yearMonth.monthValue
}