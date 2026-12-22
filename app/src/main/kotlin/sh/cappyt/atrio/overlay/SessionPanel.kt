package sh.cappyt.atrio.overlay

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.ListPanel
import sh.cappyt.atrio.design.ListPanelRow
import sh.cappyt.atrio.design.RecordMark
import sh.cappyt.atrio.input.Action

/** One entry of a legend: the action whose button the legend names, and the text. */
data class LegendSpec(val action: Action, @StringRes val label: Int)

/**
 * The legend of the session panel for the panel in focus: the buttons that move the focus. With the Device Panel in
 * focus, the legend names the way back. The Device Panel keeps the legend of phase 2.
 */
fun legendSpecs(panel: OverlayPanel): List<LegendSpec> = when (panel) {
    OverlayPanel.Session -> listOf(
        LegendSpec(Action.Library, R.string.overlay_legend_device),
        LegendSpec(Action.Back, R.string.panel_legend_close),
    )
    OverlayPanel.Device -> listOf(LegendSpec(Action.Home, R.string.overlay_legend_session))
}

/**
 * The session panel: the label of the app in front, [summary] of its profile under it when it has one, and the six
 * rows of [PanelRow]. [focused] is the row in focus, or null while the Device Panel has the focus.
 */
@Composable
internal fun SessionPanel(
    appLabel: String,
    summary: String?,
    focused: PanelRow?,
    recordedMillis: Long?,
    onRowClick: (PanelRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val record = recordRowLabel(recordedMillis, stringResource(R.string.overlay_record), stringResource(R.string.overlay_record_stop))
    val rows = listOf(
        ListPanelRow(stringResource(R.string.overlay_resume), rememberVectorPainter(Glyphs.Play)),
        ListPanelRow(stringResource(R.string.overlay_screenshot), rememberVectorPainter(Glyphs.Camera)),
        ListPanelRow(record, RecordMark, tinted = false),
        ListPanelRow(stringResource(R.string.profile_edit), rememberVectorPainter(Glyphs.Sliders)),
        ListPanelRow(stringResource(R.string.scheme_title), rememberVectorPainter(Glyphs.Touch)),
        ListPanelRow(stringResource(R.string.overlay_close_app), rememberVectorPainter(Glyphs.Close)),
    )
    ListPanel(
        rows = rows,
        focused = focused?.ordinal ?: NO_ROW,
        onRowClick = { onRowClick(PanelRow.entries[it]) },
        modifier = modifier,
        title = appLabel,
        subtitle = summary,
    )
}

private const val NO_ROW = -1
