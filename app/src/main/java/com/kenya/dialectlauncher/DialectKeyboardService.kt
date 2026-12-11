package com.kenya.dialectlauncher

import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking

class DialectKeyboardService : InputMethodService() {

    private var isCaps = false

    override fun onCreateInputView(): View {
        val dialects = DialectRepository.loadAllDialects(this)
        val savedId = runBlocking { DialectRepository.getSelectedDialectId(this@DialectKeyboardService).firstOrNull() }
        val activePack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFECEFF1.toInt())
            setPadding(8, 10, 8, 16)
        }

        // Row 1: Quick Phrases Scroll Bar
        val phraseScroll = HorizontalScrollView(this)
        val phraseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        (activePack?.keyboard_config?.quick_phrases ?: emptyList()).forEach { phrase ->
            val btn = Button(this).apply {
                text = phrase
                isAllCaps = false
                setOnClickListener { currentInputConnection?.commitText("$phrase ", 1) }
            }
            phraseRow.addView(btn)
        }
        phraseScroll.addView(phraseRow)
        root.addView(phraseScroll)

        // Row 2: Dialect Special Characters
        val specialKeys = activePack?.keyboard_config?.extra_top_row_keys ?: listOf("ĩ", "ũ", "ŋ", "ɔ", "ɛ")
        root.addView(buildKeyRow(specialKeys))

        // Rows 3-5: Standard QWERTY + Controls
        root.addView(buildKeyRow(listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")))
        root.addView(buildKeyRow(listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")))

        val bottomLetters = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val shiftBtn = Button(this).apply {
            text = "⇧"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f)
            setOnClickListener {
                isCaps = !isCaps
                setInputView(onCreateInputView())
            }
        }
        bottomLetters.addView(shiftBtn)

        listOf("z", "x", "c", "v", "b", "n", "m").forEach { letter ->
            val display = if (isCaps) letter.uppercase() else letter
            val btn = Button(this).apply {
                text = display
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { currentInputConnection?.commitText(display, 1) }
            }
            bottomLetters.addView(btn)
        }

        val delBtn = Button(this).apply {
            text = "⌫"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f)
            setOnClickListener { currentInputConnection?.deleteSurroundingText(1, 0) }
        }
        bottomLetters.addView(delBtn)
        root.addView(bottomLetters)

        // Spacebar & Enter Row
        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val spaceBtn = Button(this).apply {
            text = activePack?.keyboard_config?.spacebar_label ?: "Space"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f)
            setOnClickListener { currentInputConnection?.commitText(" ", 1) }
        }
        val enterBtn = Button(this).apply {
            text = activePack?.keyboard_config?.enter_label ?: "Send"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
            setOnClickListener { currentInputConnection?.commitText("\n", 1) }
        }
        actionRow.addView(spaceBtn)
        actionRow.addView(enterBtn)
        root.addView(actionRow)

        return root
    }

    private fun buildKeyRow(keys: List<String>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { k ->
                val display = if (isCaps && k.length == 1) k.uppercase() else k
                val btn = Button(this@DialectKeyboardService).apply {
                    text = display
                    isAllCaps = false
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { currentInputConnection?.commitText(display, 1) }
                }
                addView(btn)
            }
        }
    }
}

fun fetchContacts(context: Context): List<ContactItem> = buildList {
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { c ->
            val n = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val p = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val name = if (n >= 0) c.getString(n)?.trim() ?: "" else ""
                val num = if (p >= 0) c.getString(p)?.trim() ?: "" else ""
                if (name.isNotBlank() && num.isNotBlank()) add(ContactItem(name, num))
            }
        }
    }
}.distinctBy { it.name.lowercase() + "_" + it.number.filter { ch -> ch.isDigit() }.takeLast(9) }
