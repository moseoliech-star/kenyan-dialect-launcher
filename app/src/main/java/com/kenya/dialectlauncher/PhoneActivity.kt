package com.kenya.dialectlauncher

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme

class PhoneActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
        val dialectId = intent.getStringExtra("dialect_id")
            ?: prefs.getString("instant_dialect_id", "dholuo")
            ?: "dholuo"

        setContent {
            MaterialTheme {
                DialectPhoneScreen(dialectId = dialectId) {
                    finish()
                }
            }
        }
    }
}
