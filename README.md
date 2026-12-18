![Nusantara Project 10 LTS Galaxy S8 Banner](screenshots/00_xda_banner.jpg)

# Nusantara 10 LTS for Samsung Galaxy S8 (`dreamlte` / SM-G950F)

Pure Vanilla Android 10 (`nad_dreamlte-user`, SELinux `Enforcing`, `user/release-keys`) maintained by **@admsoloraya**.

## Verified Release (`v2026.12.17`)

- **ROM ZIP**: `Nusantara-10-LTS-Vanilla-dreamlte-20261217-user-enforcing-nad12ui-9in1-stealth-admsoloraya-final.zip` (download from [GitHub Releases](https://github.com/rahmajulianto/nusantara10-dreamlte/releases/tag/v2026.12.17))
- **SHA-256**: `f878fe95f26c7646dd807753ab2b3327b8f4900e88ff276af5dc59eb7cb8813a`
- **Live Hardware Verification (SM-G950F, Clean Flash)**:
  - SELinux `Enforcing` cold boot, BakaSU v4.2.0-rc3 (`Working (Built-in)`), SUSFS `v2.4.0`
  - Auto ADB ON & Auto-Approve RSA keys on first boot after wiped `/data` (`ro.adb.secure=1` preserved)
  - Touchscreen sleep/wake fixed (`sec_ts 5-0048` + Exynos PowerHAL)
  - SIM 2 4G LTE active (`SHANNON355` 8-byte `NET_DUAL_STANDBY_PREF` RIL patch + DSDS manifest) and Telkomsel 4G LTE validated out of the box
  - Duck Detector: **`0 Warnings`**, `22 Ready` (`Custom ROM`, `System Properties`, `Dangerous Apps`, `Bootloader`, `ADB Runtime`, `Root Managers`, `SELinux` all clean)
  - VDInfo v2.28 (zero-script clean flash): **`6 divergences / 1,119 probes`** (`prop_area_holes` = `HOLES=0`, `maps_isolated` clean via kernel VMA stealth, `custom_rom_paths` clean, `pkg_enum_divergence` clean)
  - Google Play Store `Play Protect certification: Device is certified`
  - Play Integrity API `MEETS_STRONG_INTEGRITY` (`BASIC` + `DEVICE` + `STRONG`, verified with `TEESimulator` + `PlayIntegrityFork`)

## Live Hardware Proof Screenshots (SM-G950F)

### UI, Icons, Status Bar & ROM Stealth

| Settings Homepage (Nusantara 12.1 + Obsidian Icons) | Nusantara Wings | ROM Stealth & Auto ADB |
| :---: | :---: | :---: |
| ![Settings Homepage](screenshots/01_settings_homepage.png) | ![Nusantara Wings](screenshots/02_nusantara_wings.png) | ![ROM Stealth Auto ADB](screenshots/03_rom_stealth_autoadb.png) |

| Adaptive Quick Settings (Light + iOS 27 Duo) | Adaptive Quick Settings (Dark + iOS 27 Duo) | Telkomsel 4G LTE+ (iOS 27 Duo) |
| :---: | :---: | :---: |
| ![QS Light](screenshots/04_ios27_duo_qs_light.png) | ![QS Dark](screenshots/05_ios27_duo_qs_dark.png) | ![LTE Fixed](screenshots/06_lte_ios27_duo.png) |

### Integrity, Root & Stealth Verification

| Strong Integrity (SPIC) | Play Protect Certified | Duck Detector (0 Warnings) |
| :---: | :---: | :---: |
| ![Strong Integrity](screenshots/07_strong_integrity.png) | ![Play Protect](screenshots/08_play_protect_certified.png) | ![Duck Detector](screenshots/09_duck_detector_zero_warnings.png) |

| BakaSU + SUSFS v2.4.0 Enforcing | VDInfo v2.28 (Clean Flash, Zero Script) |
| :---: | :---: |
| ![BakaSU Enforcing](screenshots/10_bakasu_susfs_enforcing.png) | ![VDInfo Clean Flash](screenshots/11_vdinfo_clean_flash.png) |

## Highlights

- **Kernel 4.4.111 (9-in-1)**: BakaSU v4.2.0-rc3 (`Enforcing`), SUSFS v2.4.0, Re:Kernel, Baseband Guard, Droidspaces, NoMount, fgetpriority, VPNHide Next, KInjector + uFrida, and boot-time `/proc/cmdline` sanitization (`verifiedbootstate=green`, `warranty_bit=0`, `odin_download=0`).
- **ROM Stealth & Strong Integrity Readiness**:
  - 4-layer Native Hide Developer Options & ADB (shadow shmem, JDWP, USB_STATE)
  - Kernel Hide App List (including sdcardfs `/sdcard/MT2`, TWRP, Magisk, KernelSU, and `/system/addon.d` protection), kernel `/data/adb/*` VMA maps/smaps/pagemap/map_files hiding for apps & isolated processes (zero-script clean flash), AccessibilityManagerService hidden-package filtering, SELinux Oracle / DirtySepolicy protection, root TracerPid filter
  - Auto ADB ON & Auto-Approve PC RSA keys (broken-screen rescue toggle in ROM Stealth, default ON, while preserving `ro.adb.secure=1`)
  - Zero `prop_area` holes (`ro.build.selinux=1` removed from `vendor/nusantara/config/common.mk`), SettingsProvider bulk query spoofing across Global/Secure/System
  - Platform & vendor security patch aligned (`2026-12-05`), `ro.product.first_api_level=28`, certified SM-G950F stock fingerprint (`PPR1.180610.011 / G950FXXUCDUD1`)
  - Android 10 safe `/system_ext/etc/vintf/manifest.xml` (`android.hardware.keymaster@4.0`) for Keymaster 4.0 `(3, 4)` attestation parity
  - Legacy `PixelPropsUtils` DroidGuard `UnsupportedOperationException` and native `/system/bin/keystore` GMS attestation blocks removed
  - Clean Telkomsel 4G LTE APN out of the box (stale `TSEL-WAP` `10.1.89.130:8000` proxy removed from `apns-conf.xml`)
- **UI & System Apps**:
  - iOS 27 (iPhone Duo) unified circular status bar indicator as new ROM default (live battery arc, Wi-Fi/LTE/Airplane center glyph, 4 curved cellular signal dots; selectable in Nusantara Wings)
  - Nusantara 12.1 Settings, adaptive Light/Dark Quick Settings with pill brightness slider, upgraded Changelog reader, and dedicated About Maintainer (`@admsoloraya`) page with Solo Raya banner
  - Full 37-icon custom obsidian 3D macOS-style icon pack covering every Settings homepage tile (incl. Google), ROM Stealth badges, and all 15 Nusantara Wings categories
  - Redesigned adaptive Light/Dark ROM Stealth per-app selector bottom-sheet modal with live search and selection counter
  - Default Android System WebView upgraded to Chromium `159.0.8154.80` (arm64 + arm)
  - Default keyboard upgraded to Gboard `17.2.3` (replaces AOSP LatinIME)

## Repository Layout

| Repository | Path in ROM Tree | Branch |
| --- | --- | --- |
| `rahmajulianto/nusantara10-dreamlte` | Manifest, AOSP patches (`14` repos), scripts, Releases | `main` |
| `rahmajulianto/android_device_samsung_dreamlte` | `device/samsung/dreamlte` | `nad-10` |
| `rahmajulianto/android_device_samsung_universal8895-common` | `device/samsung/universal8895-common` | `nad-10` |
| `rahmajulianto/android_kernel_samsung_universal8895` | `kernel/samsung/universal8895` | `nad-10` |
| `rahmajulianto/proprietary_vendor_samsung_dreamlte` | `vendor/samsung/dreamlte` | `nad-10` |
| `rahmajulianto/proprietary_vendor_samsung_universal8895-common` | `vendor/samsung/universal8895-common` | `nad-10` |

## Build From Source

```bash
mkdir -p ~/nusantara10 && cd ~/nusantara10

# 1. Sync NusantaraProject Android 10 LTS base manifest
repo init -u https://github.com/NusantaraProject-ROM/android_manifest -b 10 --depth=1

# 2. Clone this repo and install local manifest
git clone https://github.com/rahmajulianto/nusantara10-dreamlte ~/nusantara10-dreamlte
mkdir -p .repo/local_manifests
cp ~/nusantara10-dreamlte/local_manifests/dreamlte.xml .repo/local_manifests/

# 3. Sync source + dreamlte device/vendor/kernel trees
repo sync -c --no-clone-bundle --no-tags -j$(nproc)

# 4. Apply all 14 AOSP/Nusantara source patches & overlays
~/nusantara10-dreamlte/scripts/apply_patches.sh ~/nusantara10

# 5. Download large prebuilt assets (>50 MB) from GitHub Releases (SHA-256 verified)
~/nusantara10-dreamlte/scripts/fetch_large_assets.sh ~/nusantara10

# 6. Generate your own private release signing keys (never commit private keys!)
mkdir -p vendor/extra/keys
# Create releasekey.pk8 / releasekey.x509.pem (plus platform/shared/media/testkey) using development/tools/make_key

# 7. Build signed Full ROM OTA ZIP
~/nusantara10-dreamlte/scripts/build_full_rom_admsoloraya_final.sh
```

## Flashing in TWRP

- **Clean Flash**: Wipe Dalvik/ART Cache, System, Data, Cache -> Flash ROM ZIP -> Flash GApps (optional, e.g. BiTGApps Android 10) -> Reboot System.
- **Dirty Flash (over an earlier Nusantara 10 LTS build signed with the same releasekey)**: Flash ROM ZIP -> **re-flash GApps immediately in the same TWRP session** (the ROM ZIP writes a full Pure Vanilla `system` image without `backuptool.sh`) -> Wipe Dalvik/ART Cache -> Reboot System.
