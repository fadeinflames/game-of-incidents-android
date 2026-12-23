package ru.sresh.gameofincidents

import androidx.compose.ui.test.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class ControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loginKeepsServerVisibleAndRequiresCredentials() {
        val app = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as android.app.Application
        val vm = Journal(app, app.getSharedPreferences("controls-test", 0)) { error("No server expected") }
        compose.setContent { SignIn(vm, Screen(Page.LOGIN, "https://training.example")) }
        compose.onNodeWithText("https://training.example").assertExists()
        val login = compose.onNodeWithText(tr("Войти", "Sign in"))
        login.assertIsNotEnabled()
        val inputs = compose.onAllNodes(hasSetTextAction())
        inputs[0].performTextInput("learner")
        login.assertIsNotEnabled()
        inputs[1].performTextInput("sample")
        login.assertIsEnabled()
        compose.onNodeWithText(tr("Регистрация", "Register")).performClick()
        compose.onNodeWithText(tr("Создать аккаунт", "Create account")).assertIsEnabled()
    }

    @Test fun briefRendersTechnicalDataAndReference() {
        val item = obj("brief" to obj("rest" to "## Тест\n**HTTP** `502`", "extracted" to "Учебная памятка"))
        compose.setContent { Materials(item) }
        compose.onNodeWithText("HTTP 502").assertExists()
        compose.onNodeWithText("Учебная памятка").assertExists()
    }

    @Test fun launchIsExplicit() {
        var calls = 0
        compose.setContent { Action("Start") { calls++ } }
        compose.onNodeWithText("Start").assertIsEnabled().performClick()
        compose.runOnIdle { check(calls == 1) }
    }

    @Test fun checkComparisonIsCompactAndDetailsAreOptional() {
        val snapshot = CheckSnapshot("session", 2, false, listOf(
            CheckRow("a", true, "Fixed", CheckChange.FIXED),
            CheckRow("b", false, "Regression", CheckChange.REGRESSED)
        ), compared = true)
        compose.setContent {
            var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.foundation.layout.Column {
                CheckSummary(snapshot, expanded) { expanded = !expanded }
            }
        }
        compose.onNodeWithText("1 " + tr("из", "of") + " 2 · " + tr("исправлено", "fixed") + " 1 · " + tr("снова не проходит", "regressed") + " 1").assertExists()
        compose.onNodeWithText(tr("Регрессия", "Regression")).assertDoesNotExist()
        compose.onNodeWithText(tr("Подробнее", "Details")).performClick()
        compose.onNodeWithText(tr("Снова не проходит", "Regressed") + " · Regression").assertExists()
        compose.onNodeWithText(tr("Скрыть", "Hide")).performClick()
        compose.onNodeWithText(" · Regression", substring = true).assertDoesNotExist()
    }

    @Test fun resultKeepsOpenAcrossTwoEqualScores() {
        val first = CheckSnapshot("attempt", 1, false, listOf(
            CheckRow("api", true, "API"), CheckRow("requests", false, "Requests"), CheckRow("delivery", true, "Delivery")
        ))
        var snapshot by androidx.compose.runtime.mutableStateOf(first)
        compose.setContent {
            var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.foundation.layout.Column {
                CheckSummary(snapshot, open) { open = !open }
            }
        }
        compose.onNodeWithText("2 " + tr("из", "of") + " 3").assertIsDisplayed()
        compose.onNodeWithText(tr("Подробнее", "Details")).performClick()
        compose.runOnIdle {
            snapshot = compareChecks(first, first.copy(number = 2, criteria = listOf(
                CheckRow("requests", true, "Requests"), CheckRow("api", true, "API"), CheckRow("delivery", false, "Delivery")
            )))!!
        }
        compose.onNodeWithText(tr("Снова не проходит", "Regressed") + " · Delivery").assertIsDisplayed()
        compose.onNodeWithText(tr("Исправлено", "Fixed") + " · Requests").assertIsDisplayed()
        compose.onNodeWithText(tr("Скрыть", "Hide")).performClick()
        compose.onNodeWithText(" · Delivery", substring = true).assertDoesNotExist()
    }

    @Test fun themeButtonsIncludeAmoledAndSystem() {
        var theme by androidx.compose.runtime.mutableStateOf("system")
        compose.setContent { Appearance(theme) { theme = it } }
        for ((key, label) in listOf("light" to tr("Светлая", "Light"), "dark" to tr("Тёмная", "Dark"),
            "AMOLED" to "AMOLED", "system" to tr("Система", "System"))) {
            compose.onNodeWithText(label).performClick().assertIsSelected()
            compose.runOnIdle { check(theme == key) }
        }
    }
}
