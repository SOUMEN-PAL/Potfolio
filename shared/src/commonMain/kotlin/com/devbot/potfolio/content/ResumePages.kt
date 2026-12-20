package com.devbot.potfolio.content

import org.jetbrains.compose.resources.DrawableResource
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.resume_page_1

// Written by scripts/build-resume.sh from resume/resume.tex: change that and run it again.

/** One page of the résumé: its picture, its width ÷ height, and the links on it. */
class ResumePage(val image: DrawableResource, val aspect: Float, val links: List<ResumeLink>)

/** A link on a résumé page. Its place and size are fractions of the page's width and height. */
class ResumeLink(val url: String, val left: Float, val top: Float, val width: Float, val height: Float)

val ResumePages = listOf(
    ResumePage(
        image = Res.drawable.resume_page_1,
        aspect = 0.7727f,
        links = listOf(
            ResumeLink("https://sudo-apt-install-brain.dev/", 0.5670f, 0.0965f, 0.0606f, 0.0097f),
            ResumeLink("https://github.com/SOUMEN-PAL", 0.6484f, 0.0965f, 0.0638f, 0.0112f),
            ResumeLink("https://www.linkedin.com/in/soumen-pal-a8598b245/", 0.7331f, 0.0965f, 0.0624f, 0.0097f),
            ResumeLink("https://drive.google.com/file/d/1qceBeeAGQ1AOU3FlLzCwyQOM8IJnuPV6/view?usp=sharing", 0.8036f, 0.0965f, 0.0577f, 0.0122f),
            ResumeLink("https://github.com/SOUMEN-PAL/ApyLock", 0.1732f, 0.7755f, 0.0513f, 0.0097f),
            ResumeLink("https://drive.google.com/file/d/1EFOAjQaVMkpxictZH2O3mipwM-v1ERyi/view?usp=sharing", 0.0695f, 0.7890f, 0.1698f, 0.0138f),
        ),
    ),
)
