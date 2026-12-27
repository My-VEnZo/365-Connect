<p align="center">
  <img src="app/branding/logo.png" width="112" alt="365 Connect">
</p>

<h1 align="center">365 Connect</h1>

<p align="center">A clean VPN client for OpenVPN and Cisco OpenConnect.</p>

<p align="center">
  <a href="https://github.com/My-VEnZo/365-Connect/releases/latest"><img src="https://img.shields.io/github/v/release/My-VEnZo/365-Connect?style=flat-square&color=CBF24B&labelColor=15170B&label=release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android%20%C2%B7%20Linux%20%C2%B7%20Windows%20%C2%B7%20macOS-CBF24B?style=flat-square&labelColor=15170B" alt="Android, Linux, Windows, macOS">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-CBF24B?style=flat-square&labelColor=15170B" alt="AGPL-3.0"></a>
</p>

---

## What it is

365 Connect connects you to a server you already have. It speaks two protocols only:

| Protocol | How it works | What you give it |
|---|---|---|
| **OpenVPN** | The sing-box OpenVPN endpoint, inside a real `VpnService` tunnel | A `.ovpn` file, or the fields of one |
| **OpenConnect** | The OpenConnect library through its JNI wrapper | Server, gateway group, user and password, or a certificate |

Nothing else is in the app: no subscription links, no share links, no proxy
protocols, no donation page, no advertising channel.

## Platforms

| System | Packages |
|---|---|
| Android 8.0+ | APK for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`; one AAB for stores |
| Linux x86_64 | `.deb` installer and a portable `.tar.gz` |
| Windows x64 / ARM64 | `.msi` installer and portable `.zip`, built with `:desktop:packageMsi` |
| macOS Apple Silicon / Intel | `.dmg`, built with `:desktop:packageDmg` |

All packages carry the same version number and come from the same source. The Windows and
macOS installers are built on those systems, because `jpackage` cannot make them on Linux.

## Features

- Add a server by importing a `.ovpn` file, or by filling in an OpenConnect profile.
- Server templates: save a profile once, reuse it many times.
- Auto-connect on start, and auto-reconnect after a network change.
- Kill switch: no traffic leaves the device if the tunnel drops.
- Per-app routing on Android, DNS override, IPv4/IPv6 switch.
- Live download and upload speed in the app, in the notification, and in the
  status bar chip.
- Material 3 design in light and dark, in English, Persian (RTL), Spanish,
  Russian and Chinese.

## Download

Take the file for your system from
[Releases](https://github.com/My-VEnZo/365-Connect/releases/latest).

**Android:** `365-Connect-<version>-arm64-v8a.apk` fits almost every phone.
Use `armeabi-v7a` for older 32-bit phones, `x86_64` for emulators and Intel
tablets. The `.aab` is for the Play Store.

**Linux:** `sudo apt install ./365-Connect-<version>-x86_64.deb`, or unpack the
`.tar.gz` and run `365Connect/bin/365Connect`.

**Windows:** run the `.msi`, or unpack the `.zip` and start `365Connect.exe`.

**macOS:** open the `.dmg` and drag the app to Applications. The build is not
notarized, so the first start needs right-click, then Open.

## Build from source

Needs JDK 17 and the Android SDK (platform 35, build-tools 35.0.0).

```sh
./tools/get-cores.sh android      # native cores for the APK
./gradlew :app:assembleRelease    # one APK per ABI

./tools/get-cores.sh linux        # native cores for the desktop app
./gradlew :desktop:packageDeb     # also packageRpm, packageMsi, packageDmg
```

`local.properties` must point at the SDK:

```properties
sdk.dir=/path/to/android-sdk
```

## Status of this build

The app compiles for Android, Linux, Windows and macOS, and the release APKs are
signed and checked with `apksigner` and `aapt2`. **No tunnel was opened against a
real server in the build environment**, because no device and no OpenVPN or
OpenConnect server were available there. Test a connection on your own device
before you rely on it.

## Security

- Profiles and passwords are stored with a Keystore AES-256-GCM key.
- Backups use PBKDF2-HMAC-SHA256 (120 000 rounds) and AES-GCM.
- Credentials never reach the log.
- The local SOCKS inbound that carries the OpenVPN tunnel listens on
  `127.0.0.1` only, on a random port, and closes with the tunnel.

## License

[AGPL-3.0](LICENSE). 365 Connect is a fork of
[ZedSecure](https://github.com/CluvexStudio/ZedSecure) by Cluvex Studio, and it
keeps the upstream licence and notices. It also links sing-box, which is
GPL-3.0; section 13 of GPL-3.0 allows that combination with AGPL-3.0 code.
See [NOTICE](NOTICE) for every component and its licence.

The full source of every release stays in this repository.
