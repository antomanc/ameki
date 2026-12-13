package dev.antomanc.ameki.feature.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.antomanc.ameki.core.ui.theme.AmekiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w320dp-h640dp")
class FirstRunTest {
    @get:Rule val compose = createComposeRule()

    @Test fun scaledRtlWelcomeAndSourceChoiceRemainReachable() {
        val started = androidx.compose.runtime.mutableStateOf(false)
        val selected = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f), LocalLayoutDirection provides LayoutDirection.Rtl) {
                AmekiTheme(dynamicColor = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (!started.value) Welcome { started.value = true }
                        else SourceCard(R.string.ob_source_om, R.string.ob_source_om_body, selected.value) { selected.value = true }
                    }
                }
            }
        }
        compose.onNodeWithText("Let's start").performScrollTo().performClick()
        compose.onNodeWithText("Open-Meteo").performClick().assertIsSelected()
    }
}
