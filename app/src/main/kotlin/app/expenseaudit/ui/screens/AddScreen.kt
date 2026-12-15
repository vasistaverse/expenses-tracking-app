package app.expenseaudit.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.expenseaudit.core.AccountKind
import app.expenseaudit.core.Amounts
import app.expenseaudit.core.ColumnMapping
import app.expenseaudit.core.Dates
import app.expenseaudit.core.Direction
import app.expenseaudit.ui.AppViewModel
import app.expenseaudit.ui.ChoiceField
import app.expenseaudit.ui.ImportUi
import app.expenseaudit.ui.SectionTitle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val entryDate = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun AddScreen(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Add expense") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Import CSV") })
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) ManualEntry(vm) else ImportFlow(vm)
        }
    }
}

@Composable
private fun ManualEntry(vm: AppViewModel) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().format(entryDate)) }
    var direction by rememberSaveable { mutableStateOf(Direction.DEBIT) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(accounts) { if (accountId == null || accounts.none { it.id == accountId }) accountId = accounts.firstOrNull()?.id }

    val paise = Amounts.rupeesToPaise(amount)
    val date = Dates.parse(dateText)
    val valid = paise != null && date != null && description.isNotBlank() && accountId != null

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = direction == Direction.DEBIT, onClick = { direction = Direction.DEBIT }, label = { Text("Spent") })
        FilterChip(selected = direction == Direction.CREDIT, onClick = { direction = Direction.CREDIT }, label = { Text("Received") })
    }
    OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
        isError = amount.isNotEmpty() && paise == null)
    OutlinedTextField(description, { description = it }, label = { Text("What was it for?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(dateText, { dateText = it }, label = { Text("Date (dd/mm/yyyy)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        isError = date == null)
    ChoiceField("Paid from", accounts.map { it.name to it.id as Long? }, accountId, { accountId = it }, Modifier.fillMaxWidth())
    ChoiceField("Category", listOf<Pair<String, Long?>>("Pick from rules" to null) + categories.map { it.name to it.id }, categoryId, { categoryId = it }, Modifier.fillMaxWidth())
    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
    Button(enabled = valid, onClick = {
        vm.addManual(accountId!!, date!!, paise!!, direction, description, categoryId, note)
        amount = ""; description = ""; note = ""; categoryId = null
    }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
}

@Composable
private fun ImportFlow(vm: AppViewModel) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val state by vm.importUi.collectAsStateWithLifecycle()
    val importable = accounts.filter { it.kind == AccountKind.BANK || it.kind == AccountKind.CREDIT_CARD }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(importable) { if (accountId == null || importable.none { it.id == accountId }) accountId = importable.firstOrNull()?.id }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val id = accountId
        if (uri != null && id != null) vm.startImport(uri, id)
    }

    when (val s = state) {
        ImportUi.Idle, is ImportUi.Failed -> {
            Text("Download your statement as CSV from your bank's or card's website or app, then pick it here. " +
                "The file is read on this phone only. Importing the same statement twice adds nothing new.",
                style = MaterialTheme.typography.bodyMedium)
            if (importable.isEmpty()) {
                Text("Add your bank account or credit card in Setup first.", color = MaterialTheme.colorScheme.error)
            } else {
                ChoiceField("Account", importable.map { it.name to it.id as Long? }, accountId, { accountId = it }, Modifier.fillMaxWidth())
                Button(onClick = { picker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) },
                    enabled = accountId != null, modifier = Modifier.fillMaxWidth()) { Text("Pick CSV file") }
            }
            if (s is ImportUi.Failed) Text(s.message, color = MaterialTheme.colorScheme.error)
        }
        ImportUi.Reading -> CircularProgressIndicator()
        is ImportUi.Preview -> ImportPreview(vm, s)
        is ImportUi.Done -> {
            SectionTitle("Import finished")
            Text("Added ${s.added} transactions.")
            if (s.alreadyThere > 0) Text("${s.alreadyThere} were already in the app and were skipped.")
            if (s.unreadable > 0) Text("${s.unreadable} rows couldn't be read and were left out.")
            Button(onClick = vm::resetImport, modifier = Modifier.fillMaxWidth()) { Text("Import another") }
        }
    }
}

@Composable
private fun ImportPreview(vm: AppViewModel, s: ImportUi.Preview) {
    val m = s.mapping
    if (m == null) {
        Text("I couldn't recognise this file's columns. Pick them below.", color = MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = { vm.updateMapping(ColumnMapping(0, 0, 1, amount = 2, singleAmountSign = s.sign)) }) { Text("Choose columns") }
        OutlinedButton(onClick = vm::resetImport) { Text("Cancel") }
        return
    }
    val header = s.table.getOrNull(m.headerRow).orEmpty()
    val cols: List<Pair<String, Int?>> = listOf<Pair<String, Int?>>("None" to null) +
        header.indices.map { i -> (header[i].ifBlank { "Column ${i + 1}" }) to i }
    val headerChoices = s.table.take(40).indices.map { i -> "Row ${i + 1}: " + s.table[i].take(3).joinToString(" | ") to i }

    SectionTitle("Check the columns")
    ChoiceField("Header row", headerChoices, m.headerRow, { vm.updateMapping(m.copy(headerRow = it)) }, Modifier.fillMaxWidth())
    ChoiceField("Date", cols, m.date, { it?.let { c -> vm.updateMapping(m.copy(date = c)) } }, Modifier.fillMaxWidth())
    ChoiceField("Description", cols, m.description, { it?.let { c -> vm.updateMapping(m.copy(description = c)) } }, Modifier.fillMaxWidth())
    ChoiceField("Withdrawal / debit", cols, m.debit, { vm.updateMapping(m.copy(debit = it, amount = if (it != null) null else m.amount)) }, Modifier.fillMaxWidth())
    ChoiceField("Deposit / credit", cols, m.credit, { vm.updateMapping(m.copy(credit = it, amount = if (it != null) null else m.amount)) }, Modifier.fillMaxWidth())
    if (m.debit == null && m.credit == null) {
        ChoiceField("Amount", cols, m.amount, { vm.updateMapping(m.copy(amount = it)) }, Modifier.fillMaxWidth())
        ChoiceField("Dr/Cr column", cols, m.drCr, { vm.updateMapping(m.copy(drCr = it)) }, Modifier.fillMaxWidth())
    }

    val r = s.result
    if (r == null) {
        Text("Those columns don't work for this file.", color = MaterialTheme.colorScheme.error)
    } else {
        val out = r.rows.filter { it.direction == Direction.DEBIT }.sumOf { it.amountPaise }
        val inn = r.rows.filter { it.direction == Direction.CREDIT }.sumOf { it.amountPaise }
        SectionTitle("${r.rows.size} transactions found")
        Text("Out ${Amounts.format(out)} · In ${Amounts.format(inn)}")
        if (r.errors.isNotEmpty()) {
            Text("${r.errors.size} rows couldn't be read, for example line ${r.errors.first().line}: ${r.errors.first().reason}",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        r.rows.take(5).forEach { row ->
            Row {
                Text("${row.date}  ${row.description}", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall)
                Text((if (row.direction == Direction.DEBIT) "-" else "+") + Amounts.format(row.amountPaise), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = vm::resetImport) { Text("Cancel") }
        Button(onClick = vm::confirmImport, enabled = (r?.rows?.isNotEmpty() == true)) { Text("Import") }
    }
}
