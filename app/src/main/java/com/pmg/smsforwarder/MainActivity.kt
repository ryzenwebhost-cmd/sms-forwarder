package com.pmg.smsforwarder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var url: EditText
    private lateinit var secret: EditText
    private lateinit var senders: EditText
    private lateinit var enabled: Switch
    private lateinit var status: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = Prefs(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, pad / 2, 0, 0) }
        fun field(v: String, hint: String) = EditText(this).apply {
            setText(v); this.hint = hint; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }

        url = field(p.url, "https://yoursite.com/wp-json/pmg/v1/sms")
        secret = field(p.secret, "Webhook secret")
        senders = field(p.senders, "bKash,NAGAD,16216,Rocket")
        enabled = Switch(this).apply { text = "Forwarding enabled"; isChecked = p.enabled }
        status = TextView(this).apply { setPadding(0, pad, 0, 0) }

        val save = Button(this).apply { text = "Save" }
        val test = Button(this).apply { text = "Test connection" }
        val battery = Button(this).apply { text = "Disable battery optimization" }
        val refresh = Button(this).apply { text = "Refresh log" }
        val clear = Button(this).apply { text = "Clear log" }
        refresh.setOnClickListener { refreshStatus() }
        clear.setOnClickListener { Prefs(this).clearLog(); refreshStatus() }

        save.setOnClickListener { saveAll(); Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show() }
        test.setOnClickListener {
            saveAll()
            val pp = Prefs(this)
            thread {
                val code = Http.post(pp.url, pp.secret, "test", "ping")
                runOnUiThread {
                    val msg = when (code) {
                        200 -> "Connected (HTTP 200)"
                        403 -> "Wrong secret (HTTP 403)"
                        -1 -> "URL must start with https://"
                        -2 -> "Network error"
                        else -> "HTTP $code"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
        battery.setOnClickListener {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }

        listOf(
            label("Webhook URL"), url, label("Secret"), secret,
            label("Forward only SMS from (comma separated)"), senders,
            enabled, save, test, battery, refresh, clear, status
        ).forEach { root.addView(it) }
        setContentView(ScrollView(this).apply { addView(root) })

        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val granted = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        val p = Prefs(this)
        val log = p.log.ifEmpty { "(no SMS seen yet)" }
        status.text = "SMS permission: ${if (granted) "granted" else "NOT granted"}\nLast: ${p.last}\n\nLog (newest first):\n$log"
    }

    private fun saveAll() {
        val p = Prefs(this)
        p.url = url.text.toString(); p.secret = secret.text.toString()
        p.senders = senders.text.toString(); p.enabled = enabled.isChecked
    }
}
