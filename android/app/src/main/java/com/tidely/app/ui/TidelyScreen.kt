package com.tidely.app.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tidely.app.TidelyViewModel
import com.tidely.app.hasLocationPermission
import com.tidely.app.requestCurrentLocation
import com.tidely.app.chart.scheduleDays
import com.tidely.app.format.formatDayLabel
import com.tidely.app.format.formatDistance
import com.tidely.app.format.formatHeight
import com.tidely.app.format.formatPageTitle
import com.tidely.app.format.formatTime
import com.tidely.app.format.stationDisplayName
import com.tidely.app.format.timezoneLabel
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
import com.tidely.app.ui.theme.TidelyText
@Composable
fun TidelyScreen(viewModel: TidelyViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val widthDp = LocalConfiguration.current.screenWidthDp
    val compact = widthDp < 420
    val medium = widthDp < 700
    val title = formatPageTitle(state.location.name)
    val context = LocalContext.current
    LaunchedEffect(title) {
        (context as? Activity)?.title = title
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(TidelyAccent.copy(alpha = 0.12f), Color.Transparent),
                    radius = 900f,
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(TidelyAccent2.copy(alpha = 0.10f), TidelyBg),
                    radius = 1100f,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 12.dp else 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
            ) {
                HeaderBar(
                    locationName = state.location.name,
                    compact = compact,
                    menuOpen = state.menuOpen,
                    units = state.units,
                    backendUrl = state.backendUrl,
                    onToggleMenu = { viewModel.setMenuOpen(!state.menuOpen) },
                    onOpenLocation = viewModel::openPicker,
                    onUnits = viewModel::setUnits,
                    onBackend = viewModel::setBackendUrl,
                )

                if (state.loading && state.tides == null) {
                    StatusBanner("Loading tide predictions…", error = false)
                }
                state.error?.let { StatusBanner(it, error = true) }

                state.tides?.let { tides ->
                    TideChartPanel(tides, compact)
                    TideSchedulePanel(tides, compact)
                    TideSummaryPanel(tides, compact, medium)
                    StationBanner(tides, state.units, compact)
                    Footer(tides)
                }
            }
        }

        if (state.pickerOpen) {
            LocationPickerDialog(
                location = state.location,
                recents = state.recents,
                query = state.query,
                results = state.results,
                busy = state.searchBusy,
                error = state.searchError,
                compact = compact,
                onQuery = viewModel::onQueryChange,
                onSubmit = viewModel::submitSearch,
                onSelect = viewModel::selectLocation,
                onUseLocation = viewModel::useCoordinates,
                onError = viewModel::setSearchError,
                onClose = viewModel::closePicker,
            )
        }
    }
}

@Composable
private fun HeaderBar(
    locationName: String,
    compact: Boolean,
    menuOpen: Boolean,
    units: UnitSystem,
    backendUrl: String,
    onToggleMenu: () -> Unit,
    onOpenLocation: () -> Unit,
    onUnits: (UnitSystem) -> Unit,
    onBackend: (String) -> Unit,
) {
    var backendDraft by remember(backendUrl) { mutableStateOf(backendUrl) }
    TidelyCard(radius = if (compact) 14.dp else 18.dp) {
        Column(Modifier.padding(if (compact) 12.dp else 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrandMark(compact)
                Column(Modifier.weight(1f)) {
                    Eyebrow("Ocean tides")
                    Text(
                        text = buildString {
                            append("Tidely")
                            val name = locationName.trim()
                            if (name.isNotEmpty()) append(" @ $name")
                        },
                        color = TidelyText,
                        fontFamily = Fraunces,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 22.sp else 28.sp,
                        lineHeight = if (compact) 26.sp else 32.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, if (menuOpen) TidelyText else TidelyLine, CircleShape)
                        .semantics { contentDescription = "Menu" }
                        .clickable(onClick = onToggleMenu),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) {
                            Box(
                                Modifier
                                    .width(16.dp)
                                    .height(2.dp)
                                    .background(TidelyText, RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
            if (menuOpen) {
                Spacer(Modifier.height(14.dp))
                Text("LOCATION", color = TidelyMuted, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, TidelyLine, RoundedCornerShape(12.dp))
                        .background(TidelyBgElev2)
                        .semantics { contentDescription = "Select shore" }
                        .clickable(onClick = onOpenLocation)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = locationName.ifBlank { "Location" },
                        color = TidelyText,
                        fontFamily = SourceSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("MEASUREMENT", color = TidelyMuted, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, TidelyLine, RoundedCornerShape(10.dp))
                        .background(TidelyInput)
                        .padding(3.dp),
                ) {
                    UnitChip("m", units == UnitSystem.Metric, Modifier.weight(1f)) { onUnits(UnitSystem.Metric) }
                    UnitChip("ft", units == UnitSystem.Imperial, Modifier.weight(1f)) { onUnits(UnitSystem.Imperial) }
                }
                Spacer(Modifier.height(14.dp))
                Text("OPTIONAL BACKEND", color = TidelyMuted, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = backendDraft,
                    onValueChange = { backendDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Leave blank for on-device tides", color = TidelyMuted, fontSize = 13.sp) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onBackend(backendDraft) }),
                    colors = fieldColors(),
                )
                Text(
                    "On-device predictions are the default. A Tidely server URL is only needed if you want to reuse a NAS instance.",
                    color = TidelyMuted,
                    fontFamily = SourceSans,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun UnitChip(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) TidelyBgElev2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) TidelyText else TidelyMuted, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BrandMark(compact: Boolean) {
    val size = if (compact) 36.dp else 42.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF123044), Color(0xFF0B1C28))))
            .border(1.dp, Color(0xFF2D5368), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(TidelyHigh))
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .width(if (compact) 18.dp else 22.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(TidelyAccent),
            )
        }
    }
}

@Composable
private fun StatusBanner(message: String, error: Boolean) {
    TidelyCard(radius = 12.dp) {
        Text(
            text = message,
            color = if (error) TidelyDanger else TidelyText,
            fontFamily = SourceSans,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun TideSummaryPanel(tides: TidePrediction, compact: Boolean, medium: Boolean) {
    val cards = listOf<@Composable () -> Unit>(
        {
            SummaryCard("Current tide") {
                Text(formatHeight(tides.now.height, tides.units), color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                val rising = tides.now.trend == TideTrend.Rising
                Text(
                    text = "${if (rising) "▲" else "▼"} ${trendLabel(tides.now.trend)}",
                    color = if (rising) TidelyAccent else TidelyLow,
                    fontFamily = SourceSans,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        {
            SummaryCard("Next high") {
                val next = tides.nextHigh
                if (next != null) {
                    Text(formatTime(next.time, tides.timezone), color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                    Text("${formatHeight(next.height, tides.units)} · ${formatDayLabel(next.time, tides.timezone)}", color = TidelyMuted, fontFamily = SourceSans)
                } else {
                    Text("No high tide in the next 3 days", color = TidelyMuted, fontFamily = SourceSans)
                }
            }
        },
        {
            SummaryCard("Next low") {
                val next = tides.nextLow
                if (next != null) {
                    Text(formatTime(next.time, tides.timezone), color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                    Text("${formatHeight(next.height, tides.units)} · ${formatDayLabel(next.time, tides.timezone)}", color = TidelyMuted, fontFamily = SourceSans)
                } else {
                    Text("No low tide in the next 3 days", color = TidelyMuted, fontFamily = SourceSans)
                }
            }
        },
    )
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { cards.forEach { it() } }
    } else if (medium) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { cards[0]() }
                Box(Modifier.weight(1f)) { cards[1]() }
            }
            cards[2]()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            cards.forEach { card -> Box(Modifier.weight(1f)) { card() } }
        }
    }
}

@Composable
private fun SummaryCard(eyebrow: String, content: @Composable () -> Unit) {
    TidelyCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow(eyebrow)
            content()
        }
    }
}

@Composable
private fun TideSchedulePanel(tides: TidePrediction, compact: Boolean) {
    val days = scheduleDays(tides)
    TidelyCard(radius = if (compact) 14.dp else 18.dp) {
        Column(Modifier.padding(if (compact) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow("Today and the next 3 days")
            Heading("High and low tides")
            val columns = scheduleColumnCount(LocalConfiguration.current.screenWidthDp)
            days.chunked(columns).forEach { rowDays ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowDays.forEach { day ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, TidelyLine, RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                day.label,
                                color = TidelyText,
                                fontFamily = Fraunces,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (day.events.isEmpty()) {
                                Text("No extrema in range", color = TidelyMuted, fontFamily = SourceSans)
                            } else {
                                day.events.forEach { event ->
                                    val high = event.kind == ExtremeType.High
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = if (high) "HIGH" else "LOW",
                                            color = if (high) TidelyHigh else TidelyLow,
                                            fontFamily = SourceSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(if (high) TidelyHigh.copy(alpha = 0.16f) else TidelyLow.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                        Text(
                                            formatTime(event.time, tides.timezone),
                                            color = TidelyText,
                                            fontFamily = SourceSans,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            formatHeight(event.height, tides.units),
                                            color = TidelyText,
                                            fontFamily = SourceSans,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat(columns - rowDays.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun StationBanner(tides: TidePrediction, units: UnitSystem, compact: Boolean) {
    val stationName = stationDisplayName(tides.station.locality, tides.station.name)
    val inland = tides.station.distanceKm > 50.0
    TidelyCard(radius = if (compact) 14.dp else 18.dp) {
        Column(Modifier.padding(if (compact) 12.dp else 16.dp)) {
            Eyebrow("Nearest reference station")
            Text(
                text = "$stationName · ${formatDistance(tides.station.distanceKm, units)} · datum ${tides.station.datum} · ${tides.station.source}",
                color = TidelyText,
                fontFamily = SourceSans,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
            )
            Text(
                text = buildString {
                    append("Times in ${timezoneLabel(tides.timezone, tides.now.time)}")
                    if (inland) append(" · this shore is inland of the nearest gauge, so treat heights as indicative")
                },
                color = TidelyMuted,
                fontFamily = SourceSans,
            )
        }
    }
}

@Composable
private fun Footer(tides: TidePrediction) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Text(tides.disclaimer, color = TidelyMuted, fontFamily = SourceSans, fontSize = 12.sp, lineHeight = 17.sp)
        Text(tides.station.attribution, color = TidelyMuted, fontFamily = SourceSans, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationPickerDialog(
    location: SavedLocation,
    recents: List<SavedLocation>,
    query: String,
    results: List<com.tidely.app.model.GeocodeResult>,
    busy: Boolean,
    error: String?,
    compact: Boolean,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelect: (SavedLocation) -> Unit,
    onUseLocation: (Double, Double) -> Unit,
    onError: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) {
            readLocation(context, onUseLocation, onError)
        } else {
            onError("Location permission is needed to use your current shore")
        }
    }

    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TidelyBg.copy(alpha = 0.92f))
            .padding(if (compact) 12.dp else 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        TidelyCard(radius = if (compact) 14.dp else 18.dp) {
            Column(
                Modifier
                    .padding(if (compact) 12.dp else 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow("Select shore")
                        Heading(location.name, size = 22)
                        Text(location.label, color = TidelyMuted, fontFamily = SourceSans, modifier = Modifier.padding(top = 6.dp))
                    }
                    PillButton("Close", onClick = onClose)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Town, beach, harbour, or 51.36, 1.03", color = TidelyMuted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    colors = fieldColors(),
                )
                if (compact) {
                    PillButton("Search", enabled = !busy, onClick = onSubmit, modifier = Modifier.fillMaxWidth())
                    PillButton("Use my location", enabled = !busy, ghost = true, onClick = {
                        requestLocation(context, permissionLauncher, onUseLocation, onError)
                    }, modifier = Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Search", enabled = !busy, onClick = onSubmit, modifier = Modifier.weight(1f))
                        PillButton("Use my location", enabled = !busy, ghost = true, onClick = {
                            requestLocation(context, permissionLauncher, onUseLocation, onError)
                        }, modifier = Modifier.weight(1f))
                    }
                }
                error?.let { Text(it, color = TidelyDanger, fontFamily = SourceSans) }
                results.forEach { result ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, TidelyLine, RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A1822))
                            .clickable {
                                onSelect(SavedLocation(result.name, result.label, result.latitude, result.longitude))
                            }
                            .padding(10.dp),
                    ) {
                        Text(result.name, color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold)
                        Text(result.label, color = TidelyMuted, fontFamily = SourceSans, fontSize = 13.sp)
                    }
                }
                if (recents.isNotEmpty()) {
                    Eyebrow("Recent")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recents.forEach { recent ->
                            val active = recent.latitude == location.latitude && recent.longitude == location.longitude
                            Text(
                                text = recent.name,
                                color = if (active) TidelyAccent else TidelyText,
                                fontFamily = SourceSans,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .border(1.dp, if (active) TidelyAccent else TidelyLine, RoundedCornerShape(99.dp))
                                    .background(TidelyBgElev2)
                                    .clickable { onSelect(recent) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ghost: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (ghost) Color.Transparent else TidelyBgElev2,
            contentColor = TidelyText,
            disabledContainerColor = TidelyBgElev2.copy(alpha = 0.5f),
        ),
        shape = RoundedCornerShape(99.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TidelyLine),
    ) {
        Text(label, fontFamily = SourceSans)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TidelyText,
    unfocusedTextColor = TidelyText,
    focusedBorderColor = TidelyAccent,
    unfocusedBorderColor = TidelyLine,
    cursorColor = TidelyAccent,
    focusedContainerColor = TidelyInput,
    unfocusedContainerColor = TidelyInput,
)

private fun requestLocation(
    context: android.content.Context,
    launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    onUseLocation: (Double, Double) -> Unit,
    onError: (String) -> Unit,
) {
    if (hasLocationPermission(context)) {
        readLocation(context, onUseLocation, onError)
    } else {
        launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}

private fun readLocation(
    context: android.content.Context,
    onUseLocation: (Double, Double) -> Unit,
    onError: (String) -> Unit,
) {
    requestCurrentLocation(context) { location ->
        if (location != null) {
            onUseLocation(location.latitude, location.longitude)
        } else {
            onError("Unable to read your location")
        }
    }
}
