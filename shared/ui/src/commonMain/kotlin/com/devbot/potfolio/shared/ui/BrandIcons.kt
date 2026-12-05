package com.devbot.potfolio.shared.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The sites the footer links to, drawn like their app icons: a brand-coloured tile, white mark. */
enum class Brand(val tile: Color, val label: String) {
    GitHub(Color(0xFF24292F), "GitHub"),
    LinkedIn(Color(0xFF0A66C2), "LinkedIn"),
}

/** GitHub's mark (Octicons "mark-github", MIT licence), in a 16 × 16 box. */
private const val GitHubMark =
    "M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49" +
        "-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07" +
        "-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2" +
        ".82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82" +
        " 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0" +
        "016 8c0-4.42-3.58-8-8-8z"

/** LinkedIn's "in", drawn in the same 16 × 16 box: the dot and stem of the i, then the n. */
private const val LinkedInMark =
    "M3.6 6.2h2.2v7.2H3.6z" +
        "M4.7 2.4a1.3 1.3 0 1 1 0 2.6a1.3 1.3 0 1 1 0-2.6z" +
        "M7.3 6.2h2.1v1c.4-.7 1.3-1.2 2.4-1.2 2 0 2.6 1.3 2.6 3.2v4.2h-2.2V9.7c0-1-.2-1.7-1.1-1.7-1 0-1.6.7-1.6 1.8v3.6H7.3z"

/** A brand tile at [size]: rounded square in the brand colour with the white mark inside. */
@Composable
fun BrandIcon(brand: Brand, modifier: Modifier = Modifier, size: Dp = 26.dp) {
    Spacer(
        modifier
            .size(size)
            .semantics { contentDescription = "${brand.label} logo" }
            .drawWithCache {
                val mark: Path = PathParser().parsePathString(if (brand == Brand.GitHub) GitHubMark else LinkedInMark).toPath()
                val inset = this.size.width * if (brand == Brand.GitHub) 0.17f else 0.12f
                val markSize = this.size.width - inset * 2
                onDrawBehind {
                    drawRoundRect(brand.tile, cornerRadius = CornerRadius(this.size.width * 0.24f))
                    translate(inset, inset) {
                        scale(markSize / 16f, markSize / 16f, pivot = Offset.Zero) {
                            drawPath(mark, Color.White)
                        }
                    }
                }
            },
    )
}

