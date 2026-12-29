package com.almamun252.nikhuthisab.view

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.utils.AmountExpression
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.AccountsState
import com.almamun252.nikhuthisab.model.Transaction
import com.almamun252.nikhuthisab.ui.theme.AppTheme

private class Preset(@StringRes val name: Int, val icon: String, val color: Long, val inMain: Boolean = true)

private val presets = listOf(
    Preset(R.string.account_bkash, "mobile", 0xFFE2136EL),
    Preset(R.string.account_nagad, "mobile", 0xFFF6921EL),
    Preset(R.string.account_rocket, "mobile", 0xFF9B59B6L),
    Preset(R.string.account_bank, "bank", 0xFF3B82F6L),
    Preset(R.string.account_business, "business", 0xFF14B8A6L, inMain = false)
)

private val accountColors = listOf(
    0xFF10B981L, 0xFFE2136EL, 0xFFF6921EL, 0xFF9B59B6L, 0xFF3B82F6L, 0xFF14B8A6L, 0xFFEF4444L, 0xFF6366F1L
)

private fun Double.asInput(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** নতুন অ্যাকাউন্ট ([account] null) বা আগেরটা এডিট করার ফর্ম। */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountEditDialog(
    account: Account?,
    canDelete: Boolean = false,
    canHide: Boolean = false,
    onSave: (Account) -> Unit,
    onDelete: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(account?.displayName(context) ?: "") }
    var icon by rememberSaveable { mutableStateOf(account?.icon ?: "other") }
    var color by rememberSaveable { mutableLongStateOf(account?.color ?: 0xFF6366F1L) }
    var opening by rememberSaveable { mutableStateOf(account?.openingBalance?.takeIf { it != 0.0 }?.asInput() ?: "") }
    var inMain by rememberSaveable { mutableStateOf(account?.includeInMain ?: true) }
    var showError by rememberSaveable { mutableStateOf(false) }

    val openingValue = if (opening.isBlank()) 0.0 else opening.trim().toDoubleOrNull()
    val valid = name.isNotBlank() && openingValue != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (account == null) R.string.account_add else R.string.account_edit), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (account == null) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val presetName = stringResource(preset.name)
                            SuggestionChip(
                                onClick = {
                                    name = presetName; icon = preset.icon; color = preset.color; inMain = preset.inMain
                                },
                                label = { Text(presetName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.account_name)) },
                    isError = showError && name.isBlank(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accountIcons.forEach { (key, vector) ->
                        val selected = key == icon
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color(color).copy(alpha = 0.2f) else AppTheme.colors.surfaceMuted)
                                .border(if (selected) 2.dp else 0.dp, if (selected) Color(color) else Color.Transparent, RoundedCornerShape(12.dp))
                                .selectable(selected = selected, role = Role.RadioButton) { icon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vector, contentDescription = key, tint = if (selected) Color(color) else AppTheme.colors.textSecondary, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accountColors.forEach { value ->
                        val selected = value == color
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .border(if (selected) 3.dp else 0.dp, if (selected) AppTheme.colors.textPrimary else Color.Transparent, CircleShape)
                                .selectable(selected = selected, role = Role.RadioButton) { color = value }
                        )
                    }
                }
                OutlinedTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = { Text(stringResource(R.string.account_opening)) },
                    supportingText = if (account?.id == Account.DEFAULT_ID) null else {
                        { Text(stringResource(R.string.account_opening_hint)) }
                    },
                    isError = showError && openingValue == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = inMain, role = Role.Switch) { inMain = it },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.account_include), modifier = Modifier.weight(1f), fontSize = 15.sp, color = AppTheme.colors.textPrimary)
                    Switch(checked = inMain, onCheckedChange = null)
                }
                if (account != null && (canDelete || canHide || account.isArchived)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canHide || account.isArchived) {
                            TextButton(onClick = { onSave(account.copy(isArchived = !account.isArchived)) }) {
                                Text(stringResource(if (account.isArchived) R.string.account_unhide else R.string.account_hide))
                            }
                        }
                        if (canDelete) {
                            TextButton(onClick = onDelete) {
                                Text(stringResource(R.string.btn_delete), color = AppTheme.colors.danger)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!valid) {
                    showError = true
                } else {
                    val typed = name.trim()
                    // "ক্যাশ" নাম না বদলালে খালিই থাকে, যাতে ভাষা বদলালে নামও বদলায়
                    val keepDefaultName = account != null && account.name.isBlank() && typed == account.displayName(context)
                    onSave(
                        (account ?: Account()).copy(
                            name = if (keepDefaultName) "" else typed,
                            icon = icon, color = color, openingBalance = openingValue!!, includeInMain = inMain
                        )
                    )
                }
            }) { Text(stringResource(R.string.btn_save), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
    )
}

/** এক অ্যাকাউন্ট থেকে আরেকটায় টাকা সরানো। এটা আয় বা ব্যয় হিসেবে ধরা হয় না। */
@Composable
fun TransferDialog(
    state: AccountsState,
    currency: String,
    initialFrom: Int,
    onTransfer: (Transaction) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var from by rememberSaveable { mutableIntStateOf(initialFrom) }
    var to by rememberSaveable { mutableIntStateOf(state.visible.firstOrNull { it.id != initialFrom }?.id ?: initialFrom) }
    var amount by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transfer_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AccountPicker(state, from, stringResource(R.string.transfer_from), currency) {
                    if (it == to) to = from
                    from = it
                }
                AccountPicker(state, to, stringResource(R.string.transfer_to), currency) {
                    if (it == from) from = to
                    to = it
                }
                AmountField(
                    value = amount,
                    onValueChange = { amount = it; error = null },
                    label = stringResource(R.string.hint_how_much),
                    currency = currency,
                    themeColor = MaterialTheme.colorScheme.primary,
                    labelBackgroundColor = AlertDialogDefaults.containerColor
                )
                Text(
                    stringResource(error ?: R.string.transfer_note), fontSize = 12.sp,
                    color = if (error != null) AppTheme.colors.danger else AppTheme.colors.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = AmountExpression.valueOf(amount)
                val fromAccount = state.find(from)
                val toAccount = state.find(to)
                if (value == null || value <= 0) {
                    error = R.string.msg_enter_valid_amount
                } else if (from != to && fromAccount != null && toAccount != null) {
                    onTransfer(
                        Transaction(
                            title = "${fromAccount.displayName(context)} → ${toAccount.displayName(context)}",
                            amount = value,
                            amountExpression = AmountExpression.toStore(amount),
                            type = "Transfer",
                            category = context.getString(R.string.transfer_title),
                            date = System.currentTimeMillis(),
                            accountId = from,
                            toAccountId = to
                        )
                    )
                }
            }) { Text(stringResource(R.string.btn_confirm), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
    )
}
