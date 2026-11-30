package com.minmtools.mount.model

import java.math.BigInteger

data class Account(val name: String, val currency: String, val opening: Long)
data class Movement(val amount: Long, val recordedAt: Long, val note: String)

class Summary(opening: Long) {
    var balance = opening.toBigInteger()
        private set
    var income = BigInteger.ZERO
        private set
    var expenses = BigInteger.ZERO
        private set

    fun include(amount: Long, inMonth: Boolean) {
        val value = amount.toBigInteger()
        balance += value
        if (inMonth) {
            if (amount > 0) income += value else expenses -= value
        }
    }
}
