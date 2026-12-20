package ru.sresh.gameofincidents

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class ControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loginKeepsServerVisibleAndRequiresCredentials() {
        val app = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as android.app.Application
        val vm = Journal(app)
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
}
