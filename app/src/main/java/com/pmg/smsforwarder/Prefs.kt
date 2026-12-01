package com.pmg.smsforwarder

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("pmg", Context.MODE_PRIVATE)
    var url: String
        get() = sp.getString("url", "") ?: ""
        set(v) = sp.edit().putString("url", v.trim()).apply()
    var secret: String
        get() = sp.getString("secret", "") ?: ""
        set(v) = sp.edit().putString("secret", v.trim()).apply()
    var senders: String
        get() = sp.getString("senders", "bKash,NAGAD,16216,Rocket") ?: ""
        set(v) = sp.edit().putString("senders", v).apply()
    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) = sp.edit().putBoolean("enabled", v).apply()
    var last: String
        get() = sp.getString("last", "No SMS forwarded yet") ?: ""
        set(v) = sp.edit().putString("last", v).commit().let { }

    /** Last 30 events (newest first): every SMS the app sees, and what it did with it. */
    val log: String
        get() = sp.getString("log", "") ?: ""

    fun addLog(line: String) {
        synchronized(Prefs::class.java) {
            val old = (sp.getString("log", "") ?: "").split("\n").filter { it.isNotEmpty() }
            val all = (listOf("${now()}  $line") + old).take(30)
            sp.edit().putString("log", all.joinToString("\n")).commit()
        }
    }

    fun clearLog() {
        sp.edit().remove("log").commit()
    }

    companion object {
        fun now(): String = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US).format(Date())
    }
}
