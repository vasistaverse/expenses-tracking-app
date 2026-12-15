package app.expenseaudit.data

import androidx.room.withTransaction
import app.expenseaudit.core.AccountInfo
import app.expenseaudit.core.AccountKind
import app.expenseaudit.core.AuditEngine
import app.expenseaudit.core.AuditInput
import app.expenseaudit.core.Budget
import app.expenseaudit.core.Categoriser
import app.expenseaudit.core.CategoryRule
import app.expenseaudit.core.DefaultData
import app.expenseaudit.core.Direction
import app.expenseaudit.core.Finding
import app.expenseaudit.core.Fingerprint
import app.expenseaudit.core.ParsedRow
import app.expenseaudit.core.Txn
import app.expenseaudit.core.TxnSource
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class ImportSummary(val added: Int, val alreadyThere: Int)

class Repository(private val db: AppDatabase) {
    val accounts: Flow<List<AccountEntity>> = db.accounts().observeAll()
    val categories: Flow<List<CategoryEntity>> = db.categories().observeAll()
    val rules: Flow<List<RuleEntity>> = db.rules().observeAll()
    val budgets: Flow<List<BudgetEntity>> = db.budgets().observeAll()

    fun txnsForMonth(month: YearMonth): Flow<List<TxnEntity>> =
        db.txns().observeBetween(month.atDay(1), month.atEndOfMonth())

    /** First launch: default categories, keyword rules and a Cash account. */
    suspend fun ensureSeeded() {
        if (db.categories().count() > 0) return
        db.withTransaction {
            db.categories().insertAll(DefaultData.categories.map { CategoryEntity(name = it, isSpend = it !in DefaultData.nonSpendCategories) })
            val ids = db.categories().getAll().associate { it.name to it.id }
            db.rules().insertAll(DefaultData.keywords.flatMap { (cat, kws) ->
                val id = ids[cat] ?: return@flatMap emptyList()
                kws.map { RuleEntity(keyword = it, categoryId = id) }
            })
            db.accounts().insert(AccountEntity(name = "Cash", kind = AccountKind.CASH))
        }
    }

    private suspend fun categoriser() =
        Categoriser(db.rules().getAll().map { CategoryRule(it.keyword, it.categoryId, it.priority) })

    suspend fun addManual(accountId: Long, date: LocalDate, amountPaise: Long, direction: Direction, description: String, categoryId: Long?, note: String?) {
        val cat = categoryId ?: categoriser().categorise(description)
        db.txns().insert(
            TxnEntity(
                accountId = accountId, date = date, amountPaise = amountPaise, direction = direction,
                description = description.trim(), note = note?.takeIf { it.isNotBlank() }, categoryId = cat,
                categoryLocked = categoryId != null, source = TxnSource.MANUAL, fingerprint = "manual:" + UUID.randomUUID(),
            ),
        )
    }

    suspend fun importRows(accountId: Long, rows: List<ParsedRow>): ImportSummary {
        val c = categoriser()
        val fps = Fingerprint.forRows(accountId, rows)
        val entities = rows.mapIndexed { i, r ->
            TxnEntity(
                accountId = accountId, date = r.date, amountPaise = r.amountPaise, direction = r.direction,
                description = r.description, categoryId = c.categorise(r.description), source = TxnSource.CSV, fingerprint = fps[i],
            )
        }
        val added = db.withTransaction {
            val ids = db.txns().insertAll(entities)
            db.accounts().markImported(accountId, LocalDate.now())
            ids.count { it != -1L }
        }
        return ImportSummary(added, rows.size - added)
    }

    suspend fun setCategory(txnId: Long, categoryId: Long?) {
        val t = db.txns().get(txnId) ?: return
        db.txns().update(t.copy(categoryId = categoryId, categoryLocked = categoryId != null))
    }

    suspend fun deleteTxn(id: Long) = db.txns().delete(id)

    suspend fun addAccount(name: String, kind: AccountKind) { db.accounts().insert(AccountEntity(name = name.trim(), kind = kind)) }
    suspend fun deleteAccount(a: AccountEntity) = db.accounts().delete(a)
    suspend fun account(id: Long) = db.accounts().get(id)

    suspend fun addCategory(name: String, isSpend: Boolean) { db.categories().insert(CategoryEntity(name = name.trim(), isSpend = isSpend)) }

    suspend fun addRule(keyword: String, categoryId: Long) {
        db.rules().insert(RuleEntity(keyword = keyword.lowercase(), categoryId = categoryId))
        reapplyRules()
    }
    suspend fun deleteRule(id: Long) = db.rules().delete(id)

    /** Runs the rules again on every transaction whose category you haven't set by hand. Returns how many changed. */
    suspend fun reapplyRules(): Int {
        val c = categoriser()
        val changed = db.txns().getUnlocked().mapNotNull { t ->
            val cat = c.categorise(t.description)
            if (cat != t.categoryId) t.copy(categoryId = cat) else null
        }
        db.txns().updateAll(changed)
        return changed.size
    }

    suspend fun setBudget(categoryKey: Long, limitPaise: Long?) {
        if (limitPaise == null || limitPaise <= 0) db.budgets().delete(categoryKey)
        else db.budgets().upsert(BudgetEntity(categoryKey, limitPaise))
    }

    suspend fun runAudit(today: LocalDate = LocalDate.now()): List<Finding> {
        val txns = db.txns().getSince(today.minusMonths(4).withDayOfMonth(1)).map {
            Txn(it.id, it.accountId, it.date, it.amountPaise, it.direction, it.description, it.categoryId, it.source)
        }
        val cats = db.categories().getAll()
        return AuditEngine().run(
            AuditInput(
                today = today,
                txns = txns,
                budgets = db.budgets().getAll().map { Budget(it.categoryKey.takeIf { k -> k != 0L }, it.monthlyLimitPaise) },
                accounts = db.accounts().getAll().map { AccountInfo(it.id, it.name, it.kind, it.lastImportOn) },
                categoryNames = cats.associate { it.id to it.name },
                nonSpendCategoryIds = cats.filter { !it.isSpend }.map { it.id }.toSet(),
                feesCategoryId = cats.firstOrNull { it.name == "Fees & Charges" }?.id,
            ),
        )
    }

    suspend fun notYetNotified(findings: List<Finding>): List<Finding> {
        val seen = db.notified().keys().toSet()
        return findings.filter { it.key !in seen }
    }

    suspend fun markNotified(findings: List<Finding>) {
        val now = System.currentTimeMillis()
        db.notified().insertAll(findings.map { NotifiedEntity(it.key, now) })
        db.notified().deleteOlderThan(now - 180L * 24 * 60 * 60 * 1000)
    }
}
