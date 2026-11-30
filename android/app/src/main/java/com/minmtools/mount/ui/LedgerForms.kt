package com.minmtools.mount.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.minmtools.mount.R
import com.minmtools.mount.model.Account
import com.minmtools.mount.model.Money
import com.minmtools.mount.model.Movement
import java.util.Currency

@Composable
private fun Form(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MountWordmark()
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface)
            Text(title, style = MaterialTheme.typography.headlineMedium)
            content()
        }
    }
}

@Composable
private fun AmountField(value: String, label: String, error: Int?, onChange: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= 30) onChange(it) }, Modifier.fillMaxWidth(),
        label = { Text(label) }, placeholder = { Text(stringResource(R.string.amount_hint)) },
        singleLine = true, isError = error != null,
        supportingText = error?.let { { Text(stringResource(it)) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
internal fun AccountSetup(onCreate: (Account) -> Unit) {
    val defaultName = stringResource(R.string.cash)
    var name by rememberSaveable { mutableStateOf(defaultName) }
    var currency by rememberSaveable { mutableStateOf("COP") }
    var opening by rememberSaveable { mutableStateOf("") }
    var invalidName by rememberSaveable { mutableStateOf(false) }
    var invalidAmount by rememberSaveable { mutableStateOf(false) }
    Form(stringResource(R.string.setup_title)) {
        OutlinedTextField(name, { if (it.length <= 80) name = it; invalidName = false },
            Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.account_name)) }, singleLine = true,
            isError = invalidName, supportingText = if (invalidName) {{ Text(stringResource(R.string.missing_name)) }} else null)
        Text(stringResource(R.string.currency), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("COP", "USD", "EUR").forEach {
                FilterChip(selected = it == currency, onClick = { currency = it }, label = { Text(it) })
            }
        }
        AmountField(opening, stringResource(R.string.opening), if (invalidAmount) R.string.invalid_amount else null) {
            opening = it
            invalidAmount = false
        }
        Button(onClick = {
            val initial = Money(Currency.getInstance(currency)).parse(opening.ifBlank { "0" })
            invalidName = name.isBlank()
            invalidAmount = initial == null
            if (!invalidName && initial != null) onCreate(Account(name.trim(), currency, initial))
        }, shape = RectangleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(stringResource(R.string.create_account)) }
    }
}

@Composable
internal fun QuickAdd(account: Account, startWithIncome: Boolean, onSave: (Movement) -> Unit) {
    var income by rememberSaveable { mutableStateOf(startWithIncome) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    Form(stringResource(R.string.new_movement)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!income, { income = false }, { Text(stringResource(R.string.expense)) })
            FilterChip(income, { income = true }, { Text(stringResource(R.string.income)) })
        }
        AmountField(amount, stringResource(R.string.amount_label, account.currency), error) {
            amount = it
            error = null
        }
        OutlinedTextField(note, { if (it.length <= 160) note = it }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.note)) }, singleLine = true)
        Button(onClick = {
            val minor = Money(Currency.getInstance(account.currency)).parse(amount)
            when {
                minor == null -> error = R.string.invalid_amount
                minor <= 0 -> error = R.string.positive_amount
                else -> onSave(Movement(if (income) minor else -minor, System.currentTimeMillis(), note.trim()))
            }
        }, shape = RectangleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(stringResource(R.string.save)) }
    }
}
