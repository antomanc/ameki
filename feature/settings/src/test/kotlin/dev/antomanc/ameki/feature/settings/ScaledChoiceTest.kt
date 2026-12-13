package dev.antomanc.ameki.feature.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import dev.antomanc.ameki.core.ui.theme.AmekiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w320dp-h640dp")
class ScaledChoiceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun largeChoicesAreReadableAndSelectable() {
        val selected = androidx.compose.runtime.mutableStateOf("Auto")
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                AmekiTheme(dynamicColor = false) {
                    SegmentedRow(R.string.time_format, listOf("Auto", "12 hours", "24 hours"), selected.value, { it }) { selected.value = it }
                }
            }
        }
        compose.onNodeWithText("24 hours").performClick().assertIsSelected()
    }
}
