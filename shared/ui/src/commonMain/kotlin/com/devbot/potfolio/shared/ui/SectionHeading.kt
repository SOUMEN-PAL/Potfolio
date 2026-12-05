package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType

/**
 * The heading every section opens with: a red kicker beside a large title,
 * plus optional [trailing] content pushed to the far end (it receives the modifier to apply).
 */
@Composable
fun SectionHeading(
    kicker: String,
    title: String,
    titleStyle: TextStyle = LocalType.current.h2,
    trailing: (@Composable (Modifier) -> Unit)? = null,
) {
    val heading = Modifier.semantics { heading() }
    if (LocalMetrics.current.isCompact) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Kicker(kicker)
            Txt(title, titleStyle, heading)
            trailing?.invoke(Modifier)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Kicker(kicker, Modifier.alignByBaseline())
            Txt(title, titleStyle, heading.weight(1f).alignByBaseline())
            trailing?.invoke(Modifier.alignByBaseline())
        }
    }
}
