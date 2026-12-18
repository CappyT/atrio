package sh.cappyt.atrio.devicepage

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type

@Composable
fun DevicePage(hub: Hub) {
    Box(Modifier.fillMaxSize().padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
        Label(stringResource(R.string.hub_device_title), Type.PageTitle)
    }
}
