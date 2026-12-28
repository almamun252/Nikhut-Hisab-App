package com.almamun252.nikhuthisab.view

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.AccountFilter
import com.almamun252.nikhuthisab.model.AccountsState
import com.almamun252.nikhuthisab.model.Transaction
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import kotlin.math.abs

val accountIcons: Map<String, ImageVector> = linkedMapOf(
    "cash" to Icons.Rounded.Payments,
    "mobile" to Icons.Rounded.PhoneAndroid,
    "bank" to Icons.Rounded.AccountBalance,
    "card" to Icons.Rounded.CreditCard,
    "business" to Icons.Rounded.BusinessCenter,
    "shop" to Icons.Rounded.Store,
    "savings" to Icons.Rounded.Savings,
    "other" to Icons.Rounded.AccountBalanceWallet
)

fun Account.iconVector(): ImageVector = accountIcons[icon] ?: Icons.Rounded.AccountBalanceWallet

@Composable
fun Account.displayName(): String = name.ifBlank { stringResource(R.string.account_cash) }

fun Account.displayName(context: Context): String = name.ifBlank { context.getString(R.string.account_cash) }

fun formatMoney(amount: Double, currency: String): String =
    (if (amount <= -1) "-" else "") + "$currency${abs(amount).toLong()}"

/** যেমন "ক্যাশ + বিকাশ + ব্যাংক" */
@Composable
fun mainAccountNames(state: AccountsState): String {
    val names = state.mainAccounts.map { it.displayName() }
    return if (names.isEmpty()) stringResource(R.string.main_balance_none) else names.joinToString(" + ")
}

/** লেনদেনের পাশে দেখানোর জন্য অ্যাকাউন্টের নাম। একটাই অ্যাকাউন্ট থাকলে null। */
@Composable
fun AccountsState.labelFor(transaction: Transaction): String? {
    if (accounts.size <= 1) return null
    val from = find(transaction.accountId)?.displayName() ?: return null
    val to = find(transaction.toAccountId)?.displayName()
    return if (to == null) from else "$from → $to"
}

@Composable
fun AccountIcon(account: Account, size: Dp = 38.dp) {
    val color = Color(account.color)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(account.iconVector(), contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun AccountChip(text: String, icon: ImageVector?, color: Color, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color.copy(alpha = 0.16f) else AppTheme.colors.card,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) color else AppTheme.colors.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * কোন অ্যাকাউন্টে টাকা এলো বা কোথা থেকে গেল, সেটা বাছার সারি।
 * বাছার মতো একটাই অ্যাকাউন্ট থাকলে কিছু দেখায় না।
 */
@Composable
fun AccountPicker(
    state: AccountsState,
    selectedId: Int,
    label: String,
    currency: String,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    // পুরোনো লেনদেন এডিটের সময় লুকানো অ্যাকাউন্টও দেখাতে হয়, যদি সেটাই বাছা থাকে
    val options = state.accounts.filter { !it.isArchived || it.id == selectedId }
    if (options.size <= 1) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontWeight = FontWeight.Bold, color = AppTheme.colors.textMuted, fontSize = 14.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { account ->
                AccountChip(
                    text = "${account.displayName()}  ${formatMoney(state.balanceOf(account.id), currency)}",
                    icon = account.iconVector(),
                    color = Color(account.color),
                    selected = account.id == selectedId,
                    onClick = { onSelect(account.id) }
                )
            }
        }
    }
}

/** তালিকা কোন অ্যাকাউন্টের হবে, সেটা বাছার সারি। */
@Composable
fun AccountFilterRow(
    state: AccountsState,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    if (state.accounts.size <= 1) return
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AccountChip(stringResource(R.string.account_filter_all), null, primary, selected == AccountFilter.ALL) { onSelect(AccountFilter.ALL) }
        AccountChip(stringResource(R.string.account_filter_main), null, primary, selected == AccountFilter.MAIN) { onSelect(AccountFilter.MAIN) }
        state.accounts.forEach { account ->
            AccountChip(account.displayName(), account.iconVector(), Color(account.color), selected == account.id) { onSelect(account.id) }
        }
    }
}

/** হোমে মোট ঋণের পরে অ্যাকাউন্টের কার্ডগুলো। */
@Composable
fun AccountsSection(
    state: AccountsState,
    currency: String,
    onAccountClick: (Account) -> Unit,
    onManageClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.accounts_title),
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary
            )
            TextButton(onClick = onManageClick) {
                Text(stringResource(R.string.accounts_see_all), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (state.accounts.size > 1) {
            Text(
                stringResource(
                    if (state.showMainBalance) R.string.main_balance_made_of else R.string.main_totals_made_of,
                    mainAccountNames(state)
                ),
                fontSize = 12.sp, color = AppTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.visible.forEach { account ->
                Card(
                    onClick = { onAccountClick(account) },
                    modifier = Modifier.width(140.dp).fillMaxHeight(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        AccountIcon(account, size = 34.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            account.displayName(), fontSize = 12.sp, color = AppTheme.colors.textMuted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        val balance = state.balanceOf(account.id)
                        Text(
                            formatMoney(balance, currency), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            color = if (balance <= -1) AppTheme.colors.danger else AppTheme.colors.textPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (!account.includeInMain) {
                            Text(stringResource(R.string.account_not_in_main), fontSize = 10.sp, color = AppTheme.colors.textSecondary)
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .fillMaxHeight()
                    .heightIn(min = 104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .clickable(onClick = onManageClick),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.account_add_short), fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/** প্রোফাইল থেকে: মূল ব্যালেন্স দেখাবে কি না, আর কোন কোন অ্যাকাউন্ট মিলে হবে। */
@Composable
fun MainBalanceDialog(
    state: AccountsState,
    currency: String,
    onShowChange: (Boolean) -> Unit,
    onAccountChange: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_balance_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = state.showMainBalance, role = Role.Switch, onValueChange = onShowChange)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.main_balance_show), modifier = Modifier.weight(1f),
                        fontSize = 15.sp, fontWeight = FontWeight.Medium, color = AppTheme.colors.textPrimary
                    )
                    Switch(checked = state.showMainBalance, onCheckedChange = null)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = AppTheme.colors.border)
                Text(stringResource(R.string.main_balance_choose), fontSize = 13.sp, color = AppTheme.colors.textSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                state.accounts.forEach { account ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .toggleable(value = account.includeInMain, role = Role.Checkbox) {
                                onAccountChange(account.copy(includeInMain = it))
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = account.includeInMain, onCheckedChange = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account.displayName(), fontSize = 15.sp, color = AppTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (account.isArchived) {
                                Text(stringResource(R.string.account_hidden), fontSize = 11.sp, color = AppTheme.colors.textSecondary)
                            }
                        }
                        Text(formatMoney(state.balanceOf(account.id), currency), fontSize = 14.sp, color = AppTheme.colors.textSecondary)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = AppTheme.colors.border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.main_balance_title), fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary)
                    Text(formatMoney(state.mainBalance, currency), fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.main_balance_note), fontSize = 12.sp, color = AppTheme.colors.textSecondary)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_ok), fontWeight = FontWeight.Bold) } }
    )
}
