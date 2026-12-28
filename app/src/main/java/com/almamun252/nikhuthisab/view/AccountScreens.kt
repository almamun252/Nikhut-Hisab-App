package com.almamun252.nikhuthisab.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.data.LanguagePreferences
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.Transaction
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import com.almamun252.nikhuthisab.viewmodel.AccountViewModel
import com.almamun252.nikhuthisab.viewmodel.TransactionViewModel

@Composable
internal fun AccountHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().background(AppTheme.colors.card).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(AppTheme.colors.surfaceMuted)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = stringResource(R.string.desc_back), tint = AppTheme.colors.textStrong)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            title, modifier = Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
            color = AppTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        action()
    }
}

/** প্রোফাইল → আমার অ্যাকাউন্ট: সব অ্যাকাউন্টের তালিকা, নতুন যোগ এবং টাকা সরানো। */
@Composable
fun AccountsScreen(
    navController: NavController,
    accountViewModel: AccountViewModel = viewModel(),
    transactionViewModel: TransactionViewModel = viewModel()
) {
    val state by accountViewModel.state.collectAsState()
    val context = LocalContext.current
    val currency by remember { LanguagePreferences(context) }.selectedCurrency.collectAsState(initial = "৳")
    var showAdd by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = AppTheme.colors.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.account_add)) },
                text = { Text(stringResource(R.string.account_add), fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AccountHeader(stringResource(R.string.accounts_title), onBack = { navController.popBackStack() })
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.visible.size > 1) {
                    item {
                        OutlinedButton(
                            onClick = { showTransfer = true },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.transfer_title), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                // লুকানোগুলো নিচে
                items(state.accounts.sortedBy { it.isArchived }, key = { it.id }) { account ->
                    Card(
                        onClick = { navController.navigate("account_detail/${account.id}") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AccountIcon(account, size = 44.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(account.displayName(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    stringResource(
                                        when {
                                            account.isArchived -> R.string.account_hidden
                                            account.includeInMain -> R.string.account_in_main
                                            else -> R.string.account_not_in_main
                                        }
                                    ),
                                    fontSize = 12.sp, color = AppTheme.colors.textSecondary
                                )
                            }
                            val balance = state.balanceOf(account.id)
                            Text(
                                formatMoney(balance, currency), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (balance <= -1) AppTheme.colors.danger else AppTheme.colors.textPrimary
                            )
                        }
                    }
                }
                if (state.accounts.size <= 1) {
                    item {
                        Text(
                            stringResource(R.string.accounts_intro), modifier = Modifier.fillMaxWidth().padding(16.dp),
                            fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = AppTheme.colors.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AccountEditDialog(
            account = null,
            onSave = { accountViewModel.save(it); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }
    if (showTransfer) {
        TransferDialog(
            state, currency, initialFrom = state.defaultAccountId,
            onTransfer = { transactionViewModel.insertTransaction(it); showTransfer = false },
            onDismiss = { showTransfer = false }
        )
    }
}

/** একটা অ্যাকাউন্টের ব্যালেন্স, মোট আয়-ব্যয় এবং সব লেনদেন। */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    navController: NavController,
    accountId: Int,
    accountViewModel: AccountViewModel = viewModel(),
    transactionViewModel: TransactionViewModel = viewModel()
) {
    val state by accountViewModel.state.collectAsState()
    val allTransactions by transactionViewModel.allTransactions.collectAsState()
    val context = LocalContext.current
    val currency by remember { LanguagePreferences(context) }.selectedCurrency.collectAsState(initial = "৳")
    var showEdit by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Transaction?>(null) }

    val account: Account = state.find(accountId) ?: return
    val transactions = remember(allTransactions, accountId) {
        allTransactions.filter { it.accountId == accountId || it.toAccountId == accountId }
    }
    val income = transactions.filter { it.type == "Income" }.sumOf { it.amount }
    val expense = transactions.filter { it.type == "Expense" }.sumOf { it.amount }

    Scaffold(containerColor = AppTheme.colors.background) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AccountHeader(account.displayName(), onBack = { navController.popBackStack() }) {
                IconButton(onClick = { showEdit = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.account_edit), tint = AppTheme.colors.textStrong)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AccountIcon(account, size = 48.dp)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(stringResource(R.string.label_current_balance), fontSize = 13.sp, color = AppTheme.colors.textSecondary)
                                    val balance = state.balanceOf(accountId)
                                    Text(
                                        formatMoney(balance, currency), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                                        color = if (balance <= -1) AppTheme.colors.danger else AppTheme.colors.textPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                AccountTotal(stringResource(R.string.label_total_income), formatMoney(income, currency), Color(0xFF10B981), Modifier.weight(1f))
                                AccountTotal(stringResource(R.string.label_total_expense), formatMoney(expense, currency), Color(0xFFF43F5E), Modifier.weight(1f))
                                if (account.openingBalance != 0.0) {
                                    AccountTotal(stringResource(R.string.account_opening), formatMoney(account.openingBalance, currency), AppTheme.colors.textSecondary, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // ফর্মে এই অ্যাকাউন্টটাই আগে থেকে বাছা থাকবে
                        fun open(route: String) { accountViewModel.rememberLastAccount(accountId); navController.navigate(route) }
                        if (!account.isArchived) {
                            FilledTonalButton(onClick = { open("add_income") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text(stringResource(R.string.btn_add_income_short), maxLines = 1) }
                            FilledTonalButton(onClick = { open("add_expense") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text(stringResource(R.string.btn_add_expense_short), maxLines = 1) }
                        }
                        if (state.accounts.count { !it.isArchived || it.id == accountId } > 1) {
                            FilledTonalButton(onClick = { showTransfer = true }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text(stringResource(R.string.transfer_title), maxLines = 1) }
                        }
                    }
                }
                if (transactions.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.msg_no_transactions), modifier = Modifier.fillMaxWidth().padding(32.dp),
                            textAlign = TextAlign.Center, color = AppTheme.colors.textMuted
                        )
                    }
                }
                items(transactions, key = { it.id }) { tx ->
                    AllTransactionItemCard(
                        transaction = tx,
                        selectedCurrency = currency,
                        transferSign = if (tx.toAccountId == accountId) "+" else "-",
                        onClick = { selected = tx }
                    )
                }
            }
        }
    }

    selected?.let { tx ->
        ModalBottomSheet(
            onDismissRequest = { selected = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AllTransactionDetailsSheet(
                transaction = tx,
                selectedCurrency = currency,
                accountName = state.labelFor(tx),
                onEdit = { selected = null; navController.navigate(editRoute(tx)) },
                onDelete = { transactionViewModel.deleteTransaction(tx); selected = null }
            )
        }
    }
    if (showEdit) {
        AccountEditDialog(
            account = account,
            canDelete = accountId != Account.DEFAULT_ID && accountId !in state.usedAccountIds,
            canHide = state.visible.any { it.id != accountId },
            onSave = { accountViewModel.save(it); showEdit = false },
            onDelete = { showEdit = false; accountViewModel.delete(account); navController.popBackStack() },
            onDismiss = { showEdit = false }
        )
    }
    if (showTransfer) {
        TransferDialog(
            state, currency, initialFrom = accountId,
            onTransfer = { transactionViewModel.insertTransaction(it); showTransfer = false },
            onDismiss = { showTransfer = false }
        )
    }
}

@Composable
private fun AccountTotal(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 12.sp, color = AppTheme.colors.textSecondary, maxLines = 1)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
