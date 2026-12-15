package app.expenseaudit.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.expenseaudit.ExpenseApp
import app.expenseaudit.core.FindingType
import app.expenseaudit.core.Severity
import java.time.LocalTime

/** Runs the audit and notifies about anything new. Scheduled daily; also run after each import. */
class AuditWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as ExpenseApp).container.repository
        return try {
            repo.ensureSeeded()
            // The "nothing logged today" reminder only makes sense in the evening.
            val evening = LocalTime.now().hour >= 20
            val worth = repo.runAudit().filter {
                it.severity >= Severity.WARNING || (it.type == FindingType.NOTHING_LOGGED_TODAY && evening)
            }
            val shown = Notifier.show(applicationContext, repo.notYetNotified(worth))
            repo.markNotified(shown)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
