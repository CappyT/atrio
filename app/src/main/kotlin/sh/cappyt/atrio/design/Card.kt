package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A block of a page section: an optional [label] over its content. */
@Composable
fun Card(modifier: Modifier = Modifier, label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .background(Palette.Ink.copy(alpha = Sizes.CardAlpha), RoundedCornerShape(Sizes.CardRadius))
            .padding(
                start = Sizes.CardPaddingSide,
                top = Sizes.CardPaddingTop,
                end = Sizes.CardPaddingSide,
                bottom = Sizes.CardPaddingBottom,
            ),
    ) {
        if (label != null) {
            Label(label, Type.Small, color = Palette.Paper.copy(alpha = Sizes.CardLabelAlpha))
            Spacer(Modifier.height(Sizes.CardLabelGap))
        }
        content()
    }
}
