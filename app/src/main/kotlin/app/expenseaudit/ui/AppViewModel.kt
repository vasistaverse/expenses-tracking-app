package app.expenseaudit.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.expenseaudit.ExpenseApp
import app.expenseaudit.core.AccountKind
import app.expenseaudit.core.ColumnMapping
import app.expenseaudit.core.Direction
import app.expenseaudit.core.Finding
import app.expenseaudit.core.ParseResult
import app.expenseaudit.core.SingleAmountSign
import app.expenseaudit.core.StatementParser
import app.expenseaudit.data.AccountEntity
import app.expenseaudit.data.BudgetEntity
import app.expenseaudit.data.CategoryEntity
import app.expenseaudit.data.RuleEntity
import app.expenseaudit.data.TxnEntity
import app.expenseaudit.work.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

sealed interface ImportUi {
    data object Idle : ImportUi
    data object Reading : ImportUi
    data class Preview(
        val accountId: Long,
        val table: List<List<String>>,
        val mapping: ColumnMapping?,
        val result: ParseResult?,
        val sign: SingleAmountSign,
    ) : ImportUi
    data class Done(val added: Int, val alreadyThere: Int, val unreadable: Int) : ImportUi
    data class Failed(val message: String) : ImportUi
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as ExpenseApp).container
    private val repo = container.repository

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val month = MutableStateFlow(YearMonth.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthTxns: StateFlow<List<TxnEntity>> = month.flatMapLatest { repo.txnsForMonth(it) }.state(emptyList())
    val accounts: StateFlow<List<AccountEntity>> = repo.accounts.state(emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repo.categories.state(emptyList())
    val rules: StateFlow<List<RuleEntity>> = repo.rules.state(emptyList())
    val budgets: StateFlow<List<BudgetEntity>> = repo.budgets.state(emptyList())

    private val _findings = MutableStateFlow<List<Finding>>(emptyList())
    val findings: StateFlow<List<Finding>> = _findings.asStateFlow()

    private val _import = MutableStateFlow<ImportUi>(ImportUi.Idle)
    val importUi: StateFlow<ImportUi> = _import.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            refreshAudit()
        }
    }

    fun shiftMonth(by: Long) { month.value = month.value.plusMonths(by) }

    fun refreshAudit() {
        viewModelScope.launch { _findings.value = repo.runAudit() }
    }

    fun addManual(accountId: Long, date: LocalDate, amountPaise: Long, direction: Direction, description: String, categoryId: Long?, note: String?) {
        viewModelScope.launch {
            repo.addManual(accountId, date, amountPaise, direction, description, categoryId, note)
            _message.value = "Saved"
            refreshAudit()
        }
    }

    fun setCategory(txnId: Long, categoryId: Long?) = launchThenAudit { repo.setCategory(txnId, categoryId) }
    fun deleteTxn(id: Long) = launchThenAudit { repo.deleteTxn(id); _message.value = "Deleted" }
    fun addAccount(name: String, kind: AccountKind) = launchThenAudit { repo.addAccount(name, kind) }
    fun deleteAccount(a: AccountEntity) = launchThenAudit { repo.deleteAccount(a) }
    fun addCategory(name: String, isSpend: Boolean) = launchThenAudit { repo.addCategory(name, isSpend) }
    fun addRule(keyword: String, categoryId: Long) = launchThenAudit { repo.addRule(keyword, categoryId) }
    fun deleteRule(id: Long) = launchThenAudit { repo.deleteRule(id) }
    fun setBudget(categoryKey: Long, paise: Long?) = launchThenAudit { repo.setBudget(categoryKey, paise) }
    fun reapplyRules() = launchThenAudit { _message.value = "Updated ${repo.reapplyRules()} transactions" }

    private fun launchThenAudit(block: suspend () -> Unit) {
        viewModelScope.launch { block(); refreshAudit() }
    }

    fun startImport(uri: Uri, accountId: Long) {
        viewModelScope.launch {
            _import.value = ImportUi.Reading
            _import.value = runCatching {
                val account = repo.account(accountId) ?: error("Pick an account first")
                val sign = if (account.kind == AccountKind.CREDIT_CARD) SingleAmountSign.POSITIVE_IS_DEBIT else SingleAmountSign.NEGATIVE_IS_DEBIT
                val table = withContext(Dispatchers.IO) { container.csvImporter.readTable(uri) }
                val mapping = StatementParser.detect(table, sign)
                ImportUi.Preview(accountId, table, mapping, mapping?.let { StatementParser.parse(table, it) }, sign)
            }.getOrElse { ImportUi.Failed(it.message ?: "Couldn't read that file") }
        }
    }

    fun updateMapping(m: ColumnMapping) {
        val p = _import.value as? ImportUi.Preview ?: return
        _import.value = p.copy(mapping = m, result = runCatching { StatementParser.parse(p.table, m) }.getOrNull())
    }

    fun confirmImport() {
        val p = _import.value as? ImportUi.Preview ?: return
        val result = p.result ?: return
        viewModelScope.launch {
            val s = repo.importRows(p.accountId, result.rows)
            _import.value = ImportUi.Done(s.added, s.alreadyThere, result.errors.size)
            refreshAudit()
            WorkScheduler.runAuditNow(getApplication())
        }
    }

    fun resetImport() { _import.value = ImportUi.Idle }
}
