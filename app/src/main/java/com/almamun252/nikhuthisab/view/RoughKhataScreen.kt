package com.almamun252.nikhuthisab.view

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.utils.AmountExpression
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import com.almamun252.nikhuthisab.ui.theme.DarkTint
import com.almamun252.nikhuthisab.ui.theme.themed
import com.almamun252.nikhuthisab.data.LanguagePreferences // 🔥 এটি যুক্ত করা হয়েছে
import com.almamun252.nikhuthisab.model.RoughTransaction
import com.almamun252.nikhuthisab.model.categoryOptions
import com.almamun252.nikhuthisab.viewmodel.AccountViewModel
import com.almamun252.nikhuthisab.viewmodel.CategoryViewModel
import com.almamun252.nikhuthisab.viewmodel.RoughViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoughKhataScreen(
    navController: NavController,
    roughViewModel: RoughViewModel = viewModel(),
    accountViewModel: AccountViewModel = viewModel(),
    categoryViewModel: CategoryViewModel = viewModel()
) {
    val context = LocalContext.current
    val roughTransactions by roughViewModel.allRoughTransactions.collectAsState(initial = emptyList<RoughTransaction>())

    // 🔥 কারেন্সি প্রিফারেন্স রিড করা হচ্ছে
    val currencyPreferences = remember { LanguagePreferences(context) }
    val selectedCurrency by currencyPreferences.selectedCurrency.collectAsState(initial = "৳")
    val accounts by accountViewModel.state.collectAsState()

    // UI States
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { isVisible = true }

    var showAddDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var transferConfirmDialogItem by remember { mutableStateOf<RoughTransaction?>(null) }

    // Form States
    var inputTitle by remember { mutableStateOf("") }
    var inputAmount by remember { mutableStateOf("") }
    var inputNote by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var categoryExpanded by remember { mutableStateOf(false) }

    val catOtherStr = stringResource(R.string.cat_other)

    val customCategories by categoryViewModel.categories.collectAsState()
    var showNewCategory by remember { mutableStateOf(false) }
    val availableCategories = categoryOptions(defaultCategories(isIncome = false), customCategories, emptyList(), isIncome = false, other = catOtherStr)

    val totalAmount = roughTransactions.sumOf { it.amount }
    val themeColor = themed(Color(0xFF6366F1), Color(0xFF7479F5)) // Indigo/Purple theme for Rough Khata
    val lightThemeColor = themed(Color(0xFFEEF2FF), DarkTint.indigo)

    Scaffold(
        containerColor = AppTheme.colors.background,
        floatingActionButton = {
            AnimatedVisibility(
                visible = isVisible,
                enter = slideInVertically(tween(600, delayMillis = 300)) { 150 } + fadeIn(tween(600)),
            ) {
                ExtendedFloatingActionButton(
                    onClick = {
                        inputTitle = ""
                        inputAmount = ""
                        inputNote = ""
                        selectedCategory = ""
                        showAddDialog = true
                    },
                    modifier = Modifier.padding(bottom = 90.dp),
                    containerColor = themeColor,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_new_rough_khata), fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // --- Header Section ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.colors.card)
                    .padding(top = 16.dp, bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                        Column {
                            Text(stringResource(R.string.title_rough_khata), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = AppTheme.colors.textPrimary)
                            Text(stringResource(R.string.subtitle_rough_khata), fontSize = 13.sp, color = AppTheme.colors.textMuted, fontWeight = FontWeight.Medium)
                        }
                    }

                    if (roughTransactions.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.background(themed(Color(0xFFFEF2F2), DarkTint.red), CircleShape)
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = stringResource(R.string.desc_clear_all), tint = Color(0xFFEF4444))
                        }
                    }
                }
            }

            // --- Total Summary Card ---
            AnimatedVisibility(visible = isVisible, enter = fadeIn(tween(600))) {
                Box(modifier = Modifier.padding(20.dp)) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, RoundedCornerShape(20.dp), spotColor = themeColor.copy(alpha = 0.4f)),
                        colors = CardDefaults.cardColors(containerColor = themeColor),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(stringResource(R.string.label_rough_total_expense), color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(4.dp))
                            // 🔥 ডাইনামিক কারেন্সি
                            Text("$selectedCurrency ${totalAmount.toInt()}", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // --- List View ---
            if (roughTransactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(100.dp).clip(CircleShape).background(lightThemeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Draw, contentDescription = null, tint = themeColor.copy(alpha = 0.6f), modifier = Modifier.size(50.dp))
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(stringResource(R.string.msg_rough_empty), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.colors.textSecondary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.msg_rough_empty_desc), fontSize = 14.sp, color = AppTheme.colors.textMuted)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(roughTransactions, key = { it.id }) { tx ->
                        RoughTransactionCard(
                            transaction = tx,
                            themeColor = themeColor,
                            selectedCurrency = selectedCurrency, // 🔥 কারেন্সি পাস করা হলো
                            onMoveClick = { transferConfirmDialogItem = tx },
                            onDeleteClick = { roughViewModel.deleteRough(tx.id) }
                        )
                    }
                }
            }
        }

        // --- Add Dialog ---
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = AppTheme.colors.card,
                title = { Text(stringResource(R.string.btn_new_rough_khata), fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Category Dropdown
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = !categoryExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedCategory,
                                onValueChange = { },
                                readOnly = true,
                                label = { Text(stringResource(R.string.label_category)) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(),
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = themeColor,
                                    unfocusedBorderColor = AppTheme.colors.outline.copy(alpha = 0.8f),
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false },
                                modifier = Modifier.background(AppTheme.colors.card)
                            ) {
                                CategoryMenuItems(
                                    categories = availableCategories,
                                    onAddNew = { categoryExpanded = false; showNewCategory = true },
                                    onSelect = { selectedCategory = it; categoryExpanded = false }
                                )
                            }
                        }
                        if (showNewCategory) {
                            NewCategoryDialog(
                                isIncome = false,
                                existing = availableCategories,
                                viewModel = categoryViewModel,
                                onDone = { selectedCategory = it; showNewCategory = false },
                                onDismiss = { showNewCategory = false }
                            )
                        }

                        RoughKhataFloatingTextField(
                            value = inputTitle,
                            onValueChange = { inputTitle = it },
                            label = stringResource(R.string.label_rough_name_hint),
                            themeColor = themeColor,
                            labelBackgroundColor = AppTheme.colors.card
                        )

                        AmountField(
                            value = inputAmount,
                            onValueChange = { inputAmount = it },
                            label = stringResource(R.string.label_amount_only),
                            currency = selectedCurrency,
                            themeColor = themeColor,
                            labelBackgroundColor = AppTheme.colors.card
                        )

                        RoughKhataFloatingTextField(
                            value = inputNote,
                            onValueChange = { inputNote = it },
                            label = stringResource(R.string.label_detailed_note_optional),
                            themeColor = themeColor,
                            labelBackgroundColor = AppTheme.colors.card
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val amount = AmountExpression.valueOf(inputAmount)
                            if (amount != null && amount > 0 && inputTitle.isNotBlank()) {
                                roughViewModel.insertRough(
                                    RoughTransaction(
                                        title = inputTitle.trim(),
                                        amount = amount,
                                        amountExpression = AmountExpression.toStore(inputAmount),
                                        category = selectedCategory.ifEmpty { catOtherStr },
                                        note = inputNote.trim(),
                                        date = System.currentTimeMillis()
                                    )
                                )
                                showAddDialog = false
                            } else {
                                Toast.makeText(context, context.getString(R.string.msg_enter_valid_info), Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = themeColor),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(stringResource(R.string.btn_add), fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) }
                }
            )
        }

        // --- Transfer Confirmation Dialog ---
        if (transferConfirmDialogItem != null) {
            // খরচটা কোন অ্যাকাউন্ট থেকে গেছে
            var pickedAccountId by remember { mutableStateOf<Int?>(null) }
            val moveAccountId = pickedAccountId ?: accounts.defaultAccountId
            AlertDialog(
                onDismissRequest = { transferConfirmDialogItem = null },
                containerColor = AppTheme.colors.card,
                icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = themeColor, modifier = Modifier.size(40.dp)) },
                title = { Text(stringResource(R.string.title_move_to_main_confirm), fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        Text(stringResource(R.string.msg_move_to_main_desc, transferConfirmDialogItem?.category ?: ""))
                        AccountPicker(
                            state = accounts,
                            selectedId = moveAccountId,
                            label = stringResource(R.string.account_pick_expense),
                            currency = selectedCurrency,
                            modifier = Modifier.padding(top = 16.dp),
                            onSelect = { pickedAccountId = it }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            roughViewModel.moveToMain(transferConfirmDialogItem!!, moveAccountId)
                            transferConfirmDialogItem = null
                            Toast.makeText(context, context.getString(R.string.msg_moved_to_main_success), Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = themeColor)
                    ) { Text(stringResource(R.string.btn_yes_add), fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { transferConfirmDialogItem = null }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) }
                }
            )
        }

        // --- Clear All Confirmation Dialog ---
        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                containerColor = AppTheme.colors.card,
                title = { Text(stringResource(R.string.title_clear_all_rough), color = Color(0xFFEF4444), fontWeight = FontWeight.Bold) },
                text = { Text(stringResource(R.string.msg_clear_all_rough_desc)) },
                confirmButton = {
                    Button(
                        onClick = {
                            roughViewModel.clearAll()
                            showClearDialog = false
                            Toast.makeText(context, context.getString(R.string.msg_all_deleted_successfully), Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(contentColor = Color.White, containerColor = Color(0xFFEF4444))
                    ) { Text(stringResource(R.string.btn_yes_delete), fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) }
                }
            )
        }
    }
}

@Composable
fun RoughTransactionCard(
    transaction: RoughTransaction,
    themeColor: Color,
    selectedCurrency: String, // 🔥 কারেন্সি প্যারামিটার
    onMoveClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateString = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(transaction.date))
    val isMoved = transaction.isMovedToMain == 1

    Card(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                // Left Side (Icon, Title, Category & Note)
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(themeColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        // Assuming getCategoryIcon is imported or globally available
                        Icon(getCategoryIcon(transaction.category), contentDescription = null, tint = themeColor, modifier = Modifier.size(20.dp))
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = transaction.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = transaction.category, fontSize = 12.sp, color = AppTheme.colors.textSecondary, fontWeight = FontWeight.Medium)
                            Text(text = " • $dateString", fontSize = 11.sp, color = themed(Color.LightGray, AppTheme.colors.textFaint))
                        }

                        // নোট থাকলে দেখাবে
                        transaction.amountExpression?.let {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(it, fontSize = 12.sp, color = AppTheme.colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (transaction.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.label_note_prefix, transaction.note),
                                fontSize = 12.sp,
                                color = AppTheme.colors.textFaint,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right Side (Amount & Delete)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        // 🔥 ডাইনামিক কারেন্সি
                        text = "$selectedCurrency${transaction.amount.toInt()}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = themeColor
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(themed(Color(0xFFFEF2F2), DarkTint.red))
                            .clickable { onDeleteClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_delete), tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Magic Transfer / Status Badge
            if (isMoved) {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(themed(Color(0xFFECFDF5), DarkTint.green)).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.status_moved_to_main), color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onMoveClick,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = themeColor),
                    border = androidx.compose.foundation.BorderStroke(1.dp, themeColor.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = "Move", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_move_to_main), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

// --- Custom Always Floating Label Component ---
@Composable
private fun RoughKhataFloatingTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    themeColor: Color,
    labelBackgroundColor: Color = AppTheme.colors.card
) {
    Box(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!singleLine) Modifier.heightIn(min = 120.dp) else Modifier),
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = themeColor,
                unfocusedBorderColor = AppTheme.colors.outline.copy(alpha = 0.8f),
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            ),
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            textStyle = textStyle
        )

        // Custom always-floating label text placed exactly over the border line
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = themeColor,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp)
                .offset(y = (-8).dp)
                .background(labelBackgroundColor) // Background color to match exactly with screen or dialog
                .padding(horizontal = 4.dp)
        )
    }
}