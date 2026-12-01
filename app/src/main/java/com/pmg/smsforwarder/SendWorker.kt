package com.pmg.smsforwarder

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Retry path only: used when the instant send from SmsReceiver failed because of network/server trouble. */
class SendWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val p = Prefs(applicationContext)
        val from = inputData.getString("from") ?: return Result.failure()
        val msg = inputData.getString("message") ?: return Result.failure()
        val code = Http.post(p.url, p.secret, from, msg)
        p.last = "${Prefs.now()}  ($from) -> HTTP $code (retry)"
        p.addLog("retry send ($from) -> HTTP $code")
        return when {
            code in 200..299 -> Result.success()
            code == -1 || code == 401 || code == 403 -> Result.failure() // config problem, don't loop
            else -> Result.retry()                                      // network/server error, retry later
        }
    }
}
