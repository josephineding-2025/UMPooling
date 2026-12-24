package com.fopgang.umpooling.dashboard

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fopgang.umpooling.ai.ImpactInsight
import com.fopgang.umpooling.ai.ImpactInsightRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.data.repository.StaffImpactCell
import com.fopgang.umpooling.data.repository.StaffImpactWeek
import com.fopgang.umpooling.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Weeks shown in the staff trend chart. */
internal const val STAFF_TREND_WEEKS = 8

/**
 * FR5.3(c): what a staff analyst sees in place of the personal impact page. Every figure comes from
 * the database already anonymised: weeks and groups with fewer than 5 commuters are never sent.
 */
@Composable
internal fun StaffReportHeader() {
    val dark = LocalBrandPalette.current.dark
    val foreground = if (dark) MaterialTheme.colorScheme.onSurface else Color.White
    Column(Modifier.fillMaxWidth().impactHeroFill().padding(horizontal = 24.dp).padding(top = 52.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.staff_report_title), fontSize = 25.sp, fontFamily = DashboardFont,
            fontWeight = FontWeight.Bold, color = foreground)
        Text(stringResource(R.string.staff_report_subtitle), style = MaterialTheme.typography.bodyMedium, color = foreground)
    }
}

@Composable
internal fun StaffImpactReport(
    reportWeek: LocalDate,
    trendEnd: LocalDate,
    canGoForward: Boolean,
    previous: () -> Unit,
    next: () -> Unit,
    selectWeek: (LocalDate) -> Unit,
    weeks: List<StaffImpactWeek>?,
    cells: List<StaffImpactCell>?,
    failed: Boolean,
) {
    val week = weeks?.firstOrNull { it.weekStart == reportWeek.toString() }
    val loading = (weeks == null || cells == null) && !failed
    val dateLabel = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(reportWeek)

    DashboardCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(previous) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.impact_previous_week))
                }
                Text(stringResource(R.string.impact_week_of, dateLabel), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                IconButton(next, enabled = canGoForward) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.impact_next_week))
                }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (weeks != null && week == null) {
                Text(stringResource(R.string.staff_week_hidden), color = PoolDesign.Secondary.brandInk)
            }
        }
    }
    if (week != null) {
        DashboardPair(
            first = { DashboardMetric(stringResource(R.string.staff_week_commuters), week.users.toString(), "", it) },
            second = { DashboardMetric(stringResource(R.string.staff_week_trips), week.trips.toString(), "", it) },
        )
        DashboardPair(
            first = { DashboardMetric(stringResource(R.string.staff_week_distance),
                String.format(Locale.getDefault(), "%.1f", week.distanceKm), "km", it) },
            second = { DashboardMetric(stringResource(R.string.staff_week_co2),
                String.format(Locale.getDefault(), "%.1f", week.co2Kg), stringResource(R.string.four_kg_co2), it, dark = true) },
        )
    }
    if (weeks != null) StaffTrendCard(trendEnd, reportWeek, weeks, selectWeek)
    if (cells != null) {
        StaffGroupCard(R.string.impact_staff_faculties, R.string.staff_faculty_empty, cells.filter { it.groupType == "faculty" })
        StaffGroupCard(R.string.impact_staff_colleges, R.string.staff_college_empty, cells.filter { it.groupType == "college" })
    }
    // FR5.3: an AI-written briefing of the anonymised figures, which the Share text then includes.
    var briefing by remember(reportWeek) { mutableStateOf<ImpactInsight?>(null) }
    val insights = remember { ImpactInsightRepository() }
    if (weeks != null && cells != null) {
        AiInsightCard(key = reportWeek, title = R.string.ai_briefing_title, button = R.string.ai_briefing_button,
            actionLabel = R.string.ai_recommendation, load = { insights.campus(reportWeek) }, onResult = { briefing = it })
        StaffShareButton(dateLabel, week, cells.orEmpty(), briefing)
    }
}

@Composable
private fun StaffTrendCard(end: LocalDate, selected: LocalDate, weeks: List<StaffImpactWeek>, select: (LocalDate) -> Unit) {
    val byWeek = weeks.associateBy { it.weekStart }
    val starts = (STAFF_TREND_WEEKS - 1 downTo 0).map { end.minusWeeks(it.toLong()) }
    val largest = weeks.maxOfOrNull { it.co2Kg }?.coerceAtLeast(0.1) ?: 1.0
    val dark = LocalBrandPalette.current.dark
    val colors = MaterialTheme.colorScheme
    val shortDate = DateTimeFormatter.ofPattern("d/M")
    DashboardCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.staff_trend_title), style = MaterialTheme.typography.titleSmall)
            if (weeks.isNotEmpty()) Text(stringResource(R.string.staff_trend_hint), style = MaterialTheme.typography.bodySmall,
                color = PoolDesign.Secondary.brandInk)
            // With no week to show, a row of empty dots says nothing: say it in words.
            if (weeks.isEmpty()) Text(stringResource(R.string.staff_trend_empty), color = PoolDesign.Secondary.brandInk)
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                starts.forEach { start ->
                    val row = byWeek[start.toString()]
                    val isSelected = start == selected
                    val label = shortDate.format(start)
                    val value = row?.let { String.format(Locale.getDefault(), "%.1f", it.co2Kg) } ?: "-"
                    val description = if (row == null) stringResource(R.string.staff_trend_hidden_bar, label)
                    else stringResource(R.string.staff_trend_bar, label, value)
                    Column(
                        Modifier.weight(1f)
                            .clickable(role = Role.Button) { select(start) }
                            .semantics(mergeDescendants = true) { contentDescription = description }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val fraction = row?.let { (it.co2Kg / largest).toFloat() } ?: 0f
                        val fill = when {
                            row == null -> if (dark) colors.onSurfaceVariant.copy(alpha = .28f) else PoolDesign.Track
                            isSelected -> if (dark) colors.primary else PoolDesign.Strong
                            else -> if (dark) colors.primary.copy(alpha = .55f) else PoolDesign.CoralLight
                        }
                        Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.widthIn(max = 22.dp).fillMaxWidth().height((20 + 64 * fraction).dp)
                                .background(fill, CircleShape))
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (isSelected) PoolDesign.Text.brandInk else PoolDesign.Secondary.brandInk)
                        Text(value, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = PoolDesign.Text.brandInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffGroupCard(title: Int, empty: Int, rows: List<StaffImpactCell>) {
    val sorted = rows.sortedByDescending { it.co2Kg }
    val largest = sorted.firstOrNull()?.co2Kg?.coerceAtLeast(0.01) ?: 1.0
    val dark = LocalBrandPalette.current.dark
    val colors = MaterialTheme.colorScheme
    DashboardCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            if (sorted.isEmpty()) Text(stringResource(empty), color = PoolDesign.Secondary.brandInk)
            sorted.forEach { cell ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(cell.groupName, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(String.format(Locale.getDefault(), "%.2f kg", cell.co2Kg), fontWeight = FontWeight.ExtraBold,
                            color = if (dark) colors.primary else PoolDesign.Strong)
                    }
                    Text(stringResource(R.string.staff_group_detail, cell.users, cell.trips, cell.distanceKm),
                        style = MaterialTheme.typography.bodySmall, color = PoolDesign.Secondary.brandInk)
                    Box(Modifier.fillMaxWidth().height(6.dp)
                        .background(if (dark) colors.onSurfaceVariant.copy(alpha = .2f) else PoolDesign.Track, CircleShape)) {
                        Box(Modifier.fillMaxWidth((cell.co2Kg / largest).toFloat().coerceIn(0.03f, 1f)).fillMaxHeight()
                            .background(if (dark) colors.primary else PoolDesign.Coral, CircleShape))
                    }
                }
            }
        }
    }
}

/** Sends the week's anonymised figures as plain text, for staff to paste into a planning report. */
@Composable
private fun StaffShareButton(dateLabel: String, week: StaffImpactWeek?, cells: List<StaffImpactCell>, briefing: ImpactInsight?) {
    val context = LocalContext.current
    val header = stringResource(R.string.staff_share_header, dateLabel)
    val totals = week?.let {
        stringResource(R.string.staff_share_totals, it.users, it.trips, it.distanceKm, it.co2Kg)
    } ?: stringResource(R.string.staff_week_hidden)
    val faculties = stringResource(R.string.impact_staff_faculties)
    val colleges = stringResource(R.string.impact_staff_colleges)
    val none = stringResource(R.string.staff_share_none)
    val footer = stringResource(R.string.impact_staff_privacy)
    val rowFormat = stringResource(R.string.staff_share_row)
    val chooser = stringResource(R.string.staff_share)
    val briefingTitle = stringResource(R.string.ai_briefing_title)
    val recommendation = stringResource(R.string.ai_recommendation)
    Button(
        onClick = {
            fun section(title: String, type: String): String {
                val rows = cells.filter { it.groupType == type }.sortedByDescending { it.co2Kg }
                val lines = rows.map {
                    String.format(Locale.getDefault(), rowFormat, it.groupName, it.users, it.trips, it.distanceKm, it.co2Kg)
                }.ifEmpty { listOf(none) }
                return (listOf("$title:") + lines.map { "- $it" }).joinToString("\n")
            }
            val ai = briefing?.let { b ->
                (listOf("$briefingTitle: ${b.headline}", b.body) + b.points.map { "- $it" } + "$recommendation: ${b.action}")
                    .joinToString("\n")
            }
            val text = listOfNotNull(header, totals, ai, section(faculties, "faculty"), section(colleges, "college"), footer)
                .joinToString("\n\n")
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, header)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(send, chooser))
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = PoolDesign.Strong, contentColor = Color.White),
    ) { Text(chooser, fontWeight = FontWeight.Bold) }
}
