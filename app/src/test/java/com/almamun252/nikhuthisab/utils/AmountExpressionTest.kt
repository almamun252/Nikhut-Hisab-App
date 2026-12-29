package com.almamun252.nikhuthisab.utils

import com.almamun252.nikhuthisab.utils.AmountExpression.Result
import com.almamun252.nikhuthisab.utils.AmountExpression.evaluate
import com.almamun252.nikhuthisab.utils.AmountExpression.forEditing
import com.almamun252.nikhuthisab.utils.AmountExpression.insertSymbol
import com.almamun252.nikhuthisab.utils.AmountExpression.toStore
import com.almamun252.nikhuthisab.utils.AmountExpression.valueOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionTest {
    private fun check(expected: Double, text: String) = assertEquals(text, expected, valueOf(text)!!, 0.0)

    @Test fun calculatesInTheUsualOrder() {
        check(520.0, "170+70+50+230")
        check(380.0, "500−120")
        check(360.0, "120×3")
        check(225.0, "900÷4")
        check(200.0, "100+50×2")
        check(370.0, "(120+20)×3−50")
        check(10.0, "100−50−40")
        check(5.0, "100÷10÷2")
        check(14.0, "2×((3+4)×2)÷2")
        check(420.0, "3(120+20)")
        check(-50.0, "10×−5")
    }

    @Test fun decimalsAreExactAndRoundedToPaisa() {
        check(0.3, "0.1+0.2")
        check(166.67, "500÷3")
        check(500.0, "500÷3×3")
        check(120.5, "120.50")
    }

    @Test fun keyboardSymbolsAndBanglaDigitsWork() {
        check(370.0, "(120 + 20) * 3 - 50")
        check(60.0, "১২০/২")
        check(1500.0, "1,500")
    }

    @Test fun unfinishedInputIsCompleted() {
        check(170.0, "170+")
        check(5.0, "5+(")
        check(420.0, "(120+20)×(3")
        assertEquals("(120+20)×(3)", toStore("(120+20)×(3+"))
    }

    @Test fun mistakesAreReportedInsteadOfGuessed() {
        assertEquals(Result.DivideByZero, evaluate("100÷0"))
        assertEquals(Result.DivideByZero, evaluate("100÷(5−5)"))
        for (text in listOf("5)", "()", "1.2.3", "5+×3", ".", "999999999×999999999")) {
            assertEquals(text, Result.Invalid, evaluate(text))
        }
        for (text in listOf("", " ", "+", "((")) assertEquals(text, Result.Empty, evaluate(text))
    }

    @Test fun onlyRealCalculationsAreStored() {
        assertNull(toStore("170"))
        assertNull(toStore("170+"))
        assertNull(toStore(""))
        assertEquals("170+70", toStore("170+70+"))
    }

    @Test fun editingShowsTheCalculationAsWritten() {
        assertEquals("170+70+50", forEditing(290.0, "170+70+50"))
        assertEquals("500÷3", forEditing(166.67, "500÷3"))
        assertEquals("290", forEditing(290.0, null))
        assertEquals("120.5", forEditing(120.5, null))
        assertEquals("100000000", forEditing(100_000_000.0, null))
        // The amount was changed some other way, so the old calculation no longer explains it
        assertEquals("300", forEditing(300.0, "170+70+50"))
    }

    @Test fun symbolButtonsWorkAtTheCursor() {
        assertEquals("170+" to 4, insertSymbol("170", 3, '+'))
        assertEquals("170×" to 4, insertSymbol("170+", 4, '×'))
        assertEquals("10×−" to 4, insertSymbol("10×", 3, '−'))
        assertEquals("170−" to 4, insertSymbol("170+", 4, '−'))
        assertEquals("(120" to 1, insertSymbol("120", 0, '('))
        assertEquals("1+20" to 2, insertSymbol("120", 1, '+'))
    }
}
