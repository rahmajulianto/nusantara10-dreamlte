#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
ROM_DIR="${1:-$(pwd)}"

if [ ! -d "$ROM_DIR/.repo" ]; then
    echo "Usage: $0 /path/to/nusantara10" >&2
    exit 1
fi

while IFS="|" read -r rel_path slug base_sha patch_bytes overlay_count; do
    [ -z "$rel_path" ] && continue
    target="$ROM_DIR/$rel_path"
    pdir="$REPO_ROOT/patches/$slug"
    if [ ! -d "$target" ]; then
        echo "ERROR: Missing target repo: $target" >&2
        exit 1
    fi
    echo "=== Applying $rel_path ($slug) ==="
    if [ -f "$pdir/changes.patch" ] && [ -s "$pdir/changes.patch" ]; then
        if git -C "$target" apply --reverse --check "$pdir/changes.patch" 2>/dev/null; then
            echo "  [skip] patch already applied"
        else
            git -C "$target" apply --whitespace=nowarn "$pdir/changes.patch"
            echo "  [ok] applied changes.patch"
        fi
    fi
    if [ -d "$pdir/overlay" ]; then
        cp -a "$pdir/overlay/." "$target/"
        echo "  [ok] copied $overlay_count overlay files"
    fi
done < "$REPO_ROOT/patches/MANIFEST.txt"

echo "ALL_PATCHES_APPLIED=OK"
