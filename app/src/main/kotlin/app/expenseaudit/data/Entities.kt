package app.expenseaudit.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.expenseaudit.core.AccountKind
import app.expenseaudit.core.Direction
import app.expenseaudit.core.TxnSource
import java.time.LocalDate

/** A bank account, card, wallet or cash pocket, by a name you choose. No account or card numbers are stored. */
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: AccountKind,
    val lastImportOn: LocalDate? = null,
)

@Entity(tableName = "categories", indices = [Index(value = ["name"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** False for transfers, investments, card bill payments and income, which aren't spending. */
    val isSpend: Boolean = true,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index(value = ["fingerprint"], unique = true), Index("date"), Index("accountId"), Index("categoryId")],
)
data class TxnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val date: LocalDate,
    val amountPaise: Long,
    val direction: Direction,
    val description: String,
    val note: String? = null,
    val categoryId: Long? = null,
    /** True once you set the category by hand, so rules never change it again. */
    val categoryLocked: Boolean = false,
    val source: TxnSource,
    /** Imported rows: a hash of the row, so re-importing a statement adds nothing. Manual rows: a random id. */
    val fingerprint: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "category_rules",
    foreignKeys = [ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoryId")],
)
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    val categoryId: Long,
    val priority: Int = 0,
)

/** Monthly limit. [categoryKey] is a category id, or 0 for all spending together. */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val categoryKey: Long,
    val monthlyLimitPaise: Long,
)

/** Audit findings already shown as a notification, so each issue alerts you once. */
@Entity(tableName = "notified_findings")
data class NotifiedEntity(
    @PrimaryKey val key: String,
    val notifiedAt: Long,
)
