package app.katari.upcoming.components.calendar

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fixed geometry of the release calendar that the spacing scale has no step for. */
internal object CalendarMetrics {
    /** Widest the month grid gets in a medium window, where filling a landscape phone would make every day huge. */
    val gridMaxWidth: Dp = 360.dp
}
