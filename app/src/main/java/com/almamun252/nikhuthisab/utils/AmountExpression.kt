package com.almamun252.nikhuthisab.utils

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** টাকার ঘরে লেখা হিসাব, যেমন "(120+20)×3−50"। আগে ব্র্যাকেট, তারপর গুণ-ভাগ, শেষে যোগ-বিয়োগ। */
object AmountExpression {
    const val MAX_LENGTH = 100
    private const val OPERATORS = "+−×÷"
    private val LIMIT = BigDecimal("1000000000000")

    sealed interface Result {
        data class Value(val amount: Double) : Result
        data object Empty : Result
        data object DivideByZero : Result
        data object Invalid : Result
    }

    /** কিবোর্ডের *, /, - ও বাংলা সংখ্যাকে এক রকম করে, বাকি সব অক্ষর বাদ দেয়। */
    fun sanitize(text: String): String = buildString {
        for (c in text) when (c) {
            in '0'..'9', '.', '+', '−', '×', '÷', '(', ')' -> append(c)
            in '০'..'৯' -> append('0' + (c - '০'))
            '-', '–' -> append('−')
            '*', 'x', 'X' -> append('×')
            '/' -> append('÷')
        }
    }

    /** শেষের বাড়তি চিহ্ন বাদ দেয় এবং খোলা থেকে যাওয়া ব্র্যাকেট বন্ধ করে। */
    private fun complete(text: String): String {
        val trimmed = sanitize(text).trimEnd { it in OPERATORS || it == '(' }
        val open = trimmed.count { it == '(' } - trimmed.count { it == ')' }
        return trimmed + ")".repeat(open.coerceAtLeast(0))
    }

    fun evaluate(text: String): Result {
        val expression = complete(text)
        if (expression.isEmpty()) return Result.Empty
        return try {
            val value = Parser(expression).parse()
            if (value.abs() > LIMIT) Result.Invalid
            else Result.Value(value.setScale(2, RoundingMode.HALF_UP).toDouble())
        } catch (e: DivideByZeroException) {
            Result.DivideByZero
        } catch (e: IllegalArgumentException) { // ভুলভাবে লেখা সংখ্যা বা হিসাব
            Result.Invalid
        }
    }

    /** হিসাবের ফল, ফাঁকা বা ভুল হলে null। */
    fun valueOf(text: String): Double? = (evaluate(text) as? Result.Value)?.amount

    /** এন্ট্রির সাথে রাখার জন্য। শুধু একটা সংখ্যা লেখা হলে null। */
    fun toStore(text: String): String? =
        complete(text).takeIf { expression -> expression.any { it in OPERATORS || it == '(' } }

    /** এডিটের সময় টাকার ঘরে যা বসবে: যেভাবে লেখা হয়েছিল সেভাবেই, নাহলে শুধু টাকার অঙ্ক। */
    fun forEditing(amount: Double, expression: String?): String =
        expression?.takeIf { valueOf(it) == amount } ?: BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

    /** [text]-এর [cursor] জায়গায় চিহ্ন বসায়; পাশাপাশি দুটো চিহ্ন হলে আগেরটা বদলে দেয়। নতুন লেখা ও cursor। */
    fun insertSymbol(text: String, cursor: Int, symbol: Char): Pair<String, Int> {
        var before = text.take(cursor)
        val after = text.drop(cursor)
        // "×−" রাখা হয়, কারণ সেটা ঋণাত্মক সংখ্যা দিয়ে গুণ
        val replaced = if (symbol == '−') "+−" else OPERATORS
        if (symbol in OPERATORS) before = before.trimEnd { it in replaced }
        return (before + symbol + after) to before.length + 1
    }

    private class DivideByZeroException : RuntimeException()

    private class Parser(private val text: String) {
        private var position = 0

        private fun peek(): Char? = text.getOrNull(position)

        fun parse(): BigDecimal {
            val value = sum()
            require(position == text.length)
            return value
        }

        private fun sum(): BigDecimal {
            var value = product()
            while (true) when (peek()) {
                '+' -> { position++; value = value.add(product(), MathContext.DECIMAL64) }
                '−' -> { position++; value = value.subtract(product(), MathContext.DECIMAL64) }
                else -> return value
            }
        }

        private fun product(): BigDecimal {
            var value = signed()
            while (true) {
                val next = peek() ?: return value
                when {
                    next == '÷' -> {
                        position++
                        val divisor = signed()
                        if (divisor.signum() == 0) throw DivideByZeroException()
                        value = value.divide(divisor, MathContext.DECIMAL64)
                    }
                    next == '×' -> { position++; value = value.multiply(signed(), MathContext.DECIMAL64) }
                    // "3(120+20)" মানে 3×(120+20)
                    next == '(' || next.isDigit() -> value = value.multiply(signed(), MathContext.DECIMAL64)
                    else -> return value
                }
            }
        }

        private fun signed(): BigDecimal = when (peek()) {
            '−' -> { position++; signed().negate() }
            '+' -> { position++; signed() }
            else -> number()
        }

        private fun number(): BigDecimal {
            if (peek() == '(') {
                position++
                val value = sum()
                require(peek() == ')')
                position++
                return value
            }
            val start = position
            while (peek()?.let { it.isDigit() || it == '.' } == true) position++
            return BigDecimal(text.substring(start, position))
        }
    }
}
