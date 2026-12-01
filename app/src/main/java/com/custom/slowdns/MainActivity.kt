package com.custom.slowdns

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var etDns: EditText
    private lateinit var etNs: EditText
    private lateinit var etPubkey: EditText
    private lateinit var etSocksTarget: EditText
    private lateinit var tvLog: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val logUpdater = object : Runnable {
        override fun run() {
            val current = LogBus.dump()
            if (current.isNotEmpty()) {
                tvLog.text = current
            }
            handler.postDelayed(this, 800)
        }
    }

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            launchService()
        } else {
            LogBus.append("Izin VPN ditolak.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etDns = findViewById(R.id.etDns)
        etNs = findViewById(R.id.etNs)
        etPubkey = findViewById(R.id.etPubkey)
        etSocksTarget = findViewById(R.id.etSocksTarget)
        tvLog = findViewById(R.id.tvLog)

        findViewById<Button>(R.id.btnStart).setOnClickListener {
            val intent = VpnService.prepare(this)
            if (intent != null) {
                vpnPermissionLauncher.launch(intent)
            } else {
                launchService()
            }
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, SlowDnsVpnService::class.java))
            LogBus.append("Layanan dihentikan.")
        }

        handler.post(logUpdater)
    }

    private fun launchService() {
        val intent = Intent(this, SlowDnsVpnService::class.java).apply {
            putExtra("DNS", etDns.text.toString().trim())
            putExtra("NS", etNs.text.toString().trim())
            putExtra("PUBKEY", etPubkey.text.toString().trim())
            putExtra("SOCKS", etSocksTarget.text.toString().trim())
        }
        startService(intent)
        LogBus.append("Memulai SlowDNS Lite...")
    }

    override fun onDestroy() {
        handler.removeCallbacks(logUpdater)
        super.onDestroy()
    }
}
