package com.devbot.potfolio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.devbot.potfolio.content.ResumePage
import com.devbot.potfolio.content.ResumePages
import com.devbot.potfolio.platform.downloadFile
import com.devbot.potfolio.theme.Drafting
import com.devbot.potfolio.theme.LocalMetrics
import com.devbot.potfolio.theme.LocalType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource

/** Opens the résumé. Always in the window's bottom-right corner, wherever the page is scrolled. */
@Composable
fun ResumeButton(onClick: () -> Unit) {
    SheetButton("Résumé", onClickLabel = "Open the résumé", onClick = onClick, filled = true) { color -> drawPageIcon(color) }
}

/**
 * The résumé over the page, as LaTeX typeset it, with a button that downloads the PDF from [url].
 * The pages are pictures of that same PDF (scripts/build-resume.sh makes both), always black on
 * white, whatever the page's theme. Escape, Close or a click beside the sheet puts it away.
 */
@Composable
fun ResumeViewer(url: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val margin = if (LocalMetrics.current.isCompact) 12.dp else 32.dp
        val frame = if (Drafting.isManga) Modifier.mangaPanel().padding(3.dp) else Modifier.border(2.dp, Drafting.Ink).background(Drafting.Paper).padding(2.dp)
        Column(Modifier.padding(vertical = margin).padding(horizontal = 12.dp).widthIn(max = 880.dp).then(frame)) {
            Row(
                Modifier.fillMaxWidth().bottomRule().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Txt("Résumé", LocalType.current.drawingTitle, Modifier.weight(1f).semantics { heading() }, softWrap = false)
                SheetButton(
                    text = if (LocalMetrics.current.isCompact) "PDF" else "Download PDF",
                    onClickLabel = "Download the résumé as a PDF",
                    onClick = { downloadFile(url, fileName = url.substringAfterLast('/')) },
                    filled = true,
                ) { color -> drawDownloadIcon(color) }
                SheetButton("Close", onClickLabel = "Close the résumé", onClick = onClose) { color -> drawCloseIcon(color) }
            }
            PageStack(Modifier.weight(1f))
        }
    }
}

/**
 * The pages, fitted to the width and scrolled down. Where that leaves the text too small to read,
 * as on a phone, a tap zooms in on the spot tapped, and another tap zooms back out.
 */
@Composable
private fun PageStack(modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().background(Drafting.Hairline)) {
        val padding = if (LocalMetrics.current.isCompact) 8.dp else 16.dp
        val fitted = maxWidth - padding * 2
        val canZoom = fitted < ReadableWidth
        var zoomed by remember { mutableStateOf(false) }
        val width = if (canZoom && zoomed) ReadableWidth else fitted
        val down = rememberScrollState()
        val across = rememberScrollState()
        val scope = rememberCoroutineScope()
        val window = constraints
        val tapToZoom = if (!canZoom) {
            Modifier
        } else {
            Modifier.pointerInput(fitted, window) {
                detectTapGestures { tap ->
                    val grow = if (zoomed) fitted / ReadableWidth else ReadableWidth / fitted
                    zoomed = !zoomed
                    scope.launch {
                        // The new size is laid out in the next frame; only then is there room to scroll to.
                        withFrameNanos { }
                        withFrameNanos { }
                        across.scrollTo((tap.x * grow - window.maxWidth / 2).roundToInt())
                        down.scrollTo((tap.y * grow - window.maxHeight / 2).roundToInt())
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().verticalScroll(down).horizontalScroll(across)) {
            Column(tapToZoom.padding(padding), verticalArrangement = Arrangement.spacedBy(padding)) {
                ResumePages.forEachIndexed { index, page -> Page(page, number = index + 1, width = width) }
                if (canZoom) {
                    Label(
                        if (zoomed) "Tap the page to zoom out" else "Tap the page to zoom in",
                        Modifier.align(Alignment.CenterHorizontally),
                        color = Drafting.Ink,
                    )
                }
            }
        }
    }
}

/** One page at [width], with its links live. Plain white paper until its picture has loaded. */
@Composable
private fun Page(page: ResumePage, number: Int, width: Dp) {
    val height = width / page.aspect
    Box(Modifier.size(width, height).background(Color.White)) {
        Image(
            painterResource(page.image),
            contentDescription = "Résumé, page $number of ${ResumePages.size}. The PDF has it as text.",
            modifier = Modifier.fillMaxSize(),
        )
        page.links.forEach { link ->
            // A little taller than the line of type, so it's easier to hit.
            val slack = height * 0.004f
            LinkArea(
                LinkTarget.Url(link.url),
                Modifier
                    .offset(x = width * link.left, y = height * link.top - slack)
                    .size(width * link.width, height * link.height + slack * 2)
                    .semantics { contentDescription = link.url },
            ) {}
        }
    }
}

/** The narrowest a Letter page can be and still be comfortable to read: its 10 pt text is about 11 dp tall. */
private val ReadableWidth = 680.dp

private fun DrawScope.drawPageIcon(color: Color) {
    val s = 1.5.dp.toPx()
    val fold = size.width * 0.4f
    val top = 1.dp.toPx()
    val bottom = size.height - top
    val sheet = Path().apply {
        moveTo(s / 2, top)
        lineTo(size.width - fold, top)
        lineTo(size.width - s / 2, top + fold)
        lineTo(size.width - s / 2, bottom)
        lineTo(s / 2, bottom)
        close()
    }
    drawPath(sheet, color, style = Stroke(s))
    for (y in listOf(0.55f, 0.75f)) {
        drawLine(color, Offset(size.width * 0.28f, size.height * y), Offset(size.width * 0.72f, size.height * y), 1.dp.toPx())
    }
}

/** An arrow down to a datum line: the back-to-top button's, turned over. */
private fun DrawScope.drawDownloadIcon(color: Color) {
    val s = 1.5.dp.toPx()
    val cx = size.width / 2
    val headLength = 6.dp.toPx()
    val tip = size.height - s
    drawLine(color, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
    drawLine(color, Offset(cx, 0f), Offset(cx, tip - headLength), s)
    val head = Path().apply {
        moveTo(cx, tip)
        lineTo(cx - size.width * 0.4f, tip - headLength)
        lineTo(cx + size.width * 0.4f, tip - headLength)
        close()
    }
    drawPath(head, color)
}

private fun DrawScope.drawCloseIcon(color: Color) {
    val s = 1.5.dp.toPx()
    val box = Size(size.width, size.width)
    val top = (size.height - box.height) / 2
    drawLine(color, Offset(0f, top), Offset(box.width, top + box.height), s)
    drawLine(color, Offset(box.width, top), Offset(0f, top + box.height), s)
}
