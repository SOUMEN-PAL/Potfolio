#!/usr/bin/env bash
# Typesets resume/resume.tex into the PDF that the page links to:
# webApp/src/webMain/resources/Soumen-Pal-Resume.pdf. Its name stays as it is: links to it are out there.
#
# Run it after every change to resume.tex and commit what it writes; the site's own build doesn't
# need LaTeX. Needs tectonic (`brew install tectonic`).
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"
pdf="webApp/src/webMain/resources/Soumen-Pal-Resume.pdf"
work="$(mktemp -d "${TMPDIR:-/tmp}/potfolio-resume.XXXXXX")"
trap 'rm -rf "${work:?}"' EXIT

tectonic -X compile resume/resume.tex --outdir "$work"
cp "$work/resume.pdf" "$pdf"
ls -l "$pdf"
