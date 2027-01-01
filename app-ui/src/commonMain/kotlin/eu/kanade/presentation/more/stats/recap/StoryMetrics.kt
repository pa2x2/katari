package eu.kanade.presentation.more.stats.recap

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fixed geometry of a shared story page, such as a statistics recap page. A page is laid out at [pageWidth] by
 * [pageHeight] and captured at three pixels per dp, so these values are positions on the shared 1080 by 1920 image
 * rather than spacing that adapts to the screen. A wide window shows it as an open book [bookHeight] tall and as wide as
 * the window makes it.
 */
internal object StoryMetrics {
    val pageWidth: Dp = 360.dp
    val pageHeight: Dp = 640.dp
    val pageSideMargin: Dp = 28.dp
    val pageTop: Dp = 38.dp

    /** The room under a page's words, which holds the footer. */
    val pageBottom: Dp = 74.dp
    val footerBottom: Dp = 18.dp

    /** Between a page's head, picture and foot. */
    val pageGap: Dp = 14.dp

    /** The same on the summary card, which has the most to fit. */
    val cardGap: Dp = 11.dp

    /** How much further than the window what runs past a page is drawn, so rounding never leaves a line open. */
    val pastWindow: Dp = 1.dp

    val bookHeight: Dp = 500.dp
    val bookSideMargin: Dp = 32.dp

    /** Clears the story's controls, which lie over the corners of an open book. */
    val bookEndMargin: Dp = 48.dp

    /** The widest a picture or a paragraph gets on its half of an open book; past it the margins grow instead. */
    val bookContentMax: Dp = 400.dp
    val bookWordsGap: Dp = 18.dp

    /** Cover of the title a year starts or ends with. */
    val coverBookend: Dp = 214.dp

    /** Cover of the title with the most time. */
    val coverTop: Dp = 206.dp

    /** Cover beside a paragraph about it. */
    val coverStandout: Dp = 130.dp

    /** Covers of the drifting wall behind the opening page. */
    val coverWall: Dp = 84.dp

    /** Cover beside a sentence. */
    val coverMedium: Dp = 72.dp

    /** Cover in a grid of months. */
    val coverMonth: Dp = 62.dp

    /** Cover beside a sentence on a page with little room. */
    val coverSmall: Dp = 52.dp

    /** Covers standing on the floor, by how many stand there: one, two or three. */
    val coversStanding: List<Dp> = listOf(150.dp, 138.dp, 94.dp)

    /** Corners of a cover of [width], in proportion so small and large covers look alike. */
    fun coverShape(width: Dp): Shape = RoundedCornerShape(width / COVER_CORNER_DIVISOR)

    /** Shadow a cover of [width] casts on the page. */
    fun coverShadow(width: Dp): Dp = (width / COVER_SHADOW_DIVISOR).coerceAtMost(coverShadowMax)

    private val coverShadowMax: Dp = 12.dp

    /** Gaps of the grid of months, and its width where the page has room for a wider one. */
    val monthGridMax: Dp = 304.dp
    val monthColumnGap: Dp = 12.dp
    val monthRowGap: Dp = 9.dp
    val monthLabelGap: Dp = 2.dp

    /** How far the grid of months rises as it enters. */
    val monthsRise: Dp = 40.dp

    /** From how far above its place a lone cover falls, and how far it bounces. */
    val coverFall: Dp = 520.dp
    val coverBounce: Dp = 9.dp

    /** The same for a book of a pile. */
    val pileFall: Dp = 470.dp
    val pileBounce: Dp = 6.dp

    /** The floor books lie and stand on. */
    val floorHeight: Dp = 3.dp

    /** The tallest a pile grows, so it stays a pile with air over it. */
    val pileTallest: Dp = 392.dp

    /** The thinnest book of a ranked pile that still holds its name and time, on a page and on the summary card. */
    val rankedBookMin: Dp = 38.dp
    val rankedBookMinOnCard: Dp = 34.dp

    /** The thickest book of a pile of finished titles. */
    val finishedBookMax: Dp = 40.dp

    /** How much narrower than the page the narrowest book of a pile is, and how far to the side one lies at most. */
    val pileNarrowing: Dp = 34.dp
    val pileShift: Dp = 13.dp
    val bookCorner: Dp = 4.dp
    val bookEdge: Dp = 1.dp
    val bookShade: Dp = 4.dp
    val bookGap: Dp = 10.dp

    /** From this thickness a lying book has its time under its name rather than beside it. */
    val thickBook: Dp = 150.dp

    /** The strip of its cover a lying book shows. */
    val coverStripMin: Dp = 26.dp
    val coverStripMax: Dp = 58.dp
    val coverStripMaxThick: Dp = 96.dp

    /** The least thickness of an unnamed book before the pile is split in more. */
    val slabMin: Dp = 6.5.dp
    val slabPileGap: Dp = 8.dp
    val slabCorner: Dp = 1.5.dp

    /** Cells of time: the tallest a row of one of many days gets, a lone row, and a month's row in a year of days. */
    val timeRowMax: Dp = 27.dp
    val timeRowLone: Dp = 64.dp
    val timeRowYear: Dp = 14.dp
    val timeRowGap: Dp = 6.dp
    val timeRowGapTight: Dp = 2.dp
    val timeRowGapYear: Dp = 4.dp
    val timeCellGap: Dp = 2.dp
    val timeCellCorner: Dp = 1.5.dp
    val timeMonthLabel: Dp = 19.dp

    /** The day a biggest day is drawn on, and the least width a sitting shows. */
    val dayTrackHeight: Dp = 104.dp
    val sittingMin: Dp = 3.dp
    val midnightDash: Dp = 6.dp

    /** How far the clock of a day reaches past the page's margins, so it is nearly as wide as the page. */
    val hourClockOutset: Dp = 18.dp

    /** Width of the hand that runs round the clock. */
    val hourHand: Dp = 3.dp

    /** The least height of a type's part of the page, which still holds its name. */
    val typePartMin: Dp = 34.dp

    /** From this height a type's part sets its name under its share. */
    val typePartTall: Dp = 140.dp

    /** The tallest column of a comparison, and the least one shows. */
    val comparedColumnMax: Dp = 190.dp
    val comparedColumnMin: Dp = 4.dp
    val comparedColumnGap: Dp = 14.dp

    /** Height of the bars comparing the months of a period. */
    val monthBarsHeight: Dp = 236.dp

    /** The most width a figure on the right of the summary card takes. */
    val cardFigureMax: Dp = 190.dp

    /** Height of a week in a calendar of weeks. */
    val calendarWeekHeight: Dp = 34.dp

    /** Height of a week in a month calendar with day numbers. */
    val calendarMonthWeekHeight: Dp = 20.dp

    /** Height of a week in a month calendar of dots. */
    val calendarDotWeekHeight: Dp = 12.dp

    /** Gap at each end of a run's pill, so neighbouring weeks' pills read apart. */
    val calendarPillInset: Dp = 1.5.dp

    /** Distance of an active day's dot from the foot of its numbered week. */
    val calendarDotInset: Dp = 3.dp

    /** Radius of an active day's dot under its number. */
    val calendarDotRadius: Dp = 2.dp

    /** Radius of an active day's dot standing in for its number. */
    val calendarActiveDotRadius: Dp = 2.5.dp

    /** Radius of a day's dot in a calendar of dots. */
    val calendarDayDotRadius: Dp = 1.5.dp

    /** Height of the progress bars above a story. */
    val progressHeight: Dp = 3.dp

    /** Height of the progress bars with the room around them. */
    val progressRoom: Dp = 19.dp

    /** Height of the bar with a story's title and menu. */
    val topBarHeight: Dp = 48.dp

    /** Height of the controls below a story. */
    val controlsHeight: Dp = 64.dp

    /** How far a story is dragged down to close it. */
    val dismissDrag: Dp = 120.dp
}

private const val COVER_CORNER_DIVISOR = 18
private const val COVER_SHADOW_DIVISOR = 14
