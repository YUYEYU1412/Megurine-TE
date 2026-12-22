package moe.megurine.music.ui.basic
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Stable
class NativeTextFieldHandle {
    internal var editText: EditText? = null

    internal var focusedFlag by mutableStateOf(false)

    private var imeGeneration = 0

    val isFocused: Boolean get() = focusedFlag

    fun requestFocus() {
        editText?.requestFocus()
    }

    fun clearFocus() {
        editText?.clearFocus()
    }

    fun requestFocusAndShowIme() {
        val view = editText ?: return
        val generation = ++imeGeneration
        view.requestFocus()
        moveCaretToEnd(view)
        view.post {
            if (generation != imeGeneration) return@post
            moveCaretToEnd(view)
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(view, 0)
        }
    }

    fun hideIme() {
        imeGeneration++
        val view = editText ?: return
        view.clearFocus()
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
        view.post {
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun moveCaretToEnd(view: EditText) {
        (view as? CaretEditText)?.let { it.caretEndUntil = Long.MAX_VALUE }
        val end = view.text?.length ?: 0
        runCatching { view.setSelection(end) }.let {}
    }
}

object SearchImeBridge {
    @Volatile
    var hide: (() -> Unit)? = null
}

@Composable
fun rememberNativeTextFieldHandle(): NativeTextFieldHandle = remember { NativeTextFieldHandle() }

private class CaretEditText(context: Context) : EditText(context) {
    var caretEndUntil = 0L

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        val end = text?.length ?: 0
        if (end == 0) {
            scrollTo(0, 0)
        } else if (selectionEnd == end) {
            bringPointIntoView(end)
        }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        val end = text?.length ?: 0
        if (end > 0 && caretEndUntil > 0L && selStart == 0 && selEnd == 0) {
            runCatching { setSelection(end) }.let {}
        }
    }
}

@Composable
fun AutoFocusImeEffect(
    handle: NativeTextFieldHandle,
    active: Boolean,
) {
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        repeat(10) { attempt ->
            handle.requestFocusAndShowIme()
            delay(60)
            val field = handle.editText ?: return@LaunchedEffect
            if (attempt >= 3 && field.isFocused && field.hasWindowFocus()) return@LaunchedEffect
        }
    }
}

@Composable
fun NativeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    textStyle: TextStyle = TextStyle.Default,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    maxLength: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start,
    enabled: Boolean = true,
    autoFocus: Boolean = false,
    handle: NativeTextFieldHandle? = null,
    onDone: (() -> Unit)? = null,
    password: Boolean = false,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    bare: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val textColor = textStyle.color.takeIf { it != Color.Unspecified } ?: scheme.onSurface
    val fieldFill = scheme.secondaryContainer
    val hintColor = if (bare) scheme.onSurfaceVariantActions else scheme.onSecondaryContainer
    val accent = scheme.primary

    val doneState = rememberUpdatedState(onDone)
    val focusState = rememberUpdatedState(onFocusChanged)
    val changeState = rememberUpdatedState(onValueChange)
    val valueState = rememberUpdatedState(value)

    val fontSizeSp = textStyle.fontSize
        .takeIf { it.type == TextUnitType.Sp }
        ?.value
        ?.takeIf { it > 0f }
        ?: 16f
    val weight = textStyle.fontWeight?.weight ?: FontWeight.Medium.weight

    val applied = remember { IntArray(6) { -1 } }
    val accentHolder = remember { IntArray(1) }
    val lastReported = remember { arrayOfNulls<String>(1) }

    val watcher = remember {
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString() ?: return
                lastReported[0] = text
                if (text != valueState.value) changeState.value(text)
            }
        }
    }

    Box(modifier = modifier) {
    AndroidView(
        factory = { context ->
            CaretEditText(context).apply {
                handle?.editText = this
                val density = resources.displayMetrics.density
                background = if (bare) {
                    null
                } else {
                    GradientDrawable().apply {
                        cornerRadius = 16 * density
                        setStroke(0, 0)
                    }
                }
                val inset = if (bare) 0 else (16 * density).toInt()
                setPadding(inset, inset, inset, inset)
                minHeight = if (bare) 0 else (54 * density).toInt()
                isSingleLine = singleLine
                this.maxLines = if (singleLine) 1 else maxLines
                gravity = if (singleLine) {
                    Gravity.CENTER_VERTICAL or Gravity.START
                } else {
                    Gravity.TOP or Gravity.START
                }
                textAlignment = when (textAlign) {
                    TextAlign.Center -> EditText.TEXT_ALIGNMENT_CENTER
                    TextAlign.End, TextAlign.Right -> EditText.TEXT_ALIGNMENT_VIEW_END
                    else -> EditText.TEXT_ALIGNMENT_VIEW_START
                }
                inputType = if (password) {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                } else if (!singleLine) {
                    // 多行框必须带 MULTI_LINE 标志，否则 EditText 仍按单行测量（歌词框只显示一条）
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                } else {
                    InputType.TYPE_CLASS_TEXT
                }
                if (maxLength < Int.MAX_VALUE) {
                    filters = arrayOf(InputFilter.LengthFilter(maxLength))
                }
                imeOptions = if (singleLine) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NONE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                typeface = Typeface.create(Typeface.SANS_SERIF, weight, false)
                setText(value)
                setSelection(text.length)
                addTextChangedListener(watcher)
                setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        doneState.value?.invoke()
                        doneState.value != null
                    } else {
                        false
                    }
                }
                var focusedBeforeTouch = false
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            focusedBeforeTouch = view.isFocused
                            caretEndUntil = 0L
                        }
                        MotionEvent.ACTION_UP -> if (!focusedBeforeTouch) {
                            caretEndUntil = Long.MAX_VALUE
                            view.post { setSelection(text.length) }
                        }
                    }
                    false
                }
                setOnFocusChangeListener { _, focused ->
                    handle?.focusedFlag = focused
                    if (!bare) {
                        (background as? GradientDrawable)?.setStroke(
                            if (focused) (2 * resources.displayMetrics.density).toInt() else 0,
                            accentHolder[0],
                        )
                    }
                    if (focused) {
                        caretEndUntil = Long.MAX_VALUE
                        post {
                            setSelection(text.length)
                            postDelayed({ setSelection(text.length) }, 80)
                        }
                    } else {
                        caretEndUntil = 0L
                    }
                    focusState.value?.invoke(focused)
                }
                if (autoFocus) {
                    post {
                        requestFocus()
                        setSelection(text.length)
                    }
                }
            }
        },
        update = { field ->
            val textArgb = textColor.toArgb()
            if (applied[0] != textArgb) {
                applied[0] = textArgb
                field.setTextColor(textArgb)
            }
            val hintArgb = hintColor.toArgb()
            if (applied[1] != hintArgb) {
                applied[1] = hintArgb
                field.setHintTextColor(hintArgb)
            }
            val accentArgb = accent.toArgb()
            if (applied[2] != accentArgb) {
                applied[2] = accentArgb
                field.highlightColor = accent.copy(alpha = 0.2f).toArgb()
                field.textCursorDrawable?.setTint(accentArgb)
                field.textSelectHandle?.setTint(accentArgb)
                field.textSelectHandleLeft?.setTint(accentArgb)
                field.textSelectHandleRight?.setTint(accentArgb)
            }
            accentHolder[0] = accentArgb
            if (!bare) {
                val bgArgb = fieldFill.toArgb()
                val strokePx = if (field.isFocused) {
                    (2 * field.resources.displayMetrics.density).toInt()
                } else {
                    0
                }
                if (applied[3] != bgArgb || applied[4] != strokePx || applied[5] != accentArgb) {
                    applied[3] = bgArgb
                    applied[4] = strokePx
                    applied[5] = accentArgb
                    (field.background as? GradientDrawable)?.apply {
                        setColor(bgArgb)
                        setStroke(strokePx, accentArgb)
                    }
                }
            }
            if (field.hint?.toString() != hint) field.hint = hint
            if (field.isEnabled != enabled) field.isEnabled = enabled
            if (value != lastReported[0] && field.text.toString() != value) {
                field.removeTextChangedListener(watcher)
                field.setText(value)
                field.setSelection(field.text.length)
                lastReported[0] = value
                field.addTextChangedListener(watcher)
                field.post {
                    field.setSelection(field.text.length)
                    field.caretEndUntil = Long.MAX_VALUE
                }
            }
            if (autoFocus && !field.isFocused) {
                field.requestFocus()
                field.setSelection(field.text.length)
                field.caretEndUntil = Long.MAX_VALUE
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    }
}

@Composable
fun DialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = TextStyle.Default,
    handle: NativeTextFieldHandle? = null,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    password: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    NativeTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        hint = hint,
        textStyle = if (textStyle.color == Color.Unspecified) {
            textStyle.copy(color = MiuixTheme.colorScheme.onSurface)
        } else {
            textStyle
        },
        singleLine = singleLine,
        maxLines = maxLines,
        textAlign = TextAlign.Start,
        handle = handle,
        onDone = onDone,
        password = password,
    )
}
