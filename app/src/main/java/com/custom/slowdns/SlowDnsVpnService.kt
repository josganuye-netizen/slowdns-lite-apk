package com.custom.slowdns

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class SlowDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var dnsttProcess: Process? = null
    private var tunProcess: Process? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val dns = intent?.getStringExtra("DNS").orEmpty().ifEmpty { "112.215.198.254:53" }
        val ns = intent?.getStringExtra("NS").orEmpty()
        val pubkey = intent?.getStringExtra("PUBKEY").orEmpty()
        val socksTarget = intent?.getStringExtra("SOCKS").orEmpty().ifEmpty { "127.0.0.1:1080" }

        if (ns.isEmpty() || pubkey.isEmpty()) {
            LogBus.append("ERROR: NS dan PublicKey wajib diisi.")
            stopSelf()
            return START_NOT_STICKY
        }

        stopTunnels()

        Thread {
            try {
                startDnstt(dns, pubkey, ns)
                Thread.sleep(1200)
                startVpnAndTun(socksTarget)
            } catch (e: Exception) {
                LogBus.append("ERROR: ${e.message}")
            }
        }.start()

        return START_STICKY
    }

    private fun startDnstt(dns: String, pubkey: String, ns: String) {
        val nativeDir = applicationInfo.nativeLibraryDir
        val bin = File(nativeDir, "libdnstt.so").absolutePath

        val pb = ProcessBuilder(bin, "-udp", dns, "-pubkey", pubkey, ns, "127.0.0.1:7000")
        pb.redirectErrorStream(true)
        dnsttProcess = pb.start()

        Thread {
            try {
                BufferedReader(InputStreamReader(dnsttProcess!!.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        LogBus.append("DNSTT: $line")
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun startVpnAndTun(socksTarget: String) {
        val builder = Builder()
            .setSession("SlowDNS Lite")
            .setMtu(1280)
            .addAddress("10.66.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("1.1.1.1")
            .addDisallowedApplication(packageName)

        vpnInterface = builder.establish() ?: throw IllegalStateException("Gagal membuat tun0")
        val fd = vpnInterface!!.detachFd()

        val parts = socksTarget.split(":")
        val host = parts.getOrElse(0) { "127.0.0.1" }
        val port = parts.getOrElse(1) { "1080" }

        val cfgFile = File(cacheDir, "hev.yml")
        cfgFile.writeText(
            """
            tunnel:
              mtu: 1280
            socks5:
              address: $host
              port: $port
              udp: udp
            """.trimIndent()
        )

        val tunBin = File(applicationInfo.nativeLibraryDir, "libhev-socks5-tunnel.so").absolutePath
        val pb = ProcessBuilder(tunBin, cfgFile.absolutePath, fd.toString())
        pb.redirectErrorStream(true)
        tunProcess = pb.start()

        LogBus.append("VPN aktif -> SOCKS5 $host:$port")
    }

    private fun stopTunnels() {
        try {
            tunProcess?.destroyForcibly()
        } catch (_: Exception) {
        }
        tunProcess = null

        try {
            dnsttProcess?.destroyForcibly()
        } catch (_: Exception) {
        }
        dnsttProcess = null

        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
    }

    override fun onDestroy() {
        stopTunnels()
        super.onDestroy()
    }
}
