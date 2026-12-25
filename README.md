# DevTools

Offline developer tools with a built-in API client for Android. Material 3 Expressive design, in English and Tajik.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="24%" alt="List of tools">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="24%" alt="Text encrypted with AES">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="24%" alt="API client showing a 200 response">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="24%" alt="Dark theme in Tajik">
</p>

## Features

| Group | Tools |
| --- | --- |
| Encryption | AES (password or key), RSA-OAEP, hashes, HMAC, JWT, password generator, UUID |
| Encoding and converters | Base64, URL, HTML, hex, JSON ↔ YAML, JSON ↔ CSV, number bases, Unix time, colors |
| Text and code | JSON formatter, regex tester, text diff, Markdown preview, letter case |
| Network and more | QR codes, cron, HTTP status codes, URL parser, IPv4 subnets |

The API client sends HTTP requests with parameters, headers, body and authentication. It has collections, environment variables and history, and it imports cURL commands and Postman collections (v2.0 and v2.1).

## Privacy

- No ads, trackers or accounts. The only permission is `INTERNET`.
- Only the API client uses the network, and only for the addresses you enter.
- Saved requests, history and environments are encrypted with an Android Keystore key and left out of backups.
- Passwords and keys typed into the tools are never written to storage.
- Plain `http://` is allowed so that you can test local servers. The app shows a warning when you use it.

## Build

You need JDK 21 and the Android SDK (platform 37.1). Set `sdk.dir` in `local.properties` or the `ANDROID_HOME` variable.

```bash
./gradlew :app:assembleDebug                  # debug APK
./gradlew :app:assembleRelease                # unsigned release APK, as F-Droid builds it
./gradlew :app:assembleRelease -PlocalSign    # release APK signed with your debug key
./gradlew :app:testDebugUnitTest              # unit and UI tests, screenshots in app/build/screenshots/
./gradlew :app:lintDebug
```

The UI tests run on Robolectric, so no emulator is needed.

## Code layout

| Directory | Contents |
| --- | --- |
| `core/` | Tool logic, independent of Android |
| `api/` | Request model, HTTP, cURL and Postman import, encrypted storage |
| `ui/` | Compose screens |

To add a tool, put its logic in `core/` and its screen in `ui/tools/`, then add one entry to `ToolRegistry.kt`. The list, search and favorites are built from that registry. Strings are in `values/strings.xml` and `values-tg/strings.xml`.

## Password encryption format

`DT1.` + Base64(`salt[16] | iv[12] | ciphertext | tag[16]`)

- Key: PBKDF2-HMAC-SHA256, 600,000 iterations, 256 bits
- Cipher: AES-256-GCM over UTF-8 text

RSA uses OAEP with SHA-256 for both the hash and MGF1. Keys are PEM: X.509 for public, PKCS#8 for private.

## License

DevTools is licensed under [GPL-3.0](LICENSE).

The JetBrains Mono font is under the [SIL Open Font License 1.1](licenses/JetBrainsMono-OFL.txt). The design guidance in `.claude/skills/material-expressive-skill/` is under the MIT license.
