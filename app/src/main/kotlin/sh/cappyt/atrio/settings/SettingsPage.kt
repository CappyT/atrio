package sh.cappyt.atrio.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import sh.cappyt.atrio.Hub

@Composable
fun SettingsPage(@Suppress("UNUSED_PARAMETER") hub: Hub) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BasicText("Settings", style = TextStyle(color = Color.White, fontSize = 48.sp))
    }
}
