package dev.antomanc.ameki.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import dev.antomanc.ameki.core.ui.R as UiR
import dev.antomanc.ameki.core.model.DataPart
import dev.antomanc.ameki.core.model.DailyForecast
import dev.antomanc.ameki.core.model.Nowcast
import dev.antomanc.ameki.core.model.Units
import dev.antomanc.ameki.core.ui.HourView
import dev.antomanc.ameki.core.ui.TimeFormatter
import dev.antomanc.ameki.core.ui.label

// Size buckets in dp, close to launcher cells: 2×1, 2×2, 4×1, 4×2, 4×3, 5×5...
private val S2x1 = DpSize(110.dp, 48.dp)
private val S2x2 = DpSize(110.dp, 110.dp)
private val S3x2 = DpSize(180.dp, 110.dp)
private val S4x1 = DpSize(250.dp, 48.dp)
private val S4x2 = DpSize(250.dp, 110.dp)
private val S5x2 = DpSize(320.dp, 110.dp)
private val S4x3 = DpSize(250.dp, 180.dp)
private val S4x4 = DpSize(250.dp, 250.dp)
private val S5x5 = DpSize(320.dp, 320.dp)

@Composable
private fun Dial(w: ReadyWidget, palette: WidgetPalette, size: Dp, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val c = w.snapshot.current ?: return
    val today = w.view.today
    val low = minOf(today?.temperatureMin ?: c.temperature, c.temperature)
    val high = maxOf(today?.temperatureMax ?: c.temperature, c.temperature)
    val night = palette.dark ?: context.isNight()
    val px = (size.value * context.resources.displayMetrics.density).toInt().coerceIn(64, 900)
    val bmp = DialBitmap.draw(
        px, c.temperature, low, high,
        track = Color(palette.track.getColor(context).value).copy(alpha = 0.35f),
        lowColor = palette.temperatureColor(low, night),
        highColor = palette.temperatureColor(high, night),
        now = if (night) Color(0xFFFF6A36) else Color(0xFFE2501F),
    )
    val units = w.units
    Box(
        GlanceModifier.size(size).semantics {
            contentDescription = context.getString(dev.antomanc.ameki.core.ui.R.string.cd_temperature_dial, units.temp(c.temperature), units.temp(low), units.temp(high), c.feelsLike?.let { context.getString(dev.antomanc.ameki.core.ui.R.string.feels_like, units.temp(it)) } ?: "")
        },
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(bmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
        content()
    }
}

@Composable
private fun TempText(celsius: Double, units: Units, palette: WidgetPalette, size: Int, light: Boolean = true) =
    Text(units.temp(celsius), style = textStyle(palette.onSurface, when (units.temp(celsius).length) {
        in 0..3 -> size
        4 -> size * 4 / 5
        else -> size * 2 / 3
    }.sp, FontWeight.Normal, light = light), maxLines = 1)

/** High and low from the same daily row the dial uses, with explicit meaning for TalkBack. */
@Composable
private fun HighLow(today: DailyForecast?, units: Units, palette: WidgetPalette, size: Int = 12) {
    today ?: return
    val context = LocalContext.current
    Text(
        context.getString(R.string.widget_high_low, units.temp(today.temperatureMax), units.temp(today.temperatureMin)),
        style = textStyle(palette.onSurfaceVariant, size.sp),
        maxLines = 1,
        modifier = GlanceModifier.semantics {
            contentDescription = context.getString(R.string.widget_high_low_cd, units.temp(today.temperatureMax), units.temp(today.temperatureMin))
        },
    )
}

/** Place, current reading and the update stamp: the header of the Hourly, Daily and Complete widgets. */
@Composable
private fun Header(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter, iconSize: Dp, temperatureSp: Int, nameSp: Int = 14) {
    val c = w.snapshot.current
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (c != null) {
            ConditionIcon(c.condition, c.isDaytime, iconSize, palette)
            Spacer(GlanceModifier.width(6.dp))
            TempText(c.temperature, w.units, palette, temperatureSp)
            Spacer(GlanceModifier.width(10.dp))
        }
        Column(GlanceModifier.defaultWeight()) {
            Text(w.place.name, style = textStyle(palette.onSurface, nameSp.sp, FontWeight.Medium), maxLines = 1)
            c?.let { Text(it.conditionText ?: LocalContext.current.getString(it.condition.label(it.isDaytime)), style = textStyle(palette.onSurfaceVariant, 12.sp), maxLines = 1) }
        }
        Freshness(w.view, palette, fmt)
    }
}

// ---------------------------------------------------------------- Compact (2×1 → 2×2+)

class CompactWidget : AmekiWidget(setOf(S2x1, S2x2, S3x2)) {
    override val need = WidgetNeed.CURRENT

    @Composable
    override fun Content(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
        val size = LocalSize.current
        val context = LocalContext.current
        val c = w.snapshot.current ?: return
        val units = w.units
        when (WidgetLayout.compact(size)) {
            WidgetLayout.Compact.ROW -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (units.temp(c.temperature).length <= 3 && context.resources.configuration.fontScale <= 1f) {
                    ConditionIcon(c.condition, c.isDaytime, 16.dp, palette)
                    Spacer(GlanceModifier.width(2.dp))
                }
                TempText(c.temperature, units, palette, 18)
                Spacer(GlanceModifier.width(4.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(w.place.name, style = textStyle(palette.onSurface, 10.sp, FontWeight.Medium), maxLines = 1)
                    Freshness(w.view, palette, fmt, compact = true)
                }
            }
            WidgetLayout.Compact.DIAL -> Column(
                GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ConditionIcon(c.condition, c.isDaytime, 16.dp, palette)
                    Spacer(GlanceModifier.width(3.dp))
                    Text(w.place.name, style = textStyle(palette.onSurface, 11.sp, FontWeight.Medium), maxLines = 1)
                }
                Dial(w, palette, size.height - 44.dp) { TempText(c.temperature, units, palette, 23) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (context.resources.configuration.fontScale <= 1f && !w.view.stale &&
                        w.view.today?.let { units.temp(it.temperatureMin).length + units.temp(it.temperatureMax).length <= 6 } == true
                    ) {
                        HighLow(w.view.today, units, palette, 9)
                        Spacer(GlanceModifier.width(4.dp))
                    }
                    Freshness(w.view, palette, fmt, compact = true)
                }
            }
            WidgetLayout.Compact.DIAL_AND_TEXT -> Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Dial(w, palette, size.height - 34.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ConditionIcon(c.condition, c.isDaytime, 22.dp, palette)
                        TempText(c.temperature, units, palette, 24)
                    }
                }
                Spacer(GlanceModifier.width(6.dp))
                Column {
                    Text(w.place.name, style = textStyle(palette.onSurface, 14.sp, FontWeight.Medium), maxLines = 1)
                    Text(c.conditionText ?: context.getString(c.condition.label(c.isDaytime)), style = textStyle(palette.onSurfaceVariant, 12.sp), maxLines = 1)
                    HighLow(w.view.today, units, palette, 12)
                    Freshness(w.view, palette, fmt, compact = context.resources.configuration.fontScale > 1f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Hourly (4×1 → 5×2)

@Composable
private fun HourStrip(
    hours: List<HourView>,
    w: ReadyWidget,
    palette: WidgetPalette,
    fmt: TimeFormatter,
    layout: WidgetLayout.Hours,
    modifier: GlanceModifier = GlanceModifier.fillMaxWidth(),
    trailing: (@Composable () -> Unit)? = null,
) {
    val s = w.snapshot
    val units = w.units
    val context = LocalContext.current
    val large = layout.large
    val compact = layout.compact
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        hours.forEach { hv ->
            val h = hv.forecast
            val label = if (hv.isNow) context.getString(dev.antomanc.ameki.core.ui.R.string.now) else fmt.hour(h.time, s.timeZone)
            val day = h.time.atZone(s.timeZone).toLocalDate()
            val spoken = listOfNotNull(
                context.getString(h.condition.label(h.isDaytime)),
                h.precipitationProbability?.let { context.getString(UiR.string.rain_chance, it) },
                context.getString(R.string.widget_hour_cd, label, units.temp(hv.temperature)),
            ).joinToString(", ")
            Column(
                GlanceModifier.defaultWeight().height(if (layout.tiny) WidgetLayout.ROW else if (large) 88.dp else 76.dp)
                    .clickable(androidx.glance.appwidget.action.actionStartActivity(detailIntent(context, w.place.id, day, h.time)))
                    .semantics { contentDescription = spoken },
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (layout.tiny) {
                    // A 1-row widget has ~30 dp of content: label and icon share a line.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = textStyle(if (hv.isNow) palette.now else palette.onSurfaceVariant, 10.sp), maxLines = 1)
                        Spacer(GlanceModifier.width(2.dp))
                        ConditionIcon(h.condition, h.isDaytime, 16.dp, palette)
                    }
                    Text(units.temp(hv.temperature), style = textStyle(palette.onSurface, 12.sp, FontWeight.Medium), maxLines = 1)
                } else {
                    Text(label, style = textStyle(if (hv.isNow) palette.now else palette.onSurfaceVariant, if (large) 12.sp else if (compact) 10.sp else 11.sp), maxLines = 1)
                    Spacer(GlanceModifier.height(2.dp))
                    ConditionIcon(h.condition, h.isDaytime, if (large) 26.dp else if (compact) 22.dp else 24.dp, palette)
                    Spacer(GlanceModifier.height(2.dp))
                    Text(units.temp(hv.temperature), style = textStyle(palette.onSurface, if (large) 16.sp else if (compact) 13.sp else 14.sp, FontWeight.Medium), maxLines = 1)
                    if (layout.rain) {
                        Text(h.precipitationProbability?.let { "$it%" } ?: "–", style = textStyle(palette.rain, 11.sp), maxLines = 1)
                    }
                }
            }
        }
        trailing?.let { stamp -> Box(GlanceModifier.width(46.dp), contentAlignment = Alignment.Center) { stamp() } }
    }
}

class HourlyWidget : AmekiWidget(setOf(S4x1, S4x2, S5x2)) {
    override val need = WidgetNeed.HOURLY

    @Composable
    override fun Content(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
        val layout = WidgetLayout.hourly(LocalSize.current)
        val hours = w.view.hours.take(layout.strip.count)
        if (layout.stripOnly) {
            // One row: the hours keep their labels and temperatures, the stamp gets its own slot.
            HourStrip(
                hours, w, palette, fmt, layout.strip.copy(tiny = true, rain = false, large = false),
                modifier = GlanceModifier.fillMaxSize(),
                trailing = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(w.place.name, style = textStyle(palette.onSurface, 11.sp, FontWeight.Medium), maxLines = 1)
                        Freshness(w.view, palette, fmt, compact = true)
                    }
                },
            )
            return
        }
        Column(GlanceModifier.fillMaxSize()) {
            Header(w, palette, fmt, iconSize = if (layout.dense) 26.dp else 30.dp, temperatureSp = if (layout.dense) 26 else 30)
            // The strip takes all the remaining height and centres in it: no dead band.
            HourStrip(hours, w, palette, fmt, layout.strip, modifier = GlanceModifier.fillMaxWidth().defaultWeight())
        }
    }
}

// ---------------------------------------------------------------- Daily (4×2 → 4×4)

@Composable
private fun DayRows(days: List<DailyForecast>, w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter, modifier: GlanceModifier) {
    if (days.isEmpty()) return
    val context = LocalContext.current
    val units = w.units
    val min = days.minOf { it.temperatureMin }
    val max = days.maxOf { it.temperatureMax }
    val night = palette.dark ?: context.isNight()
    val row = WidgetLayout.dayRow(LocalSize.current)
    val wide = row.rainColumn
    val barWidth = row.bar
    val density = context.resources.displayMetrics.density
    val track = Color(palette.track.getColor(context).value).copy(alpha = 0.25f)
    Column(modifier, verticalAlignment = Alignment.CenterVertically) {
        days.forEach { d ->
            val label = if (w.view.isToday(d.date)) context.getString(dev.antomanc.ameki.core.ui.R.string.today) else fmt.weekdayShort(d.date)
            val description = listOfNotNull(
                context.getString(d.condition.label(true)),
                d.precipitationProbability?.let { context.getString(UiR.string.rain_chance, it) },
                context.getString(R.string.widget_day_cd, label, units.temp(d.temperatureMax), units.temp(d.temperatureMin)),
            ).joinToString(", ")
            Row(
                GlanceModifier.fillMaxWidth().height(WidgetLayout.ROW)
                    .clickable(androidx.glance.appwidget.action.actionStartActivity(detailIntent(context, w.place.id, d.date)))
                    .semantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    style = textStyle(palette.onSurface, 13.sp), modifier = GlanceModifier.width(48.dp), maxLines = 1,
                )
                ConditionIcon(d.condition, true, 24.dp, palette)
                if (wide) {
                    Text(
                        d.precipitationProbability?.takeIf { it >= 10 }?.let { "$it%" } ?: "",
                        style = textStyle(palette.rain, 11.sp), modifier = GlanceModifier.width(40.dp).padding(start = 4.dp),
                    )
                } else {
                    Spacer(GlanceModifier.width(6.dp))
                }
                Text(units.temp(d.temperatureMin), style = textStyle(palette.onSurfaceVariant, 13.sp).copy(textAlign = TextAlign.End), modifier = GlanceModifier.width(38.dp), maxLines = 1)
                Spacer(GlanceModifier.width(8.dp))
                val total = (max - min).coerceAtLeast(1.0)
                val bmp = RangeBitmap.draw(
                    (barWidth.value * density).toInt(), (6 * density).toInt(),
                    ((d.temperatureMin - min) / total).toFloat(), ((d.temperatureMax - min) / total).toFloat(),
                    track, palette.temperatureColor(d.temperatureMin, night), palette.temperatureColor(d.temperatureMax, night),
                )
                Image(ImageProvider(bmp), contentDescription = null, modifier = GlanceModifier.defaultWeight().height(6.dp))
                Spacer(GlanceModifier.width(8.dp))
                Text(units.temp(d.temperatureMax), style = textStyle(palette.onSurface, 13.sp, FontWeight.Medium), modifier = GlanceModifier.width(38.dp), maxLines = 1)
            }
        }
    }
}

class DailyWidget : AmekiWidget(setOf(S4x2, S4x3, S4x4)) {
    override val need = WidgetNeed.DAILY

    @Composable
    override fun Content(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
        val size = LocalSize.current
        val days = w.view.days
        val dense = WidgetLayout.dailyDense(size)
        Column(GlanceModifier.fillMaxSize()) {
            Header(w, palette, fmt, iconSize = if (dense) 26.dp else 32.dp, temperatureSp = if (dense) 24 else 30)
            DayRows(days.take(WidgetLayout.dailyRows(size, days.size)), w, palette, fmt, GlanceModifier.fillMaxWidth().defaultWeight())
        }
    }
}

// ---------------------------------------------------------------- Complete (4×3 → 5×5)

/** A single 48dp condition + refresh target, leaving the timestamp and place room to breathe. */
@Composable
private fun RefreshGlyph(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
    val context = LocalContext.current
    val c = w.snapshot.current ?: return
    val updated = w.view.updatedAt ?: return ConditionIcon(c.condition, c.isDaytime, 40.dp, palette)
    val stamp = fmt.timestamp(updated, w.snapshot.timeZone, w.view.now)
    val full = context.getString(if (w.view.stale) UiR.string.updated_stale else UiR.string.updated_at, stamp)
    Box(
        GlanceModifier.size(48.dp).cornerRadius(12.dp)
            .clickable(androidx.glance.appwidget.action.actionRunCallback<RefreshAction>())
            .semantics { contentDescription = context.getString(R.string.widget_refresh_cd, full) },
        contentAlignment = Alignment.Center,
    ) {
        ConditionIcon(c.condition, c.isDaytime, 38.dp, palette)
        Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            Text("↻", style = textStyle(palette.onSurfaceVariant, 12.sp), maxLines = 1)
        }
    }
}

class CompleteWidget : AmekiWidget(setOf(S4x3, S4x4, S5x5)) {
    override val need = WidgetNeed.ANY

    @Composable
    override fun Content(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
        val context = LocalContext.current
        val s = w.snapshot
        val c = s.current
        val units = w.units
        val alert = s.alerts.firstOrNull { it.end?.let { end -> end > w.view.now } ?: true }
        val layout = WidgetLayout.complete(LocalSize.current, hasAlert = alert != null)
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (c != null) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Dial(w, palette, layout.dial) { TempText(c.temperature, units, palette, layout.temperatureSp) }
                    Spacer(GlanceModifier.width(12.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        Text(w.place.name, style = textStyle(palette.onSurface, 16.sp, FontWeight.Medium), maxLines = 1)
                        Text(c.conditionText ?: context.getString(c.condition.label(c.isDaytime)), style = textStyle(palette.onSurfaceVariant, 12.sp), maxLines = 1)
                        if (!layout.dense && alert == null) c.feelsLike?.let { Text(context.getString(dev.antomanc.ameki.core.ui.R.string.feels_like, units.temp(it)), style = textStyle(palette.onSurfaceVariant, 12.sp)) }
                        Spacer(GlanceModifier.height(2.dp))
                        Freshness(w.view, palette, fmt, compact = true)
                    }
                    RefreshGlyph(w, palette, fmt)
                }
            } else {
                Header(w, palette, fmt, iconSize = 0.dp, temperatureSp = 0, nameSp = 16)
            }
            if (alert != null) {
                Spacer(GlanceModifier.height(6.dp))
                Box(GlanceModifier.fillMaxWidth().cornerRadius(12.dp).background(ColorProvider(Color(0xFF992E09))).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(alert.title, style = textStyle(ColorProvider(Color.White), 12.sp, FontWeight.Medium), maxLines = 1)
                }
            }
            if (w.view.hours.isNotEmpty()) {
                Spacer(GlanceModifier.height(if (layout.dense) 4.dp else 8.dp))
                HourStrip(w.view.hours.take(layout.hours.count), w, palette, fmt, layout.hours)
            }
            if (w.view.days.isNotEmpty() && layout.dayRows > 0) {
                Spacer(GlanceModifier.height(if (layout.dense) 4.dp else 6.dp))
                DayRows(w.view.days.take(layout.dayRows), w, palette, fmt, GlanceModifier.fillMaxWidth().defaultWeight())
            }
        }
    }
}

// ---------------------------------------------------------------- Rain (2×2 → 4×2)

class RainWidget : AmekiWidget(setOf(S2x2, S4x2)) {
    override val need = WidgetNeed.RAIN

    @Composable
    override fun Content(w: ReadyWidget, palette: WidgetPalette, fmt: TimeFormatter) {
        val context = LocalContext.current
        val layout = WidgetLayout.rain(LocalSize.current)
        val sentence = w.view.rainText(context, fmt, short = true)
        val slots = w.view.rainSlots
        val bins = w.view.rainBins(if (layout.everyOtherSlot) 4 else 8)
        val showSlots = slots.isNotEmpty() && bins.any { it != null }
        val freshHours = w.snapshot.partIsFresh(DataPart.HOURLY, w.view.now)
        Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(w.place.name, style = textStyle(palette.onSurfaceVariant, 11.sp, FontWeight.Medium), maxLines = 1)
                    if (layout.wide) Text(sentence, style = textStyle(palette.onSurface, 16.sp, FontWeight.Medium), maxLines = 2)
                }
                Freshness(w.view, palette, fmt, compact = !layout.wide)
            }
            if (!layout.wide) Text(sentence, style = textStyle(palette.onSurface, 13.sp, FontWeight.Medium), maxLines = if (showSlots || freshHours) 2 else 4)
            Spacer(GlanceModifier.height(4.dp))
            if (showSlots) {
                val dot = if (layout.wide) 20.dp else 16.dp
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    bins.forEach { mm ->
                        Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                            if (mm == null) Text("–", style = textStyle(palette.onSurfaceVariant, 10.sp))
                            else RainDot((Nowcast.intensity(mm) * 100).toInt(), dot, palette)
                        }
                    }
                }
                Row(GlanceModifier.fillMaxWidth()) {
                    listOf(context.getString(UiR.string.now), "+1h", "+2h").forEachIndexed { i, label ->
                        Text(
                            label, style = textStyle(palette.onSurfaceVariant, 10.sp).copy(textAlign = if (i == 0) TextAlign.Start else if (i == 1) TextAlign.Center else TextAlign.End),
                            modifier = GlanceModifier.defaultWeight(), maxLines = 1,
                        )
                    }
                }
            } else if (freshHours && w.view.hours.isNotEmpty()) {
                // Hourly probabilities are not 15-minute intensity: label them as such.
                Row(GlanceModifier.fillMaxWidth()) {
                    w.view.hours.take(layout.fallbackHours).forEach { h ->
                        Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(fmt.hour(h.forecast.time, w.snapshot.timeZone), style = textStyle(palette.onSurfaceVariant, 10.sp), maxLines = 1)
                            Text(h.forecast.precipitationProbability?.let { "$it%" } ?: "–", style = textStyle(palette.rain, 11.sp, FontWeight.Medium), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
