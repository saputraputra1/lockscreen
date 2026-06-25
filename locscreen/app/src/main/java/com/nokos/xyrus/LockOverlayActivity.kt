package com.nokos.xyrus

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.EditText
import android.widget.Toast
import com.nokos.xyrus.data.Prefs

class LockOverlayActivity : Activity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.apply {
            addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
            setFlags(
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
        }

        prefs = Prefs(this)
        setContentView(com.nokos.xyrus.R.layout.activity_lock)

        val pinInput = findViewById<EditText>(com.nokos.xyrus.R.id.pinInput)
        val unlockBtn = findViewById<android.widget.Button>(com.nokos.xyrus.R.id.btnUnlock)

        unlockBtn.setOnClickListener {
            val input = pinInput?.text?.toString() ?: ""
            if (prefs.checkPassword(input)) {
                prefs.isLocked = false
                prefs.clearPassword()
                finishAndRemoveTask()
            } else {
                Toast.makeText(this, "Password salah", Toast.LENGTH_SHORT).show()
                pinInput?.text?.clear()
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!prefs.isLocked) return super.onKeyDown(keyCode, event)
        // Block back & recent apps
        if (keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_APP_SWITCH
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onBackPressed() {
        if (!prefs.isLocked) super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && prefs.isLocked) {
            window.decorView.apply {
                systemUiVisibility = (
                        android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                                android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                                android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                                android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        )
            }
        }
    }
}
