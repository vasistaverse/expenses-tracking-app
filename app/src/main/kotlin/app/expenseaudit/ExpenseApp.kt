package app.expenseaudit

import android.app.Application
import android.content.Context
import app.expenseaudit.data.AppDatabase
import app.expenseaudit.data.Repository
import app.expenseaudit.importer.CsvImporter
import app.expenseaudit.work.Notifier
import app.expenseaudit.work.WorkScheduler

/** Holds the app's single database and helpers. Small enough that no DI framework is needed. */
class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.open(context) }
    val repository: Repository by lazy { Repository(database) }
    val csvImporter = CsvImporter(context)
}

class ExpenseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.createChannels(this)
        WorkScheduler.scheduleDailyAudit(this)
    }
}
