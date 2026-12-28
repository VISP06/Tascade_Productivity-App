package com.example.tascade.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.NoteHistoryViewModel
import com.example.tascade.ProfileViewModel
import com.example.tascade.R
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.todo.components.TodoTopBar
import com.example.tascade.util.FocusStats
import com.example.tascade.util.HeatCell
import com.example.tascade.util.buildHeatMap
import com.example.tascade.util.computeStats
import com.example.tascade.util.formatFocusTime
import com.example.tascade.util.halftoneBackground
import com.example.tascade.util.localEpochDay
import com.example.tascade.util.secondsByDay
import java.util.TimeZone
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.ui.theme.ThemeMode

private const val HEAT_MAP_WEEKS = 15
@Composable
fun ProfileScreen(
    globalPadding: PaddingValues,
    profileViewModel: ProfileViewModel,
    historyViewModel: NoteHistoryViewModel,
    onOpenNoteHistory: (noteId: Int) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sessions by profileViewModel.sessions.collectAsState()
    // Recomputed each time the screen is entered or the sessions change.
    val model = remember(sessions) {
        val tz = TimeZone.getDefault()
        val totals = secondsByDay(sessions, tz)
        val today = localEpochDay(System.currentTimeMillis(), tz)
        Pair(computeStats(totals, today), buildHeatMap(totals, today, HEAT_MAP_WEEKS))
    }
    val stats = model.first
    val grid = model.second

    Scaffold(
        modifier = modifier,
        topBar = { TodoTopBar(topBarHeadingId = R.string.top_bar_profile, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(TascadeTheme.colors.background)
                .halftoneBackground()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            StatsBlock(stats)
            HeatMapCard(grid)
            PreferencesSection(mode = themeMode, onModeChange = onThemeModeChange)
            VoiceModelSection()
            HistorySection(historyViewModel, onOpenNoteHistory)
        }
    }
}

@Composable
private fun StatsBlock(stats: FocusStats) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard("TODAY", formatFocusTime(stats.todaySeconds.toLong()), Modifier.weight(1f))
            StatCard("THIS WEEK", formatFocusTime(stats.weekSeconds.toLong()), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard("TOTAL", formatFocusTime(stats.totalSeconds), Modifier.weight(1f))
            StatCard(
                "STREAK",
                if (stats.streakDays == 1) "1 DAY" else "${stats.streakDays} DAYS",
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(96.dp)) {
        Box(modifier = Modifier.fillMaxSize().offset(x = 4.dp, y = 4.dp).background(TascadeTheme.colors.softShadow))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.header)
                .border(2.dp, TascadeTheme.colors.border)
                .padding(12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = if (TascadeTheme.colors.isDark) TascadeTheme.colors.muted else TascadeTheme.colors.brandYellow,
                style = TextStyle(fontFamily = BebasNeue, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 2.sp)
            )
            Text(
                text = value,
                color = TascadeTheme.colors.onHeader,
                style = TextStyle(fontFamily = BebasNeue, fontWeight = FontWeight.Bold, fontSize = 36.sp)
            )
        }
    }
}

@Composable
private fun HeatMapCard(grid: List<List<HeatCell?>>) {
    Box(modifier = Modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp)) {
        Box(modifier = Modifier.matchParentSize().offset(x = 4.dp, y = 4.dp).background(TascadeTheme.colors.softShadow))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(TascadeTheme.colors.surfaceTint)
                .border(2.dp, TascadeTheme.colors.border)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "FOCUS HEAT MAP",
                color = TascadeTheme.colors.onSurface,
                style = TextStyle(fontFamily = BebasNeue, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 2.sp)
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gap = 3.dp
                val cell: Dp = ((maxWidth - gap * (grid.size - 1)) / grid.size).coerceAtLeast(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (week in grid) {
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            for (day in week) HeatSquare(day, cell)
                        }
                    }
                }
            }
            Legend()
        }
    }
}

@Composable
private fun HeatSquare(cell: HeatCell?, size: Dp) {
    if (cell == null) {
        Spacer(Modifier.size(size))
        return
    }
    Box(
        modifier = Modifier
            .size(size)
            .background(TascadeTheme.colors.heat[cell.level], RectangleShape)
            .border(if (cell.isToday) 3.dp else 1.5.dp, TascadeTheme.colors.border, RectangleShape)
    )
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LegendText("LESS")
        for (color in TascadeTheme.colors.heat) {
            Box(Modifier.size(16.dp).background(color).border(1.5.dp, TascadeTheme.colors.border))
        }
        LegendText("MORE")
    }
}

@Composable
private fun LegendText(text: String) {
    Text(
        text = text,
        color = TascadeTheme.colors.onSurface,
        modifier = Modifier.padding(horizontal = 4.dp),
        style = TextStyle(fontFamily = BebasNeue, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp)
    )
}
