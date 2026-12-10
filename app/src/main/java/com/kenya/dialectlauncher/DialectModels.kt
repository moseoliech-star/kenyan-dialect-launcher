package com.kenya.dialectlauncher

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                DialectLauncherApp()
            }
        }
    }
}

data class LauncherTileItem(val key: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

@Composable
fun DialectLauncherApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialects = remember { DialectRepository.loadAllDialects(context) }
    val savedId by DialectRepository.getSelectedDialectId(context).collectAsState(initial = null)
    var showSetupDialog by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }

    val activePack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()

    BackHandler { /* Keep user on Home Screen */ }

    if (activePack == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No dialect packs bundled in this flavor.")
        }
        return
    }

    val tiles = listOf(
        LauncherTileItem("phone_calls", Icons.Default.Call, Color(0xFF1B5E20)) {
            context.startActivity(Intent(Intent.ACTION_DIAL))
        },
        LauncherTileItem("messages_sms", Icons.Default.Message, Color(0xFF0D47A1)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            runCatching { context.startActivity(intent) }
        },
        LauncherTileItem("mpesa", Icons.Default.Payments, Color(0xFF2E7D32)) {
            val stk = context.packageManager.getLaunchIntentForPackage("com.android.stk")
            context.startActivity(stk ?: Intent(Intent.ACTION_DIAL, Uri.parse("tel:*334%23")))
        },
        LauncherTileItem("whatsapp", Icons.Default.Chat, Color(0xFF00695C)) {
            val wa = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
            if (wa != null) context.startActivity(wa)
        },
        LauncherTileItem("contacts", Icons.Default.Contacts, Color(0xFF4E342E)) {
            context.startActivity(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
        },
        LauncherTileItem("camera", Icons.Default.CameraAlt, Color(0xFF37474F)) {
            runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
        },
        LauncherTileItem("torch", Icons.Default.FlashlightOn, Color(0xFFE65100)) {
            torchOn = toggleTorch(context, !torchOn)
        },
        LauncherTileItem("settings", Icons.Default.Settings, Color(0xFF455A64)) {
            showSetupDialog = true
        }
    )

    Scaffold(
        topBar = {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(activePack.meta.display_name, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Button(onClick = { showSetupDialog = true }) {
                    Text(activePack.status_and_alerts["switch_dialect"] ?: "Setup")
                }
            }
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            items(tiles) { tile ->
                Card(
                    modifier = Modifier.height(125.dp).clickable { tile.onClick() },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = tile.color)
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = activePack.launcher_tiles[tile.key] ?: tile.key,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showSetupDialog) {
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text(activePack.onboarding_wizard["welcome_title"] ?: "Setup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    dialects.forEach { pack ->
                        OutlinedButton(
                            onClick = { scope.launch { DialectRepository.saveSelectedDialectId(context, pack.meta.dialect_id) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${pack.meta.display_name} (${pack.meta.english_name})")
                        }
                    }
                    HorizontalDivider()
                    Button(
                        onClick = { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(activePack.onboarding_wizard["step_2_set_launcher"] ?: "Set Default Home")
                    }
                    Button(
                        onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(activePack.onboarding_wizard["step_3_enable_keyboard"] ?: "Enable Keyboard")
                    }
                    OutlinedButton(
                        onClick = {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                            imm.showInputMethodPicker()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Select Active Keyboard")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSetupDialog = false }) {
                    Text(activePack.onboarding_wizard["btn_finish"] ?: "Done")
                }
            }
        )
    }
}

fun toggleTorch(context: Context, enable: Boolean): Boolean {
    return runCatching {
        val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = camManager.cameraIdList.firstOrNull() ?: return false
        camManager.setTorchMode(cameraId, enable)
        enable
    }.getOrDefault(false)
}
