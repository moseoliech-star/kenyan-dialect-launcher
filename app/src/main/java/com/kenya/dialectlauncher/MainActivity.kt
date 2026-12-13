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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeDialectScreen() } }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeDialectScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dialects = remember { DialectRepository.loadAllDialects(context) }
    val savedId by DialectRepository.getSelectedDialectId(context).collectAsState(initial = null)
    val activePack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }
    var showSetupDialog by remember { mutableStateOf(false) }
    var showPhoneScreen by remember { mutableStateOf(false) }
    var themeIndex by remember { mutableIntStateOf(0) }
    var customWallpaper by remember { mutableStateOf(loadSavedWallpaper(context)) }
    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }
    var pinDialogApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var draggingPkg by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val activeTheme = launcherThemes[(if (themeIndex == 0) 0 else themeIndex - 1) % launcherThemes.size]

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) customWallpaper = saveWallpaperFromUri(context, uri)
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
    var pinnedPackages by remember(allApps) { mutableStateOf(loadPinnedPackages(context, allApps)) }

    val pages = remember(searchQuery, allApps, pinnedPackages) {
        if (searchQuery.isNotBlank()) {
            val matches = allApps.filter { it.translatedName.contains(searchQuery, true) || it.originalName.contains(searchQuery, true) }
            if (matches.isEmpty()) listOf(emptyList()) else matches.chunked(16)
        } else {
            val frontPage = pinnedPackages.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }.take(16)
            val frontSet = frontPage.map { it.packageName }.toSet()
            val otherApps = allApps.filter { it.packageName !in frontSet }
            val otherPages = if (otherApps.isEmpty()) emptyList() else otherApps.chunked(16)
            listOf(frontPage) + otherPages
        }
    }

    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

    if (showPhoneScreen) {
        BackHandler { showPhoneScreen = false }
        DialectPhoneScreen(dialectId = activePack?.meta?.dialect_id ?: "dholuo") { showPhoneScreen = false }
        return
    }
    BackHandler {
        if (pagerState.currentPage > 0) scope.launch { pagerState.animateScrollToPage(0) }
    }
    val bgModifier = when {
        customWallpaper != null -> Modifier.background(Color.Black.copy(alpha = 0.25f))
        themeIndex == 0 -> Modifier.background(Color.Black.copy(alpha = 0.22f))
        else -> Modifier.background(Brush.verticalGradient(activeTheme.colors))
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaper != null) {
            Image(bitmap = customWallpaper!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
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

                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = draggingPkg == null,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { pageIndex ->
                    val pageApps = pages.getOrElse(pageIndex) { emptyList() }
                    val isFrontPage = pageIndex == 0 && searchQuery.isBlank()
                    val cellW = with(density) { 86.dp.toPx() }
                    val cellH = with(density) { 104.dp.toPx() }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        userScrollEnabled = false,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(pageApps, key = { _, app -> app.packageName }) { idx, app ->
                            val isDragging = draggingPkg == app.packageName
                            val dragMod = if (isFrontPage) {
                                Modifier.pointerInput(app.packageName, pageApps.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingPkg = app.packageName
                                            dragOffset = Offset.Zero
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                        },
                                        onDragEnd = {
                                            val colShift = (dragOffset.x / cellW).roundToInt()
                                            val rowShift = (dragOffset.y / cellH).roundToInt()
                                            val targetIdx = (idx + rowShift * 4 + colShift).coerceIn(0, pageApps.lastIndex)
                                            if (targetIdx != idx) {
                                                val list = pinnedPackages.toMutableList()
                                                val item = list.removeAt(idx)
                                                list.add(targetIdx, item)
                                                pinnedPackages = list
                                                savePinnedPackages(context, list)
                                            }
                                            draggingPkg = null
                                            dragOffset = Offset.Zero
                                        },
                                        onDragCancel = {
                                            draggingPkg = null
                                            dragOffset = Offset.Zero
                                        }
                                    )
                                }
                            } else {
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) showPhoneScreen = true
                                        else context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                    },
                                    onLongClick = { pinDialogApp = app }
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        if (isDragging) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.15f
                                            scaleY = 1.15f
                                        }
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (isFrontPage) Modifier.clickable {
                                            if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) showPhoneScreen = true
                                            else context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                        } else Modifier
                                    )
                                    .then(dragMod)
                                    .padding(vertical = 4.dp)
                            ) {
                                if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                                else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
                                Spacer(Modifier.height(6.dp))
Text(app.translatedName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 14.sp)
}
}
}
}
 ```kotlin
                if (pages.size > 1) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        repeat(pages.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (selected) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) activeTheme.accent else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }
    }

    pinDialogApp?.let { target ->
        AlertDialog(
            onDismissRequest = { pinDialogApp = null },
            title = { Text(target.translatedName) },
            text = { Text("Add this app to your Front Page (Page 1)?") },
            confirmButton = {
                TextButton(onClick = {
                    val updated = (pinnedPackages + target.packageName).distinct().take(16)
                    pinnedPackages = updated
                    savePinnedPackages(context, updated)
                    pinDialogApp = null
                }) { Text("Add to Front Page") }
            },
            dismissButton = { TextButton(onClick = { pinDialogApp = null }) { Text("Cancel") } }
        )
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

fun loadPinnedPackages(context: Context, allApps: List<InstalledAppInfo>): List<String> {
    val prefs = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
    val saved = prefs.getString("front_page_pkgs", null)
    if (saved != null) return saved.split(",").filter { it.isNotBlank() }
    val priorityKeys = listOf("phone", "dialer", "messages", "messaging", "sim toolkit", "camera")
    val bottomRow = priorityKeys.mapNotNull { key -> allApps.find { it.originalName.equals(key, true) }?.packageName }.distinct().take(4)
    val topDefaults = allApps.map { it.packageName }.filter { it !in bottomRow }.take(12)
    return topDefaults + bottomRow
}

fun savePinnedPackages(context: Context, pkgs: List<String>) {
    context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
        .edit().putString("front_page_pkgs", pkgs.joinToString(",")).apply()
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
