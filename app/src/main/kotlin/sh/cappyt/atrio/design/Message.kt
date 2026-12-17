package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** A short notice over a page. The caller places it and decides how long it shows. */
@Composable
fun Message(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = Sizes.MessageHeight)
            .background(Palette.Ink.copy(alpha = Sizes.MessageAlpha), RoundedCornerShape(Sizes.MessageRadius))
            .padding(horizontal = Sizes.MessagePadding),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = Type.Message)
    }
}
