#!/usr/bin/env bash
# Builds the site from the current commit and publishes it to the gh-pages branch, which GitHub
# Pages serves at https://soumen-pal.github.io/Potfolio/.
#
# It ships Compose's compatibility build: the Wasm app where the browser supports WebAssembly GC,
# the Kotlin/JS app everywhere else. The build runs in a throwaway worktree, so a dev server
# running from this checkout is never disturbed (a production JS build here would overwrite the
# files it serves). gh-pages holds only the latest build: each deploy replaces it with one commit.
#
# usage: scripts/deploy-pages.sh
set -euo pipefail

repo="$(git rev-parse --show-toplevel)"
commit="$(git -C "$repo" rev-parse --short HEAD)"
work="$(mktemp -d "${TMPDIR:-/tmp}/potfolio-deploy.XXXXXX")"

cleanup() {
  git -C "$repo" worktree remove --force "$work/src" 2>/dev/null || true
  git -C "$repo" worktree remove --force "$work/pages" 2>/dev/null || true
  git -C "$repo" branch -D deploy-pages-tmp 2>/dev/null || true
  rm -rf "${work:?}"
}
trap cleanup EXIT

if [ -n "$(git -C "$repo" status --porcelain)" ]; then
  echo "Note: uncommitted changes are not deployed; building commit $commit." >&2
fi

echo "Building $commit…"
git -C "$repo" worktree add --quiet --detach "$work/src" HEAD
(cd "$work/src" && ./gradlew --quiet :webApp:composeCompatibilityBrowserDistribution)
dist="$work/src/webApp/build/dist/composeWebCompatibility/productionExecutable"
find "$dist" -name '*.map' -delete

echo "Publishing…"
git -C "$repo" worktree add --quiet --orphan -b deploy-pages-tmp "$work/pages"
cp -R "$dist"/. "$work/pages"/
touch "$work/pages/.nojekyll"   # serve the files as they are, without Jekyll
git -C "$work/pages" add -A
git -C "$work/pages" commit --quiet -m "Deploy $commit"
git -C "$work/pages" push --quiet --force origin deploy-pages-tmp:gh-pages

echo "Deployed $commit. GitHub Pages updates https://soumen-pal.github.io/Potfolio/ within a minute or two."
