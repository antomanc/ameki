package dev.antomanc.ameki.feature.locations

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import dev.antomanc.ameki.core.ui.theme.AmekiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w320dp-h640dp")
class SearchRecoveryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun failedQueryCanRetryAndCancelWithoutRetyping() {
        val query = androidx.compose.runtime.mutableStateOf(SearchState("Prague", failed = true))
        val emitted = mutableListOf<String>()
        compose.setContent {
            AmekiTheme(dynamicColor = false) {
                PlaceSearch(query.value, { emitted.add(it); query.value = SearchState(it, searching = it.isNotBlank()) }, {})
            }
        }
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithContentDescription("Clear search").performClick()
        assertEquals(listOf("Prague", ""), emitted)
    }
}
