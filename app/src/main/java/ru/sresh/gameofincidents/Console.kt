package ru.sresh.gameofincidents

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import org.json.JSONObject

fun modifiedKey(data: String, ctrl: Boolean, alt: Boolean): String {
    val key = if (ctrl && data.length == 1 && data.uppercase()[0] in '@'..'_')
        (data.uppercase()[0].code - 64).toChar().toString() else data
    return (if (alt) "\u001b" else "") + key
}

@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class Shell(context: Context, api: Platform, id: String, scope: CoroutineScope) : WebView(context) {
    var connection by mutableStateOf("")
    var ctrl by mutableStateOf(false)
    var alt by mutableStateOf(false)
    var preview by mutableStateOf<String?>(null)
    private var disposed = false
    val link = Link(api, id, scope, { evaluateJavascript("writeFrame('$it')", null) }, { connection = it })

    override fun onCreateInputConnection(info: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? {
        val connection = super.onCreateInputConnection(info)
        info.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        info.imeOptions = info.imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return connection
    }

    fun press(data: String) {
        link.input(modifiedKey(data, ctrl, alt))
        ctrl = false
        alt = false
    }

    private inner class Bridge {
        @JavascriptInterface fun ready() { post {
            if (!disposed) {
                val reader = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled
                evaluateJavascript("term.options.screenReaderMode=$reader;setFont(" + (tag as? Int ?: 14) + ")", null)
                link.connect()
            }
        } }
        @JavascriptInterface fun keyboard() { post {
            if (!disposed && isShown) {
                requestFocus()
                context.getSystemService(InputMethodManager::class.java).showSoftInput(this@Shell, 0)
            }
        } }
        @JavascriptInterface fun resize(cols: Int, rows: Int) { post { if (!disposed) link.resize(cols, rows) } }
        @JavascriptInterface fun input(text: String) { post { if (!disposed) press(text) } }
        @JavascriptInterface fun preview(text: String) { post { if (!disposed) preview = text } }
    }

    init {
        settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val name = request.url.lastPathSegment
                val type = when (name) {
                    "index.html" -> "text/html"
                    "xterm.css" -> "text/css"
                    "xterm.js", "addon-fit.js", "shell.js" -> "text/javascript"
                    else -> null
                }
                if (type == null || request.url.toString() != "https://terminal.invalid/$name")
                    return WebResourceResponse("text/plain", "utf-8", null)
                return WebResourceResponse(type, "utf-8", context.assets.open(name!!))
            }
        }
        addJavascriptInterface(Bridge(), "Bridge")
        loadUrl("https://terminal.invalid/index.html")
    }

    fun dispose() {
        disposed = true
        link.close()
        removeJavascriptInterface("Bridge")
        destroy()
    }
}

@Composable
fun Console(api: Platform, id: String, foreground: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("controls", Context.MODE_PRIVATE) }
    var symbols by remember { mutableStateOf(prefs.getBoolean("symbols", true)) }
    var font by remember { mutableIntStateOf(prefs.getInt("font", 14)) }
    val tabs = remember(id) { mutableStateListOf(Shell(context, api, id, scope)) }
    var index by remember(id) { mutableIntStateOf(0) }
    val active = tabs[index]
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { tabs.forEach { it.link.pause() } }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { tabs.forEach { it.link.resume() } }
    DisposableEffect(tabs) { onDispose { tabs.forEach { it.dispose() } } }
    Column(modifier) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            tabs.indices.forEach { n ->
                TextButton(onClick = { index = n }, contentPadding = PaddingValues(4.dp)) {
                    Text(if (n == index) "● " + (n + 1) else "○ " + (n + 1))
                }
            }
            if (tabs.size > 1) TextButton(onClick = {
                val removed = tabs.removeAt(index)
                index = minOf(index, tabs.lastIndex)
                removed.dispose()
            }) { Text("×") }
            if (tabs.size < 3) TextButton(onClick = {
                tabs.add(Shell(context, api, id, scope))
                index = tabs.lastIndex
            }) { Text("+ TTY") }
            TextButton(onClick = { active.link.connect(true) }, enabled = active.connection in
                listOf(tr("Открыт в другом окне", "Open in another window"), tr("Отключён", "Disconnected"),
                    tr("Стенд недоступен", "Lab unavailable"))) { Text(active.connection + if (active.connection == tr("На связи", "Online")) "" else " ↻") }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            tabs.forEachIndexed { n, shell ->
                key(shell) {
                    AndroidView(factory = { shell }, modifier = Modifier.fillMaxSize()
                        .graphicsLayer { alpha = if (index == n && foreground) 1f else 0f },
                        update = {
                            val visible = n == index && foreground
                            it.visibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                            if (it.tag != font) {
                                it.tag = font
                                it.evaluateJavascript("if(typeof setFont==='function')setFont($font)", null)
                            }
                        })
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Esc" to "\u001b", "Tab" to "\t", "Ctrl" to "", "Alt" to "", "←" to "\u001b[D",
                "↑" to "\u001b[A", "↓" to "\u001b[B", "→" to "\u001b[C", "|" to "|").forEach { (title, data) ->
                val enabled = (title == "Ctrl" && active.ctrl) || (title == "Alt" && active.alt)
                KeyButton(if (enabled) "•$title" else title) {
                    when (title) {
                        "Ctrl" -> active.ctrl = !active.ctrl
                        "Alt" -> active.alt = !active.alt
                        else -> active.press(data)
                    }
                }
            }
            KeyButton("±") { symbols = !symbols; prefs.edit().putBoolean("symbols", symbols).apply() }
            KeyButton("⌨↓") { keyboard?.hide() }
        }
        if (symbols) Row(Modifier.horizontalScroll(rememberScrollState())) {
            KeyButton("✎") { active.preview = "" }
            KeyButton(tr("Вставка", "Paste")) {
                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                clipboard.primaryClip?.getItemAt(0)?.text?.let { active.preview = it.toString() }
            }
            for (c in "CDR") KeyButton("^$c") { active.link.input(modifiedKey(c.toString(), true, false)) }
            for (c in "/-~.:\"'_=<>$&;*[]{}\\") KeyButton(c.toString()) { active.press(c.toString()) }
            for (d in listOf(-1, 1)) KeyButton(if (d < 0) "A−" else "A+") {
                font = (font + d).coerceIn(10, 26)
                prefs.edit().putInt("font", font).apply()
            }
        }
    }
    active.preview?.let { value ->
        AlertDialog(onDismissRequest = { active.preview = null },
            title = { Text(tr("Проверьте текст перед вставкой", "Review before pasting")) },
            text = { Column {
                OutlinedTextField(value, { active.preview = it }, maxLines = 8)
                if (value.any { it == '\n' || it == '\r' })
                    Text(tr("Перенос строки может выполнить команду", "Line breaks may execute commands"))
            } },
            confirmButton = { TextButton(onClick = {
                val clean = value.filter { it == '\r' || it == '\n' || it == '\t' || it >= ' ' && it != '\u007f' }
                active.evaluateJavascript("term.paste(" + JSONObject.quote(clean) + ")", null)
                active.preview = null
            }) { Text(tr("Вставить", "Paste")) } },
            dismissButton = { TextButton(onClick = { active.preview = null }) { Text(tr("Отмена", "Cancel")) } })
    }
}

@Composable
private fun KeyButton(label: String, press: () -> Unit) {
    TextButton(onClick = press, contentPadding = PaddingValues(4.dp), modifier = Modifier.widthIn(min = 40.dp)) { Text(label) }
}
