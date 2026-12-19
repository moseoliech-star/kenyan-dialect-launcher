package com.kenya.dialectlauncher

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SubscriptionPaywallDialog(
    activePack: DialectPack?,
    onDismissIfAllowed: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val prompt = activePack?.subscription_prompt.orEmpty()
    val title = prompt["title"] ?: "Yearly Access"
    val priceLabel = prompt["price_label"] ?: "KSh 200 / Year"
    val ctaLabel = prompt["cta_button"] ?: "Pay KSh 200"
    val tribeName = activePack?.meta?.display_name ?: "Kenyan Dialect Launcher"

    AlertDialog(
        onDismissRequest = { onDismissIfAllowed?.invoke() },
        icon = {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = Color(0xFF1B5E20),
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Your 24-hour free trial has ended. Subscribe via Google Play to unlock all 62 Kenyan dialects, keyboard & smart dialer for 1 full year.",
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = Color(0xFF37474F)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(tribeName, fontSize = 12.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                        Text(priceLabel, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1B5E20))
                    }
                }
                Button(
                    onClick = {
                        if (activity != null) BillingManager.launchYearlySubscription(activity)
                        else BillingManager.openPlayStoreListing(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Verified, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(ctaLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    border = BorderStroke(1.dp, Color(0xFF546E7A)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Icon(Icons.Default.Home, null, tint = Color(0xFF37474F), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch to Normal Launcher", fontSize = 13.sp, color = Color(0xFF37474F), fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = { BillingManager.refreshPurchases() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Already Paid? Restore Purchase", fontSize = 12.sp, color = Color(0xFF1B5E20))
                }
            }
        },
        confirmButton = {}
    )
}
