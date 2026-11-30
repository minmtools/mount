package com.minmtools.mount

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minmtools.mount.model.Money
import java.util.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PesoPrecisionTest {
    @Test fun preservesCentavosOnAndroid() {
        val pesos = Money(Currency.getInstance("COP"))
        assertEquals(1250L, pesos.parse("12,50"))
        assertTrue(pesos.format(1250.toBigInteger()).contains("12.50"))
    }
}
