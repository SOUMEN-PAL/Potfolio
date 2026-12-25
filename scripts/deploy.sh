#!/usr/bin/env bash
# Builds the site from the current commit and deploys it to Cloudflare Workers, which serves it at
# https://sudo-apt-install-brain.dev/. wrangler.jsonc holds the Worker's name and domains.
#
# It ships Compose's compatibility build: the Wasm app where the browser supports WebAssembly GC,
# the Kotlin/JS app everywhere else. The build runs in a throwaway worktree, so a dev server
# running from this checkout is never disturbed (a production JS build here would overwrite the
# files it serves). Each deploy replaces the whole site.
#
# Needs Node (for npx) and, once per machine, `npx wrangler login`.
#
# usage: scripts/deploy.sh [wrangler deploy options, e.g. --dry-run]
set -euo pipefail

repo="$(git rev-parse --show-toplevel)"
commit="$(git -C "$repo" rev-parse --short HEAD)"
work="$(mktemp -d "${TMPDIR:-/tmp}/potfolio-deploy.XXXXXX")"

cleanup() {
  git -C "$repo" worktree remove --force "$work/src" 2>/dev/null || true
  rm -rf "${work:?}"
}
trap cleanup EXIT

if [ -n "$(git -C "$repo" status --porcelain)" ]; then
  echo "Note: uncommitted changes are not deployed; building commit $commit." >&2
fi

echo "Building $commit…"
git -C "$repo" worktree add --quiet --detach "$work/src" HEAD
# The fonts ship with only the characters scripts/subset-fonts.py keeps; text outside them would
# draw as blank boxes, so refuse to deploy it.
(cd "$work/src" && python3 scripts/subset-fonts.py --check)
(cd "$work/src" && ./gradlew --quiet :webApp:composeCompatibilityBrowserDistribution)
dist="$work/src/webApp/build/dist/composeWebCompatibility/productionExecutable"
find "$dist" -name '*.map' -delete

# Safari 27.2 blanks the page if any Skia wrapper is still a tail call (WebKit bug 329421; see
# webApp/webpack/skiko-no-tail-call-loader.cjs). Refuse to deploy a bundle the loader missed.
# (grep exits 1 when it finds nothing, which under pipefail would end the script, hence `|| true`.)
count() { { grep -oE "$1" "$2" || true; } | wc -l | tr -d ' '; }
for bundle in "$dist"/originWasmWebApp.js "$dist"/originJsWebApp.js; do
  unpatched="$(count '=>\([A-Za-z_$][A-Za-z0-9_$]*=loadedWasm\._\.' "$bundle")"
  patched="$(count 'try\{return\([A-Za-z_$][A-Za-z0-9_$]*=loadedWasm\._\.' "$bundle")"
  if [ "$unpatched" != 0 ] || [ "$patched" = 0 ]; then
    echo "$(basename "$bundle"): $unpatched Skia wrappers still tail-call Wasm ($patched patched); not deploying." >&2
    exit 1
  fi
done

# Compilers like to write down where a file lay when they read it. Nobody needs to know that of this computer.
told="$(grep -rlaF -e "$HOME/" -e "$(basename "$work")" "$dist" || true)"
if [ -n "$told" ]; then
  echo "These files name folders of this computer; not deploying:" >&2
  echo "$told" >&2
  exit 1
fi

# Webpack names the app's .wasm files after a hash of their contents, so a changed file gets a new
# name and browsers can keep these for good. Every other file (index.html, the .js loaders that
# name those .wasm files, skiko, fonts) keeps Cloudflare's default of checking for a newer copy on
# each visit, so a deploy shows up on the next reload.
for f in "$dist"/*.wasm; do
  name="$(basename "$f")"
  if [[ "$name" =~ ^[0-9a-f]{16,}\.wasm$ ]]; then
    printf '/%s\n  Cache-Control: public, max-age=31536000, immutable\n' "$name"
  fi
done > "$dist/_headers"

echo "Deploying…"
(cd "$work/src" && npx --yes wrangler deploy --message "Deploy $commit" "$@")

echo "Deployed $commit to https://sudo-apt-install-brain.dev/"
