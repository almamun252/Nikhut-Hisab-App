package com.almamun252.nikhuthisab.view

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.model.AccountFilter
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import com.almamun252.nikhuthisab.ui.theme.DarkTint
import com.almamun252.nikhuthisab.ui.theme.themed
import com.almamun252.nikhuthisab.data.LanguagePreferences // 🔥 এটি যুক্ত করা হয়েছে
import com.almamun252.nikhuthisab.model.DebtSettlementText
import com.almamun252.nikhuthisab.model.Transaction
import com.almamun252.nikhuthisab.viewmodel.AccountViewModel
import com.almamun252.nikhuthisab.viewmodel.TransactionViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DebtCreditScreen(
    navController: NavController,
    viewModel: TransactionViewModel = viewModel(),
    accountViewModel: AccountViewModel = viewModel()
) {
    val context = LocalContext.current
    val allTransactions by viewModel.allTransactions.collectAsState()
    val accounts by accountViewModel.state.collectAsState()
    // মোটের হিসাব হোমের সাথে মেলাতে শুরুতে শুধু মূল ব্যালেন্সের অ্যাকাউন্ট
    var accountFilter by remember { mutableIntStateOf(AccountFilter.MAIN) }

    // 🔥 কারেন্সি প্রিফারেন্স রিড করা হচ্ছে
    val currencyPreferences = remember { LanguagePreferences(context) }
    val selectedCurrency by currencyPreferences.selectedCurrency.collectAsState(initial = "৳")

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { isVisible = true }

    // Tab State: 0 = Receivable (পাবো/পাওনা), 1 = Payable (দিবো/দেনা)
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    // --- Dynamic Filter Strings ---
    val filterAllTime = stringResource(R.string.filter_all_time)
    val filterThisMonth = stringResource(R.string.filter_this_month)
    val filterLastMonth = stringResource(R.string.filter_last_month)
    val filterLast6Months = stringResource(R.string.filter_last_6_months)
    val filterCustomRange = stringResource(R.string.filter_custom_range)

    // --- Search & Filter States ---
    var searchQuery by remember { mutableStateOf("") }
    var selectedDateFilter by remember { mutableStateOf(filterAllTime) }

    var showCustomDateDialog by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }

    // --- Filtering Logic ---
    val baseFilteredList = allTransactions.filter { tx ->
        val searchMatch = searchQuery.isEmpty() ||
                tx.title.contains(searchQuery, ignoreCase = true) ||
                tx.category.contains(searchQuery, ignoreCase = true)

        val cal = Calendar.getInstance().apply { timeInMillis = tx.date }
        val txMonth = cal.get(Calendar.MONTH)
        val txYear = cal.get(Calendar.YEAR)

        val currentCal = Calendar.getInstance()
        val currMonth = currentCal.get(Calendar.MONTH)
        val currYear = currentCal.get(Calendar.YEAR)

        val dateMatch = when (selectedDateFilter) {
            filterAllTime -> true
            filterThisMonth -> txMonth == currMonth && txYear == currYear
            filterLastMonth -> {
                val lastMonth = if (currMonth == 0) 11 else currMonth - 1
                val lastMonthYear = if (currMonth == 0) currYear - 1 else currYear
                txMonth == lastMonth && txYear == lastMonthYear
            }
            filterLast6Months -> {
                val sixMonthsAgo = Calendar.getInstance().apply { add(Calendar.MONTH, -6) }.timeInMillis
                tx.date >= sixMonthsAgo
            }
            filterCustomRange -> {
                val start = customStartDate ?: 0L
                val end = customEndDate?.let { it + 86400000L - 1L } ?: Long.MAX_VALUE
                tx.date in start..end
            }
            else -> true
        }
        searchMatch && dateMatch && accounts.matches(tx, accountFilter)
    }

    val lendings = baseFilteredList.filter { it.type == "Lending" }.sortedByDescending { it.date }
    val borrowings = baseFilteredList.filter { it.type == "Borrowing" }.sortedByDescending { it.date }

    val totalReceivable = lendings.sumOf { it.amount - it.settledAmount }.toFloat()
    val totalPayable = borrowings.sumOf { it.amount - it.settledAmount }.toFloat()

    val currentList = if (selectedTabIndex == 0) lendings else borrowings
    val currentTotal = if (selectedTabIndex == 0) totalReceivable else totalPayable

    // Modern Premium Colors
    val themeColor = if (selectedTabIndex == 0) Color(0xFF10B981) else Color(0xFFF43F5E) // Emerald (পাওনা) vs Rose (দেনা)
    val lightThemeColor = if (selectedTabIndex == 0) themed(Color(0xFFD1FAE5), DarkTint.green) else themed(Color(0xFFFEE2E2), DarkTint.red)
    val darkThemeColor = if (selectedTabIndex == 0) themed(Color(0xFF047857), Color(0xFF6EE7B7)) else themed(Color(0xFFBE123C), Color(0xFFFDA4AF))
    val bgColor = AppTheme.colors.background // Very Light Slate Background

    // Bottom Sheet States
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Payment Dialog State
    var showPaymentDialog by remember { mutableStateOf<Transaction?>(null) }
    var paymentAmountInput by remember { mutableStateOf("") }

    Scaffold(
        containerColor = bgColor,
        floatingActionButton = {
            AnimatedVisibility(
                visible = isVisible,
                enter = slideInVertically(tween(600, delayMillis = 300)) { 150 } + fadeIn(tween(600)),
            ) {
                ExtendedFloatingActionButton(
                    onClick = {
                        try {
                            val type = if (selectedTabIndex == 0) "Lending" else "Borrowing"
                            navController.navigate("add_debt_credit?type=$type&transactionId=-1")
                        } catch (e: Exception) {
                            // Ignore silently or log it
                        }
                    },
                    modifier = Modifier.padding(bottom = 90.dp),
                    containerColor = themeColor,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp, pressedElevation = 12.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedTabIndex == 0) stringResource(R.string.btn_new_receivable) else stringResource(R.string.btn_new_payable),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // --- Clean Header ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.colors.card)
                    .padding(top = 16.dp, bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppTheme.colors.surfaceMuted)
                            .clickable { navController.popBackStack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = stringResource(R.string.desc_back), tint = AppTheme.colors.textStrong)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.title_debt_credit_ledger),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppTheme.colors.textPrimary
                    )
                }
            }

            // --- Filters & List Section ---
            AnimatedVisibility(
                visible = isVisible,
                enter = fadeIn(tween(600)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {

                    Spacer(modifier = Modifier.height(16.dp))

                    // Row 1: Modern Search Bar & Date Filter Side-by-Side
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(if (selectedTabIndex == 0) stringResource(R.string.hint_search_receivable) else stringResource(R.string.hint_search_payable), color = AppTheme.colors.textMuted, fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = themeColor) },
                            modifier = Modifier.weight(1f).height(52.dp), // Compact height
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = themeColor,
                                unfocusedBorderColor = AppTheme.colors.outline.copy(alpha = 0.5f),
                                focusedContainerColor = AppTheme.colors.card,
                                unfocusedContainerColor = AppTheme.colors.card
                            ),
                            singleLine = true
                        )

                        // Date Filter Dropdown
                        SharedDateRangeFilter(
                            selectedOption = selectedDateFilter,
                            themeColor = themeColor,
                            modifier = Modifier.width(135.dp),
                            onOptionSelected = { option ->
                                if (option == filterCustomRange) {
                                    showCustomDateDialog = true
                                } else {
                                    selectedDateFilter = option
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AccountFilterRow(accounts, accountFilter, Modifier.padding(bottom = 16.dp)) { accountFilter = it }

                    // Row 2: Total Summary Card with built-in Compact Toggle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 16.dp, // Glowing effect
                                shape = RoundedCornerShape(20.dp),
                                spotColor = themeColor.copy(alpha = 0.7f),
                                ambientColor = themeColor.copy(alpha = 0.4f)
                            )
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = lightThemeColor),
                            shape = RoundedCornerShape(20.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = if (selectedTabIndex == 0) stringResource(R.string.label_total_receivable) else stringResource(R.string.label_total_payable),
                                        color = darkThemeColor.copy(alpha = 0.8f),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        // 🔥 ডাইনামিক কারেন্সি
                                        text = "$selectedCurrency ${currentTotal.toInt()}",
                                        color = darkThemeColor,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Compact Toggle (পাবো / দিবো)
                                DebtCreditCompactToggle(
                                    selectedIndex = selectedTabIndex,
                                    onTabSelected = { selectedTabIndex = it },
                                    themeColor = themeColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // List View
                    AnimatedContent(
                        targetState = currentList.isEmpty(),
                        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
                        label = "list_anim"
                    ) { isEmpty ->
                        if (isEmpty) {
                            Box(modifier = Modifier.fillMaxSize().padding(bottom = 60.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(100.dp)
                                            .clip(CircleShape)
                                            .background(themeColor.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (selectedTabIndex == 0) Icons.Rounded.Handshake else Icons.Rounded.Payments,
                                            contentDescription = null,
                                            tint = themeColor.copy(alpha = 0.6f),
                                            modifier = Modifier.size(50.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Text(
                                        text = if (selectedTabIndex == 0) stringResource(R.string.msg_no_receivable) else stringResource(R.string.msg_no_payable),
                                        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.msg_click_bottom_button_to_add),
                                        fontSize = 14.sp, color = AppTheme.colors.textMuted, textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp) // কার্ডগুলো আরও কাছাকাছি
                            ) {
                                items(currentList, key = { it.id }) { tx ->
                                    ModernDebtCreditCard(
                                        transaction = tx,
                                        themeColor = themeColor,
                                        selectedCurrency = selectedCurrency, // 🔥 কারেন্সি পাস করা হলো
                                        modifier = Modifier.animateItemPlacement(tween(300)),
                                        onClick = { selectedTransaction = tx }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modern Bottom Sheet Details ---
    if (selectedTransaction != null) {
        val tx = selectedTransaction!!
        val isSettled = tx.amount - tx.settledAmount <= 0
        var showDeleteDialog by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { selectedTransaction = null },
            sheetState = sheetState,
            containerColor = AppTheme.colors.card,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Avatar
                Box(
                    modifier = Modifier.size(72.dp).clip(CircleShape).background(themeColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tx.title.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, color = themeColor)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(tx.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary)

                if (isSettled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF10B981).copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text(stringResource(R.string.status_fully_settled), color = Color(0xFF10B981), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = AppTheme.colors.surfaceMuted)
                Spacer(modifier = Modifier.height(24.dp))

                val sdf = SimpleDateFormat("dd MMM, yyyy  •  hh:mm a", Locale.getDefault())
                val dueSdf = SimpleDateFormat("dd MMM, yyyy", Locale.getDefault())

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // 🔥 ডাইনামিক কারেন্সি পাস করা হয়েছে
                    DetailRow(icon = Icons.Rounded.AccountBalanceWallet, label = stringResource(R.string.label_total_amount), value = "$selectedCurrency${tx.amount.toInt()}", color = themeColor)
                    DetailRow(icon = Icons.Rounded.CheckCircle, label = stringResource(R.string.label_settled_amount), value = "$selectedCurrency${tx.settledAmount.toInt()}", color = Color(0xFF10B981))
                    DetailRow(icon = Icons.Rounded.Pending, label = stringResource(R.string.label_remaining_amount), value = "$selectedCurrency${(tx.amount - tx.settledAmount).toInt()}", color = if (isSettled) AppTheme.colors.textMuted else themeColor)
                    DetailRow(icon = Icons.Rounded.CalendarToday, label = stringResource(R.string.label_date_time_given), value = sdf.format(Date(tx.date)), color = AppTheme.colors.textMuted)
                    if (tx.dueDate != null) {
                        val isOverdue = tx.dueDate < System.currentTimeMillis() && !isSettled
                        DetailRow(icon = Icons.Rounded.EventBusy, label = stringResource(R.string.label_deadline), value = dueSdf.format(Date(tx.dueDate)), color = if (isOverdue) AppTheme.colors.danger else AppTheme.colors.textMuted)
                    }
                    accounts.labelFor(tx)?.let {
                        DetailRow(icon = Icons.Rounded.AccountBalanceWallet, label = stringResource(R.string.account_label), value = it, color = AppTheme.colors.textMuted)
                    }
                    if (!tx.note.isNullOrBlank()) {
                        DetailRow(icon = Icons.Rounded.Subject, label = stringResource(R.string.label_note), value = tx.note, color = AppTheme.colors.textMuted)
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                if (!isSettled) {
                    Button(
                        onClick = {
                            selectedTransaction = null
                            paymentAmountInput = ""
                            showPaymentDialog = tx
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = themeColor)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedTabIndex == 0) stringResource(R.string.btn_receive_payment) else stringResource(R.string.btn_give_payment), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = {
                            val id = tx.id
                            selectedTransaction = null
                            try {
                                navController.navigate("add_debt_credit?type=${tx.type}&transactionId=$id")
                            } catch (e: Exception) {
                                Toast.makeText(context, context.getString(R.string.msg_routing_error), Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppTheme.colors.border)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = AppTheme.colors.textSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_edit), fontWeight = FontWeight.Bold, color = AppTheme.colors.textSecondary)
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, themed(Color(0xFFFEE2E2), DarkTint.red)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = themed(Color(0xFFFEF2F2), DarkTint.red))
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFF43F5E))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = Color(0xFFF43F5E))
                    }
                }
            }

            // --- Delete Confirmation Dialog ---
            if (showDeleteDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = false },
                    containerColor = AppTheme.colors.card,
                    title = { Text(stringResource(R.string.title_delete_transaction), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
                    text = { Text(stringResource(R.string.msg_confirm_delete_transaction)) },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.deleteTransaction(tx)
                                showDeleteDialog = false
                                selectedTransaction = null
                                Toast.makeText(context, context.getString(R.string.msg_deleted_successfully), Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.btn_yes_delete), fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = false }) {
                            Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        }
    }

    // --- Partial Payment Dialog with Double Entry Logic ---
    if (showPaymentDialog != null) {
        val tx = showPaymentDialog!!
        val remaining = tx.amount - tx.settledAmount
        // শোধের টাকা অন্য অ্যাকাউন্টেও আসতে বা যেতে পারে
        var paymentAccountId by remember(tx.id) {
            mutableIntStateOf(if (accounts.visible.any { it.id == tx.accountId }) tx.accountId else accounts.defaultAccountId)
        }

        AlertDialog(
            onDismissRequest = { showPaymentDialog = null },
            containerColor = AppTheme.colors.card,
            title = { Text(stringResource(R.string.title_update_payment), fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary) },
            text = {
                Column {
                    Text(stringResource(R.string.label_remaining_amount_with_value, remaining.toInt()), fontSize = 14.sp, color = AppTheme.colors.textSecondary, modifier = Modifier.padding(bottom = 16.dp))
                    OutlinedTextField(
                        value = paymentAmountInput,
                        onValueChange = { paymentAmountInput = it },
                        label = { Text(stringResource(R.string.hint_how_much)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        // 🔥 ডাইনামিক কারেন্সি
                        leadingIcon = { Text(selectedCurrency, fontWeight = FontWeight.Bold, color = themeColor, modifier = Modifier.padding(start = 12.dp)) },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColor, unfocusedBorderColor = AppTheme.colors.border)
                    )
                    AccountPicker(
                        state = accounts,
                        selectedId = paymentAccountId,
                        label = stringResource(if (tx.type == "Lending") R.string.account_pick_income else R.string.account_pick_repay),
                        currency = selectedCurrency,
                        modifier = Modifier.padding(top = 16.dp),
                        onSelect = { paymentAccountId = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val input = paymentAmountInput.toDoubleOrNull()
                        if (input != null && input > 0 && input <= remaining) {
                            // ১. মূল ধারের কার্ড আপডেট করা
                            val updatedTx = tx.copy(settledAmount = tx.settledAmount + input)

                            // ২. 🔥 ডাবল এন্ট্রি: পেমেন্ট হিস্ট্রির জন্য নতুন ট্রানজেকশন তৈরি করা
                            val isLending = tx.type == "Lending"
                            val paymentTxType = if (isLending) "Income" else "Expense"

                            val paymentTxTitle = if (isLending) {
                                tx.title + DebtSettlementText.LENDING_SUFFIX
                            } else {
                                tx.title + DebtSettlementText.BORROWING_SUFFIX
                            }

                            val paymentCategoryStr = context.getString(R.string.cat_loan) // "ধার/লোন" ক্যাটাগরি

                            val paymentTransaction = Transaction(
                                title = paymentTxTitle,
                                amount = input,
                                type = paymentTxType,
                                category = paymentCategoryStr,
                                date = System.currentTimeMillis(),
                                note = DebtSettlementText.NOTE,
                                isDebtSettlement = true, // ব্যালেন্সে দুবার গোনা ঠেকাতে
                                accountId = paymentAccountId,
                                debtId = tx.id
                            )
                            viewModel.recordRepayment(updatedTx, paymentTransaction)

                            Toast.makeText(context, context.getString(R.string.msg_added_successfully), Toast.LENGTH_SHORT).show()
                            showPaymentDialog = null
                        } else {
                            Toast.makeText(context, context.getString(R.string.msg_enter_valid_amount), Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = themeColor),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.btn_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaymentDialog = null }) {
                    Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textSecondary)
                }
            }
        )
    }

    // --- Custom Date Range Dialog ---
    if (showCustomDateDialog) {
        val sdf = SimpleDateFormat("dd MMM, yyyy", Locale.getDefault())
        val startStr = customStartDate?.let { sdf.format(Date(it)) } ?: stringResource(R.string.hint_select_start_date)
        val endStr = customEndDate?.let { sdf.format(Date(it)) } ?: stringResource(R.string.hint_select_end_date)

        AlertDialog(
            onDismissRequest = { showCustomDateDialog = false },
            containerColor = AppTheme.colors.card,
            title = { Text(stringResource(R.string.title_select_date), fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = { showStartDatePicker = true },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (customStartDate != null) themeColor else AppTheme.colors.textMuted)
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(startStr, fontSize = 16.sp)
                    }
                    OutlinedButton(
                        onClick = { showEndDatePicker = true },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (customEndDate != null) themeColor else AppTheme.colors.textMuted)
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(endStr, fontSize = 16.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCustomDateDialog = false
                    selectedDateFilter = context.getString(R.string.filter_custom_range)
                }) {
                    Text(stringResource(R.string.btn_confirm), fontWeight = FontWeight.Bold, color = themeColor)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCustomDateDialog = false
                    customStartDate = null
                    customEndDate = null
                }) {
                    Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted)
                }
            }
        )
    }

    // --- Start/End Date Pickers ---
    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = customStartDate ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    customStartDate = datePickerState.selectedDateMillis
                    showStartDatePicker = false
                }) { Text(stringResource(R.string.btn_ok), fontWeight = FontWeight.Bold, color = themeColor) }
            },
            dismissButton = { TextButton(onClick = { showStartDatePicker = false }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
        ) { DatePicker(state = datePickerState, title = { Text(stringResource(R.string.title_start_date), modifier = Modifier.padding(16.dp)) }) }
    }

    if (showEndDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = customEndDate ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    customEndDate = datePickerState.selectedDateMillis
                    showEndDatePicker = false
                }) { Text(stringResource(R.string.btn_ok), fontWeight = FontWeight.Bold, color = themeColor) }
            },
            dismissButton = { TextButton(onClick = { showEndDatePicker = false }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
        ) { DatePicker(state = datePickerState, title = { Text(stringResource(R.string.title_end_date), modifier = Modifier.padding(16.dp)) }) }
    }
}

// --- Compact Toggle for Inside Card ---
@Composable
fun DebtCreditCompactToggle(selectedIndex: Int, onTabSelected: (Int) -> Unit, themeColor: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AppTheme.colors.toggleTrack)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val titles = listOf(stringResource(R.string.tab_receivable), stringResource(R.string.tab_payable))
        titles.forEachIndexed { index, title ->
            val isSelected = selectedIndex == index
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) themeColor else Color.Transparent)
                    .clickable { onTabSelected(index) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    color = if (isSelected) Color.White else AppTheme.colors.textSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

// --- Date Filter Dropdown Component ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedDateRangeFilter(selectedOption: String, themeColor: Color, modifier: Modifier = Modifier, onOptionSelected: (String) -> Unit) {
    val options = listOf(
        stringResource(R.string.filter_all_time),
        stringResource(R.string.filter_this_month),
        stringResource(R.string.filter_last_month),
        stringResource(R.string.filter_last_6_months),
        stringResource(R.string.filter_custom_range)
    )

    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AppTheme.colors.outline.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = themeColor,
                containerColor = AppTheme.colors.card
            ),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = selectedOption,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(AppTheme.colors.card)
        ) {
            options.forEach { selectionOption ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = selectionOption,
                            fontWeight = if (selectedOption == selectionOption) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedOption == selectionOption) themeColor else AppTheme.colors.textPrimary
                        )
                    },
                    onClick = {
                        onOptionSelected(selectionOption)
                        expanded = false
                    }
                )
            }
        }
    }
}

// --- Modern Compact Card Design with Glowing Shadow ---
@Composable
fun ModernDebtCreditCard(transaction: Transaction, themeColor: Color, selectedCurrency: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val remaining = transaction.amount - transaction.settledAmount
    val progress = if (transaction.amount > 0) (transaction.settledAmount / transaction.amount).toFloat() else 0f
    val isSettled = remaining <= 0

    val dateString = SimpleDateFormat("dd MMM, yyyy  •  hh:mm a", Locale.getDefault()).format(Date(transaction.date))
    val isOverdue = transaction.dueDate != null && transaction.dueDate < System.currentTimeMillis() && !isSettled
    val amountPrefix = if (transaction.type == "Borrowing") "+" else "-"

    val animProgress by animateFloatAsState(targetValue = progress, animationSpec = tween(1200), label = "progress")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (!isSettled) 10.dp else 0.dp) // প্রগ্রেস বারের জন্য নিচে প্যাডিং
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ক্যাটাগরি আইকন
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person, // Fallback icon
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // কন্টেন্ট এরিয়া
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        // টাইটেল এবং স্ট্যাটাস
                        val titleText = transaction.title.trim()
                        val categoryText = transaction.category.trim()

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (titleText.isNotBlank() && titleText != "-") titleText else categoryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(AppTheme.colors.dot))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSettled) stringResource(R.string.status_settled_short) else stringResource(R.string.label_remaining_short, remaining.toInt()),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isSettled) Color(0xFF10B981) else AppTheme.colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // পিল ব্যাজগুলো (তারিখ এবং ডেডলাইন)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // ক্যালেন্ডার আইকন বক্স
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(themeColor)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            // ডেট বক্স
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(themeColor)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(dateString, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            // ডেডলাইন বক্স (যদি থাকে)
                            if (transaction.dueDate != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isOverdue) Color.Red else Color.Gray)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val dueSdf = SimpleDateFormat("dd MMM, yy", Locale.getDefault())
                                    Text(stringResource(R.string.label_deadline_date, dueSdf.format(Date(transaction.dueDate))), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // টাকার অংক (🔥 ডাইনামিক কারেন্সি)
                    Text(
                        text = "$amountPrefix $selectedCurrency${transaction.amount.toInt()}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = themeColor
                    )
                }
            }

            // প্রগ্রেস বার (নিচে এক লাইনে)
            if (!isSettled) {
                Row(
                    modifier = Modifier.padding(start = 60.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        progress = { animProgress },
                        modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)),
                        color = themeColor,
                        trackColor = AppTheme.colors.surfaceMuted,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${(animProgress * 100).toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = themeColor)
                }
            }
        }
    }
}

@Composable
fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 12.sp, color = AppTheme.colors.textSecondary, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textPrimary)
        }
    }
}