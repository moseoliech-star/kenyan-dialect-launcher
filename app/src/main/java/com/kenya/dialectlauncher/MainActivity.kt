                    OutlinedTextField(
                        value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                        placeholder = { Text(activePack?.status_and_alerts?.get("search_placeholder") ?: "Many app ka...", color = Color.White.copy(alpha = 0.75f)) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = activeTheme.accent) },
                        trailingIcon = { IconButton(onClick = { showAllApps = false; searchQuery = "" }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) } },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedContainerColor = Color.Black.copy(alpha = 0.35f), unfocusedContainerColor = Color.Black.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(drawerApps, key = { it.packageName }) { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(
                                    onClick = { openLauncherApp(context, app) { showPhoneScreen = true } },
                                    onLongClick = { pinDialogApp = app }
                                ).padding(vertical = 4.dp)
                            ) {
                                if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                                else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
                                Spacer(Modifier.height(6.dp))
                                Text(app.translatedName, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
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
                    val updated = if (pinned) pinnedPackages.filterNot { it == target.packageName } else (pinnedPackages + target.packageName).distinct().take(16)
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
    var showAllApps by remember { mutableStateOf(false) }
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
    val frontApps = remember(allApps, pinnedPackages) {
        pinnedPackages.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
    }
    val drawerApps = remember(searchQuery, allApps) {
        if (searchQuery.isBlank()) allApps
        else allApps.filter {
            it.translatedName.contains(searchQuery, true) || it.originalName.contains(searchQuery, true)
        }
    }

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            showPhoneScreen = false
            showSetupDialog = false
            showAllApps = false
            editFrontPage = false
            searchQuery = ""
        }
    }

    if (showPhoneScreen) {
        BackHandler { showPhoneScreen = false }
        DialectPhoneScreen(dialectId = activePack?.meta?.dialect_id ?: "dholuo") { showPhoneScreen = false }
        return
    }
    BackHandler {
        if (editFrontPage) editFrontPage = false
        else if (showAllApps) { showAllApps = false; searchQuery = "" }
    }
    val bgModifier = when {
        customWallpaper != null -> Modifier.background(Color.Black.copy(alpha = 0.25f))
        themeIndex == 0 -> Modifier.background(Color.Black.copy(alpha = 0.22f))
        else -> Modifier.background(Brush.verticalGradient(activeTheme.colors))
    }
    val cellW = with(density) { 86.dp.toPx() }
    val cellH = with(density) { 104.dp.toPx() }
    val swipeThreshold = with(density) { 55.dp.toPx() }

    Box(
        Modifier.fillMaxSize().pointerInput(showAllApps, draggingPkg, editFrontPage) {
            var totalDragY = 0f
            detectVerticalDragGestures(
                onDragStart = { totalDragY = 0f },
                onVerticalDrag = { _, dragAmount ->
                    if (draggingPkg == null && !editFrontPage) {
                        totalDragY += dragAmount
                        if (!showAllApps && totalDragY < -swipeThreshold) {
                            showAllApps = true; totalDragY = 0f
                        } else if (showAllApps && totalDragY > swipeThreshold * 1.6f) {
                            showAllApps = false; searchQuery = ""; totalDragY = 0f
                        }
                    }
                }
            )
        }
    ) {
        if (customWallpaper != null) {
            Image(customWallpaper!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().then(bgModifier).statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(currentTime, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(currentDate, fontSize = 13.sp, color = activeTheme.accent, fontWeight = FontWeight.Medium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { editFrontPage = !editFrontPage; showAllApps = false },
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
                if (!showAllApps) {
                    Spacer(Modifier.weight(1f))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        userScrollEnabled = false,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                    ) {
                        itemsIndexed(frontApps, key = { _, app -> app.packageName }) { idx, app ->
                            val isDragging = draggingPkg == app.packageName
                            val dragMod = if (!editFrontPage) {
                                Modifier.pointerInput(app.packageName, frontApps.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { draggingPkg = app.packageName; dragOffset = Offset.Zero },
                                        onDrag = { change, amount -> change.consume(); dragOffset += amount },
                                        onDragEnd = {
                                            val list = pinnedPackages.toMutableList()
                                            val target = (idx + (dragOffset.y / cellH).roundToInt() * 4 + (dragOffset.x / cellW).roundToInt()).coerceIn(0, frontApps.lastIndex)
                                            if (target != idx) { val item = list.removeAt(idx); list.add(target, item) }
                                            pinnedPackages = list; savePinnedPackages(context, list)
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
                                    if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                                    else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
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
                                Text(app.translatedName, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().clickable { showAllApps = true; editFrontPage = false }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.85f))
                        Text(if (isKikuyu) "Apps Ciothe" else "Apps Duto", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                        placeholder = { Text(activePack?.status_and_alerts?.get("search_placeholder") ?: "Many app ka...", color = Color.White.copy(alpha = 0.75f)) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = activeTheme.accent) },
                        trailingIcon = { IconButton(onClick = { showAllApps = false; searchQuery = "" }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) } },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedContainerColor = Color.Black.copy(alpha = 0.35f), unfocusedContainerColor = Color.Black.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(drawerApps, key = { it.packageName }) { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(
                                    onClick = { openLauncherApp(context, app) { showPhoneScreen = true } },
                                    onLongClick = { pinDialogApp = app }
                                ).padding(vertical = 4.dp)
                            ) {
                                if (app.icon != null) Image(app.icon, app.translatedName, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                                else Box(Modifier.size(54.dp).background(activeTheme.cardColor, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Apps, null, tint = Color.White) }
                                Spacer(Modifier.height(6.dp))
                                Text(app.translatedName, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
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
                    val updated = if (pinned) pinnedPackages.filterNot { it == target.packageName } else (pinnedPackages + target.packageName).distinct().take(16)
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
