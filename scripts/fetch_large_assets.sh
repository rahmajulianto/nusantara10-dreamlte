#!/usr/bin/env bash
set -euo pipefail

ROM_DIR="${1:-$(pwd)}"
TAG="${RELEASE_TAG:-v2026.12.17}"
BASE_URL="https://github.com/rahmajulianto/nusantara10-dreamlte/releases/download/$TAG"

fetch_and_verify() {
    local asset="$1"
    local dest="$2"
    local expected="$3"
    mkdir -p "$(dirname "$dest")"
    if [ -f "$dest" ]; then
        local cur
        cur=$(sha256sum "$dest" | awk '{print $1}')
        if [ "$cur" = "$expected" ]; then
            echo "[ok] $asset already verified at $dest"
            return 0
        fi
    fi
    echo "[dl] $BASE_URL/$asset -> $dest"
    curl -fL --retry 3 -o "$dest" "$BASE_URL/$asset"
    local got
    got=$(sha256sum "$dest" | awk '{print $1}')
    if [ "$got" != "$expected" ]; then
        echo "ERROR: SHA-256 mismatch for $asset (got $got, expected $expected)" >&2
        exit 1
    fi
    echo "[verified] $asset"
}

fetch_and_verify "webview-159.0.8154.80-arm64.apk" \
    "$ROM_DIR/external/chromium-webview/prebuilt/arm64/webview.apk" \
    "8085dc8b3504bb739e11637c634d9a7a05e2d74ce8468cee28d73bb21f858e7c"

fetch_and_verify "LatinIMEGooglePrebuilt-17.2.3.apk" \
    "$ROM_DIR/device/samsung/universal8895-common/prebuilt/Gboard/LatinIMEGooglePrebuilt.apk" \
    "646e98228312d5a07d706968d33a8ec520a4fce85a8688c7a7316ce989bf6526"

fetch_and_verify "ufrida-server-arm64" \
    "$ROM_DIR/device/samsung/universal8895-common/ufrida/ufrida-server" \
    "59d6cc41baeb11f42670c7bda70a20e63c0d0e2e443d0f12f2d76486e8c790f6"
chmod 0755 "$ROM_DIR/device/samsung/universal8895-common/ufrida/ufrida-server"

echo "ALL_LARGE_ASSETS_READY=OK"
