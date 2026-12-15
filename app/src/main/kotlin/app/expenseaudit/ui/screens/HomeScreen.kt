package app.expenseaudit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.expenseaudit.core.Amounts
import app.expenseaudit.core.Direction
import app.expenseaudit.core.Severity
import app.expenseaudit.ui.AppViewModel
import app.expenseaudit.ui.SectionTitle
import app.expenseaudit.ui.creditColor
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class CategoryRow(val name: String, val spent: Long, val limit: Long?)

@Composable
fun HomeScreen(vm: AppViewModel, onOpenAudit: () -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txns by vm.monthTxns.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()

    val spendIds = remember(categories) { categories.filter { it.isSpend }.map { it.id }.toSet() }
    val names = remember(categories) { categories.associate { it.id to it.name } }
    val spends = txns.filter { it.direction == Direction.DEBIT && (it.categoryId == null || it.categoryId in spendIds) }
    val totalSpent = spends.sumOf { it.amountPaise }
    val received = txns.filter { it.direction == Direction.CREDIT }.sumOf { it.amountPaise }
    val overall = budgets.firstOrNull { it.categoryKey == 0L }?.monthlyLimitPaise
    val rows = spends.groupBy { it.categoryId }.map { (cat, list) ->
        CategoryRow(cat?.let { names[it] } ?: "No category", list.sumOf { it.amountPaise }, budgets.firstOrNull { it.categoryKey == cat }?.monthlyLimitPaise)
    }.sortedByDescending { it.spent }
    val important = findings.count { it.severity >= Severity.WARNING }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.shiftMonth(-1) }) { Text("‹") }
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.shiftMonth(1) }) { Text("›") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Spent", style = MaterialTheme.typography.labelLarge)
                    Text(Amounts.format(totalSpent, showPaise = false), style = MaterialTheme.typography.headlineMedium)
                    overall?.let { limit ->
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { (totalSpent.toFloat() / limit).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text("of ${Amounts.format(limit, showPaise = false)} budget", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Received ${Amounts.format(received, showPaise = false)}", color = creditColor)
                }
            }
        }
        if (important > 0) item {
            Card(onClick = onOpenAudit, modifier = Modifier.fillMaxWidth()) {
                Text("$important things to check in Audit", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            }
        }
        item { SectionTitle("By category") }
        if (rows.isEmpty()) item { Text("No spends this month yet. Add one or import a statement.") }
        items(rows) { r ->
            Column {
                Row {
                    Text(r.name, modifier = Modifier.weight(1f))
                    Text(Amounts.format(r.spent, showPaise = false))
                }
                r.limit?.let { limit ->
                    val over = r.spent > limit
                    LinearProgressIndicator(
                        progress = { (r.spent.toFloat() / limit).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
