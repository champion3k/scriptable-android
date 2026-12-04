package com.scriptable.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.util.AttributeSet
import android.view.KeyEvent
import androidx.appcompat.widget.AppCompatEditText

class CodeEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyleAttr) {

    var showLineNumbers: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var softTabs: Boolean = true
    var tabWidth: Int = 2

    var showInvisibleChars: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var highlighting = false
    private val gutterWidth = dp(38f)
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8E8E93.toInt()
        textSize = dp(10f).toFloat()
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.RIGHT
    }

    init {
        setPadding(gutterWidth, paddingTop, paddingRight, paddingBottom)
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (highlighting || s == null) return
                highlighting = true
                try {
                    applyHighlighting(s)
                } finally {
                    highlighting = false
                }
            }
        })
    }

    override fun onDraw(canvas: Canvas) {
        if (showLineNumbers) {
            val textLayout = layout
            val source = text
            if (textLayout != null && source != null) {
                val first = textLayout.getLineForVertical(scrollY)
                val last = textLayout.getLineForVertical(scrollY + height)
                val firstStart = textLayout.getLineStart(first)
                var number = 1
                for (i in 0 until firstStart) if (source[i] == '\n') number++
                for (i in first..last) {
                    if (i >= textLayout.lineCount) break
                    val start = textLayout.getLineStart(i)
                    val logicalStart = start == 0 || (start > 0 && source[start - 1] == '\n')
                    if (!logicalStart) continue
                    val baseline = textLayout.getLineBaseline(i) + paddingTop - scrollY
                    if (baseline < 0 || baseline > height) { number++; continue }
                    canvas.drawText(
                        number.toString(),
                        (paddingLeft - dp(8f)).toFloat(),
                        baseline.toFloat(),
                        numberPaint
                    )
                    number++
                }
            }
        }
        super.onDraw(canvas)
        if (showInvisibleChars) drawInvisible(canvas)
    }

    private fun drawInvisible(canvas: Canvas) {
        val source = text ?: return
        val textLayout = layout ?: return
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x668E8E93 }
        val firstLine = textLayout.getLineForVertical(scrollY)
        val lastLine = textLayout.getLineForVertical(scrollY + height)
        val start = textLayout.getLineStart(firstLine)
        val end = textLayout.getLineEnd(lastLine).coerceAtMost(source.length)
        for (i in start until end) {
            if (source[i] != ' ') continue
            val line = textLayout.getLineForOffset(i)
            val x = paddingLeft + textLayout.getPrimaryHorizontal(i)
            val y = textLayout.getLineBaseline(line) + paddingTop - scrollY - dp(4f)
            canvas.drawCircle(x, y.toFloat(), dp(0.8f).toFloat(), dotPaint)
        }
    }

    private fun applyHighlighting(text: Editable) {
        val existing = text.getSpans(0, text.length, ForegroundColorSpan::class.java)
        for (span in existing) text.removeSpan(span)
        if (text.isEmpty()) return

        fun paint(regex: Regex, color: Int) {
            for (match in regex.findAll(text)) {
                if (match.range.isEmpty()) continue
                text.setSpan(
                    ForegroundColorSpan(color),
                    match.range.first,
                    match.range.last + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }

        val keyword = 0xFFFF4F9A.toInt()
        val string = 0xFFFF6B6B.toInt()
        val number = 0xFFE6C07B.toInt()
        val identifier = 0xFF7FD1E8.toInt()
        val comment = 0xFF7A7A80.toInt()

        paint(
            Regex(
                "\\b(?:const|let|var|function|return|if|else|for|while|new|async|await|" +
                    "try|catch|finally|class|extends|typeof|instanceof|in|of|true|false|" +
                    "null|undefined|import|export|from|default|switch|case|break|continue|" +
                    "throw|delete|void|this|super)\\b"
            ),
            keyword
        )
        paint(Regex("\\b\\d+(?:\\.\\d+)?\\b"), number)
        paint(Regex("\\b[A-Z][A-Za-z0-9_]*\\b"), identifier)
        paint(Regex("(?<=\\.)[A-Za-z_][A-Za-z0-9_]*"), identifier)
        paint(Regex("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`"), string)
        paint(Regex("/(?:\\\\.|[^/\\\\\\n])+/[a-z]*"), string)
        paint(Regex("//[^\\n]*|(?s)/\\*.*?\\*/"), comment)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_TAB) {
            val start = selectionStart.coerceAtLeast(0)
            val end = selectionEnd.coerceAtLeast(0)
            val from = minOf(start, end)
            val to = maxOf(start, end)
            val insert = if (softTabs) " ".repeat(tabWidth.coerceAtLeast(1)) else "\t"
            text?.replace(from, to, insert)
            setSelection(from + insert.length)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()
}
