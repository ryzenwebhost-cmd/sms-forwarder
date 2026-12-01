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

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val from = parts.firstOrNull()?.originatingAddress ?: return
        val body = parts.joinToString("") { it.messageBody ?: "" }

        val p = Prefs(ctx)
        if (!p.enabled || p.url.isBlank()) return

        // Forward ONLY messages from the payment senders you list. Everything else (OTPs, personal SMS) is ignored.
        val allowed = p.senders.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (allowed.none { from.lowercase().contains(it) }) return

        val req = OneTimeWorkRequestBuilder<SendWorker>()
            .setInputData(workDataOf("from" to from, "message" to body))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx)
            .enqueueUniqueWork("sms-" + (from + body).hashCode(), ExistingWorkPolicy.KEEP, req)
    }
}
