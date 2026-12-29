package com.almamun252.nikhuthisab.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.ui.theme.AppTheme
import com.almamun252.nikhuthisab.utils.AmountExpression
import java.math.BigDecimal

/**
 * টাকার ঘর, যেখানে "170+70+50" বা "(120+20)×3" লেখা যায়। নিচে সাথে সাথে মোট দেখায়।
 * [value] হলো যেভাবে লেখা হয়েছে সেটাই; টাকার অঙ্ক পেতে [AmountExpression.valueOf]।
 */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currency: String,
    themeColor: Color,
    modifier: Modifier = Modifier,
    labelBackgroundColor: Color = AppTheme.colors.card,
    large: Boolean = false,
    allowZero: Boolean = false,
    leadingIcon: @Composable () -> Unit = {
        Text(currency, fontWeight = FontWeight.Bold, color = themeColor, modifier = Modifier.padding(start = 12.dp))
    }
) {
    // চিহ্ন বসানোর পর cursor ঠিক জায়গায় রাখতে TextFieldValue দরকার
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    val focusRequester = remember { FocusRequester() }

    fun update(text: String, cursor: Int) {
        if (text.length > AmountExpression.MAX_LENGTH && text.length > field.text.length) return
        field = TextFieldValue(text, TextRange(cursor))
        if (text != value) onValueChange(text)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    val clean = AmountExpression.sanitize(it.text)
                    if (clean == it.text && clean == field.text) field = it // শুধু cursor সরেছে
                    else update(clean, AmountExpression.sanitize(it.text.take(it.selection.end)).length)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = if (large) 72.dp else 56.dp).focusRequester(focusRequester),
                shape = RoundedCornerShape(if (large) 20.dp else 16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = themeColor,
                    unfocusedBorderColor = AppTheme.colors.outline.copy(alpha = 0.8f),
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                leadingIcon = leadingIcon,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = if (!large) LocalTextStyle.current else TextStyle(
                    // লম্বা হিসাব যেন এক নজরে দেখা যায়
                    fontSize = if (value.length <= 10) 32.sp else if (value.length <= 16) 24.sp else 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = themeColor
                )
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = themeColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp)
                    .offset(y = (-8).dp)
                    .background(labelBackgroundColor)
                    .padding(horizontal = 4.dp)
            )
        }
        AmountResult(value, currency, themeColor, allowZero)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            "+−×÷()".forEach { symbol ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeColor.copy(alpha = 0.12f))
                        .clickable(role = Role.Button) {
                            val (text, cursor) = AmountExpression.insertSymbol(field.text, field.selection.end, symbol)
                            update(text, cursor)
                            focusRequester.requestFocus()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(symbol.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = themeColor)
                }
            }
        }
    }
}

@Composable
private fun AmountResult(value: String, currency: String, themeColor: Color, allowZero: Boolean) {
    val result = AmountExpression.evaluate(value)
    val amount = (result as? AmountExpression.Result.Value)?.amount
    val error = when {
        result == AmountExpression.Result.DivideByZero -> R.string.amount_divide_by_zero
        result == AmountExpression.Result.Invalid -> R.string.amount_invalid
        amount != null && (amount < 0 || (amount == 0.0 && !allowZero)) -> R.string.amount_not_positive
        else -> null
    }
    // শুধু একটা সংখ্যা লিখলে আলাদা করে মোট দেখানোর দরকার নেই
    val isCalculation = AmountExpression.toStore(value) != null
    if (error == null && !(isCalculation && amount != null)) return
    val total = amount?.let { "= " + currency + BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }
    Text(
        text = listOfNotNull(total.takeIf { isCalculation }, error?.let { stringResource(it) }).joinToString("  •  "),
        modifier = Modifier.padding(start = 16.dp, top = 6.dp),
        fontSize = if (error == null) 18.sp else 13.sp,
        fontWeight = FontWeight.Bold,
        color = if (error == null) themeColor else AppTheme.colors.danger
    )
}
