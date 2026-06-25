package com.nokos.xyrus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.nokos.xyrus.data.Prefs
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

class AppBlockVpnService : VpnService() {

    private lateinit var prefs: Prefs
    private val running = AtomicBoolean(false)
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        createChannel()
    }

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        startForeground(9002, buildNotification())
        startVpn()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        running.set(false)
        vpnInterface?.close()
        prefs.vpnActive = false
    }

    private fun startVpn() {
        if (running.get()) return
        running.set(true)

        val builder = Builder()
        builder.setSession("LocScreen Block")
        builder.setMtu(1500)

        // Add local address
        builder.addAddress("10.0.0.2", 32)

        // Route all traffic through VPN
        builder.addRoute("0.0.0.0", 0)

        try {
            vpnInterface = builder.establish()
            prefs.vpnActive = true
            Log.d("VPN", "VPN started")

            // Start reader thread to intercept DNS
            Thread({ vpnLoop() }, "VPN-Reader").start()
        } catch (e: Exception) {
            Log.e("VPN", "Gagal start: ${e.message}")
            running.set(false)
        }
    }

    private fun vpnLoop() {
        val input = vpnInterface?.let { FileInputStream(it.fileDescriptor) } ?: return
        val output = vpnInterface?.let { FileOutputStream(it.fileDescriptor) } ?: return
        val packet = ByteArray(32767)
        val blockedSites = mutableSetOf<String>()

        while (running.get()) {
            try {
                val length = input.read(packet)
                if (length <= 0) continue

                // Refresh blocked sites periodically
                if (System.currentTimeMillis() % 30_000 < 100) {
                    blockedSites.clear()
                    blockedSites.addAll(prefs.blockedWebsites)
                }

                if (blockedSites.isEmpty()) {
                    // Forward everything
                    output.write(packet, 0, length)
                    continue
                }

                val buffer = ByteBuffer.wrap(packet, 0, length)
                buffer.order(ByteOrder.BIG_ENDIAN)

                // Parse IP header (skip if too short)
                if (length < 20) {
                    output.write(packet, 0, length)
                    continue
                }

                val version = buffer.get(0).toInt() shr 4 and 0x0F
                if (version != 4 && version != 6) {
                    output.write(packet, 0, length)
                    continue
                }

                val protocol = buffer.get(9).toInt() and 0xFF

                // Check DNS (UDP port 53) or HTTP (TCP port 80/443)
                if (protocol == 17) { // UDP
                    val srcPort = buffer.getShort(20).toInt() and 0xFFFF
                    val dstPort = buffer.getShort(22).toInt() and 0xFFFF
                    if (dstPort == 53 || srcPort == 53) {
                        if (containsBlockedDomain(packet, length, blockedSites)) {
                            continue // Drop packet
                        }
                    }
                } else if (protocol == 6) { // TCP
                    val srcPort = buffer.getShort(20).toInt() and 0xFFFF
                    val dstPort = buffer.getShort(22).toInt() and 0xFFFF
                    if (dstPort == 80 || dstPort == 443 || srcPort == 80 || srcPort == 443) {
                        if (containsBlockedDomain(packet, length, blockedSites)) {
                            continue // Drop packet
                        }
                    }
                }

                output.write(packet, 0, length)

            } catch (e: Exception) {
                if (running.get()) {
                    Log.w("VPN", "Error: ${e.message}")
                }
                break
            }
        }
    }

    private fun containsBlockedDomain(
        packet: ByteArray,
        length: Int,
        blocked: Set<String>
    ): Boolean {
        val text = String(packet, 0, length, Charsets.ISO_8859_1).lowercase()
        return blocked.any { domain ->
            text.contains(domain.lowercase())
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                "vpn_channel", "VPN Block", NotificationManager.IMPORTANCE_MIN
            )
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, "vpn_channel")
        else Notification.Builder(this).setPriority(Notification.PRIORITY_MIN)
        return b.setContentTitle("VPN Block Active")
            .setContentText("Melindungi perangkat")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }
}
