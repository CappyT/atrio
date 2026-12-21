package sh.cappyt.atrio.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import sh.cappyt.atrio.R

/** Colours of `docs/design/README.md` that do not follow the Backdrop. */
object Palette {
    val Ink = Color(0xFF14132B)
    val InkRaised = Color(0xFF2C2A55)
    val Paper = Color(0xFFFFF6E9)
    val MockPlate = Color(0xFF5A4A8E)
    val MockAccent = Color(0xFFF7C98B)
    val Shadow = Color(0xFF0C0B20)
    val Record = Color(0xFFFF5A5F)
    val GameVeil = Color(0xFF0A0A14)
}

/** Sizes of `docs/design/README.md`, sections "Scale" and "Layout". */
object Sizes {
    val ScreenSide = 36.dp
    val ScreenTop = 24.dp
    val ScreenBottom = 20.dp

    val Plate = 72.dp
    val PlateRadius = 16.dp
    val PlateGlyph = 34.dp
    val PlateFocused = 108.dp
    val PlateFocusedRadius = 24.dp
    val PlateFocusedGlyph = 50.dp
    val PlateShadowDown = 5.dp
    const val PlateShadowAlpha = 0.70f
    val PlateRingWidth = 3.5.dp
    val PlateRingGap = 4.dp
    val RowRingWidth = 3.dp
    val RowRingGap = 2.dp

    val ClockToDate = 11.dp
    val ReadingsTop = 30.dp
    val ReadingGlyph = 20.dp
    val ReadingGlyphGap = 6.dp
    val ReadingGap = 22.dp
    val FocusNameBottom = 198.dp
    val FocusNameToLine = 6.dp
    const val SecondaryAlpha = 0.85f
    val DockBottom = 62.dp
    val DockGap = 14.dp
    val DockFocusMargin = 8.dp

    val LegendHeight = 24.dp
    val LegendGap = 20.dp
    val LegendKeyPadding = 5.dp
    val LegendKeyGap = 7.dp
    val LegendBumperWidth = 34.dp
    val LegendBumperRadius = 7.dp
    val LegendBumperOuterRadius = 12.dp

    val TitleToCounts = 8.dp
    val GridTop = 122.dp
    const val GridColumns = 6
    val GridRowGap = 22.dp
    val CellLabelGap = 8.dp
    val CellLabelSide = 4.dp
    const val CellLabelAlpha = 0.88f

    val MenuWidth = 196.dp
    val MenuTitleGap = 12.dp
    val MenuItemHeight = 44.dp
    val MenuItemPadding = 12.dp
    val MenuItemRadius = 12.dp
    val MenuItemGlyph = 20.dp
    val MenuItemGlyphGap = 10.dp
    const val MenuItemAlpha = 0.8f
    val ContentLeft = 256.dp
    val ContentTop = 28.dp
    val ContentGap = 12.dp
    val ContentHeadHeight = 34.dp
    const val ContentInfoAlpha = 0.88f

    val OptionRowHeight = 52.dp
    val OptionRowRadius = 14.dp
    val OptionRowPaddingStart = 14.dp
    val OptionRowPaddingEnd = 10.dp
    val OptionRowIcon = 24.dp
    val OptionRowIconGap = 10.dp
    const val OptionRowAlpha = 0.85f
    const val NoChangeAlpha = 0.5f
    val ValueHeight = 36.dp
    val ValuePadding = 10.dp
    val ValueRadius = 10.dp
    val SwitchWidth = 46.dp
    val SwitchHeight = 28.dp
    val SwitchKnob = 20.dp
    val SwitchInset = 4.dp

    val ListPanelWidth = 264.dp
    val ListPanelEdge = 14.dp
    val ListPanelRadius = 20.dp
    val ListPanelPadding = 16.dp
    const val ListPanelAlpha = 0.96f
    val ListPanelSubtitleTop = 6.dp
    val ListPanelRowsTop = 10.dp
    val ListPanelShadowRight = 4.dp
    val ListPanelShadowDown = 6.dp
    const val ListPanelShadowAlpha = 0.45f

    val ScrollThumbWidth = 3.dp
    val ScrollThumbGap = 3.dp
    const val ScrollThumbAlpha = 0.4f
    val ListFade = 24.dp

    val SegmentHeight = 48.dp
    val SegmentRadius = 14.dp
    val SegmentPadding = 4.dp
    val SegmentGap = 2.dp
    val SegmentOptionRadius = 11.dp
    const val SegmentAlpha = 0.82f
    val SmallSegmentHeight = 36.dp
    val SmallSegmentRadius = 10.dp
    val SmallSegmentPadding = 3.dp
    val SmallSegmentOptionRadius = 8.dp
    val SmallSegmentOptionPadding = 12.dp

    const val CardAlpha = 0.85f
    val CardRadius = 18.dp
    val CardPaddingTop = 12.dp
    val CardPaddingSide = 16.dp
    val CardPaddingBottom = 8.dp
    val CardLabelGap = 2.dp
    const val CardLabelAlpha = 0.82f

    val ColorDot = 24.dp
    val ColorDotGap = 10.dp
    val ColorRingWidth = 2.dp
    val ColorRingGap = 3.dp

    val PanelWidth = 348.dp
    val PanelEdge = 12.dp
    val PanelRadius = 22.dp
    val PanelPaddingVertical = 14.dp
    val PanelPaddingSide = 18.dp
    val PanelGap = 9.dp
    val PanelHeaderHeight = 30.dp
    const val PanelAlpha = 0.96f
    const val PanelReadingsAlpha = 0.82f
    const val PanelFooterAlpha = 0.9f
    val PanelShadowLeft = 4.dp
    val PanelShadowDown = 6.dp
    const val PanelShadowAlpha = 0.45f

    val PanelRowRadius = 14.dp
    val ValueRowHeight = 52.dp
    val ValueRowPaddingStart = 14.dp
    val ValueRowPaddingEnd = 8.dp
    val ValueArrow = 16.dp
    val ValueArrowGap = 8.dp
    const val ValueArrowAlpha = 0.7f
    const val MutedValueAlpha = 0.7f
    val ValueGlyph = 20.dp
    val ValueGlyphGap = 8.dp

    val SliderRowHeight = 60.dp
    val SliderRowPaddingTop = 9.dp
    val SliderRowPaddingSide = 14.dp
    val SliderTrackTop = 11.dp
    val SliderTrack = 8.dp
    val SliderThumb = 22.dp
    val SliderThumbShadowDown = 3.dp
    const val SliderThumbShadowAlpha = 0.60f

    const val TileColumns = 5
    val TileGap = 8.dp
    val TileHeight = 62.dp
    val TileRadius = 14.dp
    val TileGlyph = 22.dp
    val TileGlyphGap = 4.dp
    val TileLabelSide = 2.dp
    val TileRing = 22.dp
    val TileRingStroke = 2.dp

    val MessageHeight = 40.dp
    val MessageRadius = 14.dp
    val MessagePadding = 16.dp
    const val MessageAlpha = 0.92f

    const val GameVeilAlpha = 0.65f
    val BarEdge = 14.dp
    val BarHeight = 28.dp
    val BarRadius = 14.dp
    val BarPadding = 12.dp
    const val BarAlpha = 0.92f
    val BarGlyph = 16.dp
    val BarGlyphGap = 4.dp
    val BarGap = 13.dp
    val RecordMark = 8.dp
    val RecordMarkGap = 6.dp
}

/** Motion of `docs/design/README.md`, section "Motion". */
object Motion {
    const val FocusMillis = 120
    const val PageMillis = 150
    const val TileRingMillis = 900
    const val OverlayVeilMillis = 120
    const val OverlayOpenMillis = 150
    const val OverlayCloseMillis = 120
    val EaseOut = CubicBezierEasing(0f, 0f, 0.2f, 1f)

    /** The change of a component: focus, switch, scroll to the focus. */
    fun <T> focus(): TweenSpec<T> = tween(FocusMillis, easing = EaseOut)
}

// The font file alone renders at weight 800 and optical size 96: each style sets both axes.
@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: Int, size: Int) = FontFamily(
    Font(
        R.font.bricolage_grotesque,
        FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(100f),
            FontVariation.Setting("opsz", size.toFloat()),
        ),
    ),
)

private fun style(size: Int, weight: Int, tracking: Float = 0f, lineHeight: TextUnit = TextUnit.Unspecified) = TextStyle(
    color = Palette.Paper,
    fontFamily = bricolage(weight, size),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    letterSpacing = tracking.em,
    lineHeight = lineHeight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Type scale of `docs/design/README.md`. */
object Type {
    val Clock = style(68, 700, -0.035f, 0.86.em)
    val Date = style(18, 500)
    val PageTitle = style(40, 750, -0.025f, 1.em)
    val FocusName = style(32, 750, -0.02f, 1.em)
    val SectionTitle = style(28, 750, -0.02f, 34.sp)
    val ListPanelTitle = style(24, 750, -0.02f, 1.em)
    val PanelTitle = style(22, 750, -0.02f)
    val Secondary = style(16, 500)
    val Label = style(16, 600)
    val Value = style(16, 700)
    val Message = style(16, 650)
    val Bar = style(15, 650)
    val Segment = style(16, 650)
    val SmallSegment = style(15, 650)
    val Small = style(14, 600)
    val CellLabel = style(14, 600, lineHeight = 18.sp)
    val Tile = style(14, 650, lineHeight = 16.sp)
    val Caption = style(14, 500)
    val LegendKey = style(13, 800)
}
