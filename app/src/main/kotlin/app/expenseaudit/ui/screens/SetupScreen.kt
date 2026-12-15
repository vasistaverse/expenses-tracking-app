package app.expenseaudit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.expenseaudit.core.AccountKind
import app.expenseaudit.core.Amounts
import app.expenseaudit.data.AccountEntity
import app.expenseaudit.ui.AppViewModel
import app.expenseaudit.ui.ChoiceField
import app.expenseaudit.ui.SectionTitle

private val kindNames = listOf(
    "Bank account" to AccountKind.BANK, "Credit card" to AccountKind.CREDIT_CARD,
    "Wallet" to AccountKind.WALLET, "Cash" to AccountKind.CASH,
)

@Composable
fun SetupScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Accounts(vm)
        HorizontalDivider()
        Budgets(vm)
        HorizontalDivider()
        Rules(vm)
        HorizontalDivider()
        Categories(vm)
    }
}

@Composable
private fun Accounts(vm: AppViewModel) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(AccountKind.BANK) }
    var confirmDelete by remember { mutableStateOf<AccountEntity?>(null) }

    SectionTitle("Accounts")
    Text("Use a name you'll recognise, like \"HDFC Savings\". Don't enter account or card numbers.", style = MaterialTheme.typography.bodySmall)
    accounts.forEach { a ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.name)
                Text(kindNames.first { it.second == a.kind }.first + (a.lastImportOn?.let { " · last import $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { confirmDelete = a }) { Text("Remove") }
        }
    }
    confirmDelete?.let { a ->
        Text("Removing ${a.name} also deletes all its transactions.", color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { confirmDelete = null }) { Text("Keep it") }
            Button(onClick = { vm.deleteAccount(a); confirmDelete = null }) { Text("Remove ${a.name}") }
        }
    }
    OutlinedTextField(name, { name = it }, label = { Text("New account name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ChoiceField("Type", kindNames, kind, { kind = it }, Modifier.fillMaxWidth())
    Button(enabled = name.isNotBlank(), onClick = { vm.addAccount(name, kind); name = "" }) { Text("Add account") }
}

@Composable
private fun Budgets(vm: AppViewModel) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    var categoryKey by rememberSaveable { mutableStateOf(0L) }
    var amount by rememberSaveable { mutableStateOf("") }
    val names = mapOf(0L to "All spending") + categories.associate { it.id to it.name }

    SectionTitle("Monthly budgets")
    Text("You'll get an alert at 80% and when a budget is passed.", style = MaterialTheme.typography.bodySmall)
    budgets.sortedBy { names[it.categoryKey] }.forEach { b ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(names[b.categoryKey] ?: "Removed category", Modifier.weight(1f))
            Text(Amounts.format(b.monthlyLimitPaise, showPaise = false))
            TextButton(onClick = { vm.setBudget(b.categoryKey, null) }) { Text("Remove") }
        }
    }
    ChoiceField("For", listOf("All spending" to 0L) + categories.filter { it.isSpend }.map { it.name to it.id }, categoryKey, { categoryKey = it }, Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(amount, { amount = it }, label = { Text("Limit (₹)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        Button(enabled = Amounts.rupeesToPaise(amount) != null, onClick = {
            vm.setBudget(categoryKey, Amounts.rupeesToPaise(amount)); amount = ""
        }, modifier = Modifier.padding(start = 8.dp)) { Text("Set") }
    }
}

@Composable
private fun Rules(vm: AppViewModel) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var keyword by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val names = categories.associate { it.id to it.name }

    SectionTitle("Category rules")
    Text("A rule matches the start of a word in the description. End a keyword with a space to match the exact word only.",
        style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(keyword, { keyword = it }, label = { Text("Keyword, like swiggy") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    ChoiceField("Category", categories.map { it.name to it.id as Long? }, categoryId, { categoryId = it }, Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = keyword.isNotBlank() && categoryId != null, onClick = { vm.addRule(keyword, categoryId!!); keyword = "" }) { Text("Add rule") }
        OutlinedButton(onClick = vm::reapplyRules) { Text("Re-apply rules") }
    }
    val list = rules.sortedBy { names[it.categoryId] }.let { if (showAll) it else it.take(15) }
    list.forEach { r ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("\"${r.keyword}\"", Modifier.width(140.dp))
            Text(names[r.categoryId] ?: "", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { vm.deleteRule(r.id) }) { Text("Remove") }
        }
    }
    if (rules.size > 15) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer" else "Show all ${rules.size} rules") }
}

@Composable
private fun Categories(vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var isSpend by rememberSaveable { mutableStateOf(true) }
    SectionTitle("Add a category")
    OutlinedTextField(name, { name = it }, label = { Text("Category name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = isSpend, onCheckedChange = { isSpend = it })
        Text("Counts as spending")
    }
    Button(enabled = name.isNotBlank(), onClick = { vm.addCategory(name, isSpend); name = "" }) { Text("Add category") }
}
