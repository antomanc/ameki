package dev.antomanc.ameki.feature.home

import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureRoboImage
import dev.antomanc.ameki.core.model.NowcastSlot
import dev.antomanc.ameki.core.model.TimeFormat
import dev.antomanc.ameki.core.model.Units
import dev.antomanc.ameki.core.ui.ForecastView
import dev.antomanc.ameki.core.ui.TimeFormatter
import dev.antomanc.ameki.core.ui.theme.AmekiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w360dp-h800dp-xhdpi")
class ForecastInspectorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun metricInspectorSkipsMissingReadingsAndKeepsItsFrame() {
        val forecast = requireNotNull(sampleState().places.first().snapshot)
        val readings = forecast.hourly.take(3).mapIndexed { i, hour ->
            hour.copy(precipitation = listOf(1.0, null, 2.0)[i])
        }
        compose.setContent {
            AmekiTheme(dynamicColor = false) {
                HourlyCharts(readings, forecast, Units(), TimeFormatter(LocalContext.current, TimeFormat.H24))
            }
        }
        val labels = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("Humidity", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(labels) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/metric_overview.png")
        assertTrue(labels.joinToString { "${it.size}: ${it.lineCount} lines, ${it.didOverflowWidth}, ${it.didOverflowHeight}" }, labels.isNotEmpty() && labels.none { it.hasVisualOverflow })
        val chart = compose.onNodeWithTag("metric-inspector")
        val initial = chart.fetchSemanticsNode().boundsInRoot
        chart.performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        compose.onNodeWithText("2.0 mm").assertIsDisplayed()
        assertEquals(initial, chart.fetchSemanticsNode().boundsInRoot)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/metric_cursor.png")
        chart.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.onNodeWithText("3.0 mm").assertIsDisplayed()
        assertEquals(initial, chart.fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun dayInspectorReadsAnHourAndReturnsToOverview() {
        val forecast = requireNotNull(sampleState().places.first().snapshot)
        val day = forecast.daily[1]
        val hours = forecast.hourly.filter { it.time.atZone(forecast.timeZone).toLocalDate() == day.date }
        compose.setContent {
            AmekiTheme(dynamicColor = false) {
                DayTemperatureChart(day, hours, forecast, Units(), TimeFormatter(LocalContext.current, TimeFormat.H24))
            }
        }
        val chart = compose.onNodeWithTag("temperature-inspector")
        val initial = chart.fetchSemanticsNode().boundsInRoot
        val initialLabel = chart.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        chart.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        assertTrue(chart.fetchSemanticsNode().config[SemanticsProperties.StateDescription].contains(Units().temp(hours.first().temperature)))
        assertEquals(initial, chart.fetchSemanticsNode().boundsInRoot)
        chart.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(initialLabel, chart.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun tinyReadingsStayDistinctFromZeroInBothUnitSystems() {
        val inches = Units.forCountry("US")
        assertTrue(Units().intervalAmount(0.001).startsWith("< "))
        assertTrue(inches.intervalAmount(0.001).startsWith("< "))
        assertTrue(inches.intervalAmount(0.06) != inches.intervalAmount(0.0))
        assertTrue(Units().intervalAmount(0.01) != Units().intervalAmount(0.0))
    }

    @Test
    fun freshRainOpensExactIntervalsButStaleRainDoesNot() {
        val forecast = requireNotNull(sampleState().places.first().snapshot)
        val now = requireNotNull(forecast.current).time
        val source = forecast.copy(nowcast = List(8) { i -> NowcastSlot(now.plusSeconds(i * 900L), if (i == 1) 0.6 else 0.0) })
        val state = androidx.compose.runtime.mutableStateOf(ForecastView(source, now, 30))
        compose.setContent {
            AmekiTheme(dynamicColor = false) {
                Surface { RainOutlookSummary(state.value, TimeFormatter(LocalContext.current, TimeFormat.H24), Units()) }
            }
        }
        compose.onNodeWithText("Rain starts in about 15 min").performClick()
        compose.onNodeWithText("0.6 mm").assertIsDisplayed()
        compose.onNodeWithText("15-minute intervals").assertIsDisplayed()
        compose.runOnIdle { state.value = ForecastView(source, now.plusSeconds(86400), 30) }
        compose.onNodeWithText("15-minute intervals").assertDoesNotExist()
        compose.runOnIdle { state.value = ForecastView(source, now, 30) }
        compose.onNodeWithText("15-minute intervals").assertDoesNotExist()
    }
}
