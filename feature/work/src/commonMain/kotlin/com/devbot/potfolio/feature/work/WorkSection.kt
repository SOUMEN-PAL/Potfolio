package com.devbot.potfolio.feature.work

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.shared.motion.Reveal
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.bottomRule

/** Detail B: apps shipped at work — icon, story, stamp, store links and store screenshots. */
@Composable
fun WorkSection(apps: List<ShippedApp>, kicker: String, title: String = "Apps I've shipped") {
    SheetSection {
        SectionHeading(kicker = kicker, title = title)
        VSpace(36.dp)
        Column(Modifier.fillMaxWidth().bottomRule()) {
            apps.forEachIndexed { i, app ->
                Reveal(Modifier.fillMaxWidth(), delayMillis = 80 * i) {
                    AppEntry(app, first = i == 0)
                }
            }
        }
    }
}
