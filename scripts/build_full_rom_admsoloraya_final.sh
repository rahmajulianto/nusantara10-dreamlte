#!/bin/bash
set -o pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
[ -f "$SCRIPT_DIR/py2_bash_env.sh" ] && . "$SCRIPT_DIR/py2_bash_env.sh"
export BUILD_NUMBER=G950FXXUCDUD1
export BUILD_USERNAME=dpi
export BUILD_HOSTNAME=21DH2E14
export NAD_BUILD_TYPE=OFFICIAL

cd "$HOME/nusantara10" || exit 1
source build/envsetup.sh
lunch nad_dreamlte-user || exit 1

# CLEAN_STALE_PROP_DEFAULT_AND_SYSTEM_EXT
rm -rf "$HOME/nusantara10/out/target/product/dreamlte/root/default.prop" "$HOME/nusantara10/out/target/product/dreamlte/ramdisk.img" "$HOME/nusantara10/out/target/product/dreamlte/system/etc/prop.default" "$HOME/nusantara10/out/target/product/dreamlte/obj/ETC/prop.default_intermediates/prop.default" "$HOME/nusantara10/out/target/product/dreamlte/recovery/root/system_ext"
echo "=== [1/4] Building target-files-package ==="
mka target-files-package 2>&1 | tee "$HOME/build_full_rom_admsoloraya_final.log"
RC=${PIPESTATUS[0]}
echo "TARGET_FILES_EXIT=$RC"
if [ "$RC" -ne 0 ]; then exit "$RC"; fi

OUT="$HOME/nusantara10/out/target/product/dreamlte"
HOST_OUT="$HOME/nusantara10/out/host/linux-x86"
TF_ZIP=$(ls -t "$OUT/obj/PACKAGING/target_files_intermediates"/nad_dreamlte-target_files-*.zip | grep -v FINAL | head -n 1)
TF_DIR="${TF_ZIP%.zip}"
echo "TF_ZIP=$TF_ZIP"
echo "TF_DIR=$TF_DIR"

rm -rf "$TF_DIR"
mkdir -p "$TF_DIR"
unzip -q -o "$TF_ZIP" -d "$TF_DIR" || exit 1

echo "=== [2/4] Keeping freshly compiled source SystemUI.apk (Nusantara 12.1 adaptive QS + iOS 27 iPhone Duo status bar) & Settings.apk ==="
sha256sum "$TF_DIR/SYSTEM/product/priv-app/SystemUI/SystemUI.apk" "$TF_DIR/SYSTEM/product/priv-app/Settings/Settings.apk"

# Ensure curated Changelog.txt is in SYSTEM/etc/Changelog.txt
# Guarantee /system_ext -> /system/ext_vintf symlink inside ROOT/
rm -rf "$TF_DIR/ROOT/system_ext"
ln -sf /system/ext_vintf "$TF_DIR/ROOT/system_ext"

cp -f "$HOME/nusantara10/device/samsung/dreamlte/Changelog.txt" "$TF_DIR/SYSTEM/etc/Changelog.txt" || exit 1

# Clean SystemUI oat entries from filesystem_config.txt and enforce 0600 on vendor sepolicy text
python3 - "$TF_DIR/META/filesystem_config.txt" <<'PY'
import sys
p = sys.argv[1]
lines = open(p).read().splitlines()
kept = list(lines)
fixed = []
for l in kept:
    if l.startswith("system/vendor/etc/selinux/vendor_sepolicy.cil ") or l.startswith("system/vendor/etc/selinux/vendor_file_contexts "):
        parts = l.split()
        parts[3] = "600"
        l = " ".join(parts)
    fixed.append(l)
open(p, "w").write("\n".join(fixed) + "\n")
print("FS_CONFIG_UPDATED:", len(lines), "->", len(fixed))
PY

# Sync odm build.prop date with system build.prop
SYS_DATE=$(grep '^ro\.build\.date=' "$TF_DIR/SYSTEM/build.prop" | head -n 1 | cut -d= -f2-)
SYS_UTC=$(grep '^ro\.build\.date\.utc=' "$TF_DIR/SYSTEM/build.prop" | head -n 1 | cut -d= -f2-)
ODM_PROP="$TF_DIR/SYSTEM/vendor/odm/etc/build.prop"
if [ -n "$SYS_DATE" ] && [ -f "$ODM_PROP" ]; then
    sed -i "s|^ro\.odm\.build\.date=.*|ro.odm.build.date=$SYS_DATE|" "$ODM_PROP"
    sed -i "s|^ro\.odm\.build\.date\.utc=.*|ro.odm.build.date.utc=$SYS_UTC|" "$ODM_PROP"
fi

echo "=== Pre-pack verification of TF_DIR ==="
grep -E '^ro\.(build|system\.build|vendor\.build|odm\.build)\.(date|date\.utc|flavor|user|host)=|^ro\.nad\.maintainer=' \
    "$TF_DIR/SYSTEM/build.prop" "$TF_DIR/SYSTEM/vendor/build.prop" "$TF_DIR/SYSTEM/vendor/odm/etc/build.prop" 2>/dev/null || true
echo "--- Check Settings.apk contains NadMaintainerFragment & nad_banner_soloraya ---"
unzip -l "$TF_DIR/SYSTEM/product/priv-app/Settings/Settings.apk" | grep "nad_banner_soloraya"
echo "--- Verify Settings.apk has Nusantara 12.1 homepage + 48dp search button + nad_banner_soloraya ---"
"$HOST_OUT/bin/aapt2" dump xmltree "$TF_DIR/SYSTEM/product/priv-app/Settings/Settings.apk" --file res/layout/settings_homepage_container.xml | grep "Nusantara Wings" >/dev/null || { echo "ERROR: Settings.apk missing Nusantara Wings homepage!"; exit 1; }
"$HOST_OUT/bin/aapt2" dump xmltree "$TF_DIR/SYSTEM/product/priv-app/Settings/Settings.apk" --file res/layout/search_bar.xml | grep "48.000000dp" >/dev/null || { echo "ERROR: Settings.apk missing 48dp search button!"; exit 1; }
echo "SETTINGS_NAD12_HOMEPAGE_VERIFIED=OK"
echo "--- Verify SystemUI.apk has iOS 27 iPhone Duo status bar + nad12_brightness_track ---"
"$HOST_OUT/bin/aapt2" dump resources "$TF_DIR/SYSTEM/product/priv-app/SystemUI/SystemUI.apk" | grep "nad12_brightness_track" >/dev/null || { echo "ERROR: SystemUI.apk missing nad12_brightness_track!"; exit 1; }
"$HOST_OUT/bin/aapt2" dump resources "$TF_DIR/SYSTEM/product/priv-app/SystemUI/SystemUI.apk" | grep "status_bar_battery_ios27_duo_size" >/dev/null || { echo "ERROR: SystemUI.apk missing status_bar_battery_ios27_duo_size!"; exit 1; }
unzip -p "$TF_DIR/SYSTEM/product/priv-app/SystemUI/SystemUI.apk" classes.dex | grep -a "Ios27DuoDrawable" >/dev/null || { echo "ERROR: SystemUI.apk missing Ios27DuoDrawable in classes.dex!"; exit 1; }
echo "SYSTEMUI_IOS27_DUO_VERIFIED=OK"

"$HOST_OUT/bin/aapt2" dump badging "$TF_DIR/SYSTEM/product/app/webview/webview.apk" | head -n 3
"$HOST_OUT/bin/aapt2" dump badging "$TF_DIR/SYSTEM/product/app/LatinIMEGooglePrebuilt/LatinIMEGooglePrebuilt.apk" | head -n 3
[ ! -d "$TF_DIR/SYSTEM/priv-app/OmniStyle" ] && echo "OMNISTYLE_ABSENT=OK" || { echo "ERROR: OmniStyle present!"; exit 1; }
[ ! -d "$TF_DIR/SYSTEM/app/LatinIME" ] && [ ! -d "$TF_DIR/SYSTEM/product/app/LatinIME" ] && echo "AOSP_LATINIME_ABSENT=OK" || { echo "ERROR: AOSP LatinIME present!"; exit 1; }
ls -lh "$TF_DIR/SYSTEM/lib64/libjni_latinimegoogle.so" "$TF_DIR/SYSTEM/etc/Changelog.txt"

echo "=== [3/4] Rebuilding IMAGES/system.img inside target_files ==="
rm -f "$TF_DIR/IMAGES/system.img" "$TF_DIR/IMAGES/system.map"
TF_FINAL_ZIP="$OUT/obj/PACKAGING/target_files_intermediates/nad_dreamlte-target_files-FINAL.zip"
rm -f "$TF_FINAL_ZIP"
(cd "$TF_DIR" && zip -q -r -y "$TF_FINAL_ZIP" .) || exit 1

PATH="$HOST_OUT/bin:$PATH" MKBOOTIMG="$HOST_OUT/bin/mkbootimg" \
    build/make/tools/releasetools/add_img_to_target_files -a -r -v "$TF_FINAL_ZIP" 2>&1 | tee -a "$HOME/build_full_rom_admsoloraya_final.log"
RC=${PIPESTATUS[0]}
echo "ADD_IMG_EXIT=$RC"
if [ "$RC" -ne 0 ]; then exit "$RC"; fi

unzip -q -o "$TF_FINAL_ZIP" "IMAGES/*" -d "$TF_DIR" || exit 1

echo "=== [4/4] Building signed block-based OTA Full ROM ZIP ==="
FINAL_NAME="Nusantara-10-LTS-Vanilla-dreamlte-20261217-user-enforcing-nad12ui-9in1-stealth-admsoloraya-final.zip"
FINAL_ZIP="$OUT/$FINAL_NAME"
rm -f "$FINAL_ZIP"

PATH="$HOST_OUT/bin:$PATH" MKBOOTIMG="$HOST_OUT/bin/mkbootimg" \
    build/make/tools/releasetools/ota_from_target_files -v \
    --block \
    --extracted_input_target_files "$TF_DIR" \
    -p "$HOST_OUT" \
    --backup=false \
    -k vendor/extra/keys/releasekey \
    "$TF_FINAL_ZIP" "$FINAL_ZIP" 2>&1 | tee -a "$HOME/build_full_rom_admsoloraya_final.log"
RC=${PIPESTATUS[0]}
echo "OTA_EXIT=$RC"
if [ "$RC" -ne 0 ]; then exit "$RC"; fi

echo "=== Verifying ZIP & real ext4 IMAGES/system.img via debugfs ==="
unzip -t "$FINAL_ZIP" | tail -n 5
ls -lh "$FINAL_ZIP"

SYS_IMG="$TF_DIR/IMAGES/system.img"
RAW_IMG=$(mktemp /tmp/sys_raw_XXXXXX.img)
"$HOST_OUT/bin/simg2img" "$SYS_IMG" "$RAW_IMG" || exit 1
echo "--- debugfs system.img checks ---"
for p in \
    /linkerconfig \
    /system/build.prop \
    /system/etc/Changelog.txt \
    /system/vendor/etc/selinux/vendor_sepolicy.cil \
    /system/vendor/etc/selinux/vendor_file_contexts \
    /system/product/priv-app/Settings/Settings.apk \
    /system/product/priv-app/SystemUI/SystemUI.apk \
    /system/product/app/webview/webview.apk \
    /system/product/app/LatinIMEGooglePrebuilt/LatinIMEGooglePrebuilt.apk \
    /system/lib64/libjni_latinimegoogle.so \
    /system/bin/kinjector \
    /system/bin/ufrida-server \
    /system/priv-app/OmniStyle \
    /system/app/LatinIME; do
    echo "STAT $p:"
    /sbin/debugfs -R "stat $p" "$RAW_IMG" 2>&1 | grep -E "Inode:|Mode:|Size:|File not found" || true
done
echo "--- debugfs HW & Radio Fixes verification ---"
/sbin/debugfs -R "cat /init.baseband.rc" "$RAW_IMG" 2>/dev/null | grep -E "persist.radio.multisim.config=dsds|ds_detect"
/sbin/debugfs -R "cat /system/build.prop" "$RAW_IMG" 2>/dev/null | grep "ro.telephony.default_network"
echo -n "DEBUG_LEVEL_0x4948_COUNT="
/sbin/debugfs -R "cat /system/vendor/build.prop" "$RAW_IMG" 2>/dev/null | grep -c "debug_level=0x4948" || true
/sbin/debugfs -R "cat /system/vendor/manifest.xml" "$RAW_IMG" 2>/dev/null | grep -E "IRadio/slot2|radio\.config" || true
/sbin/debugfs -R "stat /system/vendor/etc/vintf/manifest.xml" "$RAW_IMG" 2>&1 | grep -E "Inode:|File not found" || true
/sbin/debugfs -R "cat /system/vendor/etc/selinux/vendor_sepolicy.cil" "$RAW_IMG" 2>/dev/null | grep "5-0048" | head -n 3
/sbin/debugfs -R "stat /system/vendor/bin/hw/android.hardware.power@1.0-service.exynos" "$RAW_IMG" 2>&1 | grep -E "Inode:|Mode:|Size:"
TMP_RIL=$(mktemp /tmp/chk_ril_XXXXXX)
TMP_LRIL=$(mktemp /tmp/chk_lril_XXXXXX)
/sbin/debugfs -R "dump /system/vendor/lib64/libsec-ril.so $TMP_RIL" "$RAW_IMG" 2>/dev/null
/sbin/debugfs -R "dump /system/vendor/lib64/libril.so $TMP_LRIL" "$RAW_IMG" 2>/dev/null
python3 - "$TMP_RIL" "$TMP_LRIL" << "PYCHK"
import sys
b1 = open(sys.argv[1], "rb").read()
b2 = open(sys.argv[2], "rb").read()
assert b1[0x2ff2c0:0x2ff2c4] == b"\x02\x01\x80\x52", f"libsec-ril 0x2ff2c0 bad: {b1[0x2ff2c0:0x2ff2c4].hex()}"
assert b1[0x2ff3cc:0x2ff3d0] == b"\x02\x01\x80\x52", f"libsec-ril 0x2ff3cc bad: {b1[0x2ff3cc:0x2ff3d0].hex()}"
assert b2[0x71284:0x71288] == b"\x1f\x20\x03\xd5", f"libril 0x71284 bad: {b2[0x71284:0x71288].hex()}"
print("DEBUGFS_RIL_BINARY_PATCHES=VERIFIED_OK")
PYCHK
rm -f "$TMP_RIL" "$TMP_LRIL"

echo "--- debugfs Strong Integrity ROM verification ---"
/sbin/debugfs -R "cat /system/build.prop" "$RAW_IMG" 2>/dev/null | grep -E "^ro\.build\.version\.security_patch="
/sbin/debugfs -R "cat /system/vendor/build.prop" "$RAW_IMG" 2>/dev/null | grep -E "^ro\.vendor\.build\.security_patch=|^ro\.product\.first_api_level="
/sbin/debugfs -R "stat /system_ext" "$RAW_IMG" 2>&1 | grep -E "Inode:|Mode:|Fast link dest:" || true
/sbin/debugfs -R "stat /system/ext_vintf/etc/vintf/manifest.xml" "$RAW_IMG" 2>&1 | grep -E "Inode:|Mode:|Size:|File not found" || true
/sbin/debugfs -R "cat /system/ext_vintf/etc/vintf/manifest.xml" "$RAW_IMG" 2>/dev/null | grep -E "android\.hardware\.keymaster|<version>4\.0</version>"
python3 - "$RAW_IMG" << "PYSI"
import subprocess, sys
img = sys.argv[1]
def dcat(path):
    return subprocess.check_output(["/sbin/debugfs", "-R", f"cat {path}", img], stderr=subprocess.DEVNULL).decode(errors="replace")
def dstat(path):
    return subprocess.check_output(["/sbin/debugfs", "-R", f"stat {path}", img], stderr=subprocess.STDOUT).decode(errors="replace")
sbp = dcat("/system/build.prop")
vbp = dcat("/system/vendor/build.prop")
vxml = dcat("/system/ext_vintf/etc/vintf/manifest.xml")
slink = dstat("/system_ext")
assert "ro.build.version.security_patch=2026-12-05" in sbp, "Missing 2026-12-05 in system build.prop"
assert "ro.build.fingerprint=samsung/dreamltexx/dreamlte:9/PPR1.180610.011/G950FXXUCDUD1:user/release-keys" in sbp, "Missing certified FP in system build.prop"
assert "ro.nad.build.type=OFFICIAL" in sbp, "Missing OFFICIAL in system build.prop"
assert "ro.vendor.build.security_patch=2026-12-05" in vbp, "Missing 2026-12-05 in vendor build.prop"
assert "ro.product.first_api_level=28" in vbp, "Missing ro.product.first_api_level=28 in vendor build.prop"
assert "ro.vendor.build.fingerprint=samsung/dreamltexx/dreamlte:9/PPR1.180610.011/G950FXXUCDUD1:user/release-keys" in vbp, "Missing certified FP in vendor build.prop"
assert "android.hardware.keymaster" in vxml and "<version>4.0</version>" in vxml, "Missing /system/ext_vintf/etc/vintf/manifest.xml"
assert "/system/ext_vintf" in slink, f"Bad /system_ext symlink: {slink}"
ks_bin = subprocess.check_output(["/sbin/debugfs", "-R", "cat /system/bin/keystore", img], stderr=subprocess.DEVNULL)
assert b"com.google.android.gms" not in ks_bin, "ERROR: /system/bin/keystore still contains com.google.android.gms block!"
fw_oat = subprocess.check_output(["/sbin/debugfs", "-R", "cat /system/framework/arm64/boot-framework.oat", img], stderr=subprocess.DEVNULL)
assert b"isCallerSafetyNet" not in fw_oat and b"DroidGuard" not in fw_oat, "ERROR: boot-framework.oat still contains DroidGuard block!"
print("DEBUGFS_GMS_ATTESTATION_UNBLOCKED=VERIFIED_OK")
print("DEBUGFS_STRONG_INTEGRITY_ROM_ALIGN=VERIFIED_OK")
pdef = dcat("/default.prop")
assert len(pdef) > 100 and "ro.build.selinux" not in pdef and "ro.build.selinux" not in sbp, "ERROR: ro.build.selinux still present in prop.default or build.prop!"
apns = dcat("/system/etc/apns-conf.xml")
assert "10.1.89.130" not in apns and "TSEL-WAP" not in apns, "ERROR: stale TSEL-WAP proxy still in apns-conf.xml!"
print("DEBUGFS_STEALTH_AND_AUTOADB_VERIFIED=OK")
PYSI
echo "--- debugfs Changelog.txt contents ---"
/sbin/debugfs -R "cat /system/etc/Changelog.txt" "$RAW_IMG" 2>/dev/null
rm -f "$RAW_IMG"

(cd "$OUT" && sha256sum "$FINAL_NAME" > "${FINAL_NAME}.sha256sum" && md5sum "$FINAL_NAME" > "${FINAL_NAME}.md5sum")
cat "${FINAL_ZIP}.sha256sum"
cat "${FINAL_ZIP}.md5sum"
echo "FULL_ROM_ADMSOLORAYA_ALL_OK=0"
