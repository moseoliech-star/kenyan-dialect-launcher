package com.kenya.dialectlauncher

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeDialectScreen() } }
    }
}

@Composable
fun HomeDialectScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dialects = remember { DialectRepository.loadAllDialects(context) }
    val savedId by DialectRepository.getSelectedDialectId(context).collectAsState(initial = null)
    val activePack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }
    var showSetupDialog by remember { mutableStateOf(false) }
    var showPhoneScreen by remember { mutableStateOf(false) }
    // 0 = Phone's existing wallpaper (default), 1..4 = Built-in color themes
    var themeIndex by remember { mutableIntStateOf(0) }
    var customWallpaper by remember { mutableStateOf(loadSavedWallpaper(context)) }
    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }
    val activeTheme = launcherThemes[(if (themeIndex == 0) 0 else themeIndex - 1) % launcherThemes.size]

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            customWallpaper = saveWallpaperFromUri(context, uri)
        }
    }

    LaunchedEffect(activePack?.meta?.dialect_id) {
        while (true) {
            val now = Date()
            currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            currentDate = formatDialectDate(now, activePack?.meta?.dialect_id ?: "dholuo")
            delay(15_000L)
        }
    }

    val allApps = remember(activePack?.meta?.dialect_id) { loadTranslatedApps(context, activePack?.meta?.dialect_id ?: "dholuo") }
    val filteredApps = remember(searchQuery, allApps) {
        if (searchQuery.isBlank()) allApps else allApps.filter { it.translatedName.contains(searchQuery, true) || it.originalName.contains(searchQuery, true) }
    }

    if (showPhoneScreen) {
        BackHandler { showPhoneScreen = false }
        DialectPhoneScreen(dialectId = activePack?.meta?.dialect_id ?: "dholuo") { showPhoneScreen = false }
        return
    }
    BackHandler { }

    val bgModifier = when {
        customWallpaper != null -> Modifier.background(Color.Black.copy(alpha = 0.25f))
        themeIndex == 0 -> Modifier.background(Color.Black.copy(alpha = 0.22f))
        else -> Modifier.background(Brush.verticalGradient(activeTheme.colors))
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaper != null) {
            Image(
                bitmap = customWallpaper!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize().then(bgModifier).statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(currentTime, fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(currentDate, fontSize = 14.sp, color = activeTheme.accent, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { photoPicker.launch("image/*") }, modifier = Modifier.background(activeTheme.cardColor.copy(alpha = 0.85f), CircleShape).size(38.dp)) {
                            Icon(Icons.Default.Image, "Gallery Photo", tint = activeTheme.accent, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            if (customWallpaper != null) {
                                File(context.filesDir, "custom_wallpaper.jpg").delete()
                                customWallpaper = null
                                themeIndex = 0
                            } else {
                                themeIndex = (themeIndex + 1) % (launcherThemes.size + 1)
                            }
                        }, modifier = Modifier.background(activeTheme.cardColor.copy(alpha = 0.85f), CircleShape).size(38.dp)) {
                            Icon(Icons.Default.Palette, "Background", tint = activeTheme.accent, modifier = Modifier.size(20.dp))
                        }
                        Surface(onClick = { showSetupDialog = true }, shape = CircleShape, color = activeTheme.cardColor.copy(alpha = 0.85f), border = BorderStroke(1.dp, activeTheme.accent)) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Language, null, tint = activeTheme.accent, modifier = Modifier.size(18.dp))
                                Text(activePack?.meta?.display_name ?: "Dholuo", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                    placeholder = { Text(activePack?.status_and_alerts?.get("search_placeholder") ?: "Many app ka...", color = Color.White.copy(alpha = 0.75f)) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = activeTheme.accent) },
                    trailingIcon = { if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Clear, null, tint = Color.White) } },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedContainerColor = Color.Black.copy(alpha = 0.35f), unfocusedContainerColor = Color.Black.copy(alpha = 0.28f), focusedBorderColor = activeTheme.accent, unfocusedBorderColor = Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )

                LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                            if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) showPhoneScreen = true
                            else context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                        }.padding(vertical = 4.dp)) {
                            if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                            else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
                            Spacer(Modifier.height(6.dp))
                            Text(app.translatedName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 14.sp)
                        }
                    }
                }
            }

            Surface(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), shape = RoundedCornerShape(24.dp), color = activeTheme.cardColor.copy(alpha = 0.90f)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DockButton(Icons.Default.Call, activePack?.launcher_tiles?.get("phone_calls") ?: "Goyo Simu", Color(0xFF66BB6A)) { showPhoneScreen = true }
                    DockButton(Icons.Default.Message, activePack?.launcher_tiles?.get("messages_sms") ?: "Ote", Color(0xFF42A5F5)) { runCatching { context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)) } }
                    DockButton(Icons.Default.Payments, "M-Pesa", Color(0xFF81C784)) {
                        val simIntent = context.packageManager.getLaunchIntentForPackage("com.android.stk")
                        if (simIntent != null) context.startActivity(simIntent) else showPhoneScreen = true
                    }
                    DockButton(Icons.Default.CameraAlt, activePack?.launcher_tiles?.get("camera") ?: "Picha", Color(0xFFFFB74D)) { runCatching { context.startActivity(Intent("android.media.action.IMAGE_CAPTURE")) } }
                }
            }
        }
    }

    if (showSetupDialog) {
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text(activePack?.onboarding_wizard?.get("welcome_title") ?: "Kenyan Dialect Launcher") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    dialects.forEach { d ->
                        OutlinedButton(onClick = { scope.launch { DialectRepository.saveSelectedDialectId(context, d.meta.dialect_id) }; showSetupDialog = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("${d.meta.display_name} (${d.meta.english_name})")
                        }
                    }
                    HorizontalDivider()
                    Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) {
                        Text(activePack?.onboarding_wizard?.get("step_2_set_launcher") ?: "Set Default Launcher")
                    }
                    OutlinedButton(onClick = {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showInputMethodPicker()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(activePack?.onboarding_wizard?.get("step_3_enable_keyboard") ?: "Enable Dialect Keyboard")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSetupDialog = false }) { Text("OK") } }
        )
    }
}

@Composable
fun DockButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun saveWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? {
    return runCatching {
        val file = File(context.filesDir, "custom_wallpaper.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    }.getOrNull()
}

fun loadSavedWallpaper(context: Context): ImageBitmap? {
    return runCatching {
        val file = File(context.filesDir, "custom_wallpaper.jpg")
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
    }.getOrNull()
}
                LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                            if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) showPhoneScreen = true
                            else context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                        }.padding(vertical = 4.dp)) {
                            if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                            else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
                            Spacer(Modifier.height(6.dp))
                            Text(app.translatedName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 14.sp)
                        }
                    }
                }
            }

            Surface(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), shape = RoundedCornerShape(24.dp), color = activeTheme.cardColor.copy(alpha = 0.90f)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DockButton(Icons.Default.Call, activePack?.launcher_tiles?.get("phone_calls") ?: "Goyo Simu", Color(0xFF66BB6A)) { showPhoneScreen = true }
                    DockButton(Icons.Default.Message, activePack?.launcher_tiles?.get("messages_sms") ?: "Ote", Color(0xFF42A5F5)) { runCatching { context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)) } }
                    DockButton(Icons.Default.Payments, "M-Pesa", Color(0xFF81C784)) {
                        val simIntent = context.packageManager.getLaunchIntentForPackage("com.android.stk")
                        if (simIntent != null) context.startActivity(simIntent) else showPhoneScreen = true
                    }
                    DockButton(Icons.Default.CameraAlt, activePack?.launcher_tiles?.get("camera") ?: "Picha", Color(0xFFFFB74D)) { runCatching { context.startActivity(Intent("android.media.action.IMAGE_CAPTURE")) } }
                }
            }
        }
    }

    if (showSetupDialog) {
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text(activePack?.onboarding_wizard?.get("welcome_title") ?: "Kenyan Dialect Launcher") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    dialects.forEach { d ->
                        OutlinedButton(onClick = { scope.launch { DialectRepository.saveSelectedDialectId(context, d.meta.dialect_id) }; showSetupDialog = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("${d.meta.display_name} (${d.meta.english_name})")
                        }
                    }
                    HorizontalDivider()
                    Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) {
                        Text(activePack?.onboarding_wizard?.get("step_2_set_launcher") ?: "Set Default Launcher")
                    }
                    OutlinedButton(onClick = {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showInputMethodPicker()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(activePack?.onboarding_wizard?.get("step_3_enable_keyboard") ?: "Enable Dialect Keyboard")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSetupDialog = false }) { Text("OK") } }
        )
    }
}

@Composable
fun DockButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun saveWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? {
    return runCatching {
        val file = File(context.filesDir, "custom_wallpaper.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    }.getOrNull()
}

fun loadSavedWallpaper(context: Context): ImageBitmap? {
    return runCatching {
        val file = File(context.filesDir, "custom_wallpaper.jpg")
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
    }.getOrNull()
}
