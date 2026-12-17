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

data class CallItem(val id: Long, val name: String, val number: String, val type: Int, val time: String)
data class ContactItem(val id: Long, val lookupKey: String, val name: String, val number: String)
data class PhoneActionLabels(
    val copy: String,
    val sms: String,
    val editContact: String,
    val saveContact: String,
    val deleteContact: String,
    val deleteLog: String,
    val clearAllTitle: String,
    val newNumber: String
)
fun getPhoneActionLabels(dialectId: String): PhoneActionLabels {
    val pack = DialectRepository.getPack(dialectId)
    val key = "${dialectId} ${pack?.meta?.english_name.orEmpty()} ${pack?.meta?.display_name.orEmpty()}".lowercase()
    val rawSms = pack?.launcher_tiles?.get("messages_sms")
        ?.replace("(SMS)", "", ignoreCase = true)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    return when {
        key.contains("luo") -> PhoneActionLabels("Kop Namba", rawSms ?: "Ote", "Los Ng'ato", "Kan Namba", "Ruch Ng'ato", "Ruch Simu Ni", "Ruch Simu Duto?", "Namba Manyien")
        key.contains("kikuyu") || key.contains("gikuyu") || key.contains("embu") || key.contains("mbeere") -> PhoneActionLabels("Kobia Namba", rawSms ?: "Ndeto", "Harĩria Mũndũ", "Iga Namba", "Tharia Mũndũ", "Tharia Thimũ Ĩno", "Tharia Thimũ Ciothe?", "Namba Njerũ")
        key.contains("meru") || key.contains("chuka") || key.contains("igembe") || key.contains("tigania") || key.contains("imenti") || key.contains("tharaka") -> PhoneActionLabels("Kobia Namba", rawSms ?: "Nteto", "Thondeka Mũntũ", "Ĩka Namba", "Tharia Mũntũ", "Tharia Thimũ Ĩno", "Tharia Thimũ Cionthe?", "Namba Njĩrũ")
        key.contains("kamba") -> PhoneActionLabels("Kovia Namba", rawSms ?: "Ũtũmani", "Seũvya Mũndũ", "Ia Namba", "Vuta Mũndũ", "Vuta Simũ Ĩno", "Vuta Simũ Syonthe?", "Namba Nzaũ")
        key.contains("kalenjin") || key.contains("kipsigis") || key.contains("nandi") || key.contains("tugen") || key.contains("keiyo") || key.contains("marakwet") || key.contains("sabaot") || key.contains("pokot") || key.contains("ogiek") -> PhoneActionLabels("Kikop Namba", rawSms ?: "Ng'alek", "Yai Chiito", "Konor Namba", "Iste Chiito", "Iste Simoit Ni", "Iste Simoisiek Tugul?", "Namba Ne Leel")
        key.contains("luhya") || key.contains("bukusu") || key.contains("maragoli") || key.contains("logooli") || key.contains("wanga") || key.contains("tiriki") || key.contains("idakho") || key.contains("suba") -> PhoneActionLabels("Kopia Esinamba", rawSms ?: "Amakhuwa", "Lunjia Omundu", "Bikha Esinamba", "Sasia Omundu", "Sasia Esimu Yino", "Sasia Tsisimu Tsiosi?", "Esinamba Imbia")
        key.contains("gusii") || key.contains("kisii") || key.contains("kuria") -> PhoneActionLabels("Kobia Enamba", rawSms ?: "Amang'ana", "Rwania Omonto", "Beka Enamba", "Saria Omonto", "Saria Esimu Eye", "Saria Chisimu Chionsi?", "Enamba Enyia")
        key.contains("sheng") -> PhoneActionLabels("Kop Namba", rawSms ?: "Rada", "Edit Bazenga", "Save Bazenga", "Toa Bazenga", "Toa Gwara Hii", "Toa Ma-Gwara Zote?", "Namba Mpya")
        key.contains("maasai") || key.contains("maa") || key.contains("samburu") || key.contains("ilchamus") || key.contains("elmolo") || key.contains("yaaku") -> PhoneActionLabels("Iput Enamba", rawSms ?: "Ilomon", "Itodol Oltung'ani", "Isuj Enamba", "Iwuang'ie Oltung'ani", "Iwuang'ie Esimu Ena", "Iwuang'ie Isimui Pookin?", "Enamba Ng'ejuk")
        key.contains("somali") || key.contains("rendille") || key.contains("boni") || key.contains("dasenach") -> PhoneActionLabels("Koobi Lambarka", rawSms ?: "Farriimo", "Wax ka Beddel Qofka", "Kaydi Lambarka", "Tirtir Qofka", "Tirtir Wicitaankan", "Tirtir Dhammaan Wicitaannada?", "Lambar Cusub")
        key.contains("borana") || key.contains("gabra") || key.contains("orma") || key.contains("sakuye") || key.contains("burji") || key.contains("waata") || key.contains("wayyu") || key.contains("oromo") -> PhoneActionLabels("Lakkoofsa Koppii Godhi", rawSms ?: "Ergaa", "Nama Sirreessi", "Lakkoofsa Olkaa'i", "Nama Haqi", "Bilbila Kana Haqi", "Bilbila Hunda Haqi?", "Lakkoofsa Haaraa")
        key.contains("turkana") || key.contains("teso") -> PhoneActionLabels("Kikop Enamba", rawSms ?: "Ng'akiro", "Kitemokin Itung'anan", "Kiwa Enamba", "Kiwaar Itung'anan", "Kiwaar Esimu Nape", "Kiwaar Ng'isimui Daadang'?", "Enamba Nakitetet")
        key.contains("nubian") -> PhoneActionLabels("Kopi Nimra", rawSms ?: "Jawab", "Sali Zol", "Khali Nimra", "Amsah Zol", "Amsah Simu De", "Amsah Simu Kulu?", "Nimra Jedid")
        key.contains("ksl") || key.contains("sign") -> PhoneActionLabels("COPY NUMBER", rawSms ?: "TEXT", "EDIT PERSON", "SAVE NUMBER", "DELETE PERSON", "DELETE CALL", "CLEAR ALL CALLS?", "NEW NUMBER")
        else -> PhoneActionLabels("Nakili Namba", rawSms ?: "Ujumbe", "Hariri Jina", "Hifadhi Namba", "Futa Jina", "Futa Simu Hii", "Futa Simu Zote?", "Namba Mpya")
    }
}
@Composable
fun DialectPhoneScreen(dialectId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isDholuo = dialectId.equals("dholuo", true)
    val isKikuyu = dialectId.equals("kikuyu", true) || dialectId.equals("gikuyu", true)
    val ui = remember(dialectId) { DialectRepository.getPack(dialectId)?.phone_ui.orEmpty() }
    val actions = remember(dialectId) { getPhoneActionLabels(dialectId) }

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
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var selectedNumber by remember { mutableStateOf<String?>(null) }
    var selectedContact by remember { mutableStateOf<ContactItem?>(null) }
    var selectedCallLog by remember { mutableStateOf<CallItem?>(null) }
    var confirmClearLogs by remember { mutableStateOf(false) }

    val perms = arrayOf(
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.WRITE_CALL_LOG,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.WRITE_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.GET_ACCOUNTS
    )
    var ok by remember {
        mutableStateOf(listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS).all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { r ->
        ok = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS).all {
            r[it] == true || ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        refreshTrigger++
    }

    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms) }
    val logs = remember(ok, refreshTrigger) { if (ok) fetchCallLogs(context) else emptyList() }
    val contacts = remember(ok, refreshTrigger) { if (ok) fetchContacts(context) else emptyList() }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if ((tab == 0 || tab == 1) && logs.isNotEmpty()) {
                        IconButton(onClick = { confirmClearLogs = true }) {
                            Icon(Icons.Default.DeleteSweep, actions.clearAllTitle, tint = Color(0xFFD32F2F))
                        }
                    }
                    IconButton(onClick = {
                        selectedNumber = dial
                        selectedContact = null
                        selectedCallLog = null
                    }) {
                        Icon(Icons.Default.PersonAdd, actions.saveContact, tint = Color(0xFF1B5E20))
                    }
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
                        items(items, key = { it.id }) { c ->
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
                                    IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, callBtnText, tint = Color(0xFF1B5E20)) }
                                },
                                modifier = Modifier.clickable {
                                    selectedNumber = c.number
                                    selectedContact = matchedContact
                                    selectedCallLog = c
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
                        items(filtered, key = { "${it.id}|${it.number}" }) { c ->
                            ListItem(
                                headlineContent = { Text(c.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(c.number) },
                                leadingContent = {
                                    Box(Modifier.size(40.dp).background(Color(0xFF1B5E20), CircleShape), contentAlignment = Alignment.Center) {
                                        Text(c.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                },
                                trailingContent = {
                                    IconButton(onClick = { placeCall(context, c.number) }) { Icon(Icons.Default.Call, callBtnText, tint = Color(0xFF1B5E20)) }
                                },
                                modifier = Modifier.clickable {
                                    selectedNumber = c.number
                                    selectedContact = c
                                    selectedCallLog = null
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
                                IconButton(onClick = { clipboard.setText(AnnotatedString(dial)) }) { Icon(Icons.Default.ContentCopy, actions.copy) }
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
                                selectedCallLog = null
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

    if (confirmClearLogs) {
        AlertDialog(
            onDismissRequest = { confirmClearLogs = false },
            title = { Text(actions.clearAllTitle) },
            text = { Text("This will remove all call history entries from your phone.") },
            confirmButton = {
                TextButton(onClick = {
                    clearAllCallLogs(context)
                    confirmClearLogs = false
                    refreshTrigger++
                }) { Text(actions.clearAllTitle.removeSuffix("?"), color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { confirmClearLogs = false }) { Text("Cancel") } }
        )
    }

    selectedNumber?.let { target ->
        NumberActionDialog(
            context = context,
            number = target,
            existingContact = selectedContact,
            callLogItem = selectedCallLog,
            actions = actions,
            onCopy = {
                clipboard.setText(AnnotatedString(target))
                Toast.makeText(context, "Copied: $target", Toast.LENGTH_SHORT).show()
            },
            onDeleted = { refreshTrigger++ },
            onDismiss = {
                selectedNumber = null
                selectedContact = null
                selectedCallLog = null
            }
        )
    }
}
@Composable
fun NumberActionDialog(
    context: Context,
    number: String,
    existingContact: ContactItem?,
    callLogItem: CallItem?,
    actions: PhoneActionLabels,
    onCopy: () -> Unit,
    onDeleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val googleAccounts = remember {
        runCatching {
            AccountManager.get(context).getAccountsByType("com.google").map { it.name }
        }.getOrDefault(emptyList())
    }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var confirmDeleteContact by remember { mutableStateOf(false) }

    if (confirmDeleteContact && existingContact != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteContact = false },
            title = { Text(actions.deleteContact) },
            text = { Text("${actions.deleteContact}: ${existingContact.name}?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteExistingContact(context, existingContact)
                    confirmDeleteContact = false
                    onDeleted()
                    onDismiss()
                }) { Text(actions.deleteContact, color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteContact = false }) { Text("Cancel") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(existingContact?.name ?: number.ifBlank { actions.newNumber })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (number.isNotBlank()) {
                    OutlinedButton(onClick = { onCopy(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.copy)
                    }
                    OutlinedButton(onClick = { openSms(context, number); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.sms)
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
                        Text(actions.editContact)
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteContact = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteContact)
                    }
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Button(onClick = { accountMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(actions.saveContact)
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
                if (callLogItem != null) {
                    OutlinedButton(
                        onClick = {
                            deleteSingleCallLog(context, callLogItem.id)
                            onDeleted()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteLog)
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

fun deleteExistingContact(context: Context, contact: ContactItem) {
    val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    val ok = runCatching { context.contentResolver.delete(lookupUri, null, null) > 0 }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Deleted ${contact.name}" else "Allow Contacts permission to delete", Toast.LENGTH_SHORT).show()
}

fun deleteSingleCallLog(context: Context, logId: Long) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(logId.toString())) > 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call log deleted" else "Allow Call Log permission to delete", Toast.LENGTH_SHORT).show()
}

fun clearAllCallLogs(context: Context) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call logs cleared" else "Allow Call Log permission to clear", Toast.LENGTH_SHORT).show()
}

fun fetchCallLogs(context: Context): List<CallItem> {
    val list = mutableListOf<CallItem>()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && list.size < 60) {
                list.add(CallItem(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3), fmt.format(Date(c.getLong(4)))))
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
@Composable
fun NumberActionDialog(
    context: Context,
    number: String,
    existingContact: ContactItem?,
    callLogItem: CallItem?,
    actions: PhoneActionLabels,
    onCopy: () -> Unit,
    onDeleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val googleAccounts = remember {
        runCatching {
            AccountManager.get(context).getAccountsByType("com.google").map { it.name }
        }.getOrDefault(emptyList())
    }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var confirmDeleteContact by remember { mutableStateOf(false) }

    if (confirmDeleteContact && existingContact != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteContact = false },
            title = { Text(actions.deleteContact) },
            text = { Text("${actions.deleteContact}: ${existingContact.name}?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteExistingContact(context, existingContact)
                    confirmDeleteContact = false
                    onDeleted()
                    onDismiss()
                }) { Text(actions.deleteContact, color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteContact = false }) { Text("Cancel") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(existingContact?.name ?: number.ifBlank { actions.newNumber })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (number.isNotBlank()) {
                    OutlinedButton(onClick = { onCopy(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.copy)
                    }
                    OutlinedButton(onClick = { openSms(context, number); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.sms)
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
                        Text(actions.editContact)
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteContact = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteContact)
                    }
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Button(onClick = { accountMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(actions.saveContact)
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
                if (callLogItem != null) {
                    OutlinedButton(
                        onClick = {
                            deleteSingleCallLog(context, callLogItem.id)
                            onDeleted()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteLog)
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

fun deleteExistingContact(context: Context, contact: ContactItem) {
    val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    val ok = runCatching { context.contentResolver.delete(lookupUri, null, null) > 0 }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Deleted ${contact.name}" else "Allow Contacts permission to delete", Toast.LENGTH_SHORT).show()
}

fun deleteSingleCallLog(context: Context, logId: Long) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(logId.toString())) > 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call log deleted" else "Allow Call Log permission to delete", Toast.LENGTH_SHORT).show()
}

fun clearAllCallLogs(context: Context) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call logs cleared" else "Allow Call Log permission to clear", Toast.LENGTH_SHORT).show()
}

fun fetchCallLogs(context: Context): List<CallItem> {
    val list = mutableListOf<CallItem>()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && list.size < 60) {
                list.add(CallItem(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3), fmt.format(Date(c.getLong(4)))))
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
@Composable
fun NumberActionDialog(
    context: Context,
    number: String,
    existingContact: ContactItem?,
    callLogItem: CallItem?,
    actions: PhoneActionLabels,
    onCopy: () -> Unit,
    onDeleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val googleAccounts = remember {
        runCatching {
            AccountManager.get(context).getAccountsByType("com.google").map { it.name }
        }.getOrDefault(emptyList())
    }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var confirmDeleteContact by remember { mutableStateOf(false) }

    if (confirmDeleteContact && existingContact != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteContact = false },
            title = { Text(actions.deleteContact) },
            text = { Text("${actions.deleteContact}: ${existingContact.name}?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteExistingContact(context, existingContact)
                    confirmDeleteContact = false
                    onDeleted()
                    onDismiss()
                }) { Text(actions.deleteContact, color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteContact = false }) { Text("Cancel") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(existingContact?.name ?: number.ifBlank { actions.newNumber })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (number.isNotBlank()) {
                    OutlinedButton(onClick = { onCopy(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.copy)
                    }
                    OutlinedButton(onClick = { openSms(context, number); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(actions.sms)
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
                        Text(actions.editContact)
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteContact = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteContact)
                    }
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Button(onClick = { accountMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(actions.saveContact)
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
                if (callLogItem != null) {
                    OutlinedButton(
                        onClick = {
                            deleteSingleCallLog(context, callLogItem.id)
                            onDeleted()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F)),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actions.deleteLog)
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

fun deleteExistingContact(context: Context, contact: ContactItem) {
    val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
    val ok = runCatching { context.contentResolver.delete(lookupUri, null, null) > 0 }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Deleted ${contact.name}" else "Allow Contacts permission to delete", Toast.LENGTH_SHORT).show()
}

fun deleteSingleCallLog(context: Context, logId: Long) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID} = ?", arrayOf(logId.toString())) > 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call log deleted" else "Allow Call Log permission to delete", Toast.LENGTH_SHORT).show()
}

fun clearAllCallLogs(context: Context) {
    val ok = runCatching {
        context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) "Call logs cleared" else "Allow Call Log permission to clear", Toast.LENGTH_SHORT).show()
}

fun fetchCallLogs(context: Context): List<CallItem> {
    val list = mutableListOf<CallItem>()
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID, CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
            null, null, "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && list.size < 60) {
                list.add(CallItem(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3), fmt.format(Date(c.getLong(4)))))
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
