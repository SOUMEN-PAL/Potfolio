package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.devbot.potfolio.shared.designsystem.Drafting
import com.devbot.potfolio.shared.designsystem.LocalType
import com.devbot.potfolio.shared.motion.LocalRevealProgress

/**
 * A rubber stamp, as on an approved drawing. It lands (drops in from larger and fades up)
 * once its block is most of the way revealed.
 */
@Composable
fun Stamp(
    title: String,
    detail: String? = null,
    color: Color = Drafting.Redline,
    rotation: Float = -7f,
    modifier: Modifier = Modifier,
) {
    val type = LocalType.current
    val reveal = LocalRevealProgress.current
    Box(
        modifier
            .graphicsLayer {
                val p = ((reveal() - 0.55f) / 0.4f).coerceIn(0f, 1f)
                alpha = p * 0.9f
                val scale = 1.5f - 0.5f * p
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
            }
            .border(2.dp, color)
            .padding(3.dp)
            .border(1.dp, color)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(
                title.uppercase(),
                type.boxTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.14.em),
                color = color,
                softWrap = false,
            )
            if (detail != null) Txt(detail.uppercase(), type.label.copy(fontSize = 10.sp), color = color, softWrap = false)
        }
    }
}
