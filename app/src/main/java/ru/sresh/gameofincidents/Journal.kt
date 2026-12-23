package ru.sresh.gameofincidents

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.time.Instant
import java.util.Locale

fun tr(ru: String, en: String) = if (Locale.getDefault().language == "ru") ru else en
fun millis(date: String) = runCatching { Instant.parse(date).toEpochMilli() }.getOrNull()
val finished = setOf("FINISHED", "KILLED", "EXPIRED", "FAILED")
enum class Page { SERVER, LOGIN, CATALOG, DETAIL, HISTORY, SESSION, SETTINGS, WARMUP }
data class Screen(
    val page: Page = Page.SERVER, val server: String = "", val user: String = "", val accountId: String = "",
    val catalog: List<JSONObject> = emptyList(), val active: JSONObject? = null,
    val history: List<JSONObject> = emptyList(), val cursor: String = "",
    val historyQuery: String = "", val historyOutcome: String = "",
    val detail: JSONObject? = null, val attempt: JSONObject? = null, val materials: JSONObject? = null,
    val busy: Boolean = false, val error: String = "", val synced: Boolean = false,
    val clockBase: Long = System.currentTimeMillis() - SystemClock.elapsedRealtime(),
    val stars: Set<String> = emptySet(), val theme: String = "system",
    val checks: CheckSnapshot? = null,
    val warmupsAvailable: Boolean = false, val warmupItems: List<JSONObject> = emptyList(),
    val warmupQuestion: JSONObject? = null, val warmupFeedback: JSONObject? = null,
    val warmupPending: JSONObject? = null
)

class Journal internal constructor(
    application: Application,
    val prefs: android.content.SharedPreferences,
    private val connect: (String) -> Platform
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, application.getSharedPreferences("journal", 0),
        { server -> Platform(application, server) })

    private val current = MutableStateFlow(Screen(theme = prefs.getString("theme", null) ?: "system"))
    val flow = current.asStateFlow()
    private var screen: Screen
        get() = current.value
        set(value) { current.value = value }
    lateinit var api: Platform
        private set
    private var task: Job? = null
    private var revision = 0L
    private var previous = Page.CATALOG
    private var pending: Uri? = null
    private val starKey get() = "favorites:" + screen.server + ":" + screen.accountId

    init {
        val savedServer = prefs.getString("server", null)
        val selectedServer = migrateSavedServer(savedServer)
        if (savedServer == LEGACY_OFFICIAL) {
            clearLocalForServer(savedServer)
        }
        val savedServers = prefs.getStringSet("servers", emptySet()).orEmpty().toSet()
        val updatedServers = migratedServerList(savedServers)
        if (selectedServer != savedServer || updatedServers != savedServers) {
            prefs.edit().putString("server", selectedServer).putStringSet("servers", updatedServers).apply()
        }
        if (savedServer == LEGACY_OFFICIAL || LEGACY_OFFICIAL in savedServers) Vault(application, LEGACY_OFFICIAL).erase()
        prefs.getString("server", null)?.let { choose(it) }
    }

    fun theme(value: String) {
        prefs.edit().putString("theme", value).apply()
        screen = screen.copy(theme = value)
    }

    fun favorite(id: String) {
        val next = if (id in screen.stars) screen.stars - id else screen.stars + id
        prefs.edit().putStringSet(starKey, next).apply()
        screen = screen.copy(stars = next)
    }

    fun dismiss() { screen = screen.copy(error = "") }
    private fun failure(e: Exception) {
        if (e is HttpFailure && e.status == 401) {
            clearLocal()
            api.vault.erase()
            screen = Screen(Page.LOGIN, screen.server, theme = screen.theme)
        }
        screen = screen.copy(error = when (e) {
            is UnsupportedServer -> tr("Сервер не поддерживает API v1", "This server does not support API v1")
            is HttpFailure -> e.reason.take(280)
            else -> tr("Нет связи. Время на сервере идёт. Проверьте подключение.", "Offline. Server time continues. Check your connection.")
        })
    }

    private fun act(block: suspend () -> Unit) {
        if (screen.busy) return
        val ticket = ++revision
        screen = screen.copy(busy = true, error = "")
        task = viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (ticket == revision) failure(e) }
            finally { if (ticket == revision) screen = screen.copy(busy = false) }
        }
    }

    private fun clearLocal() {
        AttemptExtras.updateWidget(getApplication(), null)
        val account = prefs.getString("lastAccount", null)
        prefs.edit().apply {
            if (account != null) remove("brief:" + account)
            remove("lastAccount")
        }.apply()
        getApplication<Application>().getSystemService(android.app.NotificationManager::class.java).cancelAll()
    }

    private fun clearLocalForServer(server: String) {
        if (prefs.getString("lastAccount", null)?.startsWith(server + "|") == true) clearLocal()
    }

    fun offlineBrief(): JSONObject? {
        val account = prefs.getString("lastAccount", null) ?: return null
        if (!account.startsWith(screen.server + "|") || api.vault.read() == null) return null
        return prefs.getString("brief:" + account, null)?.let { JSONObject(it) }
    }

    fun servers() {
        clearLocal()
        pending = null
        revision++
        task?.cancel()
        prefs.edit().remove("server").apply()
        screen = Screen(theme = screen.theme)
    }

    fun choose(raw: String) {
        if (screen.busy) return
        val url = runCatching { migrateSavedServer(origin(raw)) }.getOrNull()
        if (url == null) {
            screen = screen.copy(error = tr("Нужен адрес HTTPS без пути", "Enter an HTTPS origin without a path"))
            return
        }
        if (url != OFFICIAL) pending = null
        api = connect(url)
        screen = Screen(server = url, theme = screen.theme)
        act {
            val info = try { api.me() } catch (e: HttpFailure) {
                if (e.status != 401) throw e
                null
            }
            prefs.edit().putString("server", url).putStringSet("servers",
                prefs.getStringSet("servers", emptySet()).orEmpty() + url).apply()
            if (info == null) {
                clearLocal()
                api.vault.erase()
                screen = screen.copy(page = Page.LOGIN)
            }
            else populate(info)
        }
    }

    fun login(identity: String, password: String, register: Boolean) = act {
        api.api(if (register) "/api/auth/register" else "/api/auth/login",
            obj((if (register) "username" else "identity") to identity.trim(), "password" to password))
        populate(api.me())
    }

    fun logout() = act {
        val success = try { api.api("/api/auth/logout", JSONObject()); true } catch (_: Exception) { false }
        clearLocal()
        api.vault.erase()
        screen = Screen(Page.LOGIN, screen.server, theme = screen.theme, error = if (success) ""
            else tr("Локальный выход. Сервер не подтвердил отзыв сессии.", "Signed out locally. Server revocation not confirmed."))
    }

    private fun base(data: JSONObject) = millis(data.str("serverNow"))?.minus(SystemClock.elapsedRealtime()) ?: screen.clockBase
    private suspend fun populate(me: JSONObject) {
        val user = me.getJSONObject("user")
        screen = screen.copy(user = user.getString("username"), accountId = user.getString("id"), clockBase = base(me),
            active = me.optJSONObject("activeSession"), page = Page.CATALOG)
        prefs.edit().putString("lastAccount", screen.server + "|" + screen.accountId).apply()
        AttemptExtras.updateWidget(getApplication(), screen.active)
        screen = screen.copy(stars = prefs.getStringSet(starKey, emptySet()).orEmpty())
        val catalog = api.api("/api/v1/scenarios")
        screen = screen.copy(catalog = catalog.list("items"), clockBase = base(catalog), synced = true)
        val history = api.api("/api/v1/history")
        screen = screen.copy(historyQuery = "", historyOutcome = "", history = history.list("items"), cursor = history.optJSONObject("page")?.str("nextCursor").orEmpty())
        val warmupsEnabled = me.optJSONObject("capabilities")?.optInt("warmups") == 1
        if (warmupsEnabled) {
            try {
                val warmups = api.warmups()
                screen = screen.copy(warmupsAvailable = true, warmupItems = warmups.list("items"))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // This optional endpoint must never make the live incident catalogue unavailable.
                screen = screen.copy(warmupsAvailable = false, warmupItems = emptyList())
            }
        } else screen = screen.copy(warmupsAvailable = false, warmupItems = emptyList())
        val link = pending
        pending = null
        if (link != null && screen.server == OFFICIAL) follow(link)
    }

    fun openLink(uri: Uri) {
        if (!isOfficialContentLink(uri.toString())) return
        if (screen.server != OFFICIAL || screen.user.isEmpty() || screen.busy) {
            if (screen.server.isEmpty() || screen.server == OFFICIAL) pending = uri
            return
        }
        act { follow(uri) }
    }
    private suspend fun follow(uri: Uri) {
        val key = segment(uri.pathSegments[1])
        when (uri.pathSegments[0]) {
            "scenarios" -> showDetail(key)
            "sessions" -> showAttempt(key)
        }
    }

    fun home() = act {
        screen = screen.copy(page = Page.CATALOG, attempt = null, materials = null, detail = null, synced = false, checks = null)
        populate(api.me())
    }
    fun settings() { screen = screen.copy(page = Page.SETTINGS) }
    fun history(query: String = "", outcome: String = "", more: Boolean = false) = act {
        val path = "/api/v1/history?q=" + Uri.encode(query) + "&outcome=" + Uri.encode(outcome) +
            if (more) "&cursor=" + Uri.encode(screen.cursor) else ""
        val data = api.api(path)
        screen = screen.copy(page = Page.HISTORY, historyQuery = query, historyOutcome = outcome, history = (if (more) screen.history else emptyList()) + data.list("items"),
            cursor = data.optJSONObject("page")?.str("nextCursor").orEmpty())
    }

    fun detail(slug: String) = act { showDetail(slug) }
    private suspend fun showDetail(slug: String) {
        val item = api.api("/api/v1/scenarios/" + segment(slug)).getJSONObject("scenario")
        screen = screen.copy(page = Page.DETAIL, detail = item)
    }

    fun openWarmup(id: String? = null, repeat: Boolean = false) = act {
        screen = screen.copy(warmupQuestion = null, warmupFeedback = null, warmupPending = null)
        loadWarmup(id, repeat)
    }

    private suspend fun loadWarmup(id: String?, repeat: Boolean, variant: String? = null) {
        val data = api.warmups()
        val items = data.list("items")
        screen = screen.copy(warmupsAvailable = true, warmupItems = items)
        val item = when {
            repeat -> items.firstOrNull { it.str("review").isNotBlank() }
            id != null -> items.firstOrNull { it.str("id") == id }
            else -> items.minByOrNull { it.optInt("answered") }
        }
        if (item == null) {
            screen = screen.copy(page = Page.CATALOG, warmupQuestion = null, warmupFeedback = null,
                error = tr("Сейчас нет доступных разминок.", "No warm-ups are available right now."))
            return
        }
        val target = variant ?: item.str("variant")
        val question = api.warmupQuestion(item.str("id"), target).getJSONObject("question")
        require(question.str("id") == item.str("id") && question.str("variant") == target)
        screen = screen.copy(page = Page.WARMUP, warmupQuestion = question, warmupFeedback = null,
            warmupPending = null, error = "")
    }

    fun answerWarmup(selected: List<String>) {
        if (screen.busy || screen.page != Page.WARMUP || screen.warmupFeedback != null) return
        val question = screen.warmupQuestion ?: return
        val pending = screen.warmupPending ?: obj(
            "id" to question.str("id"), "variant" to question.str("variant"),
            "step" to question.optInt("step"), "revision" to question.optInt("revision"),
            "submissionId" to java.util.UUID.randomUUID().toString(), "selected" to org.json.JSONArray(selected)
        )
        screen = screen.copy(warmupPending = pending)
        sendWarmupAnswer(pending)
    }

    fun retryWarmupAnswer() {
        screen.warmupPending?.let(::sendWarmupAnswer)
    }

    private fun sendWarmupAnswer(payload: JSONObject) = act {
        try {
            val response = api.warmupAnswer(payload)
            val feedback = response.getJSONObject("feedback")
            screen = screen.copy(warmupFeedback = feedback, warmupPending = null, error = "")
            try { screen = screen.copy(warmupItems = api.warmups().list("items")) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { }
        } catch (e: HttpFailure) {
            if (e.status == 409) {
                val question = screen.warmupQuestion ?: throw e
                loadWarmup(question.str("id"), false)
                screen = screen.copy(error = tr("Задача обновилась. Проверьте новый вариант перед ответом.",
                    "The task changed. Review the updated variant before answering."))
                return@act
            }
            if (e.status in 400..499) screen = screen.copy(warmupPending = null)
            throw e
        }
    }

    fun nextWarmup(id: String) = act {
        val other = if (screen.warmupQuestion?.str("variant") == "a") "b" else "a"
        loadWarmup(id, false, other)
    }

    fun start(id: String) = act {
        val existing = api.me().optJSONObject("activeSession")
        val created = existing ?: try { api.api("/api/sessions", obj("scenarioId" to id)) }
        catch (e: Exception) {
            if (e is CancellationException) throw e
            api.me().optJSONObject("activeSession") ?: throw e
        }
        showAttempt(created.getString("id"))
    }
    fun resume(id: String) = act { showAttempt(id) }
    private suspend fun showAttempt(id: String) {
        val info = api.materials(id)
        val attempt = info.getJSONObject("session")
        require(attempt.str("id") == id)
        val material = info.getJSONObject("materials")
        val offline = obj("title" to material.str("title"), "summary" to material.str("summary"),
            "brief" to (material.optJSONObject("brief") ?: JSONObject()))
        prefs.edit().putString("brief:" + screen.server + "|" + screen.accountId, offline.toString()).apply()
        if (attempt.str("status") !in finished) AttemptExtras.updateWidget(getApplication(), attempt)
        previous = if (screen.page == Page.HISTORY) Page.HISTORY else Page.CATALOG
        screen = screen.copy(page = Page.SESSION, attempt = attempt, materials = info, clockBase = base(info),
            checks = attempt.readCheck())
    }

    fun back() {
        if (screen.busy) return
        when (screen.page) {
            Page.SERVER, Page.CATALOG -> Unit
            Page.LOGIN -> servers()
            Page.WARMUP -> screen = screen.copy(page = Page.CATALOG, warmupQuestion = null,
                warmupFeedback = null, warmupPending = null)
            Page.SESSION -> if (previous == Page.HISTORY) {
                screen = screen.copy(page = Page.HISTORY, attempt = null, materials = null, checks = null)
                history(screen.historyQuery, screen.historyOutcome)
            } else home()
            else -> home()
        }
    }

    fun change(action: String, level: Int? = null) = act {
        val id = segment(screen.attempt!!.getString("id"))
        try {
            when (action) {
                "end" -> api.api("/api/sessions/$id", delete = true)
                "check" -> api.api("/api/sessions/$id/check", JSONObject())
                "hint" -> api.api("/api/sessions/$id/hints", obj("level" to requireNotNull(level)))
            }
        } finally {
            if (currentCoroutineContext().isActive) reconcile(id, revision, true)
        }
    }

    private suspend fun reconcile(id: String, ticket: Long, force: Boolean) {
        val latest = api.session(id)
        val old = screen.attempt ?: return
        if (ticket != revision || old.str("id") != id || latest.str("id") != id || old.str("status") in finished) return
        if ((latest.checkNumber() ?: Int.MAX_VALUE) < (old.checkNumber() ?: 0)) return
        if (old.str("status") !in setOf("RUNNING", "CHECKING") && latest.str("status") in setOf("RUNNING", "CHECKING"))
            AttemptExtras.notify(getApplication(), id, tr("Стенд готов", "Environment ready"), tr("Можно продолжить тренировку", "Your training is ready"), "ready")
        val remaining = millis(latest.str("expiresAt"))?.minus(screen.clockBase + SystemClock.elapsedRealtime())
        if (latest.str("status") == "RUNNING" && remaining != null && remaining in 1..300_000L)
            AttemptExtras.notify(getApplication(), id, tr("Попытка скоро завершится", "Attempt ending soon"), tr("До окончания осталось около пяти минут", "About five minutes remain"), "soon")
        AttemptExtras.updateWidget(getApplication(), latest)
        val refresh = force || latest.str("status") in finished || old.str("hintsUsed") != latest.str("hintsUsed")
        val info = if (refresh) api.materials(id) else null
        if (ticket != revision || screen.attempt !== old) return
        val materialState = info?.getJSONObject("session")
        require(materialState == null || materialState.str("id") == id)
        val newest = materialState?.takeIf {
            (latest.str("status") !in finished || it.str("status") in finished) &&
                (it.checkNumber() ?: 0) >= (latest.checkNumber() ?: 0)
        } ?: latest
        val checks = compareChecks(screen.checks, latest.readCheck())
        screen = screen.copy(attempt = newest, materials = info ?: screen.materials,
            checks = if (newest === latest) checks else compareChecks(checks, newest.readCheck()),
            clockBase = info?.let(::base) ?: screen.clockBase, error = "")
    }

    suspend fun watch() {
        var force = true
        while (currentCoroutineContext().isActive) {
            val item = screen.attempt ?: return
            if (item.str("status") in finished) return
            val ticket = revision
            if (!screen.busy) try {
                reconcile(item.getString("id"), ticket, force)
                force = false
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (revision == ticket) failure(e) }
            delay(if (item.str("status") == "RUNNING") 5000 else 1700)
        }
    }
}
