package com.devbot.potfolio.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.construction.construction
import com.devbot.potfolio.content.PageSection
import com.devbot.potfolio.content.Profile
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import com.devbot.potfolio.ui.Label
import com.devbot.potfolio.ui.LinkArea
import com.devbot.potfolio.ui.LinkTarget
import com.devbot.potfolio.ui.ScaleBar
import com.devbot.potfolio.ui.SectionHeading
import com.devbot.potfolio.ui.SheetSection
import com.devbot.potfolio.ui.TextLink
import com.devbot.potfolio.ui.Txt
import com.devbot.potfolio.ui.UnderlinedText
import com.devbot.potfolio.ui.VSpace
import com.devbot.potfolio.ui.anchor
import com.devbot.potfolio.ui.bottomRule
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextDecoration
import com.devbot.potfolio.ui.Brand
import com.devbot.potfolio.ui.BrandIcon

/** 8 — Contact: the email address as the biggest thing on the sheet. */
@Composable
fun ContactSection(profile: Profile, kicker: String) {
    val type = LocalType.current
    SheetSection(bottomRuleWidth = 2.dp) {
        SectionHeading(kicker = kicker, title = "Need a layer built? Let's draw it up.", titleStyle = type.contactLine)
        VSpace(32.dp)
        Box(Modifier.construction("Text(Modifier.clickable { uriHandler.openUri(mailto) })")) {
            LinkArea(LinkTarget.Url("mailto:${profile.email}")) { hovered ->
                UnderlinedText(
                    text = profile.email,
                    style = type.email.copy(color = if (hovered) Drafting.Redline else Drafting.Ink),
                    underline = Drafting.Redline,
                    thickness = 4.dp,
                    offset = 12.dp,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }
        VSpace(40.dp)
        ScaleBar()
    }
}

/** The closing title block: status, profiles and what the sheet was drawn with. */
@Composable
fun FooterBlock(profile: Profile) {
    val type = LocalType.current
    val value = type.code
    val cells: List<@Composable ColumnScope.() -> Unit> = listOf(
        { Label("Status"); Txt(profile.availability, value) },
        { Label("GitHub"); SocialLink(Brand.GitHub, "${profile.github.label} ↗", profile.github.url) },
        { Label("LinkedIn"); SocialLink(Brand.LinkedIn, "${profile.linkedin.label} ↗", profile.linkedin.url) },
        { Label("Drawn with"); Txt("Compose Multiplatform · Kotlin/Wasm · © ${profile.year}", value) },
    )
    val cell = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
    if (LocalMetrics.current.isCompact) {
        Column(Modifier.fillMaxWidth()) {
            cells.forEachIndexed { i, content ->
                val ruled = if (i < cells.lastIndex) Modifier.bottomRule() else Modifier
                Column(ruled.fillMaxWidth().then(cell), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            cells.forEachIndexed { i, content ->
                Column(Modifier.weight(1f).then(cell), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
                if (i < cells.lastIndex) Box(Modifier.fillMaxHeight().width(1.dp).background(Drafting.Ink))
            }
        }
    }
}

/** A footer link with the site's app-style icon beside it; the text turns redline on hover. */
@Composable
private fun SocialLink(brand: Brand, text: String, url: String?) {
    val type = LocalType.current
    LinkArea(LinkTarget.Url(url), Modifier.padding(top = 6.dp)) { hovered ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrandIcon(brand)
            Txt(
                text,
                type.code.copy(
                    color = if (hovered) Drafting.Redline else Drafting.Ink,
                    textDecoration = TextDecoration.Underline,
                ),
            )
        }
    }
}
