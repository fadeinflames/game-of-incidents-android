package ru.sresh.gameofincidents

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
internal fun SearchField(value: String, onChange: (String) -> Unit, label: String, submit: (() -> Unit)? = null) {
    val focus = LocalFocusManager.current
    val bg = MaterialTheme.colorScheme.surfaceContainer
    TextField(value, onChange, Modifier.fillMaxWidth(), placeholder = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true, shape = ControlShape, leadingIcon = { Glyph(Mark.Search, 20.dp, description = label) },
        trailingIcon = if (value.isBlank()) null else ({ Tool(Mark.Close, tr("Очистить", "Clear")) { onChange("") } }),
        colors = TextFieldDefaults.colors(unfocusedContainerColor = bg, focusedContainerColor = bg,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); submit?.invoke() }))
}

private fun JSONObject.tags() = optJSONArray("tags")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
internal fun JSONObject.solved() = optJSONObject("progress")?.str("state") == "solved"
internal fun JSONObject.platform() = if (str("kind") == "kubernetes") "Kubernetes" else "Linux"

internal fun matchesIncident(card: JSONObject, query: String, selected: List<String>, stars: Set<String>): Boolean {
    if (query.isNotBlank() && listOf("title", "summary", "type", "tags", "slug", "kind").none {
        card.str(it).contains(query.trim(), true)
    }) return false
    val options = card.list("options")
    return selected.all { key ->
        when (key) {
            "star" -> card.str("id") in stars
            "solved" -> options.any { it.solved() }
            "fresh" -> options.all { it.isNull("progress") }
            "Grafana" -> card.optBoolean("grafana")
            "20", "40", "60" -> options.any { it.optInt("durationMin", 999) <= key.toInt() }
            "Junior", "Middle", "Senior" -> card.str("difficulty").equals(key, true)
            "Kubernetes", "Linux" -> card.platform() == key
            else -> key.removePrefix("tag:") in card.tags()
        }
    }
}

@Composable
internal fun Catalog(vm: Journal, s: Screen, list: LazyListState, query: String, search: (String) -> Unit,
                     filters: List<String>, change: (List<String>) -> Unit) {
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val shown = remember(s.catalog, query, filters, s.stars) { s.catalog.filter { matchesIncident(it, query, filters, s.stars) } }
    val options = remember(s.catalog) { s.catalog.flatMap { it.list("options") } }
    val choices = remember(shown) {
        shown.mapNotNull { card ->
            card.str("slug").ifBlank { card.list("options").firstOrNull()?.str("slug").orEmpty() }.takeIf { it.isNotBlank() }
        }
    }
    val filterTitle = tr("Фильтры", "Filters")
    val focus = LocalFocusManager.current
    fun resetPosition() { list.requestScrollToItem(0) }
    Column {
        PageTitle(tr("Инциденты", "Incidents")) {
            if (options.isNotEmpty()) {
                val count = options.count { it.solved() }
                Row(Modifier.semantics(mergeDescendants = true) { contentDescription = tr("Решено", "Solved") },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(progress = { count.toFloat() / options.size }, Modifier.size(18.dp),
                        strokeWidth = 3.dp, trackColor = MaterialTheme.colorScheme.outlineVariant)
                    Text("$count/${options.size}", style = MaterialTheme.typography.labelLarge)
                }
            }
            Box {
                Tool(Mark.More, tr("Действия", "Actions")) { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Случайный кейс", "Random case")) }, leadingIcon = { Glyph(Mark.Shuffle) },
                        enabled = choices.isNotEmpty() && !s.busy, onClick = {
                            menu = false
                            choices.randomOrNull()?.let(vm::detail)
                        })
                    DropdownMenuItem(text = { Text(tr("Обновить", "Refresh")) }, leadingIcon = { Glyph(Mark.Refresh) },
                        enabled = !s.busy, onClick = { menu = false; vm.home() })
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            s.active?.let { a -> item(key = "active") {
                Surface(onClick = { vm.resume(a.str("id")) }, enabled = !s.busy, shape = PanelShape,
                    color = Ink, contentColor = Color.White) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).background(Amber, CircleShape))
                            Text(tr("Активная попытка", "Active session"), Modifier.weight(1f), color = Amber,
                                style = MaterialTheme.typography.labelLarge)
                            Clock(a.str("expiresAt"), s.clockBase)
                        }
                        Text(a.str("scenarioTitle"), style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Продолжить", "Continue"), color = Mint, style = MaterialTheme.typography.labelLarge)
                            Glyph(Mark.Forward, 18.dp, Mint)
                        }
                    }
                }
            } }
            item(key = "search") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        SearchField(query, search, tr("Поиск по каталогу", "Search incidents"))
                    }
                    FilledTonalIconButton(onClick = { focus.clearFocus(); filterOpen = true },
                        modifier = Modifier.size(54.dp), shape = ControlShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (filters.isEmpty()) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primary,
                            contentColor = if (filters.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary)) {
                        BadgedBox(badge = { if (filters.isNotEmpty()) Badge { Text(filters.size.toString()) } }) {
                            Glyph(Mark.Tune, description = filterTitle)
                        }
                    }
                }
            }
            if (query.isBlank() && filters.isEmpty() && s.warmupsAvailable) item(key = "warmup") { QuickPractice(vm, s) }
            if (filters.isNotEmpty()) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Subtle(tr("Найдено", "Matches") + " · " + shown.size, Modifier.weight(1f))
                    TextButton(onClick = { change(emptyList()); resetPosition() }) { Text(tr("Сбросить фильтры", "Clear filters")) }
                }
            }
            if (shown.isEmpty() && !s.busy) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading(if (s.catalog.isEmpty()) tr("Каталог пуст", "No incidents") else tr("Ничего не найдено", "No matches"))
                    if (query.isNotEmpty() || filters.isNotEmpty()) TextButton(onClick = { search(""); change(emptyList()); resetPosition() }) {
                        Text(tr("Показать все", "Show all"))
                    }
                }
            }
            items(shown, key = { "case:" + it.str("id") }) { card ->
                IncidentCard(card, card.str("id") in s.stars, s.busy, { vm.favorite(card.str("id")) }, vm::detail)
            }
        }
    }
    if (filterOpen) {
        val tags = remember(s.catalog) { s.catalog.flatMap { it.tags() }.distinct().sorted() }
        var draft by rememberSaveable { mutableStateOf(filters) }
        OptionsSheet(filterTitle, { filterOpen = false }, footer = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { draft = emptyList() }) { Text(tr("Сбросить", "Reset")) }
                Box(Modifier.weight(1f)) {
                    val count = s.catalog.count { matchesIncident(it, query, draft, s.stars) }
                    Action(tr("Показать", "Show") + " · $count") { change(draft); filterOpen = false; resetPosition() }
                }
            }
        }) {
            @Composable fun group(title: String, choices: List<Pair<String, String>>, exclusive: Boolean = true) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { (key, text) ->
                        FilterChip(key in draft, {
                            draft = when {
                                key in draft -> draft - key
                                exclusive -> (draft - choices.map { it.first }.toSet()) + key
                                else -> draft + key
                            }
                        }, label = { Text(text) })
                    }
                }
            }
            group(tr("Быстрый выбор", "Quick filters"), listOf("star" to tr("Избранное", "Favorites"), "Grafana" to "Grafana"), false)
            group(tr("Прогресс", "Progress"), listOf("fresh" to tr("Новые", "New"), "solved" to tr("Решено", "Solved")))
            group(tr("Окружение", "Environment"), listOf("Linux", "Kubernetes").map { it to it })
            group(tr("Сложность", "Difficulty"), listOf("Junior", "Middle", "Senior").map { it to it })
            group(tr("Длительность", "Duration"), listOf("20", "40", "60").map { it to "≤ $it " + tr("мин", "min") })
            if (tags.isNotEmpty()) group(tr("Технологии", "Technologies"), tags.map { "tag:$it" to it }, false)
        }
    }
}

@Composable
private fun QuickPractice(vm: Journal, s: Screen) {
    var topics by rememberSaveable { mutableStateOf(false) }
    val review = s.warmupItems.firstOrNull { it.str("review").isNotBlank() }
    val title = tr("Разминка", "Warm-up")
    Surface(shape = PanelShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(enabled = !s.busy) { vm.openWarmup() }.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Mark.Bolt, 22.dp, filled = true)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(tr("2–5 мин · без стенда", "2–5 min · no lab"), style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = { topics = true }, modifier = Modifier.padding(end = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) {
                Text(if (review == null) tr("Темы", "Topics") else tr("Повторить", "Review"))
                Glyph(Mark.Down, 16.dp)
            }
        }
    }
    if (topics) OptionsSheet(tr("Темы разминок", "Warm-up topics"), { topics = false }) {
        if (review != null) Action(tr("Повторить", "Review") + " · " + review.str("skill"), !s.busy) {
            topics = false; vm.openWarmup(review.str("id"), true)
        }
        s.warmupItems.forEach { task ->
            Column(Modifier.fillMaxWidth().clickable(enabled = !s.busy) { topics = false; vm.openWarmup(task.str("id")) }
                .padding(vertical = 8.dp)) {
                Text(task.str("skill"), style = MaterialTheme.typography.titleMedium)
                Subtle(tr("Верно с первого раза ", "Correct on first try ") + task.optInt("correct") + " / " + task.optInt("answered"))
            }
        }
    }
}

@Composable
internal fun IncidentCard(card: JSONObject, starred: Boolean, busy: Boolean, favorite: () -> Unit, open: (String) -> Unit) {
    val options = card.list("options").filter { it.str("slug").isNotBlank() }
    val k8s = card.platform() == "Kubernetes"
    val colors = MaterialTheme.colorScheme
    val solved = options.any { it.solved() }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val duration = options.map { it.optInt("durationMin") }.filter { it > 0 }.distinct().sorted()
    val slug = options.singleOrNull()?.str("slug").orEmpty().ifBlank { card.str("slug") }
    Surface(onClick = { if (options.size > 1) choosing = true else open(slug) },
        enabled = !busy && (options.size > 1 || slug.isNotBlank()), color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant), shape = PanelShape) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (k8s) IconTile(Mark.Cluster, colors.secondaryContainer, colors.onSecondaryContainer) else IconTile(Mark.Terminal)
                Column(Modifier.weight(1f)) {
                    Text(card.str("title"), style = MaterialTheme.typography.titleMedium)
                    Text(listOf(card.platform(), card.str("difficulty"), if (card.optBoolean("grafana")) "Grafana" else "")
                        .filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                IconToggleButton(checked = starred, onCheckedChange = { favorite() }) {
                    Glyph(Mark.Star, tint = if (starred) colors.tertiary else colors.onSurfaceVariant, filled = starred,
                        description = if (starred) tr("Убрать из избранного", "Remove favorite") else tr("В избранное", "Add favorite"))
                }
            }
            if (card.str("summary").isNotBlank()) Text(card.str("summary"), Modifier.padding(end = 4.dp), maxLines = 2,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (duration.isNotEmpty()) Meta(Mark.Clock, listOf(duration.first(), duration.last()).distinct().joinToString("–") + tr(" мин", " min"))
                if (options.size > 1) Meta(Mark.Book, tr("Выбрать режим", "Choose mode"), colors.primary)
                else if (options.firstOrNull()?.str("format") == "tutorial") Meta(Mark.Book, tr("С руководством", "Guided"))
                if (solved) Meta(Mark.Check, tr("Решено", "Solved"), colors.primary)
            }
        }
    }
    if (choosing) OptionsSheet(card.str("title"), { choosing = false }) {
        options.forEach { option ->
            val guided = option.str("format") == "tutorial"
            Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { choosing = false; open(option.str("slug")) }.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(if (guided) Mark.Book else Mark.Terminal)
                Column(Modifier.weight(1f)) {
                    Text(if (guided) tr("С руководством", "Guided") else tr("Самостоятельно", "Independent"), style = MaterialTheme.typography.titleMedium)
                    val progress = option.optJSONObject("progress")
                    Subtle(listOf(option.str("durationMin") + tr(" мин", " min"), progress?.let { statusText(it.str("state")) }.orEmpty(),
                        progress?.str("score").orEmpty()).filter { it.isNotBlank() }.joinToString(" · "))
                }
                Glyph(Mark.Right)
            }
        }
    }
}

@Composable
internal fun Meta(mark: Mark, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(mark, 16.dp, color)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
