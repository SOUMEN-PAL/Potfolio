#!/usr/bin/env bash
# Typesets resume/resume.tex and puts the result where the site uses it:
#   webApp/src/webMain/resources/Soumen-Pal-Resume.pdf     what the Download button saves
#   shared/…/composeResources/drawable/resume_page_N.webp  the same pages, as the viewer shows them
#   shared/…/content/ResumePages.kt                        the pages' shape and where their links are
#
# Run it after every change to resume.tex and commit what it writes; the site's own build doesn't
# need LaTeX. Needs tectonic and cwebp (`brew install tectonic webp`) and macOS, whose PDFKit
# draws the pages.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"
pdf="webApp/src/webMain/resources/Soumen-Pal-Resume.pdf"
drawables="shared/src/commonMain/composeResources/drawable"
kotlin="shared/src/commonMain/kotlin/com/devbot/potfolio/content/ResumePages.kt"
work="$(mktemp -d "${TMPDIR:-/tmp}/potfolio-resume.XXXXXX")"
trap 'rm -rf "${work:?}"' EXIT

tectonic -X compile resume/resume.tex --outdir "$work"
swift scripts/render-resume.swift "$work/resume.pdf" "$work" > "$work/ResumePages.kt"

# Everything rendered, so replace the old files (and any pages the résumé no longer has).
rm -f "$drawables"/resume_page_*.webp
for page in "$work"/resume_page_*.png; do
  cwebp -quiet -lossless -z 9 "$page" -o "$drawables/$(basename "$page" .png).webp"
done
cp "$work/resume.pdf" "$pdf"
cp "$work/ResumePages.kt" "$kotlin"
ls -l "$pdf" "$drawables"/resume_page_*.webp
