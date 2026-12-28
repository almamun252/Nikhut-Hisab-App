package com.almamun252.nikhuthisab.view

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.model.CustomCategory
import com.almamun252.nikhuthisab.model.categoryOptions
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import com.almamun252.nikhuthisab.viewmodel.CategoryViewModel

/** আগে থেকে থাকা ক্যাটাগরি, "অন্যান্য" ছাড়া। */
@Composable
fun defaultCategories(isIncome: Boolean): List<String> =
    (if (isIncome) listOf(R.string.cat_salary, R.string.cat_freelance, R.string.cat_gift, R.string.cat_business)
    else listOf(
        R.string.cat_food, R.string.cat_transport, R.string.cat_rent, R.string.cat_shopping,
        R.string.cat_bills, R.string.cat_health, R.string.cat_education
    )).map { stringResource(it) }

/** ক্যাটাগরির ড্রপডাউনের ভেতরের তালিকা, সবার ওপরে "নতুন ক্যাটাগরি"। */
@Composable
fun CategoryMenuItems(categories: List<String>, onAddNew: () -> Unit, onSelect: (String) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    DropdownMenuItem(
        text = { Text(stringResource(R.string.category_add), fontWeight = FontWeight.Bold, color = primary) },
        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = primary) },
        onClick = onAddNew
    )
    HorizontalDivider(color = AppTheme.colors.border)
    categories.forEach { category ->
        DropdownMenuItem(
            text = { Text(category, fontWeight = FontWeight.Medium) },
            onClick = { onSelect(category) }
        )
    }
}

/** ফর্ম থেকেই নতুন ক্যাটাগরি বানানো। নামটা আগে থেকে থাকলে সেটাই বাছা হয়। */
@Composable
fun NewCategoryDialog(
    isIncome: Boolean,
    existing: List<String>,
    viewModel: CategoryViewModel,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    CategoryNameDialog(
        title = stringResource(R.string.category_add),
        initial = "",
        taken = emptyList(),
        onSave = { name ->
            val same = existing.find { it.equals(name, ignoreCase = true) }
            if (same == null) viewModel.add(name, isIncome)
            onDone(same ?: name)
        },
        onDismiss = onDismiss
    )
}

@Composable
private fun CategoryNameDialog(
    title: String,
    initial: String,
    taken: List<String>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = { Text(stringResource(R.string.category_name)) },
                isError = error != null,
                supportingText = error?.let { { Text(stringResource(it)) } },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val typed = name.trim()
                when {
                    typed.isEmpty() -> error = R.string.category_name_required
                    taken.any { it.equals(typed, ignoreCase = true) } -> error = R.string.category_exists
                    else -> onSave(typed)
                }
            }) { Text(stringResource(R.string.btn_save), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
    )
}

/** প্রোফাইল → আমার ক্যাটাগরি: নিজের ক্যাটাগরি যোগ, নাম বদল ও ডিলিট। */
@Composable
fun CategoriesScreen(navController: NavController, viewModel: CategoryViewModel = viewModel()) {
    val custom by viewModel.categories.collectAsState()
    var addIncome by remember { mutableStateOf<Boolean?>(null) }
    var editing by remember { mutableStateOf<CustomCategory?>(null) }
    var deleting by remember { mutableStateOf<CustomCategory?>(null) }

    val other = stringResource(R.string.cat_other)
    val expenseDefaults = defaultCategories(isIncome = false)
    val incomeDefaults = defaultCategories(isIncome = true)
    fun taken(isIncome: Boolean) =
        categoryOptions(if (isIncome) incomeDefaults else expenseDefaults, custom, emptyList(), isIncome, other)

    Scaffold(containerColor = AppTheme.colors.background) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AccountHeader(stringResource(R.string.categories_title), onBack = { navController.popBackStack() })
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(false, true).forEach { isIncome ->
                    item(key = "head_$isIncome") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(if (isIncome) R.string.categories_income else R.string.categories_expense),
                                modifier = Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                color = AppTheme.colors.textPrimary
                            )
                            FilledTonalButton(onClick = { addIncome = isIncome }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.account_add_short))
                            }
                        }
                        Text(
                            stringResource(
                                R.string.categories_builtin,
                                ((if (isIncome) incomeDefaults else expenseDefaults) + other).joinToString(", ")
                            ),
                            fontSize = 12.sp, lineHeight = 18.sp, color = AppTheme.colors.textSecondary
                        )
                    }
                    items(custom.filter { it.isIncome == isIncome && !it.isHidden }, key = { it.id }) { category ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AppTheme.colors.card),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(modifier = Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    category.name, modifier = Modifier.weight(1f).padding(vertical = 14.dp), fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium, color = AppTheme.colors.textPrimary,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { editing = category }) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.category_rename), tint = AppTheme.colors.textSecondary)
                                }
                                IconButton(onClick = { deleting = category }) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.btn_delete), tint = AppTheme.colors.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    addIncome?.let { isIncome ->
        CategoryNameDialog(
            title = stringResource(if (isIncome) R.string.category_add_income else R.string.category_add_expense),
            initial = "",
            taken = taken(isIncome),
            onSave = { viewModel.add(it, isIncome); addIncome = null },
            onDismiss = { addIncome = null }
        )
    }
    editing?.let { category ->
        CategoryNameDialog(
            title = stringResource(R.string.category_rename),
            initial = category.name,
            taken = taken(category.isIncome) - category.name,
            onSave = { viewModel.rename(category, it); editing = null },
            onDismiss = { editing = null }
        )
    }
    deleting?.let { category ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.category_delete_title, category.name), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.category_delete_note)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(category); deleting = null }) {
                    Text(stringResource(R.string.btn_delete), fontWeight = FontWeight.Bold, color = AppTheme.colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.btn_cancel), color = AppTheme.colors.textMuted) } }
        )
    }
}
