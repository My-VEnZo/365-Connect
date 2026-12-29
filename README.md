<p align="center">
  <img src="app/branding/logo.png" width="120" alt="365 Connect">
</p>

<h1 align="center">365 Connect</h1>

<p align="center">A small, fast VPN client for OpenVPN and Cisco OpenConnect.</p>

<p align="center">
  <a href="https://github.com/My-VEnZo/365-Connect/releases/latest"><img src="https://img.shields.io/github/v/release/My-VEnZo/365-Connect?style=flat-square&color=CBF24B&labelColor=15170B&label=release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android%20%C2%B7%20Windows%20%C2%B7%20macOS-CBF24B?style=flat-square&labelColor=15170B" alt="Android, Windows, macOS">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-CBF24B?style=flat-square&labelColor=15170B" alt="AGPL-3.0"></a>
</p>

---

## Download

Get the newest files from the [Releases](https://github.com/My-VEnZo/365-Connect/releases/latest) page.

| System | File |
|---|---|
| Android 7.0 and newer | `365-Connect-<version>-arm64-v8a.apk`, `armeabi-v7a.apk`, `x86.apk`, `x86_64.apk` |
| Windows 10 and 11 (64-bit) | `365-Connect-<version>.msi` |
| macOS 12 and newer (Apple Silicon and Intel) | `365-Connect-<version>.dmg` |

Install the file for your system and open it. Android may ask you to allow
install from this source. Windows may show a SmartScreen warning: choose
**More info**, then **Run anyway**.

## What it does

365 Connect connects you to a VPN server that you already have. It speaks two
protocols only:

| Protocol | What you give it |
|---|---|
| **OpenVPN** | A `.ovpn` profile file |
| **OpenConnect** | Server address, group, user name and password, or a certificate |

There is nothing else in the app. No subscription links, no share links, no
other protocols, no ads.

## Features

- One tap to connect, from the 365 mark on the home screen.
- Server list with ping test, search and groups.
- Split tunneling: choose which apps use the tunnel.
- Kill switch, IPv6 and DNS controls.
- Light and dark themes, five interface styles.
- Works on phones, tablets, Windows and macOS.

## Build from source

You need JDK 21, Android SDK 37 and an internet connection for the first build.

```bash
git clone https://github.com/My-VEnZo/365-Connect.git
cd 365-Connect
./gradlew :app:assembleRelease      # Android APK
./gradlew :desktop:packageMsi       # Windows installer (run on Windows)
./gradlew :desktop:packageDmg       # macOS installer (run on macOS)
./gradlew :desktop:createDistributable   # portable desktop app (any system)
```

The Windows and macOS installers must be built on those systems. `jpackage`
cannot make them on Linux.

## Brand files

The images in `app/branding/` are the source of the icons:

- `logo.png` is the app icon.
- `mark.png` is the 365 mark on the connect screen.

After you change them, run `python3 tools/make_brand_assets.py` to write the
launcher icons, the status bar icon and the desktop icons.

## License

365 Connect is free software under the [GNU AGPL-3.0](LICENSE). You can read,
change and share it. If you run a changed version as a network service, you must
publish your changes.

Third-party notices are in [NOTICE](NOTICE).

## Thanks

This app is a fork of the ZedSecure client. Many thanks to
[CluvexStudio](https://github.com/CluvexStudio) for the original work that made
it possible.
