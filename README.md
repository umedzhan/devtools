# DevTools

Android uchun developer toollari: shifrlash, kodlash, matn va tarmoq toollari hamda Postman'ga o'xshash API mijoz. Dizayn: Material 3 Expressive. Tillar: ingliz va tojik.

## Yig'ish

Android SDK 37.1 va JDK 21 kerak. `local.properties` da `sdk.dir` ko'rsatiladi.

```bash
./gradlew :app:assembleDebug        # APK: app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # mantiq va UI testlari, skrinshotlar: app/build/screenshots/
./gradlew :app:lintDebug
```

UI testlari Robolectric'da ishlaydi, emulator kerak emas. `assembleRelease` imzosiz APK beradi, uni F-Droid o'zi imzolaydi. O'z telefoningizga o'rnatish uchun: `./gradlew :app:assembleRelease -PlocalSign`. F-Droid sahifasi matni va rasmlari `fastlane/` da.

## Tuzilishi

| Papka | Vazifasi |
| --- | --- |
| `core/` | Toollar mantiqi, Android'ga bog'liq emas |
| `api/` | So'rov modeli, OkHttp, cURL va Postman importi, shifrlangan saqlash |
| `ui/` | Compose ekranlari |

Yangi tool qo'shish: mantiqni `core/` ga, ekranni `ui/tools/` ga yozing va `ToolRegistry.kt` ga bitta yozuv qo'shing. Ro'yxat, qidiruv va sevimlilar undan quriladi. Matnlar `values/strings.xml` va `values-tg/strings.xml` da.

## Parol bilan shifrlash formati

`DT1.` + Base64(`salt[16] | iv[12] | shifrlangan matn | tag[16]`)

Kalit: PBKDF2-HMAC-SHA256, 600 000 iteratsiya, 256 bit. Shifr: AES-256-GCM. Matn: UTF-8.

RSA: OAEP, SHA-256, MGF1 ham SHA-256. Kalitlar: X.509 (ochiq) va PKCS#8 (maxfiy) PEM.

## Maxfiylik

Internetga faqat API mijoz chiqadi. So'rovlar, tarix va muhitlar Android Keystore kaliti bilan shifrlanadi, backup o'chirilgan. Toollarga yozilgan parol va kalitlar diskka yozilmaydi. Oddiy `http://` ga ruxsat bor (lokal serverlar uchun), ilova bunda ogohlantiradi.

## Litsenziyalar

DevTools: GPL-3.0, matni [LICENSE](LICENSE) da.

JetBrains Mono shrifti: SIL OFL 1.1, `licenses/JetBrainsMono-OFL.txt`. Dizayn skilli `.claude/skills/material-expressive-skill/` da, MIT.
