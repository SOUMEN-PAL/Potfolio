package com.devbot.potfolio.feature.contact

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devbot.potfolio.core.model.Profile
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.ui.LinkArea
import com.devbot.potfolio.shared.ui.ScaleBar
import com.devbot.potfolio.shared.ui.SectionHeading
import com.devbot.potfolio.shared.ui.SheetSection
import com.devbot.potfolio.shared.ui.UnderlinedText
import com.devbot.potfolio.shared.ui.VSpace
import com.devbot.potfolio.shared.ui.construction.construction
import com.devbot.potfolio.shared.ui.navigation.LinkTarget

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
