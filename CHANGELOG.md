# AEmulator Evo 0.0.0.3.1

### New in Evo
- **Evo branding**: `Evo` badge and version label on the main screen (`MainActivity`) and boot overlay (`VmActivity`, showing the active engine mode such as `N64 · 32-bit`).
- **Version-first engine routing (`Engine.select`)**: Android 8.0+ (API 26+) now always routes to `N64` before checking bitness (so 32-bit Android 8–11 ROMs run with `binderd64`, `hwbinder`, `APEX`, and `linkerconfig` via `qemu-arm` instead of falling back to legacy `KK`).
- **Live Crash Inspector**: real-time diagnostic overlay (accessible from the ⋮ menu and directly on the failure card) that scans `aemu.log` and service logs for missing libraries, `/dev/binder` failures, `linker64` errors, `SIGSEGV`/`SIGABRT`, Watchdog timeouts, and x86 host translation warnings, with 1-tap report copy.
- **Experimental 32-bit Android 8+ support on `N64`**: added `host64 shim` (borrows read-only host 64-bit `linker64` + Bionic/LL-NDK for engine HALs without increasing APK size), `parkConflictingVendorInit()` (stops vendor `.rc` files like MediaTek `mtkpower` from hijacking engine HAL service names), and goldfish `health@2.0` HAL unpacking.
- **CI & tests**: added GitHub Actions workflow (`Android CI`) and unit tests (`EngineRoutingTest`).

### WIP / Not finished yet
- **32-bit Android 10–11 vendor ROMs (e.g. Redmi 9A `dandelion` MIUI 12.5 / API 30)**: reaches `SystemServer.startCoreServices()` (`PackageManagerService` + `ActivityManagerService` pass), but full boot to launcher is still WIP — needs follow-up work on `goldfish health@2.0` linking, `MiuiLightsService` (`ILight` HAL), and 32-bit `SurfaceFlinger` stability under `qemu-arm`.
- **Engine cleanup**: deduplicate the 16 identical copies of `native/guest64/*/binderd.c` / `libbinderd64_*.so` and wire `RomMatrixTest.kt` to test `Analyzer.kt` directly.
- **Planned features**: VM `/data` snapshots/cloning, Bootloop Doctor 1-tap vendor service parking, and broader hardware `glbridge` coverage.

---

# AEmulator 0.0.0.3

**🇬🇧 English** · [🇷🇺 Русский](docs/i18n/CHANGELOG.ru.md) · [🇺🇦 Українська](docs/i18n/CHANGELOG.uk.md) · [🇩🇪 Deutsch](docs/i18n/CHANGELOG.de.md) · [🇫🇷 Français](docs/i18n/CHANGELOG.fr.md) · [🇪🇸 Español](docs/i18n/CHANGELOG.es.md) · [🇧🇷 Português](docs/i18n/CHANGELOG.pt-BR.md) · [🇮🇹 Italiano](docs/i18n/CHANGELOG.it.md) · [🇵🇱 Polski](docs/i18n/CHANGELOG.pl.md) · [🇹🇷 Türkçe](docs/i18n/CHANGELOG.tr.md) · [🇸🇦 العربية](docs/i18n/CHANGELOG.ar.md) · [🇮🇷 فارسی](docs/i18n/CHANGELOG.fa.md) · [🇮🇳 हिन्दी](docs/i18n/CHANGELOG.hi.md) · [🇮🇩 Indonesia](docs/i18n/CHANGELOG.id.md) · [🇻🇳 Tiếng Việt](docs/i18n/CHANGELOG.vi.md) · [🇨🇳 简体中文](docs/i18n/CHANGELOG.zh-CN.md) · [🇯🇵 日本語](docs/i18n/CHANGELOG.ja.md) · [🇰🇷 한국어](docs/i18n/CHANGELOG.ko.md)

### Emulation
- New native arm64 engine: Android 5.0–17 and GSIs (8–17) run directly on the phone; Android 2.3–4.4 runs through QEMU.
- 64-bit firmware support; 32-bit programs inside them run through qemu-arm.
- Full Android 8 support, including GSIs.
- zygote and mediaserver crash much less often (binder fixes, system_server deadlock fixed).
- `/system` is read-only for the guest, so precompiled framework code is no longer lost.
- Faster first boot of Dalvik firmware (Galaxy S III: 104 s → 59 s).
- Option for hardware 32-bit execution (AArch32) without a translator, with QEMU as the fallback.
- GLES 1/2/3 through SwiftShader.

### Firmware and vendors
- TouchWiz: `ro.tvout.enable=false`, `ro.SecEDS.enable=false` and binder patches.
- Qualcomm firmware: removed `qti_permissions.xml`, `com.qti.dpmframework.xml`, `com.qualcomm.location`, `qcrilmsgtunnel`, `dpmserviceapp`, `DiracAudioControlService`, `DiracManager`.
- Infinix (AOSP / XUI / XOS) and Tecno (AOSP / HiOS) detected by Android version.
- Sony: notification LED emulation.
- Fixes for MIUI, HTC Sense, TouchWiz, Xperia and AOSP. Tested on Nexus 4, Galaxy Nexus, Galaxy S II/S III, Redmi 1S, Desire HD, One M7, Nexus 5X, Phh 9, AOSP GSI 17.

### Import
- New formats: 7z, RAR, `.pac`, yaffs2, rfs, EROFS, `super.img`, APEX, `.tar.gz`.

### Features
- Internet works in more firmware.
- Sound fixed; microphone, camera, accelerometer and vibration added.
- Navigation bar: Back, Home and Recents work on every firmware.
- ADB over the local network and a built-in ADB terminal.
- Three-dot menu in a running system fixed: screenshots, screen recording, VNC, SMS, airplane mode, APK install and more.
- The menu button can be moved in a running system.
- Option to hide the LED indicator: in defaults for new systems and per system.
