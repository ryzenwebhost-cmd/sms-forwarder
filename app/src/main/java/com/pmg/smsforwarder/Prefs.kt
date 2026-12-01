package com.pmg.smsforwarder

import android.content.Context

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
        set(v) = sp.edit().putString("last", v).apply()
}
