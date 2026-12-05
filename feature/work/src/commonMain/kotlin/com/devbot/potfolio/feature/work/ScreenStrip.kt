package com.devbot.potfolio.feature.work

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Txt
import org.jetbrains.compose.resources.painterResource

/** Store screenshots in thin frames with figure numbers; scrolls sideways when it doesn't fit. */
@Composable
internal fun ScreenStrip(app: ShippedApp) {
    val type = LocalType.current
    val m = LocalMetrics.current
    val height = when {
        m.isCompact -> 260.dp
        m.isWide -> 360.dp
        else -> 300.dp
    }
    val indent = if (m.isCompact) 0.dp else 72.dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = indent)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        app.screens.forEachIndexed { i, shot ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .height(height)
                        .width(height * shot.aspect)
                        .border(1.dp, Drafting.Ink)
                        .background(Drafting.PaperRaised)
                        .padding(4.dp),
                ) {
                    Image(
                        painterResource(shot.image),
                        contentDescription = "${app.name}, store screenshot ${i + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        // Store screenshots are bright white; on dark paper, let a little of the paper through.
                        alpha = if (Drafting.current.isDark) 0.86f else 1f,
                    )
                }
                Txt("${app.code}.${i + 1}", type.monoSmall, color = Drafting.InkMuted)
            }
        }
    }
}
