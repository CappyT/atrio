package sh.cappyt.atrio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import sh.cappyt.atrio.design.Motion
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.panel.DevicePanel

/**
 * The layer of the Device Panel over the page in front. The panel slides in and out over the page time. A tap outside
 * the strip of the panel closes it, and the page behind gets nothing from that tap. The strip takes each tap in it.
 */
@Composable
internal fun PanelOverlay(hub: Hub) {
    val open = hub.panelOpen
    val slide by animateFloatAsState(if (open) 1f else 0f, tween(Motion.PageMillis, easing = Motion.EaseOut), label = "panel")
    if (!open && slide == 0f) return
    Box(Modifier.fillMaxSize()) {
        if (open) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures {
                        hub.closePanel()
                        hub.report(Outcome.Closed)
                    }
                },
            )
        }
        Box(
            Modifier.align(Alignment.CenterEnd)
                .width(Sizes.PanelWidth + Sizes.PanelEdge)
                .fillMaxHeight()
                .graphicsLayer { translationX = (1f - slide) * size.width }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            key(hub.panel.openings) { DevicePanel(hub) }
        }
    }
}
