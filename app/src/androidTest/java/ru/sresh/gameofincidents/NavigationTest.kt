package ru.sresh.gameofincidents

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import java.io.File

class NavigationTest {
    @get:Rule val compose = createComposeRule()

    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val prefs = app.getSharedPreferences("navigation-test", 0)
    private lateinit var vm: Journal
    private val first = "Nginx отдаёт 502"
    private val second = "Поды не запускаются"
    private val incidents = """[
        {"id":"web","slug":"web","title":"$first","summary":"После релиза пользователи не могут открыть главную страницу.",
         "kind":"linux","difficulty":"Junior","tags":["Nginx","HTTP"],"options":[
         {"slug":"web","durationMin":30},{"slug":"web-guide","durationMin":45,"format":"tutorial"}]},
        {"id":"pods","slug":"pods","title":"$second","summary":"Новая версия сервиса застряла на этапе развёртывания.",
         "kind":"kubernetes","difficulty":"Middle","grafana":true,"tags":["Kubernetes"],"options":[
         {"slug":"pods","durationMin":40,"progress":{"state":"solved","score":100}}]},
        {"id":"disk","slug":"disk","title":"Закончилось место","kind":"linux","difficulty":"Junior",
         "summary":"Приложение перестало записывать логи. Найдите причину и восстановите запись.",
         "tags":["Linux"],"options":[{"slug":"disk","durationMin":20}]}
    ]"""
    private val attempts = """[
        {"id":"a","scenarioTitle":"$second","slug":"pods","createdAt":"2026-10-19T13:06:00Z","status":"FINISHED","score":100},
        {"id":"b","scenarioTitle":"$first","slug":"web","createdAt":"2026-10-18T08:30:00Z","status":"KILLED","score":40}
    ]"""

    private fun start(server: String = "https://training.example", active: Boolean = false) {
        val expires = java.time.Instant.now().plusSeconds(1200)
        val session = """{"id":"lab","scenarioTitle":"$first","status":"RUNNING","expiresAt":"$expires"}"""
        val activeSession = if (active) session else "null"
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val data = when (path) {
                "/api/sessions/lab" -> session
                "/api/sessions/lab/terminal-token" -> """{"error":"Test environment offline"}"""
                "/api/v1/sessions/lab/materials" -> """{"session":$session,"materials":{"title":"$first","summary":"HTTP 502"}}"""
                "/api/v1/me" -> """{"activeSession":$activeSession,"user":{"id":"learner","username":"Alex"},"capabilities":{"warmups":1}}"""
                "/api/v1/scenarios" -> """{"items":$incidents}"""
                "/api/v1/history" -> """{"items":$attempts}"""
                "/api/v1/warmups" -> """{"items":[{"id":"metrics","skill":"PromQL","answered":4,"correct":3}]}"""
                "/api/v1/scenarios/web-guide" -> """{"scenario":{"id":"guided","slug":"web-guide","title":"$first",
                    "kind":"linux","difficulty":"Junior","durationMin":45,"tags":["Nginx","HTTP"],
                    "summary":"После релиза пользователи не могут открыть главную страницу.",
                    "brief":{"rest":"## Задача\nНайдите причину ошибки 502 и верните сервис в рабочее состояние."},
                    "guide":"Проверьте доступность приложения и настройки прокси."}}"""
                else -> throw java.io.IOException("Unexpected route $path")
            }
            val body = if (path.startsWith("/api/v1/")) """{"version":1,"data":$data}""" else data
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(if (path.endsWith("terminal-token")) 403 else 200).message("Test response")
                .body(body.toResponseBody()).build()
        }.build()
        prefs.edit().clear().putString("server", server).putStringSet("servers", setOf(server, "https://lab.example")).commit()
        compose.runOnIdle { vm = Journal(app, prefs) { Platform(app, it, client) } }
        compose.setContent {
            val state by vm.flow.collectAsState()
            IncidentTheme(state.theme == "dark" || state.theme == "AMOLED", state.theme == "AMOLED") { App(vm, state) }
        }
        loaded(Page.CATALOG)
    }

    private fun loaded(page: Page) {
        compose.waitUntil(7_000) { vm.flow.value.page == page && !vm.flow.value.busy }
        compose.waitForIdle()
        check(vm.flow.value.error.isEmpty())
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("screens") != "true") return
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(app.getExternalFilesDir(null), "$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun migratedSelectionAndFavoriteStayOnTheRightServer() {
        start(LEGACY_OFFICIAL)
        check(vm.flow.value.server == OFFICIAL)
        check(prefs.getStringSet("servers", null) == setOf(OFFICIAL, "https://lab.example"))
        compose.onAllNodesWithContentDescription(tr("В избранное", "Add favorite"))[0].performClick()
        compose.onNodeWithContentDescription(tr("Убрать из избранного", "Remove favorite")).assertExists()
        compose.mainClock.advanceTimeBy(600)
        capture("catalog")
        compose.onNodeWithContentDescription(tr("Фильтры", "Filters")).performClick()
        compose.onNodeWithText(tr("Избранное", "Favorites")).performClick()
        compose.onNodeWithText(tr("Показать", "Show") + " · 1").assertIsDisplayed().performClick()
        compose.onNodeWithText(first).assertExists()
        compose.onNodeWithText(second).assertDoesNotExist()
        compose.onNodeWithText(tr("Сбросить фильтры", "Clear filters")).performClick()
        compose.onNodeWithText(second).assertExists()
    }

    @Test fun chooseModeBeforeLaunchAndReturnToSearch() {
        start()
        compose.onNode(hasSetTextAction()).performTextInput("Nginx")
        compose.onNodeWithText(first).performClick()
        compose.onNodeWithText(tr("С руководством", "Guided")).performClick()
        loaded(Page.DETAIL)
        check(vm.flow.value.detail?.str("slug") == "web-guide")
        compose.onNodeWithText(tr("Запустить", "Start lab")).assertIsEnabled()
        capture("incident")
        compose.onNodeWithContentDescription(tr("Назад", "Back")).performClick()
        loaded(Page.CATALOG)
        compose.onNodeWithText("Nginx").assertExists()
        compose.onNodeWithText(second).assertDoesNotExist()
    }

    @Test fun sectionsAndAppearance() {
        start()
        compose.onNodeWithText(tr("История", "History")).performClick()
        loaded(Page.HISTORY)
        compose.onNodeWithText(first).assertExists()
        capture("history")
        compose.onNodeWithText(tr("Профиль", "Profile")).performClick()
        loaded(Page.SETTINGS)
        compose.onNodeWithText(tr("Тёмная", "Dark")).performScrollTo().performClick().assertIsSelected()
        capture("profile")
        compose.onNodeWithText(tr("Каталог", "Catalog")).performClick()
        loaded(Page.CATALOG)
        capture("catalog-dark")
        compose.onNodeWithText(tr("Темы", "Topics")).performClick()
        compose.onNodeWithText("PromQL").assertExists()
    }

    // A WebView can paint over a control that still passes a semantics-only assertion.
    private fun assertCheckButtonVisible() {
        val pixels = compose.onNodeWithText(tr("Проверить", "Check")).assertIsDisplayed()
            .captureToImage().toPixelMap()
        val colors = mutableSetOf<Int>()
        for (y in pixels.height / 4 until pixels.height * 3 / 4 step 2) {
            for (x in pixels.width / 4 until pixels.width * 3 / 4 step 2) {
                colors.add((pixels[x, y].green * 255).toInt())
            }
        }
        check(colors.max() - colors.min() > 60) { "WebView covered the check button" }
    }

    @Test fun terminalTabsSurviveFocusAndBriefWithNoLiveSocket() {
        start(active = true)
        compose.onNodeWithText(tr("Продолжить", "Continue")).performClick()
        loaded(Page.SESSION)
        compose.onNodeWithContentDescription(tr("Новая вкладка", "New terminal")).performClick()
        compose.onNodeWithText("TTY 2").assertIsSelected()
        capture("terminal-offline")
        assertCheckButtonVisible()
        compose.onNodeWithContentDescription(tr("Только терминал", "Focus terminal")).performClick()
        compose.onNodeWithText("TTY 2").assertIsSelected()
        capture("terminal-focus-offline")
        assertCheckButtonVisible()
        compose.onNodeWithContentDescription(tr("Обычный вид", "Full view")).performClick()
        compose.onNodeWithText(tr("Задание", "Brief")).performClick()
        compose.onNodeWithText("HTTP 502").assertIsDisplayed()
        compose.onNodeWithText("TTY").performClick()
        compose.onNodeWithText("TTY 2").assertIsSelected()
        compose.onNodeWithContentDescription(tr("Инструменты терминала", "Terminal tools")).performClick()
        compose.onNodeWithText(tr("Закрыть TTY ", "Close TTY ") + "2").performScrollTo().performClick()
        compose.onNodeWithText("TTY 1").assertIsSelected()
        compose.onNodeWithContentDescription(tr("Остановить тренировку", "Stop training")).performClick()
        compose.onNodeWithText(tr("Отмена", "Cancel")).performClick()
        compose.onNodeWithText("TTY 1").assertIsSelected()
        compose.onNodeWithContentDescription(tr("Назад", "Back")).performClick()
        loaded(Page.CATALOG)
    }

    @Test fun focusLeavesGradingAccessibleAndRestoresPanels() {
        var checked by mutableStateOf(false)
        compose.setContent {
            var focus by remember { mutableStateOf(false) }
            var panel by remember { mutableStateOf("TTY") }
            androidx.compose.foundation.layout.Column {
                SessionHeader(first, "", 0, focus, panel, true, null, checked, {}, { checked = true },
                    { focus = !focus }, { panel = it }, {})
            }
        }
        compose.onNodeWithText(tr("Задание", "Brief")).performClick().assertIsSelected()
        compose.onNodeWithContentDescription(tr("Только терминал", "Focus terminal")).performClick()
        compose.onNodeWithText(tr("Задание", "Brief")).assertDoesNotExist()
        compose.onNodeWithText(tr("Проверить", "Check")).performClick()
        compose.onNodeWithContentDescription(tr("Проверяем решение", "Checking solution")).assertIsDisplayed()
        compose.onNodeWithContentDescription(tr("Обычный вид", "Full view")).performClick()
        compose.onNodeWithText("Grafana").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun filterGroupsDoNotConfusePlatformAndTag() {
        val card = JSONObject("""{"kind":"linux","tags":["Kubernetes"],"options":[{"durationMin":30}]}""")
        check(matchesIncident(card, "", listOf("tag:Kubernetes", "40", "fresh"), emptySet()))
        check(!matchesIncident(card, "", listOf("Kubernetes"), emptySet()))
        check(!matchesIncident(card, "", listOf("20"), emptySet()))
    }
}
