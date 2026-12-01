package com.pmg.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val p = Prefs(ctx)

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts == null || parts.isEmpty()) { p.addLog("SMS broadcast received but no message data"); return }
        val from = parts.firstOrNull()?.originatingAddress
        if (from == null) { p.addLog("SMS received but sender is empty"); return }
        val body = parts.joinToString("") { it.messageBody ?: "" }
        p.addLog("SMS received from '$from' (${body.length} chars)")

        if (!p.enabled) { p.addLog("  -> skipped: forwarding is disabled"); return }
        if (p.url.isBlank()) { p.addLog("  -> skipped: webhook URL is empty"); return }

        // Forward ONLY messages from the payment senders you list. Everything else (OTPs, personal SMS) is ignored.
        val allowed = p.senders.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (allowed.none { from.lowercase().contains(it) }) {
            p.addLog("  -> ignored: '$from' is not in the sender list")
            return
        }

        // Send right now (no waiting for WorkManager). goAsync keeps the process alive while we post.
        val pending = goAsync()
        val appCtx = ctx.applicationContext
        thread {
            try {
                val code = Http.post(p.url, p.secret, from, body, 8000)
                p.last = "${Prefs.now()}  ($from) -> HTTP $code"
                p.addLog("  -> sent to server: HTTP $code")
                val configProblem = code == -1 || code == 401 || code == 403
                if (code !in 200..299 && !configProblem) enqueueRetry(appCtx, from, body)
            } catch (e: Exception) {
                p.addLog("  -> error: ${e.javaClass.simpleName}")
                enqueueRetry(appCtx, from, body)
            } finally {
                pending.finish()
            }
        }
    }

    private fun enqueueRetry(ctx: Context, from: String, body: String) {
        val req = OneTimeWorkRequestBuilder<SendWorker>()
            .setInputData(workDataOf("from" to from, "message" to body))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx)
            .enqueueUniqueWork("sms-" + (from + body).hashCode(), ExistingWorkPolicy.KEEP, req)
        Prefs(ctx).addLog("  -> queued for retry")
    }
}
