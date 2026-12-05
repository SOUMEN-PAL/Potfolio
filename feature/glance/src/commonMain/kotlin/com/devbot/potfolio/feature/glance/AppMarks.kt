package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.ui.LinkArea
import com.devbot.potfolio.shared.ui.navigation.entryTarget
import org.jetbrains.compose.resources.painterResource

/** Three rack units, for a project that's a backend rather than an app. */
@Composable
internal fun ServerGlyph(modifier: Modifier) {
    Spacer(
        modifier.drawBehind {
            val s = 1.dp.toPx()
            val pad = size.width * 0.14f
            val unit = size.width * 0.38f
            val gap = size.width * 0.12f
            var y = (size.height - unit * 3 - gap * 2) / 2
            repeat(3) { i ->
                drawRect(Drafting.Ink, Offset(pad, y), Size(size.width - pad * 2, unit), style = Stroke(s))
                drawCircle(if (i == 0) Drafting.Redline else Drafting.Ink, unit * 0.13f, Offset(pad + unit * 0.4f, y + unit / 2))
                val vx = size.width - pad - unit * 0.35f
                drawLine(Drafting.Ink, Offset(vx - unit * 0.5f, y + unit * 0.4f), Offset(vx, y + unit * 0.4f), s)
                drawLine(Drafting.Ink, Offset(vx - unit * 0.5f, y + unit * 0.6f), Offset(vx, y + unit * 0.6f), s)
                y += unit + gap
            }
        },
    )
}

/** A shipped app's store icon, linking to its entry in "Apps I've shipped". */
@Composable
internal fun AppMark(app: ShippedApp, size: Dp, modifier: Modifier) {
    val icon = app.icon ?: return
    val shape = RoundedCornerShape(size * 0.24f)
    LinkArea(app.entryTarget, modifier.size(size)) { hovered ->
        Image(
            painterResource(icon),
            contentDescription = "${app.name} icon",
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .border(if (hovered) 2.dp else 1.dp, if (hovered) Drafting.Redline else Drafting.Hairline, shape),
            contentScale = ContentScale.Crop,
        )
    }
}
