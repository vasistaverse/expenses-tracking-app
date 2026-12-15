package app.expenseaudit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY name") fun observeAll(): Flow<List<AccountEntity>>
    @Query("SELECT * FROM accounts") suspend fun getAll(): List<AccountEntity>
    @Query("SELECT * FROM accounts WHERE id = :id") suspend fun get(id: Long): AccountEntity?
    @Insert suspend fun insert(a: AccountEntity): Long
    @Delete suspend fun delete(a: AccountEntity)
    @Query("UPDATE accounts SET lastImportOn = :date WHERE id = :id") suspend fun markImported(id: Long, date: LocalDate)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name") fun observeAll(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories") suspend fun getAll(): List<CategoryEntity>
    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(c: List<CategoryEntity>): List<Long>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(c: CategoryEntity): Long
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<TxnEntity>>
    @Query("SELECT * FROM transactions WHERE date >= :from") suspend fun getSince(from: LocalDate): List<TxnEntity>
    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun get(id: Long): TxnEntity?
    @Query("SELECT * FROM transactions WHERE categoryLocked = 0") suspend fun getUnlocked(): List<TxnEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(t: List<TxnEntity>): List<Long>
    @Insert suspend fun insert(t: TxnEntity): Long
    @Update suspend fun update(t: TxnEntity)
    @Update suspend fun updateAll(t: List<TxnEntity>)
    @Query("DELETE FROM transactions WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM category_rules ORDER BY keyword") fun observeAll(): Flow<List<RuleEntity>>
    @Query("SELECT * FROM category_rules") suspend fun getAll(): List<RuleEntity>
    @Insert suspend fun insert(r: RuleEntity): Long
    @Insert suspend fun insertAll(r: List<RuleEntity>)
    @Query("DELETE FROM category_rules WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets") fun observeAll(): Flow<List<BudgetEntity>>
    @Query("SELECT * FROM budgets") suspend fun getAll(): List<BudgetEntity>
    @Upsert suspend fun upsert(b: BudgetEntity)
    @Query("DELETE FROM budgets WHERE categoryKey = :key") suspend fun delete(key: Long)
}

@Dao
interface NotifiedDao {
    @Query("SELECT `key` FROM notified_findings") suspend fun keys(): List<String>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(n: List<NotifiedEntity>)
    @Query("DELETE FROM notified_findings WHERE notifiedAt < :before") suspend fun deleteOlderThan(before: Long)
}
