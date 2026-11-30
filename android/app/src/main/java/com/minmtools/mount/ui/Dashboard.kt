package com.minmtools.mount.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minmtools.mount.R
import com.minmtools.mount.model.*
import java.math.BigInteger
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

internal data class Overview(val account: Account, val totals: Summary, val month: YearMonth, val recent: List<Movement>)
private enum class Page(val label: Int) {
    HOME(R.string.home), CHARTS(R.string.charts), SETTINGS(R.string.settings), HISTORY(R.string.all_movements)
}
private val locale = Locale.US
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
private val dateFormat = DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", locale)

@Composable
internal fun Dashboard(data: Overview, revision: Int, hideAmounts: Boolean,
    loadHistory: suspend () -> List<Movement>, onPrivacyChange: (Boolean) -> Unit, onAdd: (Boolean) -> Unit) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    BackHandler(page != Page.HOME) { page = Page.HOME }
    val money = remember(data.account.currency) { Money(Currency.getInstance(data.account.currency)) }
    val format = remember(money, hideAmounts) {
        { value: BigInteger -> if (hideAmounts) "••••" else money.format(value) }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface)
                NavigationBar(windowInsets = WindowInsets(0), containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(Page.HOME, Page.CHARTS, Page.SETTINGS).forEach { tab ->
                        NavigationBarItem(selected = page == tab || (tab == Page.HOME && page == Page.HISTORY),
                            onClick = { page = tab }, label = { Text(stringResource(tab.label)) }, icon = {
                                when (tab) {
                                    Page.CHARTS -> Icon(painterResource(R.drawable.ic_chart), null)
                                    Page.SETTINGS -> Icon(Icons.Default.Settings, null)
                                    else -> Icon(Icons.Default.Home, null)
                                }
                            }, colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary))
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(false) }, shape = RectangleShape, containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Default.Add, stringResource(R.string.new_movement))
            }
        }
    ) { padding ->
        val history by produceState<List<Movement>?>(null, page, revision) {
            if (page == Page.HISTORY) value = loadHistory()
        }
        key(page) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 92.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (page) {
                    Page.HOME -> {
                        item { BalanceHeader(data, format(data.totals.balance)) }
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TotalTile(stringResource(R.string.income_total), format(data.totals.income), true, Modifier.weight(1f)) { onAdd(true) }
                                TotalTile(stringResource(R.string.expense_total), format(data.totals.expenses), false, Modifier.weight(1f)) { onAdd(false) }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = { page = Page.HISTORY }) { Text(stringResource(R.string.show_all)) }
                            }
                        }
                        if (data.recent.isEmpty()) item { EmptyHistory() }
                        items(data.recent) { MovementCard(it, format, hideAmounts) }
                    }
                    Page.HISTORY -> {
                        item {
                            Row(Modifier.padding(start = 6.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ page = Page.HOME }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.go_back)) }
                                Text(stringResource(Page.HISTORY.label), style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        val entries = history
                        if (entries == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        else if (entries.isEmpty()) item { EmptyHistory() }
                        else items(entries) { MovementCard(it, format, hideAmounts) }
                    }
                    Page.CHARTS -> item { MonthlyChart(data, format, hideAmounts) }
                    Page.SETTINGS -> item {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            val uriHandler = LocalUriHandler.current
                            val website = stringResource(R.string.developer_site)
                            Text(stringResource(Page.SETTINGS.label), style = MaterialTheme.typography.headlineMedium)
                            Surface(shape = RectangleShape) {
                                Row(Modifier.fillMaxWidth().toggleable(hideAmounts, role = Role.Switch, onValueChange = onPrivacyChange)
                                    .padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.hide_amounts), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    Switch(hideAmounts, onCheckedChange = null)
                                }
                            }
                            HorizontalDivider()
                            TextButton(onClick = { uriHandler.openUri(website) }) {
                                Text(stringResource(R.string.developer))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceHeader(data: Overview, value: String) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            MountWordmark(Modifier.weight(1f))
            Text(data.month.format(monthFormat), style = MaterialTheme.typography.labelMedium)
        }
        HorizontalDivider(color = colors.onSurface)
        Surface(Modifier.fillMaxWidth(), color = colors.onSurface, contentColor = colors.surface) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.balance), style = MaterialTheme.typography.labelLarge)
                Amount(value, Modifier.fillMaxWidth(), 44, colors.surface)
                Text(stringResource(R.string.account_caption, data.account.name, data.account.currency),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Amount(value: String, modifier: Modifier, size: Int, color: Color, align: TextAlign = TextAlign.Start) {
    BasicText(value, modifier, style = MaterialTheme.typography.titleLarge.copy(color = color,
        fontSize = size.sp, textAlign = align, fontFeatureSettings = "tnum"),
        maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = size.sp))
}

@Composable
private fun Direction(income: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(34.dp).background(if (income) colors.primaryContainer else colors.background, RectangleShape),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(if (income) R.drawable.ic_income else R.drawable.ic_expense), null,
            Modifier.size(18.dp), tint = if (income) colors.primary else colors.onSurfaceVariant)
    }
}

@Composable
private fun TotalTile(label: String, value: String, income: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RectangleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Direction(income)
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Amount(value, Modifier.fillMaxWidth(), 24, MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun EmptyHistory() {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 18.dp), shape = RectangleShape) {
        Text(stringResource(R.string.empty_recent), Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MovementCard(entry: Movement, format: (BigInteger) -> String, hideAmounts: Boolean) {
    val income = entry.amount > 0
    val type = stringResource(if (income) R.string.income else R.string.expense)
    val amount = (if (income && !hideAmounts) "+" else "") + format(entry.amount.toBigInteger())
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.semantics(mergeDescendants = true) {}.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Direction(income)
            Column(Modifier.weight(1f)) {
                Text(entry.note.ifBlank { type }, style = MaterialTheme.typography.titleSmall)
                Text(dateFormat.format(Instant.ofEpochMilli(entry.recordedAt).atZone(ZoneId.systemDefault())),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.weight(0.8f)) {
                Amount(amount, Modifier.fillMaxWidth(), 16, if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    TextAlign.End)
            }
        }
    }
}

@Composable
private fun MonthlyChart(data: Overview, format: (BigInteger) -> String, hideAmounts: Boolean) {
    val totals = data.totals
    val max = totals.income.max(totals.expenses)
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Page.CHARTS.label), style = MaterialTheme.typography.headlineMedium)
        Surface(shape = RectangleShape) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(data.month.format(monthFormat), style = MaterialTheme.typography.titleMedium)
                for ((label, value) in listOf(R.string.income_total to totals.income, R.string.expense_total to totals.expenses)) {
                    Text("${stringResource(label)}   ${format(value)}", style = MaterialTheme.typography.bodyLarge)
                    if (!hideAmounts) {
                        val fraction = if (max.signum() == 0) 0f else (value.toDouble() / max.toDouble()).toFloat()
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(10.dp),
                            color = if (label == R.string.income_total) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
