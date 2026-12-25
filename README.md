# RallarMekk Mobil

> **Beta (v0.9.0-beta.7).** This is an early public test version. Expect rough edges.

RallarMekk Mobil is an Android app for [Lyrion Music Server](https://lyrion.org/). It controls your players, plays music on the phone, and works in the car with Android Auto. Away from home it can reach your server through an SSH tunnel, without a VPN.

It is the companion to [RallarMekk](https://github.com/Heggen28/RallarMekk), a set of plugins for Lyrion and applets for Squeezebox. The app also works with a plain Lyrion server on your home network, with fewer sources and menus.

RallarMekk Mobil is independent open source software. It is not affiliated with, endorsed by or supported by Lyrion, NRK, MET Norway/Yr, Pocket Casts, TIDAL, Spotify, Radio Paradise, Roon, Google or Android Auto. All names and trademarks belong to their owners. Some sources require your own account with the service.

---

## Will it work for me?

**Check this list before you install.** It tells you what is tested, what should work but is not tested, and what does not work. "Tested" means tested during development. Earlier builds have been used on one Android phone at home and with Android Auto. The Bluetooth and volume fixes in this build have only passed automated tests so far.

| Your server | At home | Away from home |
| :--- | :--- | :--- |
| **piCorePlayer, Lyrion 9.1, with the RallarMekk plugins** | **Yes, tested** | Yes, through the SSH tunnel. For experienced users: it needs OpenSSH on the server and one forwarded port in the router |
| **Lyrion 9.x or 8.x without RallarMekk**, or on other Linux, Docker, NAS, Windows or macOS | Should work, not tested. Fewer sources and menus | Not with the SSH tunnel. Use a VPN |

| Your phone and car | Works? |
| :--- | :--- |
| **Android 8.0 or newer, 64-bit ARM (`arm64-v8a`)** | **Yes.** Most phones from recent years |
| 32-bit phones, x86 tablets and emulators | No |
| iPhone and iPad, and CarPlay | No |
| **Android Auto** | **Yes**, but you must switch on "Unknown sources", or install from a PC (see [Install](#install)) |
| Cars with Android built in (Android Automotive) | No |

| Source | What it needs |
| :--- | :--- |
| Your own library | Nothing more than Lyrion |
| TIDAL, Spotify (Spotty), Radio Paradise | The Lyrion plugin for the service, and your own account where the service requires it |
| NRK Radio, Pocket Casts | The [RallarMekk plugins](https://github.com/Heggen28/RallarMekk). Seeking back in live NRK also needs the PlayHLS plugin |

**Language:** English and Norwegian. The app follows the language of the phone. On Android 13 or newer you can also choose the language for this app in the phone settings.

### Kort på norsk

- **Sikrest:** Lyrion 9.1 på piCorePlayer med RallarMekk-utvidelsene, og en 64-bits Android-telefon med Android 8.0 eller nyere.
- **Andre Lyrion-servere:** appen bør virke hjemme, men det er ikke prøvd. Utenfor hjemmet må du bruke VPN.
- **iPhone, CarPlay og biler med innebygd Android** støttes ikke.
- **Android Auto** krever «Ukjente kilder» eller installasjon fra en PC.
- Tidligere utgaver er brukt på én telefon hjemme og med Android Auto. Rettingene for Bluetooth og volum i denne utgaven er foreløpig bare prøvd med automatiske tester.

---

## What it does

- **Remote control:** choose a player, see what is playing, change volume, seek, and work with the queue. Long programmes have a two-step scrubber with undo.
- **Plays on the phone:** the phone becomes a Lyrion player of its own, with lock screen controls and a Quick Settings tile.
- **Sources:** your own library, TIDAL, Spotify (Spotty) and Radio Paradise when the Lyrion plugins are installed. NRK Radio and Pocket Casts when the [RallarMekk plugins](https://github.com/Heggen28/RallarMekk) are installed.
- **Pocket Casts:** global search across podcasts and episodes, Discover (regions, sections and categories), podcast pages with subscribe/unsubscribe and all episodes with sorting, search and an archived toggle, Up Next queue management (play next, play last, reorder, remove and clear queue), episode actions (played/unplayed, star/unstar, archive/unarchive), show notes and chapters, Plus-gated folders (browse, create, rename, color, move podcasts and delete), smart filters and manual playlists, plus starred episodes and listening history. Bookmarks and Cloud Files are deferred for a later release.
- **Android Auto:** four tabs and a 3×3 tile board. Menus are stored on the phone, so they open at once while the connection is being made.
- **Away from home:** an SSH tunnel with a key made on the phone. The app switches between home Wi-Fi and the tunnel by itself.

---

## Install

1. Download the newest `.apk` from [Releases](https://github.com/Heggen28/RallarMekk-Mobil/releases) on the phone and open it. Android may ask you to allow installation from the browser, and Google Play Protect may show a warning because the app does not come from Google Play.
2. Connect to your server:
   - **With RallarMekk:** install **RallarMekk Mobile Server** on Lyrion from this plugin address, open its settings page, make a QR code, and scan it in the app on your home Wi-Fi.

     ```text
     https://github.com/Heggen28/RallarMekk/releases/latest/download/repo.xml
     ```

   - **Without RallarMekk:** choose manual setup in the app and enter the address of your Lyrion server. This works on your home network, or through a VPN you already have.

**Android Auto** hides apps that do not come from Google Play. Either switch on **Unknown sources** in the developer settings of Android Auto, or install the app from a PC:

```bash
adb install -r -i com.android.vending RallarMekk-Mobil-v0.9.0-beta.7.apk
```

**Update** by installing the new version on top of the old one. Do not uninstall the app or clear its data first. That deletes the key and the player address (virtual MAC) of the phone, and you must pair it again.

---

## Norsk hurtigstart

1. **Last ned** den nyeste `.apk`-filen fra [Releases](https://github.com/Heggen28/RallarMekk-Mobil/releases) på telefonen, og åpne den. Play Protect kan vise en advarsel fordi appen ikke kommer fra Google Play.
2. **Koble til hjemme på Wi-Fi.** Installer utvidelsen RallarMekk Mobilserver i Lyrion, lag en QR-kode på innstillingssiden, og skann den i appen. Koden varer i fem minutter. Har du en vanlig Lyrion-server uten RallarMekk, velger du manuelt oppsett og skriver inn adressen.
3. **Android Auto:** Slå på «Ukjente kilder» i utviklerinnstillingene til Android Auto, eller installer appen fra en PC med `adb install -r -i com.android.vending <fil>.apk`.
4. **Oppdatering:** Installer alltid den nye versjonen oppå den gamle (`-r` med ADB). Ikke avinstaller først. Da beholder telefonen nøkkelen og den virtuelle MAC-adressen, og du slipper å pare på nytt.

---

## Security in short

- Anyone who can reach Lyrion on port 9000 has full control of Lyrion. Never forward port 9000 or 3483 in your router.
- The phone makes its own Ed25519 key and stores it encrypted with the Android Keystore. The key is not part of backups.
- The app checks the SSH host key of the server. On Wi-Fi it checks that it has found your own server before it connects directly.
- If you lose the phone, block it on the settings page of RallarMekk Mobile Server.

See [SECURITY.md](SECURITY.md) for the details.

---

## Build from source

The easiest way is GitHub Actions. A fork builds and tests a debug APK without any secrets. Signed releases need the repository secrets `SIGNING_KEY_B64`, `KEY_ALIAS`, `STORE_PASS` and `KEY_PASS`.

A local build needs JDK 17 and the Android SDK 35. The audio engine `libsqueezelite.so` must be built first, and **that script requires Ubuntu or Debian, or WSL on Windows**:

```bash
bash scripts/build_squeezelite_native.sh
./gradlew test assembleDebug
```

---

## Credits

- **[Squeezelite](https://github.com/ralph-irving/squeezelite)**: Adrian Smith, Ralph Irving and Craig Drummond (GPL-3.0), with DSD code by Sebastian Gesemann (BSD-2-Clause). The app uses the Android build from [CDrummond/squeezelite](https://github.com/CDrummond/squeezelite), which also builds in open source audio libraries, among them FFmpeg, FLAC, mpg123, FAAD2, Ogg, Vorbis and Opus.
- **[mwiede/jsch](https://github.com/mwiede/jsch)** (BSD-3-Clause) for SSH, and **[Bouncy Castle](https://www.bouncycastle.org/)** (MIT) for keys.
- **[ZXing](https://github.com/zxing/zxing)** and **[zxing-android-embedded](https://github.com/journeyapps/zxing-android-embedded)** (Apache-2.0) for QR codes.
- **AndroidX, Jetpack Compose, Media3 and Guava** (Apache-2.0).

## License

[GNU General Public License v3.0](LICENSE).
