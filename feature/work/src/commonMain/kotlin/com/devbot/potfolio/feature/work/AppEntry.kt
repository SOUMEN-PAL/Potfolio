package com.devbot.potfolio.feature.work

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.ShippedApp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalMetrics
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.Stamp
import com.devbot.potfolio.shared.ui.TextLink
import com.devbot.potfolio.shared.ui.Txt
import com.devbot.potfolio.shared.ui.construction.TagSide
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.shared.ui.navigation.LinkTarget
import com.devbot.potfolio.shared.ui.navigation.LocalNavigator
import com.devbot.potfolio.shared.ui.navigation.anchor
import com.devbot.potfolio.shared.ui.navigation.entryTarget
import com.devbot.potfolio.shared.ui.topRule
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun AppEntry(app: ShippedApp, first: Boolean) {
    val type = LocalType.current
    val m = LocalMetrics.current
    // Fig. 0 links here; the name lights up for a moment when it does.
    val nameColor = if (LocalNavigator.current.arrived == app.entryTarget) Drafting.Redline else Drafting.Ink
    val codeColor = if (first) Drafting.Redline else Drafting.InkMuted
    val detail = "${app.company} · ${app.role}\n${app.summary}"
    val meta = listOfNotNull(app.platforms, app.years, app.status).joinToString(" · ")
    val annotate = if (first) Modifier.construction("Row { AppIcon(); Text(name); StoreLinks() }", TagSide.End) else Modifier
    val stamp: @Composable () -> Unit = {
        if (app.inStores) {
            Stamp("Shipped", listOfNotNull(app.playStoreUrl?.let { "Google Play" }, app.appStoreUrl?.let { "App Store" }).joinToString(" · "))
        } else {
            Stamp(app.status ?: "Draft", color = Drafting.InkMuted, rotation = 5f)
        }
    }
    Column(
        Modifier.fillMaxWidth().anchor(app.entryTarget).topRule().padding(vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (m.isCompact) {
            Column(annotate.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt(app.code, type.mono, color = codeColor)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AppIcon(app, 48.dp)
                    Txt(app.name, type.rowTitle, Modifier.weight(1f), color = nameColor)
                }
                Txt(detail, type.body, color = Drafting.InkMuted)
                Txt(meta, type.mono)
                StoreLinks(app)
                Box(Modifier.padding(top = 6.dp, start = 6.dp)) { stamp() }
            }
        } else {
            Row(annotate.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Txt(app.code, type.mono, Modifier.width(40.dp).padding(top = 14.dp), color = codeColor)
                Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        AppIcon(app, 60.dp)
                        Txt(app.name, type.rowTitle, Modifier.weight(1f), color = nameColor)
                    }
                    Box(Modifier.padding(start = 78.dp, top = 4.dp)) { stamp() }
                }
                Txt(detail, type.body, Modifier.weight(1f).padding(top = 10.dp), color = Drafting.InkMuted)
                Column(Modifier.width(220.dp).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt(meta, type.mono)
                    StoreLinks(app)
                }
            }
        }
        if (app.screens.isNotEmpty()) ScreenStrip(app)
    }
}

/** The store icon, or the app's code in a box when there is none. */
@Composable
private fun AppIcon(app: ShippedApp, size: Dp) {
    val shape = RoundedCornerShape(size * 0.24f)
    val frame = Modifier.size(size).clip(shape).border(1.dp, Drafting.Hairline, shape)
    val icon = app.icon
    if (icon != null) {
        Image(painterResource(icon), contentDescription = "${app.name} icon", modifier = frame, contentScale = ContentScale.Crop)
    } else {
        Box(frame.background(Drafting.PaperRaised), contentAlignment = Alignment.Center) {
            Txt(app.code, LocalType.current.mono, color = Drafting.InkMuted)
        }
    }
}

/** "Google Play ↗" and "App Store ↗", each only when the app has that listing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreLinks(app: ShippedApp) {
    if (!app.inStores) return
    val type = LocalType.current
    val style = type.link.copy(fontSize = type.body.fontSize * 0.88f)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextLink("Google Play ↗", LinkTarget.Url(app.playStoreUrl), style, underline = true)
        TextLink("App Store ↗", LinkTarget.Url(app.appStoreUrl), style, underline = true)
    }
}
