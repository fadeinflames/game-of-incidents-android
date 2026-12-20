package ru.sresh.gameofincidents

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val vm: Journal by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) intent?.data?.let(vm::openLink)
        setContent {
            val state by vm.flow.collectAsStateWithLifecycle()
            val dark = when (state.theme) {
                "system" -> isSystemInDarkTheme()
                "light" -> false
                else -> true
            }
            val colors = if (dark) darkColorScheme(primary = Color(0xFFFFC45B), onPrimary = Color(0xFF201600),
                surface = if (state.theme == "AMOLED") Color.Black else Color(0xFF141617),
                surfaceContainer = Color(0xFF202426), surfaceContainerHighest = Color(0xFF282D2E),
                onSurface = Color(0xFFF1F0E9))
            else lightColorScheme(primary = Color(0xFF8A3900), surface = Color(0xFFF1F0E9),
                surfaceContainer = Color(0xFFFAFAF5), surfaceContainerHighest = Color(0xFFE7E6DF),
                onSurface = Color(0xFF141617))
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) { App(vm, state) }
            }
        }
    }
}

@Composable
private fun App(vm: Journal, s: Screen) {
    val list = key(s.server, s.user) { rememberLazyListState() }
    var query by rememberSaveable(s.server, s.user) { mutableStateOf("") }
    var filters by rememberSaveable(s.server, s.user) { mutableStateOf(listOf<String>()) }
    BackHandler(s.page != Page.SERVER && s.page != Page.CATALOG) { vm.back() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        if (s.page != Page.SESSION) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.page !in listOf(Page.CATALOG, Page.SERVER)) TextButton(onClick = vm::back) { Text("‹ " + tr("Назад", "Back")) }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val scale = LocalDensity.current.fontScale
                    val mark = when {
                        maxWidth >= 80.dp * scale -> "!  GOI"
                        maxWidth >= 42.dp * scale -> "GOI"
                        else -> null
                    }
                    if (mark != null) Text(mark, fontFamily = FontFamily.Monospace, fontSize = 21.sp,
                        fontWeight = FontWeight.Black, maxLines = 1)
                }
                if (s.user.isNotEmpty()) {
                    TextButton(onClick = { vm.history() }, enabled = !s.busy) { Text(tr("История", "History")) }
                    TextButton(onClick = vm::settings, enabled = !s.busy, modifier = Modifier.widthIn(max = 144.dp)) {
                        Text(s.user, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (s.error.isNotEmpty()) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer)
            .clickable { vm.dismiss() }.padding(12.dp)) {
            Text(s.error, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
            Text(" ×", color = MaterialTheme.colorScheme.onErrorContainer)
        }
        when (s.page) {
            Page.SERVER, Page.LOGIN -> key(s.server, s.page) { SignIn(vm, s) }
            Page.CATALOG -> Catalog(vm, s, list, query, { query = it }, filters, { filters = it })
            Page.DETAIL -> Details(vm, s)
            Page.HISTORY -> History(vm, s)
            Page.SESSION -> key(s.attempt!!.str("id")) { Training(vm, s) }
            Page.SETTINGS -> Settings(vm, s)
            Page.WARMUP -> WarmupScreen(vm, s)
        }
    }
}

@Composable
fun Sheet(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
fun Heading(title: String) = Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

@Composable
fun Label(title: String) = Text(title, fontFamily = FontFamily.Monospace,
    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = enabled) { Text(title) }
}

@Composable
internal fun SignIn(vm: Journal, s: Screen) = Sheet {
    var url by remember { mutableStateOf(s.server.ifEmpty { OFFICIAL }) }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    Spacer(Modifier.height(20.dp))
    Label(tr("ЖУРНАЛ ДЕЖУРНОГО", "ON-CALL JOURNAL"))
    Text("Game of\nIncidents", fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black)
    if (s.page == Page.SERVER) {
        Text(tr("Подключитесь к серверу. На нём хранятся ваши попытки и оценки.",
            "Connect to a server. It keeps your attempts and scores."))
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Сервер", "Server")) })
        Action(tr("Подключиться", "Connect"), !s.busy) { vm.choose(url) }
        QrImport { url = it }
        if (s.error.isNotBlank()) {
            vm.offlineBrief()?.let {
                Label(tr("Последнее задание · офлайн", "Last brief · offline"))
                Heading(it.str("title"))
                Materials(it)
            }
        }
        (vm.prefs.getStringSet("servers", emptySet()).orEmpty() + OFFICIAL).forEach {
            TextButton(onClick = { url = it }) { Text(it) }
        }
    } else {
        Label(s.server)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Логин", "Username")) })
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Пароль", "Password")) }, visualTransformation = PasswordVisualTransformation())
        Action(if (register) tr("Создать аккаунт", "Create account") else tr("Войти", "Sign in"),
            name.isNotBlank() && password.isNotBlank() && !s.busy) { vm.login(name, password, register); password = "" }
        TextButton(onClick = { register = !register }) {
            Text(if (register) tr("Уже есть аккаунт", "Already registered") else tr("Регистрация", "Register"))
        }
    }
}

@Composable
fun Clock(iso: String, base: Long, elapsed: Boolean = false) {
    val date = millis(iso) ?: return
    var time by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { time = SystemClock.elapsedRealtime(); delay(1000) } }
    val seconds = ((date - base - time) * (if (elapsed) -1 else 1) / 1000).coerceAtLeast(0)
    Label("%02d:%02d".format(seconds / 60, seconds % 60))
}

@Composable
private fun Catalog(vm: Journal, s: Screen, list: LazyListState, query: String, search: (String) -> Unit,
                    filters: List<String>, change: (List<String>) -> Unit) {
    val star = tr("Избранное", "Favorites")
    val solved = tr("Решено", "Solved")
    val fresh = tr("Новые", "New")
    val technologies = s.catalog.flatMap { card -> card.optJSONArray("tags")?.let { a ->
        (0 until a.length()).map { a.getString(it) } }.orEmpty() }.distinct().sorted()
    val shown = s.catalog.filter { card ->
        listOf("title", "summary", "type", "tags", "slug").any { card.str(it).contains(query.trim(), true) } &&
            filters.all { f ->
                when (f) {
                    star -> card.str("id") in s.stars
                    solved -> card.list("options").any { it.optJSONObject("progress")?.str("state") == "solved" }
                    fresh -> card.list("options").all { it.isNull("progress") }
                    "Grafana" -> card.optBoolean("grafana")
                    "≤20", "≤40", "≤60" -> card.list("options").any { it.optInt("durationMin", 999) <= f.drop(1).toInt() }
                    "Junior", "Middle", "Senior" -> card.str("difficulty").equals(f, true)
                    "Kubernetes", "Linux" -> (card.str("kind") == "kubernetes") == (f == "Kubernetes")
                    else -> card.str("tags").contains("\"$f\"")
                }
            }
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        s.active?.let { a -> item {
            Label(tr("АКТИВНАЯ ПОПЫТКА", "ACTIVE SESSION"))
            Heading(a.str("scenarioTitle"))
            Clock(a.str("expiresAt"), s.clockBase)
            Action(tr("Продолжить", "Continue"), !s.busy) { vm.resume(a.str("id")) }
        } }
        if (s.warmupsAvailable) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(tr("УЧЕБНЫЕ ДАННЫЕ · БЕЗ СТЕНДА", "TRAINING DATA · NO LAB"))
                    var expanded by remember { mutableStateOf(false) }
                    val repeat = s.warmupItems.firstOrNull { it.str("review").isNotBlank() }
                    if (repeat != null) Action(tr("Повторить", "Review"), !s.busy) { vm.openWarmup(repeat.str("id"), true) }
                    Action(tr("Разминка · 2–5 мин", "Warm-up · 2–5 min"), !s.busy) { vm.openWarmup() }
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) tr("Скрыть темы", "Hide topics") else tr("Выбрать тему", "Choose topic"))
                    }
                    if (expanded) s.warmupItems.forEach { task ->
                        TextButton(onClick = { vm.openWarmup(task.str("id")) }, enabled = !s.busy) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(task.str("skill"))
                                Text(tr("Самостоятельно верно ", "Correct on first try ") + task.optInt("correct") +
                                    tr(" · всего ответов ", " · total answers ") + task.optInt("answered"),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            Heading(if (s.warmupsAvailable) tr("Инцидент · время по сценарию", "Incident · time varies by case") else tr("Журнал дежурного", "On-call journal"))
            val options = s.catalog.flatMap { it.list("options") }
            Label(tr("Решено ", "Solved ") + options.count { it.optJSONObject("progress")?.str("state") == "solved" } + " / " + options.size)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(onClick = vm::home) { Text(tr("Обновить", "Refresh")) }
                TextButton(onClick = { shown.randomOrNull()?.let { vm.detail(it.str("slug")) } }, enabled = shown.isNotEmpty()) {
                    Text(tr("Случайный кейс", "Random case"))
                }
            }
            OutlinedTextField(query, search, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr("Поиск по инцидентам", "Search incidents")) })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (filters.isNotEmpty()) TextButton(onClick = { change(emptyList()) }) { Text("×") }
                (listOf(star, "≤20", "≤40", "≤60", "Junior", "Middle", "Senior", "Linux",
                    "Kubernetes", solved, fresh, "Grafana") + technologies).forEach { f ->
                    FilterChip(f in filters, { change(if (f in filters) filters - f else filters + f) }, { Text(f) })
                }
            }
        }
        if (query.isBlank() && filters.isEmpty()) items(s.history.take(2)) { AttemptRow(vm, it) }
        if (shown.isEmpty() && !s.busy) item { Text(tr("Совпадений нет", "No matches")) }
        items(shown, key = { it.str("id") }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(item.str("difficulty") + " · " + item.str("kind") + if (item.optBoolean("grafana")) " · Grafana" else "")
                            Text(item.str("title"), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        }
                        TextButton(onClick = { vm.favorite(item.str("id")) }, modifier = Modifier.semantics {
                            contentDescription = if (item.str("id") in s.stars) tr("Убрать из избранного", "Remove favorite") else tr("В избранное", "Add favorite")
                        }) {
                            Text(if (item.str("id") in s.stars) "★" else "☆", fontSize = 24.sp)
                        }
                    }
                    Text(item.str("summary"))
                    item.list("options").forEach { option ->
                        val p = option.optJSONObject("progress")
                        val name = if (option.str("format") == "tutorial") tr("С руководством", "Guided") else tr("Открыть", "Open")
                        OutlinedButton(onClick = { vm.detail(option.str("slug")) }) {
                            Text(name + " · " + option.str("durationMin") + tr(" мин", " min") +
                                if (p == null) "" else " · " + p.str("state") + " " + p.str("score"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmupScreen(vm: Journal, s: Screen) {
    val question = s.warmupQuestion
    Column(Modifier.fillMaxSize()) {
        if (s.warmupPending != null && !s.busy) {
            Text(tr("Ответ не подтверждён сервером. Повторить можно вручную тем же запросом.",
                "The answer was not confirmed. You can manually retry the same request."), Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Action(tr("Повторить отправку", "Retry submission"), !s.busy) { vm.retryWarmupAnswer() }
        }
        if (question != null) Warmup(question, s.warmupFeedback, s.busy || s.warmupPending != null,
            onAnswer = vm::answerWarmup,
            onNext = { vm.nextWarmup(question.str("id")) },
            onCase = vm::detail)
        else if (!s.busy) Text(tr("Задача недоступна на этом сервере.", "Warm-up is unavailable on this server."))
    }
}

@Composable
fun Reading(text: String) {
    var code = false
    val accent = MaterialTheme.colorScheme.primary
    val inline = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    text.lines().forEach { line ->
        if (line.startsWith("```")) code = !code
        else if (code) Text(line, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        else if (line.isNotBlank()) {
            val title = line.startsWith("#")
            val body = line.trimStart('#').trimStart().replaceFirst(Regex("^- "), "• ")
            Text(buildAnnotatedString {
                var cursor = 0
                inline.findAll(body).forEach { token ->
                    append(body.substring(cursor, token.range.first))
                    if (token.value.startsWith("*")) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(token.value.removeSurrounding("**"))
                    } else withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = accent)) {
                        append(token.value.removeSurrounding("`"))
                    }
                    cursor = token.range.last + 1
                }
                append(body.substring(cursor))
            }, style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (title) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
fun Materials(item: JSONObject) {
    val brief = item.optJSONObject("brief")
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Reading(brief?.str("rest") ?: item.str("summary"))
            brief?.str("extracted")?.takeIf { it.isNotBlank() }?.let {
                Heading(tr("Памятка", "Reference"))
                Reading(it)
            }
            if (item.str("guide").isNotBlank()) {
                Heading(tr("Руководство", "Guide"))
                Reading(item.str("guide"))
            }
        }
    }
}

@Composable
private fun Details(vm: Journal, s: Screen) = Sheet {
    val item = s.detail!!
    val ctx = LocalContext.current
    Label(item.str("difficulty") + " · " + item.str("kind") + " · " + item.str("durationMin") + tr(" мин", " min"))
    Heading(item.str("title"))
    Text(item.str("summary"))
    Text(item.str("tags").replace(Regex("[\\[\\]\"]"), "").replace(",", " · "))
    Label(tr("Подготовка ~", "Setup ~") + (item.optJSONObject("startup")?.optInt("expectedSec")
        ?: if (item.str("kind") == "kubernetes") 60 else 5) + tr(" с", " s"))
    if (s.active != null) Action(tr("Продолжить текущую попытку", "Resume current attempt"), !s.busy) { vm.resume(s.active.str("id")) }
    else Action(tr("Запустить", "Start lab"), !s.busy) { vm.start(item.str("id")) }
    TextButton(onClick = {
        val link = s.server + "/scenarios/" + segment(item.str("slug"))
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), null))
    }) { Text(tr("Поделиться ссылкой", "Share link")) }
    s.history.filter { it.str("slug") == item.str("slug") }.forEach { AttemptRow(vm, it) }
    Materials(item)
}

@Composable
private fun AttemptRow(vm: Journal, item: JSONObject) {
    Column(Modifier.fillMaxWidth().clickable { vm.resume(item.getString("id")) }.padding(vertical = 8.dp)) {
        Label(item.str("createdAt").take(16).replace('T', ' ') + " UTC · " + item.str("status") + " " + item.str("score"))
        Text(item.str("scenarioTitle"))
    }
}

@Composable
private fun History(vm: Journal, s: Screen) {
    var q by rememberSaveable { mutableStateOf("") }
    var outcome by rememberSaveable { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            Heading(tr("История", "History"))
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr("Название", "Title")) })
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                listOf("" to tr("Все", "All"), "solved" to tr("Решено", "Solved"), "expired" to tr("Истекло", "Expired"),
                    "stopped" to tr("Остановлено", "Stopped")).forEach { (value, label) ->
                    TextButton(onClick = { outcome = value; vm.history(q, outcome) }) { Text(label) }
                }
            }
            Action(tr("Поиск", "Search"), !s.busy) { vm.history(q, outcome) }
        }
        if (s.history.isEmpty() && !s.busy) item { Text(tr("Нет попыток", "No attempts")) }
        items(s.history) { AttemptRow(vm, it) }
        if (s.cursor.isNotEmpty()) item { Action(tr("Ещё", "More"), !s.busy) { vm.history(q, outcome, true) } }
    }
}
