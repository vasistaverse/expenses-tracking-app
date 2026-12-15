package app.expenseaudit.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.expenseaudit.security.DbKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [AccountEntity::class, CategoryEntity::class, TxnEntity::class, RuleEntity::class, BudgetEntity::class, NotifiedEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accounts(): AccountDao
    abstract fun categories(): CategoryDao
    abstract fun txns(): TxnDao
    abstract fun rules(): RuleDao
    abstract fun budgets(): BudgetDao
    abstract fun notified(): NotifiedDao

    companion object {
        /** Opens the encrypted database. The passphrase is random and wrapped by a Keystore key. */
        fun open(context: Context): AppDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = DbKeyManager(context).passphrase()
            return Room.databaseBuilder(context, AppDatabase::class.java, "expenses.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }
    }
}
