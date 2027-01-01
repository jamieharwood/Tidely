package com.tidely.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.tidely.app.TidelyViewModel
import com.tidely.app.chart.scheduleDays
import com.tidely.app.format.formatDayLabel
import com.tidely.app.format.formatHeight
import com.tidely.app.format.formatTime
import com.tidely.app.format.trendLabel
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.SavedLocation
import com.tidely.app.model.TidePrediction
import com.tidely.app.model.TideTrend
import com.tidely.app.model.UnitSystem
import com.tidely.app.ui.theme.Fraunces
import com.tidely.app.ui.theme.SourceSans
import com.tidely.app.ui.theme.TidelyAccent
import com.tidely.app.ui.theme.TidelyAccent2
import com.tidely.app.ui.theme.TidelyBg
import com.tidely.app.ui.theme.TidelyBgElev2
import com.tidely.app.ui.theme.TidelyDanger
import com.tidely.app.ui.theme.TidelyHigh
import com.tidely.app.ui.theme.TidelyInput
import com.tidely.app.ui.theme.TidelyLine
import com.tidely.app.ui.theme.TidelyLow
import com.tidely.app.ui.theme.TidelyMuted
import com.tidely.app.ui.theme.TidelyNow
import com.tidely.app.ui.theme.TidelyText

private val TvOverscan = 28.dp

@Composable
fun TidelyTvScreen(viewModel: TidelyViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = TidelyAccent,
            onPrimary = TidelyBg,
            background = TidelyBg,
            surface = TidelyBgElev2,
            onBackground = TidelyText,
            onSurface = TidelyText,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(TidelyAccent.copy(alpha = 0.14f), Color.Transparent),
                        radius = 1200f,
                    ),
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(TidelyAccent2.copy(alpha = 0.10f), TidelyBg),
                        radius = 1400f,
                    ),
                )
                .padding(TvOverscan),
        ) {
            if (state.pickerOpen) {
                BackHandler { viewModel.closePicker() }
                TvShorePicker(
                    location = state.location,
                    recents = state.recents,
                    query = state.query,
                    results = state.results,
                    busy = state.searchBusy,
                    error = state.searchError,
                    onQuery = viewModel::onQueryChange,
                    onSubmit = viewModel::submitSearch,
                    onSelect = viewModel::selectLocation,
                    onClose = viewModel::closePicker,
                )
            } else {
                TvHome(
                    locationName = state.location.name,
                    units = state.units,
                    tides = state.tides,
                    loading = state.loading,
                    error = state.error,
                    onOpenShore = viewModel::openPicker,
                    onUnits = viewModel::setUnits,
                )
            }
        }
    }
}

@Composable
private fun TvHome(
    locationName: String,
    units: UnitSystem,
    tides: TidePrediction?,
    loading: Boolean,
    error: String?,
    onOpenShore: () -> Unit,
    onUnits: (UnitSystem) -> Unit,
) {
    val shoreFocus = remember { FocusRequester() }
    val unitsFocus = remember { FocusRequester() }
    val nowFocus = remember { FocusRequester() }
    val curveFocus = remember { FocusRequester() }
    val scheduleFocus = remember { FocusRequester() }
    val footerFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        shoreFocus.requestFocus()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "OCEAN TIDES",
                    color = TidelyAccent,
                    fontFamily = SourceSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = 1.6.sp,
                )
                Text(
                    text = if (locationName.isBlank()) "Tidely" else "Tidely @ $locationName",
                    color = TidelyText,
                    fontFamily = Fraunces,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 34.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvActionButton(
                label = "Change shore",
                onClick = onOpenShore,
                modifier = Modifier
                    .focusRequester(shoreFocus)
                    .focusProperties {
                        right = unitsFocus
                        down = if (tides != null) nowFocus else FocusRequester.Default
                    },
            )
            TvActionButton(
                label = if (units == UnitSystem.Metric) "Metres" else "Feet",
                onClick = {
                    onUnits(if (units == UnitSystem.Metric) UnitSystem.Imperial else UnitSystem.Metric)
                },
                modifier = Modifier
                    .focusRequester(unitsFocus)
                    .focusProperties {
                        left = shoreFocus
                        down = if (tides != null) nowFocus else FocusRequester.Default
                    },
            )
        }

        if (loading && tides == null) {
            TvBanner("Loading tide predictions…", error = false)
        }
        error?.let { TvBanner(it, error = true) }

        tides?.let { prediction ->
            TvNowStrip(
                tides = prediction,
                firstFocus = nowFocus,
                upFocus = shoreFocus,
                downFocus = curveFocus,
            )
            TideChartPanel(
                tides = prediction,
                compact = false,
                chartHeight = 220.dp,
                television = true,
                televisionFocusRequester = curveFocus,
                televisionUp = nowFocus,
                televisionDown = scheduleFocus,
            )
            TvSchedule(
                tides = prediction,
                firstFocus = scheduleFocus,
                upFocus = curveFocus,
                downFocus = footerFocus,
            )
            TvFooter(
                disclaimer = prediction.disclaimer,
                attribution = prediction.station.attribution,
                focusRequester = footerFocus,
                upFocus = scheduleFocus,
            )
        }
    }
}

@Composable
private fun TvNowStrip(
    tides: TidePrediction,
    firstFocus: FocusRequester,
    upFocus: FocusRequester,
    downFocus: FocusRequester,
) {
    val highFocus = remember { FocusRequester() }
    val lowFocus = remember { FocusRequester() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TvStatCard(
            eyebrow = "Current tide",
            value = formatHeight(tides.now.height, tides.units),
            detail = "${if (tides.now.trend == TideTrend.Rising) "▲" else "▼"} ${trendLabel(tides.now.trend)}",
            detailColor = if (tides.now.trend == TideTrend.Rising) TidelyAccent else TidelyLow,
            modifier = Modifier
                .weight(1.2f)
                .focusRequester(firstFocus)
                .focusProperties {
                    right = highFocus
                    up = upFocus
                    down = downFocus
                },
        )
        TvStatCard(
            eyebrow = "Next high",
            value = tides.nextHigh?.let { formatTime(it.time, tides.timezone) } ?: "—",
            detail = tides.nextHigh?.let { "${formatHeight(it.height, tides.units)} · ${formatDayLabel(it.time, tides.timezone)}" }
                ?: "No high tide in the next 3 days",
            detailColor = TidelyHigh,
            modifier = Modifier
                .weight(1f)
                .focusRequester(highFocus)
                .focusProperties {
                    left = firstFocus
                    right = lowFocus
                    up = upFocus
                    down = downFocus
                },
        )
        TvStatCard(
            eyebrow = "Next low",
            value = tides.nextLow?.let { formatTime(it.time, tides.timezone) } ?: "—",
            detail = tides.nextLow?.let { "${formatHeight(it.height, tides.units)} · ${formatDayLabel(it.time, tides.timezone)}" }
                ?: "No low tide in the next 3 days",
            detailColor = TidelyLow,
            modifier = Modifier
                .weight(1f)
                .focusRequester(lowFocus)
                .focusProperties {
                    left = highFocus
                    up = upFocus
                    down = downFocus
                },
        )
    }
}

@Composable
private fun TvStatCard(
    eyebrow: String,
    value: String,
    detail: String,
    detailColor: Color,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    TidelyCard(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .border(if (focused) 3.dp else 0.dp, if (focused) TidelyAccent else Color.Transparent, shape)
            .focusable()
            .semantics { contentDescription = eyebrow },
        radius = 18.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = eyebrow.uppercase(),
                color = TidelyAccent,
                fontFamily = SourceSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = value,
                color = TidelyNow,
                fontFamily = Fraunces,
                fontWeight = FontWeight.SemiBold,
                fontSize = 36.sp,
            )
            Text(
                text = detail,
                color = detailColor,
                fontFamily = SourceSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            )
        }
    }
}

@Composable
private fun TvSchedule(
    tides: TidePrediction,
    firstFocus: FocusRequester,
    upFocus: FocusRequester,
    downFocus: FocusRequester,
) {
    val days = scheduleDays(tides)
    val widthDp = LocalConfiguration.current.screenWidthDp
    val columns = if (widthDp >= 900) 4 else scheduleColumnCount(widthDp)
    val dayFocus = remember(days.size) { List(days.size) { FocusRequester() } }
    fun dayRequester(index: Int): FocusRequester = if (index == 0) firstFocus else dayFocus[index]
    TidelyCard(radius = 18.dp) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "TODAY AND THE NEXT 3 DAYS",
                color = TidelyAccent,
                fontFamily = SourceSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = "High and low tides",
                color = TidelyText,
                fontFamily = Fraunces,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
            )
            days.chunked(columns).forEachIndexed { rowIndex, rowDays ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    rowDays.forEachIndexed { columnIndex, day ->
                        val index = rowIndex * columns + columnIndex
                        val requester = dayRequester(index)
                        var focused by remember { mutableStateOf(false) }
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .border(
                                    if (focused) 3.dp else 1.dp,
                                    if (focused) TidelyAccent else TidelyLine,
                                    shape,
                                )
                                .focusRequester(requester)
                                .focusProperties {
                                    up = if (rowIndex == 0) {
                                        upFocus
                                    } else {
                                        dayRequester((rowIndex - 1) * columns + columnIndex)
                                    }
                                    down = if (rowIndex == days.chunked(columns).lastIndex) {
                                        downFocus
                                    } else {
                                        val below = (rowIndex + 1) * columns + columnIndex
                                        if (below <= days.lastIndex) dayRequester(below) else downFocus
                                    }
                                    if (columnIndex > 0) {
                                        left = dayRequester(index - 1)
                                    }
                                    if (columnIndex < rowDays.lastIndex) {
                                        right = dayRequester(index + 1)
                                    }
                                }
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .semantics { contentDescription = "High and low tides ${day.label}" }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                day.label,
                                color = TidelyText,
                                fontFamily = Fraunces,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (day.events.isEmpty()) {
                                Text("No extrema in range", color = TidelyMuted, fontFamily = SourceSans, fontSize = 18.sp)
                            } else {
                                day.events.forEach { event ->
                                    val high = event.kind == ExtremeType.High
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (high) "HIGH" else "LOW",
                                            color = if (high) TidelyHigh else TidelyLow,
                                            fontFamily = SourceSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        Text(
                                            text = formatTime(event.time, tides.timezone),
                                            color = TidelyText,
                                            fontFamily = SourceSans,
                                            fontSize = 20.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formatHeight(event.height, tides.units),
                                            color = TidelyText,
                                            fontFamily = SourceSans,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 20.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat(columns - rowDays.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TvFooter(
    disclaimer: String,
    attribution: String,
    focusRequester: FocusRequester,
    upFocus: FocusRequester,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(if (focused) 3.dp else 0.dp, if (focused) TidelyAccent else Color.Transparent, shape)
            .focusRequester(focusRequester)
            .focusProperties { up = upFocus }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "Tide disclaimer" }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = disclaimer,
            color = TidelyMuted,
            fontFamily = SourceSans,
            fontSize = 16.sp,
        )
        Text(
            text = attribution,
            color = TidelyMuted,
            fontFamily = SourceSans,
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun TvShorePicker(
    location: SavedLocation,
    recents: List<SavedLocation>,
    query: String,
    results: List<com.tidely.app.model.GeocodeResult>,
    busy: Boolean,
    error: String?,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelect: (SavedLocation) -> Unit,
    onClose: () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        closeFocus.requestFocus()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "SELECT SHORE",
                    color = TidelyAccent,
                    fontFamily = SourceSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = location.name,
                    color = TidelyText,
                    fontFamily = Fraunces,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 36.sp,
                )
                Text(location.label, color = TidelyMuted, fontFamily = SourceSans, fontSize = 20.sp)
            }
            TvActionButton(
                label = "Close",
                onClick = onClose,
                modifier = Modifier.focusRequester(closeFocus),
            )
        }
        Text(
            text = "Search a town, beach, harbour, or coordinates. The last shore is remembered on this TV.",
            color = TidelyMuted,
            fontFamily = SourceSans,
            fontSize = 20.sp,
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Town, beach, harbour, or 51.36, 1.03", color = TidelyMuted, fontSize = 20.sp) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TidelyText,
                unfocusedTextColor = TidelyText,
                focusedBorderColor = TidelyAccent,
                unfocusedBorderColor = TidelyLine,
                cursorColor = TidelyAccent,
                focusedContainerColor = TidelyInput,
                unfocusedContainerColor = TidelyInput,
            ),
        )
        TvActionButton(label = if (busy) "Searching…" else "Search", onClick = onSubmit, enabled = !busy)
        error?.let { Text(it, color = TidelyDanger, fontFamily = SourceSans, fontSize = 20.sp) }
        results.forEach { result ->
            TvFocusRow(
                title = result.name,
                subtitle = result.label,
                onClick = { onSelect(SavedLocation(result.name, result.label, result.latitude, result.longitude)) },
            )
        }
        if (recents.isNotEmpty()) {
            Text(
                text = "RECENT",
                color = TidelyAccent,
                fontFamily = SourceSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                letterSpacing = 1.4.sp,
            )
            recents.forEach { recent ->
                TvFocusRow(
                    title = recent.name,
                    subtitle = recent.label,
                    selected = recent.latitude == location.latitude && recent.longitude == location.longitude,
                    onClick = { onSelect(recent) },
                )
            }
        }
    }
}

@Composable
private fun TvFocusRow(
    title: String,
    subtitle: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected || focused) TidelyBgElev2 else Color(0xFF0A1822))
            .border(if (focused) 3.dp else 1.dp, if (focused) TidelyAccent else TidelyLine, shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(title, color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
        Text(subtitle, color = TidelyMuted, fontFamily = SourceSans, fontSize = 18.sp)
    }
}

@Composable
private fun TvActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(99.dp)
    Text(
        text = label,
        color = if (focused) TidelyBg else TidelyText,
        fontFamily = SourceSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        modifier = modifier
            .clip(shape)
            .background(if (focused) TidelyAccent else TidelyBgElev2)
            .border(if (focused) 3.dp else 1.dp, if (focused) TidelyNow else TidelyLine, shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
    )
}

@Composable
private fun TvBanner(message: String, error: Boolean) {
    TidelyCard(radius = 12.dp) {
        Text(
            text = message,
            color = if (error) TidelyDanger else TidelyText,
            fontFamily = SourceSans,
            fontSize = 22.sp,
            modifier = Modifier.padding(16.dp),
        )
    }
}
