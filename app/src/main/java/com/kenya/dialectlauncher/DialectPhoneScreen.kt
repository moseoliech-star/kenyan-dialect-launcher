package com.kenya.dialectlauncher

import android.Manifest
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*

data class CallItem(val name: String, val number: String, val type: Int, val time: String)
data class ContactItem(val id: Long, val lookupKey: String, val name: String, val number: String)
@Composable
fun DialectPhoneScreen(dialectId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isDholuo = dialectId.equals("dholuo", true)
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    val ui = remember(dialectId) { DialectRepository.getPack(dialectId)?.phone_ui.orEmpty() }

    val titleRecent = ui["recent_calls"] ?: when {
        isKikuyu -> "Thimũ cia Ica Ikuhĩ"
        isDholuo -> "Simu Machiegni"
        else -> "Recent Calls"
    }
    val tabAll = ui["tab_all"] ?: when { isKikuyu -> "Ciothe"; isDholuo -> "Duto"; else -> "All" }
    val tabMissed = ui["tab_missed"] ?: when { isKikuyu -> "Thimũ Itahũrĩtwo"; isDholuo -> "Ma Ok Imako"; else -> "Missed" }
    val tabContacts = ui["tab_contacts"] ?: when { isKikuyu -> "Andũ Akwa"; isDholuo -> "Joma Ang'eyo"; else -> "Contacts" }
    val tabDial = ui["tab_dial"] ?: when { isKikuyu -> "Hũũra Thimũ"; isDholuo -> "Goyo Simu"; else -> "Dial" }
    val missedLabel = ui["missed_label"] ?: when { isKikuyu -> "Thimũ ĩtahũrĩtwo"; isDholuo -> "Simu ma ok imako"; else -> "Missed call" }
    val searchHint = ui["search_contact"] ?: when { isKikuyu -> "Caria mũndũ..."; isDholuo -> "Many ng'ato..."; else -> "Search contact..." }
    val callBtnText = ui["call_btn"] ?: when { isKikuyu -> "Hũũra Thimũ"; isDholuo -> "Goyo Simu"; else -> "Call" }

    var tab by remember { mutableIntStateOf(0) }
    var dial by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var selectedNumber by remember { mutableStateOf<String?>(null) }
    var selectedContact by remember { mutableStateOf<ContactItem?>(null) }
    val perms = arrayOf(
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.GET_ACCOUNTS
    )
    var ok by remember {
        mutableStateOf(perms.take(2).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { r ->
        ok = perms.take(2).all { r[it] == true ||
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms) }
    val logs = remember(ok) { if (ok) fetchCallLogs(context) else emptyList() }
    val contacts = remember(ok) { if (ok) fetchContacts(context) else emptyList() }
    val contactsByDigits = remember(contacts) {
        contacts.associateBy { normalizeKenyanDigits(it.number) }
    }
    val filtered = remember(query, contacts) {
        if (query.isBlank()) contacts
        else contacts.filter { it.name.contains(query, true) || it.number.contains(query, true) }
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFFF7F8FA)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, null) }
                    Text(titleRecent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { selectedNumber = dial; selectedContact = null }) {
                    Icon(Icons.Default.PersonAdd, "Save Number", tint = Color(0xFF1B5E20))
                }
            }
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                listOf(tabAll, tabMissed, tabContacts, tabDial).forEachIndexed { idx, label ->
                    Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
                }
            }
            if (!ok && tab != 3) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Button(onClick = { launcher.launch(perms) }) {
                        Text(ui["grant_perm"] ?: when {
                            isKikuyu -> "Hingũra Thimũ & Andũ"
                            isDholuo -> "Yaw Simu gi Joma Ang'eyo"
                            else -> "Allow Calls & Contacts"
                        })
                    }
                }
            } else when (tab) {
                0, 1 -> {
                    val items = if (tab == 1) logs.filter { it.type == CallLog.Calls.MISSED_TYPE } else logs
                    LazyColumn(Modifier.weight(1f)) {
                        items(items) { c ->
                            val missed = c.type == CallLog.Calls.MISSED_TYPE
                            val matchedContact = contactsByDigits[normalizeKenyanDigits(c.number)]
                            val resolvedName = matchedContact?.name ?: c.name
                            val isSaved = matchedContact != null || c.name.isNotBlank()
                            val primaryTitle = if (isSaved) resolvedName else c.number
                            val subLine = when {
                                missed && isSaved -> "$missedLabel • ${c.time}"
                                missed -> "$missedLabel • ${c.number} • ${c.time}"
                                isSaved -> c.time
                                else -> "${c.number} • ${c.time}"
                            }
                            ListItem(
                                headlineContent = {
                                    Text(
                                        primaryTitle,
                                        color = if (missed) Color(0xFFD32F2F) else Color.Black,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                supportingContent = { Text(subLine) },
                                leadingContent = { Icon(if (missed) Icons.Default.CallMissed else Icons.Default.Call, null, tint = if (missed) Color(0xFFD32F2F) else Color(0xFF2E7D32)) },
                                trailingContent = {
                                    IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, "Call", tint = Color(0xFF1B5E20)) }
                                },
                                modifier = Modifier.clickable {
                                    selectedNumber = c.number
                                    selectedContact = matchedContact
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                2 -> Column(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                        placeholder = { Text(searchHint) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, null) } },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyColumn(Modifier.weight(1f)) {
                        items(filtered) { c ->
                            ListItem(
                                headlineContent = { Text(c.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(c.number) },
                                leadingContent = {
                                    Box(Modifier.size(40.dp).background(Color(0xFF1B5E20), CircleShape), contentAlignment = Alignment.Center) {
                                        Text(c.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                },
                                trailingContent = {
                                    IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, "Call", tint = Color(0xFF1B5E20)) }
                                },
                                modifier = Modifier.clickable {
                                    selectedNumber = c.number
                                    selectedContact = c
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
                3 -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    OutlinedTextField(
                        value = dial,
                        onValueChange = { input -> dial = input.filter { it.isDigit() || it in setOf('+', '*', '#', '-', ' ') } },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = {
                            IconButton(onClick = {
                                val cleaned = clipboard.getText()?.text.orEmpty().filter { it.isDigit() || it in setOf('+', '*', '#') }
                                if (cleaned.isNotEmpty()) dial += cleaned
                            }) { Icon(Icons.Default.ContentPaste, "Paste") }
                        },
                        trailingIcon = {
                            if (dial.isNotEmpty()) {
                                IconButton(onClick = { clipboard.setText(AnnotatedString(dial)) }) { Icon(Icons.Default.ContentCopy, "Copy") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    )
                    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { d ->
                                OutlinedButton(onClick = { dial += d }, shape = CircleShape, modifier = Modifier.size(72.dp).padding(4.dp)) {
                                    Text(d, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (dial.isNotEmpty()) {
                            IconButton(onClick = {
                                selectedNumber = dial
                                selectedContact = contactsByDigits[normalizeKenyanDigits(dial)]
                            }) {
                                Icon(Icons.Default.MoreVert, "Options", tint = Color(0xFF1976D2))
                            }
                        }
                        Button(
                            onClick = { if (dial.isNotBlank()) placeCall(context, dial) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.height(54.dp).width(150.dp)
                        ) {
                            Icon(Icons.Default.Call, null); Spacer(Modifier.width(6.dp))
                            Text(callBtnText, fontSize = 14.sp)
                        }
                        if (dial.isNotEmpty()) IconButton(onClick = { dial = dial.dropLast(1) }) { Icon(Icons.Default.Backspace, null) }
                    }
                }
            }
        }
    }

    selectedNumber?.let { target ->
        NumberActionDialog(
            context = context,
            number = target,
            existingContact = selectedContact,
            dialectId = dialectId,
            onCopy = {
                clipboard.setText(AnnotatedString(target))
                Toast.makeText(context, "Copied: $target", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { selectedNumber = null; selectedContact = null }
        )
    }
}
@Composable
fun NumberActionDialog(
    context: Context,
    number: String,
    existingContact: ContactItem?,
    dialectId: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDholuo = dialectId.equals("dholuo", true)
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    val pack = remember(dialectId) { DialectRepository.getPack(dialectId) }
    val smsLabel = pack?.launcher_tiles?.get("messages_sms")
        ?: when { isKikuyu -> "Ndeto (SMS)"; isDholuo -> "Ote (SMS)"; else -> "Message (SMS)" }
    val copyLabel = when { isKikuyu -> "Kobia Namba (Copy)"; isDholuo -> "Kop Namba (Copy)"; else -> "Copy Number" }
    val editLabel = when { isKikuyu -> "Harĩria Mũndũ (Edit Contact)"; isDholuo -> "Los Ng'ato (Edit Contact)"; else -> "Edit Contact" }
    val saveLabel = when { isKikuyu -> "Iga Namba (Save Contact)"; isDholuo -> "Kan Namba (Save Contact)"; else -> "Save Contact" }
    val newNumTitle = when { isKikuyu -> "Namba Njerũ"; isDholuo -> "Namba Manyien"; else -> "New Number" }

    val googleAccounts = remember {
        runCatching {
            AccountManager.get(context).getAccountsByType("com.google").map { it.name }
        }.getOrDefault(emptyList())
    }
    var accountMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(existingContact?.name ?: number.ifBlank { newNumTitle })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (number.isNotBlank()) {
                    OutlinedButton(onClick = { onCopy(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(copyLabel)
                    }
                    OutlinedButton(onClick = { openSms(context, number); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(smsLabel)
                    }
                    OutlinedButton(onClick = { openWhatsAppPackage(context, number, "com.whatsapp"); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("WhatsApp")
                    }
                    OutlinedButton(onClick = { openWhatsAppPackage(context, number, "com.whatsapp.w4b"); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("WhatsApp Business")
                    }
                }
                if (existingContact != null) {
                    Button(
                        onClick = { editExistingContact(context, existingContact); onDismiss() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(editLabel)
                    }
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Button(onClick = { accountMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(saveLabel)
                        }
                        DropdownMenu(expanded = accountMenuOpen, onDismissRequest = { accountMenuOpen = false }) {
                            googleAccounts.forEach { email ->
                                DropdownMenuItem(
                                    text = { Text("Gmail: $email") },
                                    onClick = { accountMenuOpen = false; saveNewContact(context, number, email); onDismiss() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Google / Gmail (Choose in Contacts)") },
                                onClick = { accountMenuOpen = false; saveNewContact(context, number, null); onDismiss() }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

fun normalizeKenyanDigits(number: String): String {
    val digits = number.filter { it.isDigit() }
    return when {
        digits.startsWith("0") && digits.length == 10 -> "254${digits.drop(1)}"
        (digits.startsWith("7") || digits.startsWith("1")) && digits.length == 9 -> "254$digits"
        else -> digits
    }
}

fun placeCall(context: Context, number: String) {
    val canCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    runCatching { context.startActivity(Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))) }
}

fun openSms(context: Context, number: String) = runCatching {
    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")))
}

fun openWhatsAppPackage(context: Context, number: String, pkg: String) {
    val intl = normalizeKenyanDigits(number)
    val chatUrl = "https://" + "api." + "whatsapp.com" + "/send?phone=$intl"
    val direct = Intent(Intent.ACTION_VIEW, Uri.parse(chatUrl)).setPackage(pkg)
    if (runCatching { context.startActivity(direct) }.isFailure) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(chatUrl))) }
    }
}

fun saveNewContact(context: Context, number: String, gmailAccount: String?) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        if (number.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
        if (!gmailAccount.isNullOrBlank()) {
            putExtra("com.android.contacts.extra.ACCOUNT_TYPE", "com.google")
            putExtra("com.android.contacts.extra.ACCOUNT_NAME", gmailAccount)
        }
    }
    runCatching { context.startActivity(intent) }
}

fun editExistingContact(context: Context, contact: ContactItem) {
    val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    val editIntent = Intent(Intent.ACTION_EDIT).apply {
        setDataAndType(lookupUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
        putExtra("finishActivityOnSaveCompleted", true)
    }
    runCatching { context.startActivity(editIntent) }
}

fun fetchCallLogs(context: Context): List<CallItem> {
    val list = mutableListOf<CallItem>()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && list.size < 60) {
                list.add(CallItem(c.getString(0) ?: "", c.getString(1) ?: "", c.getInt(2), fmt.format(Date(c.getLong(3)))))
            }
        }
    }
    return list
}

fun fetchContacts(context: Context): List<ContactItem> {
    val list = mutableListOf<ContactItem>()
    val seen = mutableSetOf<String>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val lookup = c.getString(1) ?: ""
                val n = c.getString(2) ?: continue
                val num = c.getString(3) ?: continue
                if (seen.add("$n|$num")) list.add(ContactItem(id, lookup, n, num))
            }
        }
    }
    return list
}
