package sh.cappyt.atrio.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type

/**
 * The Device Panel. The layer of the host gives it a box that is as high as the screen and as wide as the panel
 * with its edge, at the right side. The layer slides the box and takes each tap in it.
 */
@Composable
fun DevicePanel(host: PanelHost) {
    Box(
        Modifier.fillMaxSize()
            .padding(Sizes.PanelEdge)
            .background(Palette.Ink.copy(alpha = Sizes.PanelAlpha), RoundedCornerShape(Sizes.PanelRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Label(stringResource(R.string.hub_device_title), Type.ListPanelTitle)
    }
}
