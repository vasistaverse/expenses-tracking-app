package app.expenseaudit.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.expenseaudit.core.Amounts
import app.expenseaudit.core.Direction
import app.expenseaudit.data.TxnEntity
import app.expenseaudit.ui.AppViewModel
import app.expenseaudit.ui.creditColor
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@Composable
fun ActivityScreen(vm: AppViewModel) {
    val txns by vm.monthTxns.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<TxnEntity?>(null) }
    val names = categories.associate { it.id to it.name }
    val accountNames = accounts.associate { it.id to it.name }
    val shown = if (query.isBlank()) txns else txns.filter { it.description.contains(query, ignoreCase = true) || (it.note ?: "").contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.shiftMonth(-1) }) { Text("‹") }
            Text(month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)), modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.shiftMonth(1) }) { Text("›") }
        }
        OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth().clickable { editing = t }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.description, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${t.date.format(dayFormat)} · ${t.categoryId?.let { names[it] } ?: "No category"} · ${accountNames[t.accountId] ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val sign = if (t.direction == Direction.DEBIT) "-" else "+"
                    Text(sign + Amounts.format(t.amountPaise), color = if (t.direction == Direction.CREDIT) creditColor else MaterialTheme.colorScheme.onSurface)
                }
                HorizontalDivider()
            }
        }
    }

    editing?.let { t ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(Amounts.format(t.amountPaise)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(t.description, style = MaterialTheme.typography.bodySmall)
                    t.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Text("Category", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                    (listOf<Pair<String, Long?>>("No category" to null) + categories.map { it.name to it.id }).forEach { (name, id) ->
                        Text(
                            (if (t.categoryId == id) "● " else "○ ") + name,
                            modifier = Modifier.fillMaxWidth().clickable { vm.setCategory(t.id, id); editing = null }.padding(vertical = 6.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { vm.deleteTxn(t.id); editing = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        )
    }
}
