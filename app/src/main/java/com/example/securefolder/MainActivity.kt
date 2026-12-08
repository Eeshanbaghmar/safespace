package com.example.securefolder

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.securefolder.data.session.SessionManager
import com.example.securefolder.ui.SafeSpaceApp

class MainActivity : ComponentActivity() {

    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Security Requirement: Prevent screenshots & hide app content in recent app switcher
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        sessionManager = SessionManager(applicationContext)

        setContent {
            SafeSpaceApp(sessionManager = sessionManager)
        }
    }
}
