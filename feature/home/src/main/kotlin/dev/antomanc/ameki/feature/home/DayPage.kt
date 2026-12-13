package dev.antomanc.ameki.feature.home

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.Crossfade
import dev.antomanc.ameki.core.ui.components.rememberAnimationsEnabled
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.antomanc.ameki.core.data.sync.DayHours
import dev.antomanc.ameki.core.data.sync.PlaceWeather
import dev.antomanc.ameki.core.data.sync.SyncError
import dev.antomanc.ameki.core.model.DailyForecast
import dev.antomanc.ameki.core.model.HourlyForecast
import dev.antomanc.ameki.core.model.Units
import dev.antomanc.ameki.core.model.WeatherSnapshot
import dev.antomanc.ameki.core.ui.ForecastView
import dev.antomanc.ameki.core.ui.TimeFormatter
import dev.antomanc.ameki.core.ui.components.RainDot
import dev.antomanc.ameki.core.ui.components.WeatherIcon
import dev.antomanc.ameki.core.ui.effects.rememberWeatherTime
import dev.antomanc.ameki.core.ui.label
import dev.antomanc.ameki.core.ui.theme.LocalInstrumentColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.roundToInt
import dev.antomanc.ameki.core.ui.R as UiR

/**
 * One full page per day, swiped sideways: no sheet to fight with while scrolling the hours.
 * Each page shows its [DayHours] status; a page whose hours are still needed asks for them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayPage(
    pw: PlaceWeather,
    state: HomeUiState,
    target: DayTarget,
    onDayChange: (java.time.LocalDate) -> Unit,
    onNeedHours: (java.time.LocalDate) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onFixProblem: (SyncError) -> Unit = {},
    embedded: Boolean = false,
) {
    val s = pw.snapshot ?: return
    val view = ForecastView(s, rememberWeatherTime(), state.settings.refreshIntervalMinutes)
    val days = view.days
    if (days.isEmpty()) return
    val context = LocalContext.current
    val fmt = remember(state.settings.timeFormat) { TimeFormatter(context, state.settings.timeFormat) }
    val units = state.settings.units
    val targetPage = days.indexOfFirst { it.date == target.date }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = targetPage) { days.size }
    val chips = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var backProgress by remember { mutableFloatStateOf(0f) }

    PredictiveBackHandler { progress ->
        try {
            progress.collect { event -> backProgress = event.progress }
            backProgress = 0f
            onBack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    LaunchedEffect(targetPage) {
        if (pager.currentPage != targetPage) pager.scrollToPage(targetPage)
    }
    val currentDay = days.getOrNull(pager.currentPage)
    val currentStatus = currentDay?.let { pw.dayHours(it.date) }
    LaunchedEffect(currentDay?.date) { currentDay?.let { onDayChange(it.date) } }
    LaunchedEffect(pw.place.id, currentDay?.date, currentStatus) {
        if (currentDay != null && currentStatus == DayHours.NEEDED) onNeedHours(currentDay.date)
    }
    // Scrolling the chip strip must never delay or cancel the network request.
    LaunchedEffect(pager.currentPage) { chips.animateScrollToItem((pager.currentPage - 1).coerceAtLeast(0)) }

    Scaffold(
        modifier = modifier.graphicsLayer {
            val scale = 1f - backProgress * 0.06f
            scaleX = scale
            scaleY = scale
            translationX = backProgress * 48.dp.toPx()
            alpha = 1f - backProgress * 0.25f
        },
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            TopAppBar(
                title = { Text(pw.place.name) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
                windowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else TopAppBarDefaults.windowInsets,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(state = chips, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(days) { i, d ->
                    FilterChip(
                        selected = i == pager.currentPage,
                        onClick = { scope.launch { pager.animateScrollToPage(i) } },
                        label = { Text(if (view.isToday(d.date)) stringResource(UiR.string.today) else "${fmt.weekdayShort(d.date)} ${d.date.dayOfMonth}") },
                    )
                }
            }
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                val day = days.getOrNull(page) ?: return@HorizontalPager
                val status = pw.dayHours(day.date)
                DayContent(
                    view, day, units, fmt,
                    focusHour = target.hour.takeIf { day.date == target.date },
                    loading = status == DayHours.LOADING || status == DayHours.NEEDED,
                    failure = pw.hourRequests.failed[day.date].takeIf { status == DayHours.FAILED },
                    onRetry = { onNeedHours(day.date) },
                    onFixProblem = onFixProblem,
                )
            }
        }
    }
}

@Composable
private fun DayContent(view: ForecastView, day: DailyForecast, units: Units, fmt: TimeFormatter, focusHour: Instant?, loading: Boolean, failure: SyncError?, onRetry: () -> Unit, onFixProblem: (SyncError) -> Unit) {
    val s = view.snapshot
    val failed = failure != null
    val dayHours = view.allHoursOn(day.date)
    val hours = view.hoursOn(day.date)
    val list = rememberLazyListState()
    LaunchedEffect(focusHour, hours.size) {
        val i = hours.indexOfFirst { it.time == focusHour }
        if (i >= 0) list.scrollToItem(i + 4)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stackHours = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.15f
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp)) {
            item { DayHeader(day, units, fmt) }
            item { DayTemperatureChart(day, dayHours, s, units, fmt, now = if (view.isToday(day.date)) view.now else null, loading = loading, failed = failed) }
            item { HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant) }
            if (hours.isNotEmpty() || loading) {
                item { if (!stackHours) HourHeaderRow() }
                val byTime = hours.associateBy { it.time }
                val times = if (loading) view.hourSlotsOn(day.date) else hours.map { it.time }
                items(times, key = { it.epochSecond }) { time ->
                    Crossfade(targetState = byTime[time], modifier = Modifier.testTag("day-hour-${time.epochSecond}"), animationSpec = tween(220), label = "hour-data") { hour ->
                        HourRow(hour, time, s, units, fmt, highlighted = time == focusHour, stacked = stackHours)
                    }
                }
            }
            if (failure != null) item {
                // A problem the user can fix (key, access) says so; anything else is worth a retry.
                Text(stringResource(if (failure.needsUserAction) errorText(failure) else R.string.day_hours_failed), style = MaterialTheme.typography.bodyMedium)
                if (failure.needsUserAction) androidx.compose.material3.Button(onClick = { onFixProblem(failure) }) { Text(stringResource(R.string.fix)) }
                else androidx.compose.material3.Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            } else if (!loading && hours.isEmpty()) item {
                Text(stringResource(R.string.day_hours_unavailable), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (!loading && view.hoursEndEarly(day.date)) item {
                Text(stringResource(R.string.day_hours_partial), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
internal fun skeletonColor(): Color {
    if (!rememberAnimationsEnabled()) return MaterialTheme.colorScheme.surfaceContainerHighest
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 0.7f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(tween(800), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "alpha",
    )
    return MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)
}

@Composable
private fun DayHeader(d: DailyForecast, units: Units, fmt: TimeFormatter) {
    val large = LocalDensity.current.fontScale > 1.15f
    val range = stringResource(R.string.temperature_range, units.temp(d.temperatureMin), units.temp(d.temperatureMax))
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(d.condition, true, size = if (large) 40.dp else 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(fmt.dateMedium(d.date), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(d.conditionText ?: stringResource(d.condition.label()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            d.nightCondition?.let {
                Text(stringResource(R.string.day_night, stringResource(it.label(false))), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!large) Text(range, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
    }
    if (large) Text(range, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    val facts = listOfNotNull(
        d.precipitationProbability?.let { stringResource(R.string.day_rain, it, d.precipitation?.let(units::precipitation) ?: "") },
        d.windSpeedMax?.let { stringResource(R.string.day_wind, units.wind(it)) },
        d.uvIndexMax?.let { stringResource(R.string.day_uv, it.roundToInt()) },
    )
    facts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
}

@Composable
private fun HourHeaderRow() {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp, start = 4.dp, end = 4.dp)) {
        Text(stringResource(R.string.col_hour).uppercase(), style = style, color = color, modifier = Modifier.width(70.dp))
        Spacer(Modifier.width(38.dp))
        Text(stringResource(R.string.col_temp).uppercase(), style = style, color = color, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.col_rain).uppercase(), style = style, color = color, modifier = Modifier.width(68.dp))
        Text(stringResource(R.string.col_wind).uppercase(), style = style, color = color, modifier = Modifier.width(84.dp), textAlign = TextAlign.End)
    }
}

/** Real and pending hours use one layout and fixed minimum height, so every column keeps its position. */
@Composable
private fun HourRow(h: HourlyForecast?, time: Instant, s: WeatherSnapshot, units: Units, fmt: TimeFormatter, highlighted: Boolean, stacked: Boolean) {
    val pulse = if (h == null) skeletonColor() else Color.Transparent
    val semantics = if (h == null) Modifier.clearAndSetSemantics { } else Modifier
    val feelsTemplate = stringResource(UiR.string.feels_like, units.temp(18.0))
    val feelsText = h?.feelsLike?.let { stringResource(UiR.string.feels_like, units.temp(it)) }
    val bg by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        tween(160), label = "hour-selection",
    )
    if (stacked) {
        Column(Modifier.fillMaxWidth().androidxBackground(bg).padding(vertical = 12.dp).then(semantics)) {
            Text(fmt.time(time, s.timeZone), style = MaterialTheme.typography.titleMedium)
            HourText(h?.let { stringResource(it.condition.label(it.isDaytime)) }, stringResource(dev.antomanc.ameki.core.model.WeatherCondition.PARTLY_CLOUDY.label()), MaterialTheme.typography.bodyMedium, pulse)
            HourText(h?.let { units.temp(it.temperature) }, units.temp(18.0), MaterialTheme.typography.headlineSmall, pulse)
            if (h == null || feelsText != null) {
                HourText(feelsText, feelsTemplate, MaterialTheme.typography.bodyLarge, pulse)
            }
            HourText(h?.let { it.precipitationProbability?.let { value -> stringResource(R.string.day_rain, value, it.precipitation?.let(units::precipitation) ?: "") } ?: "–" }, stringResource(R.string.day_rain, 100, units.precipitation(1.0)), MaterialTheme.typography.bodyLarge, pulse)
            HourText(h?.let { it.windSpeed?.let { value -> stringResource(R.string.day_wind, units.wind(value)) } ?: "–" }, stringResource(R.string.day_wind, units.wind(18.0)), MaterialTheme.typography.bodyLarge, pulse)
        }
        return
    }
    val colors = LocalInstrumentColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).androidxBackground(bg).padding(horizontal = 4.dp).then(semantics),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(fmt.time(time, s.timeZone), style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.width(70.dp))
        if (h == null) Box(Modifier.size(30.dp).background(pulse, androidx.compose.foundation.shape.CircleShape))
        else WeatherIcon(h.condition, h.isDaytime, size = 30.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            HourText(h?.let { units.temp(it.temperature) }, units.temp(18.0), MaterialTheme.typography.titleLarge, pulse)
            if (h == null || feelsText != null) {
                HourText(feelsText, feelsTemplate, MaterialTheme.typography.bodySmall, pulse, textColor = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.width(68.dp), verticalAlignment = Alignment.CenterVertically) {
            val prob = h?.precipitationProbability
            val showRain = prob != null && prob >= 10
            Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                if (h == null) Box(Modifier.size(16.dp).background(pulse, androidx.compose.foundation.shape.CircleShape))
                else if (showRain) RainDot(prob, max = 16.dp)
            }
            HourText(
                h?.let { if (showRain) "$prob%" else "" },
                "100%",
                MaterialTheme.typography.bodyMedium,
                pulse,
                modifier = Modifier.padding(start = 4.dp),
                textColor = colors.rain,
            )
        }
        Row(Modifier.width(84.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            h?.windDirection?.let {
                Icon(Icons.Outlined.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp).rotate(it + 180f))
                Spacer(Modifier.width(2.dp))
            }
            HourText(h?.let { it.windSpeed?.let(units::wind) ?: "–" }, units.wind(18.0), MaterialTheme.typography.bodyMedium, pulse)
        }
    }
}

@Composable
private fun HourText(value: String?, template: String, style: androidx.compose.ui.text.TextStyle, pulse: Color, modifier: Modifier = Modifier, textColor: Color = MaterialTheme.colorScheme.onSurface) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Text(value ?: template, style = style, color = textColor, modifier = Modifier.alpha(if (value == null) 0f else 1f))
        if (value == null) Box(Modifier.fillMaxWidth(.7f).height(12.dp).background(pulse, androidx.compose.foundation.shape.RoundedCornerShape(6.dp)))
    }
}

private fun Modifier.androidxBackground(c: Color) =
    this.background(c, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
