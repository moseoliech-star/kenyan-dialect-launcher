package com.kenya.dialectlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeTrigger++
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeDialectScreen(homeTrigger: Int = 0) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE) }
    val dialects = remember { DialectRepository.loadAllDialects(context) }

    var selectedDialectId by remember {
        mutableStateOf(prefs.getString("instant_dialect_id", null) ?: "dholuo")
    }
    val savedFlowId by DialectRepository.getSelectedDialectId(context).collectAsState(initial = null)
    LaunchedEffect(savedFlowId) {
        val flowId = savedFlowId
        if (!flowId.isNullOrBlank() && flowId != selectedDialectId) {
            selectedDialectId = flowId
            prefs.edit().putString("instant_dialect_id", flowId).apply()
        }
    }

    val activePack = remember(selectedDialectId, dialects) {
        dialects.find { it.meta.dialect_id == selectedDialectId } ?: dialects.firstOrNull()
    }
    val activeId = activePack?.meta?.dialect_id ?: selectedDialectId

    LaunchedEffect(Unit) { BillingManager.init(context) }
    val isSubscribed by BillingManager.isSubscribed.collectAsState()
    var trialExpired by remember { mutableStateOf(BillingManager.isTrialExpired(context)) }
    var missedCallCount by remember { mutableIntStateOf(countUnreadMissedCalls(context)) }
    var installedCount by remember { mutableIntStateOf(-1) }
    var appRefreshKey by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val currentCount = runCatching {
                    context.packageManager.getInstalledApplications(0).size
                }.getOrDefault(installedCount)
                if (installedCount != -1 && currentCount != installedCount) {
                    appRefreshKey++
                }
                installedCount = currentCount
                missedCallCount = countUnreadMissedCalls(context)
                BillingManager.refreshPurchases()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
    var draggingSlot by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val activeTheme = launcherThemes[(if (themeIndex == 0) 0 else themeIndex - 1) % launcherThemes.size]

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) customWallpaper = saveWallpaperFromUri(context, uri)
    }

    LaunchedEffect(activeId, isSubscribed) {
        while (true) {
            val now = Date()
            currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            currentDate = formatDialectDate(now, activeId)
            trialExpired = !isSubscribed && BillingManager.remainingTrialMillis(context) <= 0L
            missedCallCount = countUnreadMissedCalls(context)
            delay(15_000L)
        }
    }
    var rawApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    LaunchedEffect(appRefreshKey) {
        rawApps = withContext(Dispatchers.IO) { loadTranslatedApps(context, "en") }
    }
    val allApps = remember(rawApps, activeId) {
        rawApps.map { app ->
            app.copy(translatedName = translateAppLabel(app.originalName, activeId))
        }.sortedBy { it.translatedName.lowercase() }
    }
    var homeSlots by remember { mutableStateOf(loadSavedSlotsOnly(context)) }
    LaunchedEffect(allApps) {
        if (allApps.isNotEmpty() && homeSlots.all { it.isEmpty() }) {
            val defaults = buildDefaultSlots(allApps)
            homeSlots = defaults
            saveHomeSlots(context, defaults)
        }
    }
    val totalHPages = remember(homeSlots) { (homeSlots.size / 16).coerceAtLeast(2) }
    val drawerApps = remember(searchQuery, allApps) {
        if (searchQuery.isBlank()) allApps
        else allApps.filter {
            it.translatedName.contains(searchQuery, true) || it.originalName.contains(searchQuery, true)
        }
    }
    val verticalPager = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val horizontalPager = rememberPagerState(initialPage = 0, pageCount = { totalHPages })

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            showPhoneScreen = false; showSetupDialog = false; editFrontPage = false; searchQuery = ""
            verticalPager.animateScrollToPage(0)
            horizontalPager.animateScrollToPage(0)
        }
    }

    if (showPhoneScreen && !trialExpired) {
        BackHandler {
            showPhoneScreen = false
            missedCallCount = countUnreadMissedCalls(context)
        }
        DialectPhoneScreen(dialectId = activeId) {
            showPhoneScreen = false
            missedCallCount = countUnreadMissedCalls(context)
        }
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
    val googleHint = remember(activePack) {
        val raw = activePack?.status_and_alerts?.get("search_placeholder") ?: "Search..."
        raw.substringBefore(" ").ifBlank { "Search" } + "..."
    }
    val allAppsLabel = remember(activePack) {
        val allWord = activePack?.phone_ui?.get("tab_all") ?: "All"
        "Apps $allWord"
    }

    Box(Modifier.fillMaxSize()) {
        if (customWallpaper != null) {
            Image(customWallpaper!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .then(bgModifier)
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(Unit) {
                    var totalDy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDy = 0f },
                        onVerticalDrag = { _, dragAmount -> totalDy += dragAmount },
                        onDragEnd = { if (totalDy > 95f) expandNotificationShade(context) }
                    )
                }
        ) {
            Column(Modifier.fillMaxSize()) {
                Surface(
                    onClick = { showSetupDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.36f),
                    border = BorderStroke(1.dp, activeTheme.accent.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(42.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Language, null, tint = activeTheme.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                activePack?.meta?.display_name ?: "Dholuo (Joluo)",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Settings", color = activeTheme.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.Tune, "Settings & Dialects", tint = activeTheme.accent, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentTime, fontSize = 42.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 44.sp)
                        Text(
                            currentDate,
                            fontSize = 14.sp,
                            color = activeTheme.accent,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            editFrontPage = !editFrontPage
                            scope.launch { verticalPager.animateScrollToPage(0) }
                        },
                        modifier = Modifier
                            .background(if (editFrontPage) Color(0xFFD32F2F) else Color.Black.copy(alpha = 0.35f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .size(40.dp)
                    ) {
                        Icon(if (editFrontPage) Icons.Default.Check else Icons.Default.Edit, "Edit Home Apps", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                VerticalPager(
                    state = verticalPager,
                    userScrollEnabled = draggingSlot == -1,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { vPage ->
                    if (vPage == 0) {
                        Column(Modifier.fillMaxSize()) {
                            Surface(
                                onClick = { openGoogleSearch(context, voice = false) },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.95f),
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, Color.White),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(50.dp)
                            ) {
                                Row(Modifier.padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            buildAnnotatedString {
                                                withStyle(SpanStyle(color = Color(0xFF4285F4), fontWeight = FontWeight.Bold)) { append("G") }
                                                withStyle(SpanStyle(color = Color(0xFFEA4335), fontWeight = FontWeight.Bold)) { append("o") }
                                                withStyle(SpanStyle(color = Color(0xFFFBBC05), fontWeight = FontWeight.Bold)) { append("o") }
                                                withStyle(SpanStyle(color = Color(0xFF4285F4), fontWeight = FontWeight.Bold)) { append("g") }
                                                withStyle(SpanStyle(color = Color(0xFF34A853), fontWeight = FontWeight.Bold)) { append("l") }
                                                withStyle(SpanStyle(color = Color(0xFFEA4335), fontWeight = FontWeight.Bold)) { append("e") }
                                            },
                                            fontSize = 19.sp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(googleHint, color = Color.Gray, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { openGoogleSearch(context, voice = true) }) {
                                        Icon(Icons.Default.Mic, "Voice Search", tint = Color(0xFF4285F4), modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                            HorizontalPager(
                                state = horizontalPager,
                                userScrollEnabled = draggingSlot == -1,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) { hPage ->
                                val baseSlot = hPage * 16
                                val appMap = remember(allApps) { allApps.associateBy { it.packageName } }
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    val colW = (constraints.maxWidth / 4f).coerceAtLeast(1f)
                                    val rowH = (constraints.maxHeight / 4f).coerceAtLeast(1f)
                                    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                                        for (r in 0..3) {
                                            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                                for (c in 0..3) {
                                                    val slotIdx = baseSlot + r * 4 + c
                                                    val pkg = homeSlots.getOrElse(slotIdx) { "" }
                                                    val app = if (pkg.isNotEmpty()) appMap[pkg] else null
                                                    val isPhoneApp = app != null && (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true))
                                                    val isDragging = draggingSlot == slotIdx
                                                    val latestSlots by rememberUpdatedState(homeSlots)
                                                    val latestSlotIdx by rememberUpdatedState(slotIdx)
                                                    val latestBase by rememberUpdatedState(baseSlot)
                                                    val latestColW by rememberUpdatedState(colW)
                                                    val latestRowH by rememberUpdatedState(rowH)
                                                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                                        if (app != null) {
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
                                                                            val updated = latestSlots.toMutableList().apply { this[latestSlotIdx] = "" }
                                                                            homeSlots = updated; saveHomeSlots(context, updated)
                                                                        } else openLauncherApp(context, app) { showPhoneScreen = true }
                                                                    }
                                                                    .pointerInput(Unit) {
                                                                        detectDragGesturesAfterLongPress(
                                                                            onDragStart = {
                                                                                draggingSlot = latestSlotIdx
                                                                                dragOffset = Offset.Zero
                                                                            },
                                                                            onDrag = { change, amount ->
                                                                                change.consume()
                                                                                dragOffset += amount
                                                                            },
                                                                            onDragEnd = {
                                                                                val targetCol = (c + (dragOffset.x / latestColW).roundToInt()).coerceIn(0, 3)
                                                                                val targetRow = (r + (dragOffset.y / latestRowH).roundToInt()).coerceIn(0, 3)
                                                                                val targetSlot = latestBase + targetRow * 4 + targetCol
                                                                                if (targetSlot != latestSlotIdx && targetSlot in latestSlots.indices) {
                                                                                    val updated = latestSlots.toMutableList()
                                                                                    val moved = updated[latestSlotIdx]
                                                                                    updated[latestSlotIdx] = updated[targetSlot]
                                                                                    updated[targetSlot] = moved
                                                                                    homeSlots = updated; saveHomeSlots(context, updated)
                                                                                }
                                                                                draggingSlot = -1; dragOffset = Offset.Zero
                                                                            },
                                                                            onDragCancel = { draggingSlot = -1; dragOffset = Offset.Zero }
                                                                        )
                                                                    }
                                                                    .padding(vertical = 2.dp)
                                                            ) {
                                                                Box(contentAlignment = Alignment.TopEnd) {
                                                                    if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                                                                    else Box(Modifier.size(64.dp).background(activeTheme.cardColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                                                                    if (editFrontPage) {
                                                                        Box(
                                                                            Modifier.size(24.dp).background(Color(0xFFD32F2F), CircleShape).clickable {
                                                                                val updated = latestSlots.toMutableList().apply { this[latestSlotIdx] = "" }
                                                                                homeSlots = updated; saveHomeSlots(context, updated)
                                                                            },
                                                                            contentAlignment = Alignment.Center
                                                                        ) { Icon(Icons.Default.Close, "Remove", tint = Color.White, modifier = Modifier.size(15.dp)) }
                                                                    } else if (isPhoneApp && missedCallCount > 0) {
                                                                        Box(
                                                                            Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                                                                .background(Color(0xFFD32F2F), CircleShape)
                                                                                .border(1.5.dp, Color.White, CircleShape)
                                                                                .padding(horizontal = 5.dp),
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Text(
                                                                                if (missedCallCount > 9) "9+" else missedCallCount.toString(),
                                                                                color = Color.White,
                                                                                fontSize = 11.sp,
                                                                                fontWeight = FontWeight.Bold
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                                Spacer(Modifier.height(4.dp))
                                                                Text(app.translatedName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (p in 0 until totalHPages) {
                                    val selected = horizontalPager.currentPage == p
                                    Box(
                                        Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(if (selected) 8.dp else 6.dp)
                                            .background(
                                                if (selected) activeTheme.accent else Color.White.copy(alpha = 0.45f),
                                                CircleShape
                                            )
                                    )
                                }
                                if (editFrontPage && totalHPages < 5) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = {
                                            val updated = homeSlots + List(16) { "" }
                                            homeSlots = updated
                                            saveHomeSlots(context, updated)
                                            scope.launch { horizontalPager.animateScrollToPage(totalHPages) }
                                        },
                                        shape = CircleShape,
                                        color = activeTheme.accent,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, "Add Page", tint = Color.Black, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth().clickable {
                                    editFrontPage = false
                                    scope.launch { verticalPager.animateScrollToPage(1) }
                                }.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.85f))
                                Text(allAppsLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            }
                        }
                    } else {
Column(Modifier.fillMaxSize()) {
                            OutlinedTextField(
                                value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                                placeholder = { Text(activePack?.status_and_alerts?.get("search_placeholder") ?: "Search app...", color = Color.White.copy(alpha = 0.75f)) },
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
                                    val isPhoneApp = app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(
                                            onClick = { openLauncherApp(context, app) { showPhoneScreen = true } },
                                            onLongClick = { pinDialogApp = app }
                                        ).padding(vertical = 4.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                                            else Box(Modifier.size(64.dp).background(activeTheme.cardColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                                            if (isPhoneApp && missedCallCount > 0) {
                                                Box(
                                                    Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                                        .background(Color(0xFFD32F2F), CircleShape)
                                                        .border(1.5.dp, Color.White, CircleShape)
                                                        .padding(horizontal = 5.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        if (missedCallCount > 9) "9+" else missedCallCount.toString(),
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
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

Part 9 of 11 (Press Enter twice below Part 8)

kotlin
    pinDialogApp?.let { target ->
        val isPinned = target.packageName in homeSlots
        AlertDialog(
            onDismissRequest = { pinDialogApp = null },
            title = { Text(target.translatedName, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val updated = homeSlots.toMutableList()
                            if (isPinned) {
                                for (i in updated.indices) if (updated[i] == target.packageName) updated[i] = ""
                            } else {
                                val emptyIdx = updated.indexOfFirst { it.isEmpty() }
                                if (emptyIdx != -1) updated[emptyIdx] = target.packageName
                                else updated.addAll(listOf(target.packageName) + List(15) { "" })
                            }
                            homeSlots = updated; saveHomeSlots(context, updated); pinDialogApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (isPinned) Icons.Default.RemoveCircleOutline else Icons.Default.AddToHomeScreen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPinned) "Remove from Home Screen" else "Add to Home Screen")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            pinDialogApp = null
                            openAppInfoSettings(context, pkg)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Info, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("App Info & Settings")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            val label = target.originalName
                            pinDialogApp = null
                            shareAppPackage(context, label, pkg)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share App")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            pinDialogApp = null
                            uninstallAppPackage(context, pkg)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Uninstall App")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pinDialogApp = null }) { Text("Cancel") } }
        )
    }
Use code with caution.

Part 10 of 11 (Press Enter twice below Part 9)

kotlin
    if (showSetupDialog) {
        var dialectFilter by remember { mutableStateOf("") }
        val filteredDialects = remember(dialectFilter, dialects) {
            if (dialectFilter.isBlank()) dialects
            else dialects.filter { it.meta.display_name.contains(dialectFilter, true) || it.meta.english_name.contains(dialectFilter, true) }
        }
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text(activePack?.onboarding_wizard?.get("welcome_title") ?: "Kenyan Dialect Launcher (${dialects.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dialectFilter, onValueChange = { dialectFilter = it }, singleLine = true,
                        placeholder = { Text("Search ${dialects.size} tribes / dialects...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (dialectFilter.isNotEmpty()) IconButton(onClick = { dialectFilter = "" }) { Icon(Icons.Default.Clear, null) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                        filteredDialects.forEach { d ->
                            val selected = d.meta.dialect_id == activePack?.meta?.dialect_id
                            OutlinedButton(
                                onClick = {
                                    selectedDialectId = d.meta.dialect_id
                                    prefs.edit().putString("instant_dialect_id", d.meta.dialect_id).apply()
                                    scope.launch { DialectRepository.saveSelectedDialectId(context, d.meta.dialect_id) }
                                    showSetupDialog = false
                                },
                                colors = if (selected) ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFE8F5E9)) else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("${d.meta.display_name} (${d.meta.english_name})") }
                        }
                    }
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showSetupDialog = false; photoPicker.launch("image/*") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Gallery Wallpaper", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                if (customWallpaper != null) {
                                    File(context.filesDir, "custom_wallpaper.jpg").delete()
                                    customWallpaper = null; themeIndex = 0
                                } else themeIndex = (themeIndex + 1) % (launcherThemes.size + 1)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Switch Theme", fontSize = 12.sp) }
                    }
                    Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) { Text("Set Default Launcher") }
                    OutlinedButton(onClick = { (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }, modifier = Modifier.fillMaxWidth()) { Text("Enable Dialect Keyboard") }
                }
            },
            confirmButton = { TextButton(onClick = { showSetupDialog = false }) { Text("OK") } }
        )
    }

    if (trialExpired) {
        SubscriptionPaywallDialog(activePack = activePack)
    }
}
Use code with caution.

Part 11 of 11 (Press Enter twice below Part 10, then click Commit changes)

kotlin
fun countUnreadMissedCalls(context: Context): Int {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return 0
    return runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
            arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            null
        )?.use { it.count } ?: 0
    }.getOrDefault(0)
}

@SuppressLint("WrongConstant", "PrivateApi")
fun expandNotificationShade(context: Context) {
    runCatching {
        val service = context.getSystemService("statusbar")
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        statusBarManager.getMethod("expandNotificationsPanel").invoke(service)
    }
}

fun uninstallAppPackage(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun openAppInfoSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun shareAppPackage(context: Context, appName: String, packageName: String) {
    val playUrl = "https://" + "play." + "google.com" + "/store/apps/details?id=$packageName"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, appName)
        putExtra(Intent.EXTRA_TEXT, "$appName: $playUrl")
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Share $appName").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openGoogleSearch(context: Context, voice: Boolean = false) {
    val action = if (voice) "android.speech.action.WEB_SEARCH" else Intent.ACTION_WEB_SEARCH
    val googleApp = Intent(action).setPackage("com.google.android.googlequicksearchbox")
    if (runCatching { context.startActivity(googleApp) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://" + "www." + "google.com"))) }
    }
}

fun openLauncherApp(context: Context, app: InstalledAppInfo, onOpenDialer: () -> Unit) {
    if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) {
        val prefs = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
        val activeDialect = prefs.getString("instant_dialect_id", "dholuo") ?: "dholuo"
        val intent = Intent(context, PhoneActivity::class.java).apply {
            putExtra("dialect_id", activeDialect)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } else {
        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
    }
}

fun loadSavedSlotsOnly(context: Context): List<String> {
    val saved = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).getString("home_slots_v2", null)
    if (saved != null) {
        val list = saved.split("|").toMutableList()
        while (list.size < 32) list.add("")
        return list
    }
    return List(32) { "" }
}

fun buildDefaultSlots(allApps: List<InstalledAppInfo>): List<String> {
    val priority = listOf("phone", "dialer", "messages", "messaging", "sim toolkit", "camera")
    val defaults = priority.mapNotNull { key -> allApps.find { it.originalName.equals(key, true) }?.packageName }.distinct().take(4)
    val slots = MutableList(32) { "" }
    defaults.forEachIndexed { idx, pkg -> slots[12 + idx] = pkg }
    return slots
}

fun saveHomeSlots(context: Context, slots: List<String>) {
    context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).edit().putString("home_slots_v2", slots.joinToString("|")).apply()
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
Use code with caution.
Once you commit MainActivity.kt (Parts 1 through 11), BillingManager.kt, and PaywallDialog.kt, check Actions and let me know when the build turns green (✓) so we can generate your signed .aab release bundle for Google Play Console!
Try without personalization

There is spillage between part 7 and 8

Here is that spilled block cleanly wrapped into Part 7B of 11—paste it right after Part 7 (and before Part 8) inside MainActivity.kt, then continue with Parts 8 through 11.

Part 7B of 11 (Paste right below Part 7, before Part 8)

kotlin
                                }
                                if (editFrontPage && totalHPages < 5) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = {
                                            val updated = homeSlots + List(16) { "" }
                                            homeSlots = updated
                                            saveHomeSlots(context, updated)
                                            scope.launch { horizontalPager.animateScrollToPage(totalHPages) }
                                        },
                                        shape = CircleShape,
                                        color = activeTheme.accent,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, "Add Page", tint = Color.Black, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth().clickable {
                                    editFrontPage = false
                                    scope.launch { verticalPager.animateScrollToPage(1) }
                                }.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.85f))
                                Text(allAppsLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            }
                        }
                    } else {
Use code with caution.
Once you paste Part 7B right after Part 7 (followed by Parts 8 through 11) and click Commit changes..., check Actions and let me know when the build turns green (✓)!
Try without personalization
    pinDialogApp?.let { target ->
        val isPinned = target.packageName in homeSlots
        AlertDialog(
            onDismissRequest = { pinDialogApp = null },
            title = { Text(target.translatedName, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val updated = homeSlots.toMutableList()
                            if (isPinned) {
                                for (i in updated.indices) if (updated[i] == target.packageName) updated[i] = ""
                            } else {
                                val emptyIdx = updated.indexOfFirst { it.isEmpty() }
                                if (emptyIdx != -1) updated[emptyIdx] = target.packageName
                                else updated.addAll(listOf(target.packageName) + List(15) { "" })
                            }
                            homeSlots = updated; saveHomeSlots(context, updated); pinDialogApp = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (isPinned) Icons.Default.RemoveCircleOutline else Icons.Default.AddToHomeScreen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPinned) "Remove from Home Screen" else "Add to Home Screen")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            pinDialogApp = null
                            openAppInfoSettings(context, pkg)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Info, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("App Info & Settings")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            val label = target.originalName
                            pinDialogApp = null
                            shareAppPackage(context, label, pkg)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share App")
                    }
                    OutlinedButton(
                        onClick = {
                            val pkg = target.packageName
                            pinDialogApp = null
                            uninstallAppPackage(context, pkg)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Uninstall App")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pinDialogApp = null }) { Text("Cancel") } }
        )
    }
    if (showSetupDialog) {
        var dialectFilter by remember { mutableStateOf("") }
        val filteredDialects = remember(dialectFilter, dialects) {
            if (dialectFilter.isBlank()) dialects
            else dialects.filter { it.meta.display_name.contains(dialectFilter, true) || it.meta.english_name.contains(dialectFilter, true) }
        }
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text(activePack?.onboarding_wizard?.get("welcome_title") ?: "Kenyan Dialect Launcher (${dialects.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dialectFilter, onValueChange = { dialectFilter = it }, singleLine = true,
                        placeholder = { Text("Search ${dialects.size} tribes / dialects...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (dialectFilter.isNotEmpty()) IconButton(onClick = { dialectFilter = "" }) { Icon(Icons.Default.Clear, null) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                        filteredDialects.forEach { d ->
                            val selected = d.meta.dialect_id == activePack?.meta?.dialect_id
                            OutlinedButton(
                                onClick = {
                                    selectedDialectId = d.meta.dialect_id
                                    prefs.edit().putString("instant_dialect_id", d.meta.dialect_id).apply()
                                    scope.launch { DialectRepository.saveSelectedDialectId(context, d.meta.dialect_id) }
                                    showSetupDialog = false
                                },
                                colors = if (selected) ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFE8F5E9)) else ButtonDefaults.outlinedButtonColors(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("${d.meta.display_name} (${d.meta.english_name})") }
                        }
                    }
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showSetupDialog = false; photoPicker.launch("image/*") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Gallery Wallpaper", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                if (customWallpaper != null) {
                                    File(context.filesDir, "custom_wallpaper.jpg").delete()
                                    customWallpaper = null; themeIndex = 0
                                } else themeIndex = (themeIndex + 1) % (launcherThemes.size + 1)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Switch Theme", fontSize = 12.sp) }
                    }
                    Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) { Text("Set Default Launcher") }
                    OutlinedButton(onClick = { (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }, modifier = Modifier.fillMaxWidth()) { Text("Enable Dialect Keyboard") }
                }
            },
            confirmButton = { TextButton(onClick = { showSetupDialog = false }) { Text("OK") } }
        )
    }

    if (trialExpired) {
        SubscriptionPaywallDialog(activePack = activePack)
    }
}
fun countUnreadMissedCalls(context: Context): Int {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return 0
    return runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NEW} = 1",
            arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            null
        )?.use { it.count } ?: 0
    }.getOrDefault(0)
}

@SuppressLint("WrongConstant", "PrivateApi")
fun expandNotificationShade(context: Context) {
    runCatching {
        val service = context.getSystemService("statusbar")
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        statusBarManager.getMethod("expandNotificationsPanel").invoke(service)
    }
}

fun uninstallAppPackage(context: Context, packageName: String) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun openAppInfoSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

fun shareAppPackage(context: Context, appName: String, packageName: String) {
    val playUrl = "https://" + "play." + "google.com" + "/store/apps/details?id=$packageName"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, appName)
        putExtra(Intent.EXTRA_TEXT, "$appName: $playUrl")
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Share $appName").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openGoogleSearch(context: Context, voice: Boolean = false) {
    val action = if (voice) "android.speech.action.WEB_SEARCH" else Intent.ACTION_WEB_SEARCH
    val googleApp = Intent(action).setPackage("com.google.android.googlequicksearchbox")
    if (runCatching { context.startActivity(googleApp) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://" + "www." + "google.com"))) }
    }
}

fun openLauncherApp(context: Context, app: InstalledAppInfo, onOpenDialer: () -> Unit) {
    if (app.originalName.equals("Phone", true) || app.originalName.equals("Dialer", true)) {
        val prefs = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
        val activeDialect = prefs.getString("instant_dialect_id", "dholuo") ?: "dholuo"
        val intent = Intent(context, PhoneActivity::class.java).apply {
            putExtra("dialect_id", activeDialect)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } else {
        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
    }
}

fun loadSavedSlotsOnly(context: Context): List<String> {
    val saved = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).getString("home_slots_v2", null)
    if (saved != null) {
        val list = saved.split("|").toMutableList()
        while (list.size < 32) list.add("")
        return list
    }
    return List(32) { "" }
}

fun buildDefaultSlots(allApps: List<InstalledAppInfo>): List<String> {
    val priority = listOf("phone", "dialer", "messages", "messaging", "sim toolkit", "camera")
    val defaults = priority.mapNotNull { key -> allApps.find { it.originalName.equals(key, true) }?.packageName }.distinct().take(4)
    val slots = MutableList(32) { "" }
    defaults.forEachIndexed { idx, pkg -> slots[12 + idx] = pkg }
    return slots
}

fun saveHomeSlots(context: Context, slots: List<String>) {
    context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE).edit().putString("home_slots_v2", slots.joinToString("|")).apply()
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
