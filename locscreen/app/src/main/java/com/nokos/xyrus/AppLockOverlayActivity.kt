package com.nokos.xyrus

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.EditText
import android.widget.Toast
import com.nokos.xyrus.data.Prefs

class AppLockOverlayActivity : Activity() {

    private lateinit var prefs: Prefs
    private var lockedPackage = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.apply {
            addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        }

        prefs = Prefs(this)
        lockedPackage = intent?.getStringExtra("locked_package") ?: ""

        setContentView(com.nokos.xyrus.R.layout.activity_lock)

        val pinInput = findViewById<EditText>(com.nokos.xyrus.R.id.pinInput)
        val unlockBtn = findViewById<android.widget.Button>(com.nokos.xyrus.R.id.btnUnlock)

        unlockBtn.setOnClickListener {
            val input = pinInput?.text?.toString() ?: ""
            if (prefs.checkPassword(input)) {
                val whitelist = prefs.appLockWhitelist.toMutableMap()
                whitelist[lockedPackage] = System.currentTimeMillis() + 10 * 60 * 1000
                prefs.appLockWhitelist = whitelist
                finishAndRemoveTask()
            } else {
                Toast.makeText(this, "Password salah", Toast.LENGTH_SHORT).show()
                pinInput?.text?.clear()
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_APP_SWITCH) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onBackPressed() {
    }
}
