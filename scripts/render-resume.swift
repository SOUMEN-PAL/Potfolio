// Draws each page of a PDF to <out dir>/resume_page_N.png and prints ResumePages.kt, which tells
// the résumé viewer the pages' shape and where their links are. scripts/build-resume.sh runs it.
//
// usage: swift scripts/render-resume.swift <pdf> <out dir>
import ImageIO
import PDFKit

// 200 dpi for a Letter page: one image pixel per screen pixel at the viewer's full width on a 2x screen.
let imageWidth = 1700

guard CommandLine.arguments.count == 3, let pdf = PDFDocument(url: URL(fileURLWithPath: CommandLine.arguments[1])) else {
    fatalError("usage: render-resume.swift <pdf> <out dir>")
}
let outDir = URL(fileURLWithPath: CommandLine.arguments[2])

func fraction(_ value: CGFloat) -> String { String(format: "%.4ff", value) }

var pages = ""
for index in 0..<pdf.pageCount {
    let name = "resume_page_\(index + 1)"
    let page = pdf.page(at: index)!
    let box = page.bounds(for: .mediaBox)
    let scale = CGFloat(imageWidth) / box.width
    let imageHeight = Int((box.height * scale).rounded())

    let canvas = CGContext(
        data: nil, width: imageWidth, height: imageHeight, bitsPerComponent: 8, bytesPerRow: 0,
        space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    canvas.setFillColor(CGColor(red: 1, green: 1, blue: 1, alpha: 1))
    canvas.fill(CGRect(x: 0, y: 0, width: imageWidth, height: imageHeight))
    canvas.scaleBy(x: scale, y: scale)
    page.draw(with: .mediaBox, to: canvas)
    let file = CGImageDestinationCreateWithURL(outDir.appendingPathComponent("\(name).png") as CFURL, "public.png" as CFString, 1, nil)!
    CGImageDestinationAddImage(file, canvas.makeImage()!, nil)
    guard CGImageDestinationFinalize(file) else { fatalError("couldn't write \(name).png") }

    pages += "    ResumePage(\n        image = Res.drawable.\(name),\n        aspect = \(fraction(box.width / box.height)),\n        links = listOf(\n"
    for link in page.annotations {
        guard let url = link.url?.absoluteString else { continue }
        let r = link.bounds
        // PDF measures up from the bottom of the page; the viewer measures down from the top.
        let place = [r.minX / box.width, 1 - r.maxY / box.height, r.width / box.width, r.height / box.height]
        pages += "            ResumeLink(\"\(url)\", \(place.map(fraction).joined(separator: ", "))),\n"
    }
    pages += "        ),\n    ),\n"
}

print("""
package com.devbot.potfolio.content

import org.jetbrains.compose.resources.DrawableResource
import potfolio.shared.generated.resources.Res
""")
for index in 0..<pdf.pageCount { print("import potfolio.shared.generated.resources.resume_page_\(index + 1)") }
print("""

// Written by scripts/build-resume.sh from resume/resume.tex: change that and run it again.

/** One page of the résumé: its picture, its width ÷ height, and the links on it. */
class ResumePage(val image: DrawableResource, val aspect: Float, val links: List<ResumeLink>)

/** A link on a résumé page. Its place and size are fractions of the page's width and height. */
class ResumeLink(val url: String, val left: Float, val top: Float, val width: Float, val height: Float)

val ResumePages = listOf(
\(pages))
""")
