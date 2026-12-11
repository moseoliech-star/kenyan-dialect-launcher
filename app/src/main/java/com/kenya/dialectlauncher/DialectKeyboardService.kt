package com.kenya.dialectlauncher

import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DialectKeyboardService : InputMethodService() {
    override fun onCreateInputView(): View {
        val dialects = DialectRepository.loadAllDialects(this)
        val savedId = runBlocking { DialectRepository.getSelectedDialectId(this@DialectKeyboardService).first() }
        val pack = dialects.find { it.meta.dialect_id == savedId } ?: dialects.firstOrNull()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF14281D.toInt())
            setPadding(8, 12, 8, 16)
        }

        val phraseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        (pack?.keyboard_config?.quick_phrases ?: listOf("Idhi nade?", "Erokamano")).take(3).forEach { phrase ->
            val btn = Button(this).apply {
                text = phrase
                textSize = 12f
                setTextColor(0xFFE5B84B.toInt())
                setBackgroundColor(0xFF1F3D2D.toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 2, 4, 6) }
                setOnClickListener { currentInputConnection?.commitText("$phrase ", 1) }
            }
            phraseRow.addView(btn)
        }
        root.addView(phraseRow)

        val extraKeys = pack?.keyboard_config?.extra_top_row_keys ?: listOf("ŋ", "ɔ", "ɛ", "ɲ")
        val extraRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        extraKeys.forEach { key ->
            val btn = Button(this).apply {
                text = key
                textSize = 16f
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundColor(0xFF284B38.toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 2, 3, 6) }
                setOnClickListener { currentInputConnection?.commitText(key, 1) }
            }
            extraRow.addView(btn)
        }
        root.addView(extraRow)

        val rows = listOf(
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            listOf("z", "x", "c", "v", "b", "n", "m", "⌫")
        )
        rows.forEach { keys ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            keys.forEach { k ->
                val btn = Button(this).apply {
                    text = k
                    textSize = 15f
                    setTextColor(0xFFFFFFFF.toInt())
                    setBackgroundColor(0xFF1D3528.toInt())
                    setPadding(0, 12, 0, 12)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(2, 2, 2, 4) }
                    setOnClickListener {
                        if (k == "⌫") currentInputConnection?.deleteSurroundingText(1, 0)
                        else currentInputConnection?.commitText(k, 1)
                    }
                }
                row.addView(btn)
            }
            root.addView(row)
        }

        val bottomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val spaceBtn = Button(this).apply {
            text = pack?.keyboard_config?.spacebar_label ?: "Dholuo"
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF284B38.toInt())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f).apply { setMargins(4, 4, 4, 2) }
            setOnClickListener { currentInputConnection?.commitText(" ", 1) }
        }
        val enterBtn = Button(this).apply {
            text = pack?.keyboard_config?.enter_label ?: "Or"
            setTextColor(0xFF14281D.toInt())
            setBackgroundColor(0xFFE5B84B.toInt())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f).apply { setMargins(4, 4, 4, 2) }
            setOnClickListener { currentInputConnection?.commitText("\n", 1) }
        }
        bottomRow.addView(spaceBtn)
        bottomRow.addView(enterBtn)
        root.addView(bottomRow)

        return root
    }
}
