package com.minmtools.mount

import com.minmtools.mount.model.Money
import com.minmtools.mount.model.Summary
import java.util.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerTest {
    private val money = Money(Currency.getInstance("COP"))

    @Test fun parsesAmountsWithoutRounding() {
        assertEquals(1800050L, money.parse("18.000,50"))
        assertEquals(1800050L, money.parse("18,000.50"))
        assertEquals(1200100L, money.parse("12,001"))
        assertEquals(-50L, money.parse("-0,50"))
        assertEquals(125L, money.parse("1.25"))
        assertEquals(100000L, money.parse("1.000"))
        for (text in listOf("12,34.56", "12.3456", "1.00.000", "1e3", "", "999999999999999999999")) {
            assertNull(money.parse(text))
        }
    }

    @Test fun separatesOpeningBalanceAndPastActivityFromMonthlyFlow() {
        val summary = Summary(-500)
        summary.include(100, false)
        summary.include(20, true)
        summary.include(-200, true)
        assertEquals((-580).toBigInteger(), summary.balance)
        assertEquals(20.toBigInteger(), summary.income)
        assertEquals(200.toBigInteger(), summary.expenses)
    }

    @Test fun balanceCanExceedLargestIndividualMovement() {
        val summary = Summary(Long.MAX_VALUE)
        summary.include(1, true)
        assertEquals(Long.MAX_VALUE.toBigInteger() + 1.toBigInteger(), summary.balance)
    }
}
