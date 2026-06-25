package com.nokos.xyrus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.SECRET_CODE") {
            val data = intent.dataString ?: return
            val code = data.substringAfter("android_secret_code://")
            val prefs = com.nokos.xyrus.data.Prefs(context)
            if (code == prefs.dialerCode) {
                val main = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("from_dialer", true)
                }
                context.startActivity(main)
            }
        }
    }
}
