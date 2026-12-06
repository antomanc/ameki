package dev.antomanc.ameki.feature.settings

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.antomanc.ameki.core.ui.theme.AmekiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OtherAppsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun listsTheOtherTwoAppsOnGitHub() {
        assertEquals(
            listOf("Tameki" to "https://github.com/antomanc/tameki", "Kateki" to "https://github.com/antomanc/kateki"),
            otherApps.map { it.name to it.url },
        )
    }

    @Test
    fun tappingARowOpensThatAppsPage() {
        val opened = mutableListOf<String>()
        compose.setContent { AmekiTheme(dynamicColor = false) { OtherAppRows { opened += it } } }

        compose.onNodeWithText("Expenses and subscriptions, all on your phone").assertExists()
        compose.onNodeWithText("Kateki").assertHasClickAction().performClick()

        assertEquals(listOf("https://github.com/antomanc/kateki"), opened)
    }
}
