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
import androidx.compose.foundation.pager.VerticalPager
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
    private var homeTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeDialectScreen(homeTrigger = homeTrigger) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homeTrigger++
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeDialectScreen(homeTrigger: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dialects = remember { DialectRepository.loadAllDialects(context) }
    val savedId by DialectRepository.getSelectedDialectId(context).collectAsState(initial = null)
    val activePack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()
    val isKikuyu = (activePack?.meta?.dialect_id ?: "dholuo").let {
        it.equals("kikuyu", true) || it.equals("gikuyu", true)
    }

    var searchQuery by remember { mutableStateOf("") }
    var showSetupDialog by remember { mutableStateOf(false) }
    var showPhoneScreen by remember { mutableStateOf(false) }
    var editFrontPage by remember { mutableStateOf(false) }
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

    val allApps = remember(activePack?.meta?.dialect_id) {
        loadTranslatedApps(context, activePack?.meta?.dialect_id ?: "dholuo")
    }
    var pinnedPackages by remember(allApps) { mutableStateOf(loadPinnedPackages(context, allApps)) }
    val pinnedApps = remember(allApps, pinnedPackages) {
        pinnedPackages.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
    }
    val pinnedPages = remember(pinnedApps) {
        val base = if (pinnedApps.isEmpty()) listOf(emptyList()) else pinnedApps.chunked(16)
        if (base.size == 1) base + listOf(emptyList()) else base
    }
    val drawerApps = remember(searchQuery, allApps) {
        if (searchQuery.isBlank()) allApps
        else allApps.filter {
            it.translatedName.contains(searchQuery, true) || it.originalName.contains(searchQuery, true)
        }
    }
    val verticalPager = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val horizontalPager = rememberPagerState(initialPage = 0, pageCount = { pinnedPages.size })

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            showPhoneScreen = false; showSetupDialog = false; editFrontPage = false; searchQuery = ""
            verticalPager.animateScrollToPage(0)
            horizontalPager.animateScrollToPage(0)
        }
    }

    if (showPhoneScreen) {
        BackHandler { showPhoneScreen = false }
        DialectPhoneScreen(dialectId = activePack?.meta?.dialect_id ?: "dholuo") { showPhoneScreen = false }
        return
    }
    BackHandler {
        if (editFrontPage) editFrontPage = false
        else if (verticalPager.currentPage > 0) {
            searchQuery = ""; scope.launch { verticalPager.animateScrollToPage(0) }
        } else if (horizontalPager.currentPage > 0) {
            scope.launch { horizontalPager.animateScrollToPage(0) }
        }
    }
    val bgModifier = when {
        customWallpaper != null -> Modifier.background(Color.Black.copy(alpha = 0.25f))
        themeIndex == 0 -> Modifier.background(Color.Black.copy(alpha = 0.22f))
        else -> Modifier.background(Brush.verticalGradient(activeTheme.colors))
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaper != null) {
            Image(customWallpaper!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().then(bgModifier).statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(currentTime, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(currentDate, fontSize = 13.sp, color = activeTheme.accent, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                editFrontPage = !editFrontPage
                                scope.launch { verticalPager.animateScrollToPage(0) }
                            },
                            modifier = Modifier.background(if (editFrontPage) Color(0xFFD32F2F) else activeTheme.cardColor.copy(alpha = 0.85f), CircleShape).size(36.dp)
                        ) { Icon(if (editFrontPage) Icons.Default.Check else Icons.Default.Edit, "Edit", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        IconButton(
                            onClick = { photoPicker.launch("image/*") },
                            modifier = Modifier.background(activeTheme.cardColor.copy(alpha = 0.85f), CircleShape).size(36.dp)
                        ) { Icon(Icons.Default.Image, "Gallery", tint = activeTheme.accent, modifier = Modifier.size(18.dp)) }
                        IconButton(
                            onClick = {
                                if (customWallpaper != null) {
                                    File(context.filesDir, "custom_wallpaper.jpg").delete()
                                    customWallpaper = null; themeIndex = 0
                                } else themeIndex = (themeIndex + 1) % (launcherThemes.size + 1)
                            },
                            modifier = Modifier.background(activeTheme.cardColor.copy(alpha = 0.85f), CircleShape).size(36.dp)
                        ) { Icon(Icons.Default.Palette, "Theme", tint = activeTheme.accent, modifier = Modifier.size(18.dp)) }
                        Surface(
                            onClick = { showSetupDialog = true },
                            shape = CircleShape,
                            color = activeTheme.cardColor.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, activeTheme.accent)
                        ) {
                            Text(activePack?.meta?.display_name ?: "Dholuo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                    }
                }
                VerticalPager(
                    state = verticalPager,
                    userScrollEnabled = draggingPkg == null,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { vPage ->
                    if (vPage == 0) {
                        Column(Modifier.fillMaxSize()) {
                            Surface(
                                onClick = { openGoogleSearch(context) },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(46.dp)
                            ) {
                                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Search, "Google", tint = Color(0xFF4285F4))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Google", color = Color.DarkGray, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            HorizontalPager(
                                state = horizontalPager,
                                userScrollEnabled = draggingPkg == null,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) { hPage ->
                                val pageApps = pinnedPages.getOrElse(hPage) { emptyList() }
                                val pageOffset = hPage * 16
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    val colW = constraints.maxWidth / 4f
                                    val rowH = with(density) { 116.dp.toPx() }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        userScrollEnabled = false,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(pageApps, key = { _, app -> app.packageName }) { idx, app ->
                                            val currentGlobalIdx by rememberUpdatedState(pageOffset + idx)
                                            val currentPinned by rememberUpdatedState(pinnedPackages)
                                            val isDragging = draggingPkg == app.packageName
                                            val dragMod = if (!editFrontPage) {
                                                Modifier.pointerInput(app.packageName) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { draggingPkg = app.packageName; dragOffset = Offset.Zero },
                                                        onDrag = { change, amount -> change.consume(); dragOffset += amount },
                                                        onDragEnd = {
                                                            val list = currentPinned.toMutableList()
                                                            val from = currentGlobalIdx
                                                            val colShift = (dragOffset.x / colW).roundToInt()
                                                            val rowShift = (dragOffset.y / rowH).roundToInt()
                                                            val target = (from + rowShift * 4 + colShift).coerceIn(0, list.lastIndex)
                                                            if (target != from && from in list.indices) {
                                                                val item = list.removeAt(from)
                                                                list.add(target, item)
                                                                pinnedPackages = list
                                                                savePinnedPackages(context, list)
                                                            }
                                                            draggingPkg = null; dragOffset = Offset.Zero
                                                        },
                                                        onDragCancel = { draggingPkg = null; dragOffset = Offset.Zero }
                                                    )
                                                }
                                            } else Modifier

                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .zIndex(if (isDragging) 10f else 0f)
                                                    .graphicsLayer {
                                                        if (isDragging) {
                                                            translationX = dragOffset.x; translationY = dragOffset.y
                                                            scaleX = 1.15f; scaleY = 1.15f
                                                        }
                                                    }
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        if (editFrontPage) {
                                                            val updated = pinnedPackages.filterNot { it == app.packageName }
                                                            pinnedPackages = updated; savePinnedPackages(context, updated)
                                                        } else openLauncherApp(context, app) { showPhoneScreen = true }
                                                    }
                                                    .then(dragMod)
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.TopEnd) {
                                                    if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                                                    else Box(Modifier.size(64.dp).background(activeTheme.cardColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                                                    if (editFrontPage) {
                                                        Box(
                                                            Modifier.size(24.dp).background(Color(0xFFD32F2F), CircleShape).clickable {
                                                                val updated = pinnedPackages.filterNot { it == app.packageName }
                                                                pinnedPackages = updated; savePinnedPackages(context, updated)
                                                            },
                                                            contentAlignment = Alignment.Center
                                                        ) { Icon(Icons.Default.Close, "Remove", tint = Color.White, modifier = Modifier.size(15.dp)) }
                                                    }
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(app.translatedName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                            }
                                        }
                                    }
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth().clickable {
                                    editFrontPage = false
                                    scope.launch { verticalPager.animateScrollToPage(1) }
                                }.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.85f))
                                Text(if (isKikuyu) "Apps Ciothe" else "Apps Duto", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            OutlinedTextField(
                                value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                                placeholder = { Text(activePack?.status_and_alerts?.get("search_placeholder") ?: "Many app ka...", color = Color.White.copy(alpha = 0.75f)) },
                                leadingIcon = { Icon(Icons.Default.Search, null, tint = activeTheme.accent) },
                                trailingIcon = {
                                    IconButton(onClick = { searchQuery = ""; scope.launch { verticalPager.animateScrollToPage(0) } }) {
                                        Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedContainerColor = Color.Black.copy(alpha = 0.35f), unfocusedContainerColor = Color.Black.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                items(drawerApps, key = { it.packageName }) { app ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(
                                            onClick = { openLauncherApp(context, app) { showPhoneScreen = true } },
                                            onLongClick = { pinDialogApp = app }
                                        ).padding(vertical = 4.dp)
                                    ) {
                                        if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                                        else Box(Modifier.size(64.dp).background(activeTheme.cardColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                                        Spacer(Modifier.height(6.dp))
                                        Text(app.translatedName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pinDialogApp?.let { target ->
        val pinned = target.packageName in pinnedPackages
        AlertDialog(
            onDismissRequest = { pinDialogApp = null },
            title = { Text(target.translatedName) },
            text = { Text(if (pinned) "Remove from Front Page?" else "Add to Front Page?") },
            confirmButton = {
                TextButton(onClick = {
                    val updated = if (pinned) pinnedPackages.filterNot { it == target.packageName } else (pinnedPackages + target.packageName).distinct()
                    pinnedPackages = updated; savePinnedPackages(context, updated); pinDialogApp = null
                }) { Text(if (pinned) "Remove" else "Add") }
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
                    Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) { Text("Set Default Launcher") }
                    OutlinedButton(onClick = { (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }, modifier = Modifier.fillMaxWidth()) { Text("Enable Dialect Keyboard") }
                }
            },
            confirmButton = { TextButton(onClick = { showSetupDialog = false }) { Text("OK") } }
        )
    }
}

fun openGoogleSearch(context: Context) {
    val googleApp = Intent(Intent.ACTION_WEB_SEARCH).setPackage("com.google.android.googlequicksearchbox")
    if (runCatching { context.startActivity(googleApp) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://" + "www." + "google.com"))) }
    }
}

fun openLauncherApp(context: Context, app: InstalledAppInfo, onOpenDialer: () -> Unit) {
    if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) onOpenDialer()
    else context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
}

fun loadPinnedPackages(context: Context, allApps: List<InstalledAppInfo>): List<String> {
    val saved = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).getString("front_page_pkgs", null)
    if (saved != null) return saved.split(",").filter { it.isNotBlank() }
    val priority = listOf("phone", "dialer", "messages", "messaging", "sim toolkit", "camera")
    val defaults = priority.mapNotNull { key -> allApps.find { it.originalName.equals(key, true) }?.packageName }.distinct().take(4)
    return if (defaults.size >= 4) defaults else (defaults + allApps.map { it.packageName }).distinct().take(4)
}

fun savePinnedPackages(context: Context, pkgs: List<String>) {
    context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).edit().putString("front_page_pkgs", pkgs.joinToString(",")).apply()
}

fun saveWallpaperFromUri(context: Context, uri: Uri): ImageBitmap? = runCatching {
    val file = File(context.filesDir, "custom_wallpaper.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
}.getOrNull()

fun loadSavedWallpaper(context: Context): ImageBitmap? = runCatching {
    val file = File(context.filesDir, "custom_wallpaper.jpg")
    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
}.getOrNull()
