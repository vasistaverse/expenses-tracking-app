package app.expenseaudit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.expenseaudit.ui.AppViewModel
import app.expenseaudit.ui.SectionTitle
import app.expenseaudit.ui.severityColor

@Composable
fun AuditScreen(vm: AppViewModel) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Audit", Modifier.weight(1f))
                Button(onClick = { vm.refreshAudit() }) { Text("Run now") }
            }
            Text(
                "Checks the last 30 days for large spends, double entries and charges, this month's budgets and unusual " +
                    "category spending, and whether each bank or card statement is up to date. It also runs every evening.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (findings.isEmpty()) item { Text("Nothing to check right now.") }
        items(findings, key = { it.key }) { f ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(f.title, color = severityColor(f.severity), style = MaterialTheme.typography.titleSmall)
                    Text(f.detail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
