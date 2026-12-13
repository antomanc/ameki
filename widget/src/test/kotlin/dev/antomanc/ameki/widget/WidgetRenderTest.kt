package dev.antomanc.ameki.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.core.view.allViews
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.SizeMode
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.antomanc.ameki.core.data.widget.WidgetData
import dev.antomanc.ameki.core.data.widget.WidgetStyle
import dev.antomanc.ameki.core.model.TemperatureUnit
import dev.antomanc.ameki.core.model.TimeFormat
import dev.antomanc.ameki.core.ui.AppRequest
import java.io.File
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Inflate the real RemoteViews at the advertised host size, not the picker illustration. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-notnight-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
class WidgetRenderTest {
    private val now = Instant.parse("2026-03-12T10:00:00Z")
    private val sample = PreviewData.sample(now)
    private val widgets = listOf(CompactWidget(), HourlyWidget(), DailyWidget(), CompleteWidget(), RainWidget())

    @Test
    fun renderAllLauncherSizes() {
        for (widget in widgets) {
            for (size in (widget.sizeMode as SizeMode.Responsive).sizes) {
                val texts = render(widget, size, sample, "normal")
                assertThat(texts).contains("Roma")
                assertThat(texts.any { it.contains(":00") }).isTrue()
            }
        }
    }

    @Test
    @Config(qualifiers = "de-rDE-night-xhdpi")
    fun nightStaleLongNamesAndFahrenheit() {
        val weather = requireNotNull(sample.weather)
        val snapshot = requireNotNull(weather.snapshot)
        val old = now.minusSeconds(86400)
        val data = sample.copy(
            weather = weather.copy(
                place = weather.place.copy(name = "Freiburg im Breisgau"),
                snapshot = snapshot.copy(
                    current = requireNotNull(snapshot.current).copy(temperature = -35.0),
                    fetchedAt = snapshot.fetchedAt.mapValues { old },
                ),
            ),
            settings = sample.settings.copy(timeFormat = TimeFormat.H24, units = sample.settings.units.copy(temperature = TemperatureUnit.FAHRENHEIT)),
            config = sample.config.copy(style = WidgetStyle.DARK),
        )
        for (widget in widgets) {
            for (size in (widget.sizeMode as SizeMode.Responsive).sizes) {
                val texts = render(widget, size, data, "stale")
                assertThat(texts.any { it.startsWith("!") }).isTrue()
            }
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-notnight-xhdpi")
    fun intermediateFontScaleOnAndroid15() {
        for (widget in widgets) {
            for (size in (widget.sizeMode as SizeMode.Responsive).sizes) {
                val texts = render(widget, size, sample, "scaled", 1.3f)
                assertThat(texts).isNotEmpty()
            }
        }
    }

    @Test
    @Config(sdk = [31], qualifiers = "it-rIT-notnight-xhdpi")
    fun accessibilitySizesOnAndroid12() {
        val data = sample.copy(config = sample.config.copy(style = WidgetStyle.TRANSPARENT, opacity = 0f))
        for (widget in widgets) {
            for (size in (widget.sizeMode as SizeMode.Responsive).sizes) {
                val texts = render(widget, size, data, "large", 2f)
                assertThat(texts).isNotEmpty()
            }
        }
    }

    @Test
    fun missingRainIsNotZeroAndRefreshDoesNotChangeThePlace() {
        val weather = requireNotNull(sample.weather)
        val snapshot = requireNotNull(weather.snapshot)
        val data = sample.copy(weather = weather.copy(snapshot = snapshot.copy(nowcast = emptyList(),
            hourly = snapshot.hourly.map { it.copy(precipitationProbability = null) })))
        for (widget in listOf(CompleteWidget(), RainWidget())) {
            for (size in (widget.sizeMode as SizeMode.Responsive).sizes) {
                val texts = render(widget, size, data, "partial")
                assertThat(texts).contains("–")
                assertThat(texts).doesNotContain("0%")
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val day = snapshot.daily.first().date
        assertThat(AppRequest.from(detailIntent(context, 27, day, now).extras)).isEqualTo(AppRequest.Show(27, day, now))
        assertThat(AppRequest.from(openPlacesIntent(context).extras)).isEqualTo(AppRequest.OpenPlaces)
    }

    private fun render(widget: AmekiWidget, size: DpSize, data: WidgetData, state: String, scaleFactor: Float = 1f): List<String> {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val context = base.createConfigurationContext(Configuration(base.resources.configuration).apply { fontScale = scaleFactor })
        val remote = runBlocking {
            GlanceRemoteViews().compose(context, size) {
                GlanceTheme { widget.Render(context, data, now) }
            }.remoteViews
        }
        val host = FrameLayout(context)
        host.addView(remote.apply(context, host))
        val scale = context.resources.displayMetrics.density
        val width = (size.width.value * scale).toInt()
        val height = (size.height.value * scale).toInt()
        host.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bitmap))
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }
        File(dir, "${widget.javaClass.simpleName}-${width}x$height-$state.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val labels = host.allViews.filterIsInstance<TextView>().toList()
        labels.filter { it.text.isNotBlank() }.forEach { label ->
            val layout = requireNotNull(label.layout)
            val last = layout.lineCount - 1
            if (last >= 0) {
                val visible = label.height - label.compoundPaddingTop
                check(layout.getLineBottom(last) <= visible + 2) {
                    "${widget.javaClass.simpleName} $state $size clipped ${label.text}: ${layout.getLineBottom(last)} / $visible"
                }
            }
        }
        return labels.map { it.text.toString() }
    }
}
