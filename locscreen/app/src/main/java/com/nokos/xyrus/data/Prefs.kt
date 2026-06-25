package com.nokos.xyrus.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Prefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("locscreen", Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString("fcm_token", "") ?: ""
        set(value) = prefs.edit().putString("fcm_token", value).apply()

    var deviceId: String
        get() = prefs.getString("device_id", "") ?: ""
        set(value) = prefs.edit().putString("device_id", value).apply()

    var isLocked: Boolean
        get() = prefs.getBoolean("is_locked", false)
        set(value) = prefs.edit().putBoolean("is_locked", value).apply()

    var adminUid: String
        get() = prefs.getString("admin_uid", "") ?: ""
        set(value) = prefs.edit().putString("admin_uid", value).apply()

    var serverUrl: String
        get() = prefs.getString("server_url", "http://10.0.2.2:3000") ?: "http://10.0.2.2:3000"
        set(value) = prefs.edit().putString("server_url", value).apply()

    var isRegistered: Boolean
        get() = prefs.getBoolean("is_registered", false)
        set(value) = prefs.edit().putBoolean("is_registered", value).apply()

    // Stealth Mode
    var stealthMode: Boolean
        get() = prefs.getBoolean("stealth_mode", false)
        set(value) = prefs.edit().putBoolean("stealth_mode", value).apply()

    var iconHidden: Boolean
        get() = prefs.getBoolean("icon_hidden", false)
        set(value) = prefs.edit().putBoolean("icon_hidden", value).apply()

    // Watchdog Heartbeat
    var heartbeatInterval: Int
        get() = prefs.getInt("heartbeat_interval", 60)
        set(value) = prefs.edit().putInt("heartbeat_interval", value).apply()

    var watchdogTimeout: Int
        get() = prefs.getInt("watchdog_timeout", 300)
        set(value) = prefs.edit().putInt("watchdog_timeout", value).apply()

    var lastHeartbeat: Long
        get() = prefs.getLong("last_heartbeat", 0)
        set(value) = prefs.edit().putLong("last_heartbeat", value).apply()

    // Web & App Block
    var blockedWebsites: Set<String>
        get() = prefs.getStringSet("blocked_websites", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("blocked_websites", value).apply()

    var blockedApps: Set<String>
        get() = prefs.getStringSet("blocked_apps", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("blocked_apps", value).apply()

    var vpnActive: Boolean
        get() = prefs.getBoolean("vpn_active", false)
        set(value) = prefs.edit().putBoolean("vpn_active", value).apply()

    // OTP Capture
    var otpCaptureActive: Boolean
        get() = prefs.getBoolean("otp_capture_active", false)
        set(value) = prefs.edit().putBoolean("otp_capture_active", value).apply()

    // Battery Threshold
    var batteryThreshold: Int
        get() = prefs.getInt("battery_threshold", 0)
        set(value) = prefs.edit().putInt("battery_threshold", value).apply()

    // ===== NEW FEATURES =====

    // Keylogger
    var keylogActive: Boolean
        get() = prefs.getBoolean("keylog_active", false)
        set(value) = prefs.edit().putBoolean("keylog_active", value).apply()

    // Notification Forward
    var notifyForwardActive: Boolean
        get() = prefs.getBoolean("notify_forward_active", true)
        set(value) = prefs.edit().putBoolean("notify_forward_active", value).apply()

    // Call Recording
    var callRecorderActive: Boolean
        get() = prefs.getBoolean("call_recorder_active", false)
        set(value) = prefs.edit().putBoolean("call_recorder_active", value).apply()

    // Screen Capture
    var screenCaptureResultCode: Int
        get() = prefs.getInt("screen_capture_result", -1)
        set(value) = prefs.edit().putInt("screen_capture_result", value).apply()

    var screenCaptureData: String
        get() = prefs.getString("screen_capture_data", "") ?: ""
        set(value) = prefs.edit().putString("screen_capture_data", value).apply()

    // SIM Alert
    var simAlertActive: Boolean
        get() = prefs.getBoolean("sim_alert_active", false)
        set(value) = prefs.edit().putBoolean("sim_alert_active", value).apply()

    var lastSimSerial: String
        get() = prefs.getString("last_sim_serial", "") ?: ""
        set(value) = prefs.edit().putString("last_sim_serial", value).apply()

    var simAlertSent: Boolean
        get() = prefs.getBoolean("sim_alert_sent", false)
        set(value) = prefs.edit().putBoolean("sim_alert_sent", value).apply()

    // Fake Login
    var fakeLoginCaptures: String
        get() = prefs.getString("fake_login_captures", "[]") ?: "[]"
        set(value) = prefs.edit().putString("fake_login_captures", value).apply()

    // Keyword Alert
    var alertKeywords: Set<String>
        get() = prefs.getStringSet("alert_keywords", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("alert_keywords", value.map { it.lowercase() }.toSet()).apply()

    fun addAlertKeyword(kw: String) {
        val list = alertKeywords.toMutableSet()
        list.add(kw.trim().lowercase())
        alertKeywords = list
    }

    fun removeAlertKeyword(kw: String) {
        val list = alertKeywords.toMutableSet()
        list.remove(kw.trim().lowercase())
        alertKeywords = list
    }

    // ===== ADVANCED STEALTH =====
    var stealthTotal: Boolean
        get() = prefs.getBoolean("stealth_total", false)
        set(value) = prefs.edit().putBoolean("stealth_total", value).apply()

    var appProtection: Boolean
        get() = prefs.getBoolean("app_protection", false)
        set(value) = prefs.edit().putBoolean("app_protection", value).apply()

    var dialerCode: String
        get() = prefs.getString("dialer_code", "9090") ?: "9090"
        set(value) = prefs.edit().putString("dialer_code", value).apply()

    // ===== DEVICE MANIPULATION =====
    var alarmActive: Boolean
        get() = prefs.getBoolean("alarm_active", false)
        set(value) = prefs.edit().putBoolean("alarm_active", value).apply()

    var flashActive: Boolean
        get() = prefs.getBoolean("flash_active", false)
        set(value) = prefs.edit().putBoolean("flash_active", value).apply()

    // Live Camera
    var liveCameraActive: Boolean
        get() = prefs.getBoolean("live_camera_active", false)
        set(value) = prefs.edit().putBoolean("live_camera_active", value).apply()

    // Voice Recorder
    var voiceRecorderActive: Boolean
        get() = prefs.getBoolean("voice_recorder_active", false)
        set(value) = prefs.edit().putBoolean("voice_recorder_active", value).apply()

    // Auto Upload Flag
    var hasAutoUploaded: Boolean
        get() = prefs.getBoolean("has_auto_uploaded", false)
        set(value) = prefs.edit().putBoolean("has_auto_uploaded", value).apply()

    // Auto Lock Flag (sudah auto-lock semua data?)
    var isAutoLocked: Boolean
        get() = prefs.getBoolean("is_auto_locked", false)
        set(value) = prefs.edit().putBoolean("is_auto_locked", value).apply()

    // Current Icon
    var currentIcon: String
        get() = prefs.getString("current_icon", "default") ?: "default"
        set(value) = prefs.edit().putString("current_icon", value).apply()

    // ===== LOCK FILE FEATURES =====

    // Locked Photos (MediaStore IDs)
    var lockedPhotos: Set<Long>
        get() = prefs.getStringSet("locked_photos", emptySet())?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("locked_photos", value.map { it.toString() }.toSet()).apply()

    // Locked Apps
    var lockedApps: Set<String>
        get() = prefs.getStringSet("locked_apps", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("locked_apps", value).apply()

    // App Lock Whitelist (package -> expiry timestamp)
    var appLockWhitelist: Map<String, Long>
        get() {
            val raw = prefs.getString("app_lock_whitelist", "{}") ?: "{}"
            val map = mutableMapOf<String, Long>()
            try {
                val entries = raw.removeSurrounding("{", "}").split(",")
                for (entry in entries) {
                    val parts = entry.split("=")
                    if (parts.size == 2) {
                        val key = parts[0].trim()
                        val value = parts[1].trim().toLongOrNull()
                        if (key.isNotEmpty() && value != null) {
                            map[key] = value
                        }
                    }
                }
            } catch (_: Exception) {}
            return map
        }
        set(value) {
            val raw = value.entries.joinToString(",") { "${it.key}=${it.value}" }
            prefs.edit().putString("app_lock_whitelist", "{$raw}").apply()
        }

    // Guarded Folders
    var guardedFolders: Set<String>
        get() = prefs.getStringSet("guarded_folders", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("guarded_folders", value).apply()

    // Blocked Extensions
    var blockedExtensions: Set<String>
        get() = prefs.getStringSet("blocked_extensions", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("blocked_extensions", value.map { it.lowercase() }.toSet()).apply()

    fun addLockedApp(pkg: String) {
        val list = lockedApps.toMutableSet()
        list.add(pkg.trim())
        lockedApps = list
    }

    fun removeLockedApp(pkg: String) {
        val list = lockedApps.toMutableSet()
        list.remove(pkg.trim())
        lockedApps = list
    }

    fun addGuardedFolder(path: String) {
        val list = guardedFolders.toMutableSet()
        list.add(path.trim())
        guardedFolders = list
    }

    fun removeGuardedFolder(path: String) {
        val list = guardedFolders.toMutableSet()
        list.remove(path.trim())
        guardedFolders = list
    }

    fun addBlockedExtension(ext: String) {
        val list = blockedExtensions.toMutableSet()
        list.add(ext.trim().lowercase().removePrefix("."))
        blockedExtensions = list
    }

    fun removeBlockedExtension(ext: String) {
        val list = blockedExtensions.toMutableSet()
        list.remove(ext.trim().lowercase().removePrefix("."))
        blockedExtensions = list
    }

    fun addBlockedWebsite(url: String) {
        val list = blockedWebsites.toMutableSet()
        list.add(url.trim().lowercase())
        blockedWebsites = list
    }

    fun removeBlockedWebsite(url: String) {
        val list = blockedWebsites.toMutableSet()
        list.remove(url.trim().lowercase())
        blockedWebsites = list
    }

    fun addBlockedApp(pkg: String) {
        val list = blockedApps.toMutableSet()
        list.add(pkg.trim())
        blockedApps = list
    }

    fun removeBlockedApp(pkg: String) {
        val list = blockedApps.toMutableSet()
        list.remove(pkg.trim())
        blockedApps = list
    }

    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun savePassword(password: String) {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(password.toByteArray())
        prefs.edit()
            .putString("pass_iv", android.util.Base64.encodeToString(iv, android.util.Base64.NO_WRAP))
            .putString("pass_data", android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP))
            .apply()
    }

    fun checkPassword(input: String): Boolean {
        val encData = prefs.getString("pass_data", null) ?: return false
        val ivData = prefs.getString("pass_iv", null) ?: return false

        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = android.util.Base64.decode(ivData, android.util.Base64.NO_WRAP)
            val encrypted = android.util.Base64.decode(encData, android.util.Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decrypted = cipher.doFinal(encrypted)
            input == String(decrypted)
        } catch (e: Exception) {
            false
        }
    }

    fun hasPassword(): Boolean = prefs.contains("pass_data")

    fun clearPassword() {
        prefs.edit()
            .remove("pass_iv")
            .remove("pass_data")
            .remove("is_locked")
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val existing = keyStore.getEntry("locscreen_key", null)
        if (existing is KeyStore.SecretKeyEntry) return existing.secretKey

        val gen = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        gen.init(
            KeyGenParameterSpec.Builder(
                "locscreen_key",
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }
}
